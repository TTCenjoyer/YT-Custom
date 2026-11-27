package pl.ttc.spokojny

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.FileProvider
import androidx.work.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class UpdateState(
    val automatic: Boolean = true,
    val phase: String = "idle",
    val version: String? = null,
    val progress: Int? = null,
    val message: String = "Sprawdzanie przy uruchomieniu i co 12 godzin. Pobieranie automatyczne przez Wi-Fi.",
)

private data class ReleaseAsset(val version: ReleaseVersion, val url: String, val size: Long, val digest: String?)

class AppUpdater(private val context: Context) {
    private val disk = context.getSharedPreferences("updates", Context.MODE_PRIVATE)
    private val directory = File(context.filesDir, "updates").apply { mkdirs() }
    private val mutex = Mutex()
    private val client = OkHttpClient.Builder().callTimeout(4, TimeUnit.MINUTES).build()
    private val mutable = MutableStateFlow(UpdateState(automatic = disk.getBoolean("automatic", true)))
    val state = mutable.asStateFlow()

    init {
        val saved = disk.getString("ready", null)?.let(ReleaseVersion::parse)
        if (saved != null && saved > installedVersion() && apk(saved).isFile) {
            mutable.value = mutable.value.copy(phase = "ready", version = saved.toString(), message = "Aktualizacja jest pobrana. Zatwierdź instalację w Androidzie.")
        }
    }

    fun start() = schedule()

    fun automatic(enabled: Boolean) {
        disk.edit().putBoolean("automatic", enabled).apply()
        mutable.value = mutable.value.copy(automatic = enabled)
        schedule()
    }

    private fun schedule() {
        val manager = WorkManager.getInstance(context)
        if (!state.value.automatic) {
            manager.cancelUniqueWork("github-updates")
            return
        }
        val request = PeriodicWorkRequestBuilder<UpdateWorker>(12, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED).build())
            .build()
        manager.enqueueUniquePeriodicWork("github-updates", ExistingPeriodicWorkPolicy.KEEP, request)
    }

    suspend fun check(manual: Boolean = false) = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (!manual && (!state.value.automatic ||
                    System.currentTimeMillis() - disk.getLong("checked", 0) < 6 * 60 * 60_000L)) return@withLock
            val before = state.value
            mutable.value = before.copy(phase = "checking", message = "Sprawdzam wydania GitHuba…")
            try {
                val asset = latest()
                if (asset == null) {
                    disk.edit().putLong("checked", System.currentTimeMillis()).remove("ready").apply()
                    mutable.value = state.value.copy(phase = "current", version = null, message = "Masz aktualną wersję " + BuildConfig.VERSION_NAME + ".")
                    return@withLock
                }
                val version = asset.version.toString()
                if (apk(asset.version).isFile && verify(apk(asset.version), asset.version)) {
                    mutable.value = state.value.copy(phase = "ready", version = version, message = "Aktualizacja jest gotowa do instalacji.")
                    return@withLock
                }
                val network = context.getSystemService(ConnectivityManager::class.java)
                if (!manual && network.isActiveNetworkMetered) {
                    mutable.value = state.value.copy(phase = "wifi", version = version, message = "Nowa wersja czeka na Wi-Fi. Możesz też pobrać ją ręcznie.")
                    return@withLock
                }
                mutable.value = state.value.copy(phase = "downloading", version = version, progress = 0, message = "Pobieram aktualizację…")
                download(asset)
                disk.edit().putString("ready", version).putLong("checked", System.currentTimeMillis()).apply()
                mutable.value = state.value.copy(phase = "ready", version = version, progress = null,
                    message = "Aktualizacja jest pobrana. Zatwierdź instalację w Androidzie.")
                notifyReady(version)
            } catch (error: Exception) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                mutable.value = before.copy(message = "Nie udało się sprawdzić lub pobrać aktualizacji. Spróbuj ponownie.")
            }
        }
    }

    private fun latest(): ReleaseAsset? {
        val request = Request.Builder()
            .url("https://api.github.com/repos/TTCenjoyer/YT-Custom/releases?per_page=20")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "YT-Custom/" + BuildConfig.VERSION_NAME)
            .build()
        val releases = client.newCall(request).execute().use {
            if (!it.isSuccessful) throw IOException("GitHub HTTP " + it.code)
            JSONArray(it.body!!.string())
        }
        val prefix = if (BuildConfig.MUSIC) "Spokojna-Muzyka-" else "Spokojny-Video-"
        return (0 until releases.length()).mapNotNull { index ->
            val release = releases.getJSONObject(index)
            if (release.optBoolean("draft")) return@mapNotNull null
            val version = ReleaseVersion.parse(release.optString("tag_name")) ?: return@mapNotNull null
            if (version <= installedVersion()) return@mapNotNull null
            val assets = release.optJSONArray("assets") ?: return@mapNotNull null
            val asset = (0 until assets.length()).map { assets.getJSONObject(it) }
                .firstOrNull { it.optString("name") == prefix + version + ".apk" && it.optString("state") == "uploaded" }
                ?: return@mapNotNull null
            val url = asset.optString("browser_download_url")
            val size = asset.optLong("size")
            if (!trustedUpdateUrl(url) || size !in 1..200_000_000L) return@mapNotNull null
            ReleaseAsset(version, url, size, asset.optString("digest").takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:"))
        }.maxByOrNull { it.version }
    }

    private fun download(asset: ReleaseAsset) {
        val part = File(directory, "download.part")
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            client.newCall(Request.Builder().url(asset.url).build()).execute().use { response ->
                if (!response.isSuccessful) throw IOException("Download HTTP " + response.code)
                val body = response.body ?: throw IOException("Empty download")
                var bytes = 0L
                body.byteStream().use { input ->
                    part.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            bytes += count
                            if (bytes > asset.size) throw IOException("Wrong size")
                            digest.update(buffer, 0, count)
                            output.write(buffer, 0, count)
                            val progress = (bytes * 100 / asset.size).toInt()
                            if (progress != state.value.progress) mutable.value = state.value.copy(progress = progress)
                        }
                    }
                }
                if (bytes != asset.size) throw IOException("Incomplete download")
            }
            val hash = digest.digest().joinToString("") { "%02x".format(it) }
            if (asset.digest != null && !hash.equals(asset.digest, true)) throw IOException("Wrong digest")
            if (!verify(part, asset.version)) throw IOException("Wrong package, version or signing key")
            if (!part.renameTo(apk(asset.version))) throw IOException("Cannot save update")
        } finally {
            part.delete()
        }
    }

    @Suppress("DEPRECATION")
    private fun verify(file: File, expected: ReleaseVersion): Boolean {
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val archive = context.packageManager.getPackageArchiveInfo(file.path, flags) ?: return false
        val installed = context.packageManager.getPackageInfo(context.packageName, flags)
        fun code(info: PackageInfo) = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
        fun certificates(info: PackageInfo): Set<String> {
            val signatures = if (Build.VERSION.SDK_INT >= 28) info.signingInfo?.apkContentsSigners else info.signatures
            return signatures.orEmpty().map { it.toCharsString() }.toSet()
        }
        return archive.packageName == context.packageName && code(archive) > code(installed) &&
            ReleaseVersion.parse(archive.versionName.orEmpty()) == expected &&
            certificates(installed).isNotEmpty() && certificates(archive) == certificates(installed)
    }

    fun install() {
        val version = state.value.version?.let(ReleaseVersion::parse) ?: return
        val file = apk(version)
        if (!file.isFile || !verify(file, version)) {
            mutable.value = state.value.copy(phase = "idle", message = "Pobierz aktualizację ponownie.")
            return
        }
        if (!context.packageManager.canRequestPackageInstalls()) {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + context.packageName))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.onSuccess {
                mutable.value = state.value.copy(message = "Zezwól tej aplikacji na instalowanie aktualizacji i kliknij „Zainstaluj” ponownie.")
            }.onFailure {
                mutable.value = state.value.copy(message = "Otwórz ustawienia Androida i zezwól tej aplikacji na instalowanie aktualizacji.")
            }
            return
        }
        val uri = FileProvider.getUriForFile(context, context.packageName + ".updates", file)
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            mutable.value = state.value.copy(message = "Android nie mógł otworzyć instalatora. Spróbuj ponownie.")
        }
    }

    private fun notifyReady(version: String) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("updates", "Aktualizacje", NotificationManager.IMPORTANCE_DEFAULT))
        val intent = PendingIntent.getActivity(context, 10, Intent(context, MainActivity::class.java)
            .putExtra("updates", true), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = NotificationCompat.Builder(context, "updates")
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Aktualizacja " + version + " jest gotowa")
            .setContentText(context.getString(pl.ttc.spokojny.R.string.app_name))
            .setContentIntent(intent).setAutoCancel(true).build()
        runCatching { NotificationManagerCompat.from(context).notify(10, notification) }
    }

    private fun installedVersion() = ReleaseVersion.parse(BuildConfig.VERSION_NAME)!!
    private fun apk(version: ReleaseVersion) = File(directory, "$version.apk")
}

class UpdateWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        (applicationContext as ClientApplication).updater.check()
        return Result.success()
    }
}
