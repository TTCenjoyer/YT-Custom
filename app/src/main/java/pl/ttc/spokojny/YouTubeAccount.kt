package pl.ttc.spokojny

import android.accounts.Account
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.activity.result.IntentSenderRequest
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.identity.RevokeAccessRequest
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class AccountStatus(
    val connected: Boolean = false,
    val busy: Boolean = false,
    val message: String = if (BuildConfig.MUSIC) "Połącz konto, aby zobaczyć swoje playlisty YouTube."
        else "Połącz konto, aby zobaczyć subskrypcje i playlisty YouTube.",
)

data class AccountItem(
    val id: String,
    val title: String,
    val thumbnail: String,
    val channel: String,
    val channelId: String,
    val count: Int?,
    val videoId: String = "",
) {
    fun clip() = Clip(videoId.ifBlank { id }, title, channel,
        if (channelId.isBlank()) "" else "https://www.youtube.com/channel/$channelId", thumbnail)
}

data class AccountPage(val items: List<AccountItem>, val next: String)

class YouTubeAccount(private val context: Context) {
    private val mutable = MutableStateFlow(AccountStatus())
    val state = mutable.asStateFlow()
    @Volatile private var accessToken: String? = null
    @Volatile private var account: Account? = null
    @Volatile private var tokenTime = 0L
    private val remembered = context.getSharedPreferences("youtube-account-v1", Context.MODE_PRIVATE)
    private val jobs = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val refresh = Mutex()
    private var lastRestore = -30_000L
    private val generation = AtomicLong()
    private val scope = Scope("https://www.googleapis.com/auth/youtube.readonly")

    fun restore() {
        if (!remembered.getBoolean("restore", true) || state.value.busy) return
        if (accessToken != null && SystemClock.elapsedRealtime() - tokenTime < 45 * 60_000L) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastRestore < 30_000L) return
        lastRestore = now
        val session = generation.get()
        if (!state.value.connected) mutable.value = AccountStatus(busy = true, message = "Przywracam połączenie z YouTube…")
        jobs.launch {
            try {
                token()
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (error: Exception) {
                if (generation.get() == session) {
                    if (error.message == "GOOGLE_RECONNECT") requireConnection() else fail(error)
                }
            }
        }
    }

    private suspend fun token(rejected: String? = null): String = refresh.withLock {
        val existing = accessToken
        if (existing != null && existing != rejected && SystemClock.elapsedRealtime() - tokenTime < 45 * 60_000L) return@withLock existing
        if (!remembered.getBoolean("restore", true)) throw kotlinx.coroutines.CancellationException("Account disconnected")
        val session = generation.get()
        val client = Identity.getAuthorizationClient(context)
        if (rejected != null && rejected == existing) {
            client.clearToken(ClearTokenRequest.builder().setToken(rejected).build()).accountResult()
        }
        val result = client.authorize(AuthorizationRequest.builder().setRequestedScopes(listOf(scope)).build()).accountResult()
        if (generation.get() != session) throw kotlinx.coroutines.CancellationException("Account changed")
        if (result.hasResolution() || result.accessToken.isNullOrBlank() || scope.scopeUri !in result.grantedScopes) {
            throw IOException("GOOGLE_RECONNECT")
        }
        accept(result)
        accessToken ?: throw IOException("GOOGLE_RECONNECT")
    }

    private fun requireConnection() {
        generation.incrementAndGet()
        accessToken = null
        account = null
        mutable.value = AccountStatus(message = "Google wymaga potwierdzenia dostępu. Połącz konto ponownie.")
    }

    fun connect(activity: Activity, launch: (IntentSenderRequest) -> Unit) {
        if (state.value.busy) return
        val session = generation.incrementAndGet()
        accessToken = null
        account = null
        mutable.value = AccountStatus(busy = true, message = "Otwieram zgodę Google…")
        val client = Identity.getAuthorizationClient(activity)
        client.authorize(AuthorizationRequest.builder().setRequestedScopes(listOf(scope)).build())
            .addOnSuccessListener { result ->
                if (generation.get() != session) return@addOnSuccessListener
                if (result.hasResolution()) {
                    val pending = result.pendingIntent
                    if (pending == null) fail()
                    else runCatching { launch(IntentSenderRequest.Builder(pending.intentSender).build()) }
                        .onFailure { fail() }
                } else accept(result)
            }
            .addOnFailureListener { if (generation.get() == session) fail(it) }
    }

    fun finish(data: Intent?) {
        if (data == null) {
            mutable.value = AccountStatus(message = "Łączenie konta zostało anulowane.")
            return
        }
        runCatching { Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data) }
            .onSuccess(::accept).onFailure(::fail)
    }

    @Suppress("DEPRECATION")
    private fun accept(result: AuthorizationResult) {
        val token = result.accessToken
        if (token.isNullOrBlank() || scope.scopeUri !in result.grantedScopes) {
            fail()
            return
        }
        generation.incrementAndGet()
        accessToken = token
        tokenTime = SystemClock.elapsedRealtime()
        remembered.edit().putBoolean("restore", true).apply()
        account = result.toGoogleSignInAccount()?.account
        mutable.value = AccountStatus(connected = true, message = "Połączono z YouTube. Dostęp tylko do odczytu.")
    }

    private fun fail(error: Throwable? = null) {
        mutable.value = AccountStatus(message = if (error is ApiException && error.statusCode == 10)
            "Google wymaga rejestracji tej aplikacji i jej podpisu w Google Cloud."
        else "Nie udało się połączyć konta. Sprawdź usługi Google Play i konfigurację OAuth.")
    }

    fun disconnect() {
        val selected = account
        val token = accessToken
        val session = generation.incrementAndGet()
        remembered.edit().putBoolean("restore", false).apply()
        accessToken = null
        account = null
        mutable.value = AccountStatus(message = "Odłączono konto od aplikacji.")
        val client = Identity.getAuthorizationClient(context)
        if (selected != null) {
            client.revokeAccess(RevokeAccessRequest.builder().setAccount(selected).setScopes(listOf(scope)).build())
                .addOnFailureListener {
                    if (generation.get() == session) mutable.value = AccountStatus(message = "Konto odłączono lokalnie. Dostęp aplikacji możesz też cofnąć w ustawieniach konta Google.")
                }
        } else if (token != null) {
            client.clearToken(ClearTokenRequest.builder().setToken(token).build())
        }
    }

    suspend fun load(kind: String, id: String = "", page: String = ""): AccountPage = withContext(Dispatchers.IO) {
        try {
            val current = token()
            try {
                fetch(current, kind, id, page)
            } catch (error: IOException) {
                if (error.message != "AUTH_REQUIRED") throw error
                fetch(token(rejected = current), kind, id, page)
            }
        } catch (error: IOException) {
            if (error.message == "GOOGLE_RECONNECT" || error.message == "AUTH_REQUIRED") {
                requireConnection()
                throw IOException("Google wymaga potwierdzenia dostępu. Połącz konto ponownie.")
            }
            throw error
        }
    }

    private fun fetch(token: String, kind: String, id: String, page: String): AccountPage {
        val session = generation.get()
        val data = try {
            RustCore.execute(JSONObject().put("operation", "account").put("token", token)
                .put("kind", kind).put("id", id).put("page", page)).getJSONObject("data")
        } catch (error: IOException) {
            if (generation.get() != session) throw kotlinx.coroutines.CancellationException("Account changed")
            throw error
        }
        if (generation.get() != session) throw kotlinx.coroutines.CancellationException("Account changed")
        val items = data.getJSONArray("items")
        return AccountPage((0 until items.length()).map { index ->
            val item = items.getJSONObject(index)
            AccountItem(item.getString("id"), item.optString("title"), item.optString("thumbnail"),
                item.optString("channel"), item.optString("channelId"),
                if (item.isNull("count")) null else item.getInt("count"), item.optString("videoId"))
        }, data.optString("next"))
    }
}

private suspend fun <T> Task<T>.accountResult(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { if (continuation.isActive) continuation.resume(it) }
    addOnFailureListener { if (continuation.isActive) continuation.resumeWithException(it) }
    addOnCanceledListener { continuation.cancel() }
}
