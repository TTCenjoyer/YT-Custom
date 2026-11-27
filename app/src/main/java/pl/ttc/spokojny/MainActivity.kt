package pl.ttc.spokojny

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider

class MainActivity : ComponentActivity() {
    private lateinit var model: MainViewModel
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        model = ViewModelProvider(this)[MainViewModel::class.java]
        setContent { ClientUi(model) }
        handle(intent)
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }
    private fun handle(intent: Intent?) {
        val link = intent?.dataString ?: intent?.getStringExtra(Intent.EXTRA_TEXT) ?: return
        window.decorView.postDelayed({ model.openLink(link) }, 700)
    }
    override fun onStart() {
        super.onStart()
        if (::model.isInitialized) model.setVideoVisible(true)
    }
    override fun onStop() {
        if (::model.isInitialized) model.setVideoVisible(false)
        super.onStop()
    }
}
