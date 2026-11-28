package pl.ttc.spokojny

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

/** One-time migration screen for the Video and Music bridge releases. */
class MainActivity : ComponentActivity() {
    private val bridge by lazy { BridgeMigration(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val state by bridge.state.collectAsStateWithLifecycle()
            BridgeMigrationScreen(state, bridge::install, bridge::openNewApp,
                retry = { lifecycleScope.launch { bridge.prepareAndOffer() } })
        }
        lifecycleScope.launch { bridge.prepareAndOffer() }
    }

    override fun onStart() {
        super.onStart()
        bridge.refresh()
    }
}
