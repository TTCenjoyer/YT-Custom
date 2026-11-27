package pl.ttc.spokojny

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var model: MainViewModel
    private val authorize = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult()) {
        (application as ClientApplication).account.finish(it.data)
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        val preferences = (application as ClientApplication).preferences
        setTheme(if (preferences.state.value.darkMode) R.style.Theme_Spokojny else R.style.Theme_Spokojny_Light)
        super.onCreate(savedInstanceState)
        updateSystemBars(preferences.state.value.darkMode)
        model = ViewModelProvider(this)[MainViewModel::class.java]
        val setup = ViewModelProvider(this)[InterestSetupViewModel::class.java]
        setContent {
            val prefs by preferences.state.collectAsStateWithLifecycle()
            SideEffect { updateSystemBars(prefs.darkMode) }
            val connect = {
                (application as ClientApplication).account.connect(this, authorize::launch)
            }
            if (!prefs.interestSetupComplete) {
                InterestOnboarding(setup, prefs.darkMode, connect) {
                    model.clearMessage()
                    model.home()
                }
            } else ClientUi(model, onConnectAccount = connect)
        }
        handle(intent)
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }
    private fun updateSystemBars(dark: Boolean) {
        enableEdgeToEdge(
            statusBarStyle = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = when {
                !BuildConfig.MUSIC && dark -> SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                !BuildConfig.MUSIC -> SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                dark -> SystemBarStyle.dark(0xFF101411.toInt())
                else -> SystemBarStyle.light(0xFFF5F6F2.toInt(), 0xFF101411.toInt())
            },
        )
    }
    private fun handle(intent: Intent?) {
        if (intent?.getBooleanExtra("updates", false) == true) {
            if (!BuildConfig.MUSIC) model.showPlayer(false)
            model.tab("settings")
        }
        val link = intent?.dataString ?: intent?.getStringExtra(Intent.EXTRA_TEXT) ?: return
        window.decorView.postDelayed({ model.openLink(link) }, 700)
    }
    override fun onStart() {
        super.onStart()
        (application as ClientApplication).account.restore()
        if (::model.isInitialized) model.setVideoVisible(true)
        lifecycleScope.launch { (application as ClientApplication).updater.check() }
    }
    override fun onStop() {
        if (::model.isInitialized) model.setVideoVisible(false)
        super.onStop()
    }
}
