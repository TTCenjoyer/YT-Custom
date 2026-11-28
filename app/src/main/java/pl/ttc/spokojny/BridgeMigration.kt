package pl.ttc.spokojny

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

private const val NEW_PACKAGE = "app.morphe.android.youtube"
private const val NEW_VERSION = "21.47.483"
private const val NEW_SHA256 = "d0b21294071e21c40adc2431c716bd102512dcd16b49f5af1104e5c7592c0fa7"
private const val NEW_SIZE = 139_026_520L

data class BridgeState(
    val phase: String = "preparing",
    val progress: Int = 0,
    val message: String = "Przygotowuję nowy MyTube…",
)

class BridgeMigration(private val activity: ComponentActivity) {
    private val preferences = activity.getSharedPreferences("bridge-migration", 0)
    private val apk = File(activity.filesDir, "updates/MyTube-new.apk")
    private val mutable = MutableStateFlow(BridgeState())
    val state = mutable.asStateFlow()

    fun refresh() {
        if (newAppInstalled()) {
            mutable.value = BridgeState("installed", 100, "Nowy MyTube jest zainstalowany. Otwórz go z tego ekranu.")
        }
    }

    suspend fun prepareAndOffer() {
        if (newAppInstalled()) {
            refresh()
            return
        }
        mutable.value = BridgeState()
        try {
            withContext(Dispatchers.IO) {
                if (!validChecksum(apk)) {
                    apk.parentFile?.mkdirs()
                    val temporary = File(apk.parentFile, "MyTube-new.part")
                    try {
                        activity.assets.open("MyTube-new.apk").use { input ->
                            temporary.outputStream().use { output ->
                                val buffer = ByteArray(64 * 1024)
                                var copied = 0L
                                while (true) {
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    output.write(buffer, 0, count)
                                    copied += count
                                    val percent = (copied * 100 / NEW_SIZE).toInt().coerceIn(0, 100)
                                    if (percent != mutable.value.progress) {
                                        mutable.value = BridgeState("preparing", percent, "Przygotowuję nowy MyTube… $percent%")
                                    }
                                }
                            }
                        }
                        if (!validChecksum(temporary) || !validPackage(temporary)) {
                            throw IllegalStateException("Plik nowej aplikacji nie przeszedł weryfikacji.")
                        }
                        if (!temporary.renameTo(apk)) throw IllegalStateException("Nie mogę zapisać instalatora.")
                    } finally {
                        temporary.delete()
                    }
                }
                if (!validPackage(apk)) throw IllegalStateException("Nieprawidłowy pakiet nowej aplikacji.")
            }
            mutable.value = BridgeState("ready", 100, "Nowy MyTube jest gotowy. Android poprosi o potwierdzenie instalacji osobnej aplikacji.")
            if (!preferences.getBoolean("installer-opened", false)) install()
        } catch (error: Exception) {
            mutable.value = BridgeState("error", 0, error.message ?: "Nie udało się przygotować nowego MyTube.")
        }
    }

    fun install() {
        if (!apk.isFile || !validChecksum(apk) || !validPackage(apk)) {
            mutable.value = BridgeState("error", 0, "Plik instalacyjny jest uszkodzony. Przygotuj go ponownie.")
            return
        }
        if (!activity.packageManager.canRequestPackageInstalls()) {
            mutable.value = BridgeState("permission", 100,
                "Zezwól temu MyTube na instalowanie aplikacji i wróć tutaj. Potem kliknij „Zainstaluj nowy MyTube”.")
            activity.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${activity.packageName}")))
            return
        }
        val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.updates", apk)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        activity.startActivity(intent)
        preferences.edit().putBoolean("installer-opened", true).apply()
    }

    fun openNewApp() {
        val intent = activity.packageManager.getLaunchIntentForPackage(NEW_PACKAGE)
        if (intent != null) activity.startActivity(intent)
        else mutable.value = BridgeState("error", 0, "Nie mogę otworzyć nowego MyTube. Znajdź go na ekranie aplikacji.")
    }

    @Suppress("DEPRECATION")
    private fun newAppInstalled(): Boolean = runCatching {
        activity.packageManager.getPackageInfo(NEW_PACKAGE, 0).versionName == NEW_VERSION
    }.getOrDefault(false)

    @Suppress("DEPRECATION")
    private fun validPackage(file: File): Boolean {
        val info = activity.packageManager.getPackageArchiveInfo(file.path, 0) ?: return false
        return info.packageName == NEW_PACKAGE && info.versionName == NEW_VERSION
    }

    private fun validChecksum(file: File): Boolean {
        if (!file.isFile || file.length() != NEW_SIZE) return false
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) } == NEW_SHA256
    }
}

@Composable
fun BridgeMigrationScreen(state: BridgeState, install: () -> Unit, openNewApp: () -> Unit, retry: () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme()) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Nowy MyTube", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(12.dp))
                Text(state.message, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(24.dp))
                if (state.phase == "preparing") CircularProgressIndicator(progress = { state.progress / 100f })
                if (state.phase in listOf("ready", "permission")) {
                    Button(onClick = install, modifier = Modifier.fillMaxWidth()) { Text("Zainstaluj nowy MyTube") }
                }
                if (state.phase == "installed") {
                    Button(onClick = openNewApp, modifier = Modifier.fillMaxWidth()) { Text("Otwórz nowy MyTube") }
                }
                if (state.phase == "error") {
                    Button(onClick = retry, modifier = Modifier.fillMaxWidth()) { Text("Spróbuj ponownie") }
                }
                Spacer(Modifier.height(16.dp))
                Text("Nowa aplikacja pojawi się obok starej. Stary MyTube możesz później odinstalować; jego dane nie przeniosą się automatycznie.",
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
