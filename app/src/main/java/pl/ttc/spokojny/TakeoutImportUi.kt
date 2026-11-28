package pl.ttc.spokojny

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun TakeoutImportUi(onImported: (List<WatchEntry>) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            loading = true
            message = null
            try {
                val entries = withContext(Dispatchers.IO) { TakeoutImport.read(context, uri) }
                onImported(entries)
                message = "Zaimportowano ${entries.size} ostatnich filmów do lokalnych poleceń."
            } catch (error: Exception) {
                message = error.message ?: "Nie udało się odczytać eksportu."
            } finally { loading = false }
        }
    }
    Column {
        Button(onClick = { picker.launch(arrayOf("*/*")) }, enabled = !loading) {
            Text("Importuj historię z Google Takeout")
        }
        Text("W Takeout wybierz YouTube i YouTube Music → historia oglądania → format JSON. " +
            "Wskaż pobrany ZIP lub plik watch-history.json. Dane zostają na telefonie.",
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
        message?.let { Text(it, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(top = 4.dp)) }
    }
}
