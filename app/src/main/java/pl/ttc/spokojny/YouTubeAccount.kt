package pl.ttc.spokojny

import android.accounts.Account
import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.activity.result.IntentSenderRequest
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.identity.RevokeAccessRequest
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.atomic.AtomicLong

data class AccountStatus(
    val connected: Boolean = false,
    val busy: Boolean = false,
    val message: String = "Połącz konto, aby zobaczyć subskrypcje i playlisty YouTube.",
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
    private var accessToken: String? = null
    private var account: Account? = null
    private val generation = AtomicLong()
    private val scope = Scope("https://www.googleapis.com/auth/youtube.readonly")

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
        val token = accessToken ?: throw IOException("Połącz konto YouTube.")
        val session = generation.get()
        try {
            val data = RustCore.execute(JSONObject().put("operation", "account").put("token", token)
                .put("kind", kind).put("id", id).put("page", page)).getJSONObject("data")
            if (generation.get() != session) throw kotlinx.coroutines.CancellationException("Account changed")
            val items = data.getJSONArray("items")
            AccountPage((0 until items.length()).map { index ->
                val item = items.getJSONObject(index)
                AccountItem(item.getString("id"), item.optString("title"), item.optString("thumbnail"),
                    item.optString("channel"), item.optString("channelId"),
                    if (item.isNull("count")) null else item.getInt("count"), item.optString("videoId"))
            }, data.optString("next"))
        } catch (error: IOException) {
            if (error.message == "AUTH_REQUIRED" && generation.get() == session) {
                accessToken = null
                Identity.getAuthorizationClient(context).clearToken(ClearTokenRequest.builder().setToken(token).build())
                mutable.value = AccountStatus(message = "Sesja wygasła. Połącz konto ponownie.")
                throw IOException("Sesja konta wygasła. Połącz konto ponownie.")
            }
            throw error
        }
    }
}
