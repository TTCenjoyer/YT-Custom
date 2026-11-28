package pl.ttc.spokojny

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var model: MainViewModel
    private val bridge by lazy { BridgeMigration(this) }
    private val authorize = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult()) {
        (application as ClientApplication).account.finish(it.data)
    }
    private val authorizeSubscription = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult()) {
        (application as ClientApplication).account.finishSubscription(it.data)
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        if (!BuildConfig.MUSIC) {
            super.onCreate(savedInstanceState)
            setContent {
                val state by bridge.state.collectAsStateWithLifecycle()
                BridgeMigrationScreen(state, bridge::install, bridge::openNewApp,
                    retry = { lifecycleScope.launch { bridge.prepareAndOffer() } })
            }
            lifecycleScope.launch { bridge.prepareAndOffer() }
            return
        }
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
            } else ClientUi(model, onConnectAccount = connect,
                onChangeSubscription = { channelId, subscribe, complete ->
                    (application as ClientApplication).account.changeSubscription(
                        this, authorizeSubscription::launch, channelId, subscribe, complete)
                })
        }
        handle(intent)
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (!BuildConfig.MUSIC) return
        handle(intent)
    }
    private fun updateSystemBars(dark: Boolean) {
        val transparent = android.graphics.Color.TRANSPARENT
        val darkNavigationScrim = if (BuildConfig.MUSIC) musicColorScheme(dark = true).surfaceContainer.toArgb()
            else transparent
        val navigationBar = if (dark) {
            SystemBarStyle.dark(darkNavigationScrim)
        } else {
            val lightNavigationScrim = if (BuildConfig.MUSIC) musicColorScheme(dark = false).surfaceContainer.toArgb()
                else transparent
            SystemBarStyle.light(lightNavigationScrim, darkNavigationScrim)
        }
        enableEdgeToEdge(
            statusBarStyle = if (dark) SystemBarStyle.dark(transparent)
                else SystemBarStyle.light(transparent, transparent),
            navigationBarStyle = navigationBar,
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
        if (!BuildConfig.MUSIC) {
            bridge.refresh()
            return
        }
        (application as ClientApplication).account.restore()
        if (::model.isInitialized) model.setVideoVisible(true)
        lifecycleScope.launch { (application as ClientApplication).updater.check() }
    }
    override fun onStop() {
        if (!BuildConfig.MUSIC) {
            super.onStop()
            return
        }
        if (::model.isInitialized) model.setVideoVisible(false)
        super.onStop()
    }
}
