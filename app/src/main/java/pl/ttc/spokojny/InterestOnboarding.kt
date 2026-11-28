package pl.ttc.spokojny

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun InterestOnboarding(model: InterestSetupViewModel, dark: Boolean, connect: () -> Unit, finished: () -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    val account by model.account.collectAsStateWithLifecycle()
    var manual by rememberSaveable { mutableStateOf("") }
    val colors = if (BuildConfig.MUSIC) {
        musicColorScheme(dark)
    } else if (dark) {
        darkColorScheme(primary = Color(0xFF8BD5B6), background = Color(0xFF101411), surface = Color(0xFF171C18))
    } else {
        lightColorScheme(primary = Color(0xFF19644F))
    }
    BackHandler(state.mode != "choice") { model.choose("choice") }
    MaterialTheme(colorScheme = colors) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            LazyColumn(Modifier.fillMaxSize().safeDrawingPadding(),
                contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                item {
                    Text("Witaj w " + androidx.compose.ui.res.stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(12.dp))
                    Text("Jak ustawić Twoje zainteresowania?", style = MaterialTheme.typography.titleLarge)
                    Text("Zaczynasz z pustą listą. Wybór zapisujemy w tej aplikacji; możesz zmienić zainteresowania później w ustawieniach.",
                        style = MaterialTheme.typography.bodyMedium)
                    if (BuildConfig.MUSIC) Text("MyTube Music ma własne zainteresowania. Nie pobiera ich z subskrypcji zwykłego YouTube.",
                        style = MaterialTheme.typography.bodyMedium)
                }
                when (state.mode) {
                    "choice" -> item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (!BuildConfig.MUSIC) Button(onClick = {
                                model.choose("subscriptions")
                                if (!account.connected && !account.busy) connect()
                            }, modifier = Modifier.fillMaxWidth()) { Text("Pobierz z subskrypcji YouTube") }
                            OutlinedButton(onClick = { model.choose("manual") }, modifier = Modifier.fillMaxWidth()) {
                                Text("Wpiszę samodzielnie")
                            }
                            OutlinedButton(onClick = { model.useHomeSnapshot(); finished() }, modifier = Modifier.fillMaxWidth()) {
                                Text("Wczytaj profil z mojej głównej")
                            }
                            TakeoutImportUi { entries -> model.importTakeout(entries); finished() }
                            TextButton(onClick = { model.skip(); finished() }, modifier = Modifier.fillMaxWidth()) {
                                Text("Pomiń na razie")
                            }
                        }
                    }
                    "manual" -> item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedTextField(value = manual, onValueChange = { manual = it },
                                label = { Text("Twoje zainteresowania") }, supportingText = { Text("Oddziel tematy przecinkami lub nowymi liniami.") },
                                modifier = Modifier.fillMaxWidth(), minLines = 3)
                            Button(onClick = { model.saveManual(manual); finished() },
                                enabled = manual.split(',', '\n', ';').any { it.isNotBlank() }) { Text("Zapisz i rozpocznij") }
                        }
                    }
                    "subscriptions" -> {
                        item {
                            Text("Wybierz kanały, które mają wpływać na polecenia. Ich nazwy staną się hasłami zainteresowań, a kanały dostaną lokalny priorytet.")
                            if (!account.connected) {
                                Text(account.message)
                                if (account.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                                else Button(onClick = connect) { Text("Połącz konto Google") }
                            } else if (state.loading) {
                                LinearProgressIndicator(Modifier.fillMaxWidth())
                                Text("Pobieram subskrypcje…")
                            }
                            state.error?.let {
                                Text(it, color = MaterialTheme.colorScheme.error)
                                OutlinedButton(onClick = model::loadSubscriptions) { Text("Spróbuj ponownie") }
                            }
                            if (state.loaded && state.channels.isEmpty()) Text("Nie znaleziono subskrypcji. Możesz wpisać zainteresowania lub pominąć ten krok.")
                            if (state.loaded && state.channels.isNotEmpty()) {
                                Button(onClick = { model.saveSubscriptions(); finished() },
                                    enabled = account.connected && state.selected.isNotEmpty()) {
                                    Text("Użyj wybranych kanałów (${state.selected.size})")
                                }
                            }
                        }
                        items(state.channels, key = { it.id }) { channel ->
                            Row(Modifier.fillMaxWidth().toggleable(value = channel.id in state.selected, role = Role.Checkbox,
                                onValueChange = { model.select(channel.id, it) }).padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = channel.id in state.selected, onCheckedChange = null)
                                Text(channel.title, modifier = Modifier.weight(1f).padding(start = 8.dp))
                            }
                        }
                        if (state.loaded && state.channels.isNotEmpty()) item {
                            Button(onClick = { model.saveSubscriptions(); finished() },
                                enabled = account.connected && state.selected.isNotEmpty()) {
                                Text("Użyj wybranych kanałów (${state.selected.size})")
                            }
                        }
                    }
                }
                if (state.mode != "choice") item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { model.choose("choice") }) { Text("Wróć") }
                        TextButton(onClick = { model.skip(); finished() }) { Text("Pomiń na razie") }
                    }
                }
            }
        }
    }
}
