package pl.ttc.spokojny

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var model: MainViewModel
    private val authorize = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult()) {
        (application as ClientApplication).account.finish(it.data)
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        model = ViewModelProvider(this)[MainViewModel::class.java]
        setContent { ClientUi(model, onConnectAccount = {
            (application as ClientApplication).account.connect(this, authorize::launch)
        }) }
        handle(intent)
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }
    private fun handle(intent: Intent?) {
        if (intent?.getBooleanExtra("updates", false) == true) model.tab("settings")
        val link = intent?.dataString ?: intent?.getStringExtra(Intent.EXTRA_TEXT) ?: return
        window.decorView.postDelayed({ model.openLink(link) }, 700)
    }
    override fun onStart() {
        super.onStart()
        if (::model.isInitialized) model.setVideoVisible(true)
        lifecycleScope.launch { (application as ClientApplication).updater.check() }
    }
    override fun onStop() {
        if (::model.isInitialized) model.setVideoVisible(false)
        super.onStop()
    }
}
