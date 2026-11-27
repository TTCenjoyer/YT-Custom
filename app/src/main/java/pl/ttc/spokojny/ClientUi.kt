package pl.ttc.spokojny

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import java.util.Locale
import kotlinx.coroutines.launch

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun ClientUi(model: MainViewModel, onConnectAccount: () -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    val player by model.controller.collectAsStateWithLifecycle()
    val account by model.accountStatus.collectAsStateWithLifecycle()
    val colors = if (BuildConfig.MUSIC) {
        musicColorScheme(state.preferences.darkMode)
    } else if (state.preferences.darkMode) {
        darkColorScheme(
            primary = Color(0xFF8BD5B6), onPrimary = Color(0xFF003829),
            primaryContainer = Color(0xFF16513F), onPrimaryContainer = Color(0xFFA6F2D1),
            secondary = Color(0xFFBBCAC0), onSecondary = Color(0xFF26352D),
            secondaryContainer = Color(0xFF35483D), onSecondaryContainer = Color(0xFFD7E8DC),
            background = Color(0xFF101411), onBackground = Color(0xFFE1E5DF),
            surface = Color(0xFF171C18), onSurface = Color(0xFFE1E5DF),
            surfaceVariant = Color(0xFF414942), onSurfaceVariant = Color(0xFFC1C9C0),
            surfaceDim = Color(0xFF101411), surfaceBright = Color(0xFF353B36),
            surfaceContainerLowest = Color(0xFF0B0F0C), surfaceContainerLow = Color(0xFF191E1A),
            surfaceContainer = Color(0xFF1D221E), surfaceContainerHigh = Color(0xFF272D28),
            surfaceContainerHighest = Color(0xFF323833), outline = Color(0xFF8B958C),
        )
    } else {
        val accent = Color(0xFF19644F)
        lightColorScheme(primary = accent, background = Color(0xFFF5F6F2),
            surface = Color(0xFFFCFDF9), secondaryContainer = accent.copy(alpha = .12f))
    }
    MaterialTheme(colorScheme = colors) {
        val snackbar = remember { SnackbarHostState() }
        LaunchedEffect(state.message) {
            state.message?.let { snackbar.showSnackbar(it); model.clearMessage() }
        }
        val libraryKind = state.libraryKind.takeIf { state.tab == "library" }
        val accountId = state.accountId.takeIf { libraryKind != null }
        val accountDetail = libraryKind == "playlist" || libraryKind == "channel"
        val listState = rememberLazyListState()
        val pinColumns = if (LocalConfiguration.current.screenWidthDp >= 600) 3 else 2
        LaunchedEffect(state.tab, libraryKind, accountId, state.showPlayer) {
            if (BuildConfig.MUSIC) listState.scrollToItem(0)
        }
        BackHandler(state.showPlayer || (BuildConfig.MUSIC && (accountDetail || state.tab == "settings"))) {
            when {
                state.showPlayer -> model.showPlayer(false)
                state.tab == "settings" -> model.closeMusicSettings()
                else -> model.accountBack()
            }
        }
        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                if (BuildConfig.MUSIC) {
                    MusicBottomBar(state, model)
                    return@Scaffold
                }
                Column {
                    state.current?.let { clip ->
                        Surface(tonalElevation = 3.dp, modifier = Modifier.clickable { model.showPlayer(true) }) {
                            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(clip.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                                    Text(clip.channel, style = MaterialTheme.typography.bodySmall)
                                }
                                TextButton(onClick = model::playPause) { Text(if (state.playing) "Pauza" else "Graj") }
                            }
                        }
                    }
                    NavigationBar {
                        listOf("home" to "Dla Ciebie", "search" to "Szukaj", "library" to "Zapisane", "settings" to "Ustawienia")
                            .map { (key, label) -> key to if (key == "library") "Biblioteka" else label }
                            .forEach { (key, label) ->
                                NavigationBarItem(selected = state.tab == key, onClick = {
                                    model.showPlayer(false); model.tab(key)
                                }, icon = { Text(when (key) { "home" -> "◉"; "search" -> "⌕"; "library" -> "♡"; else -> "⚙" }) },
                                    label = { Text(label) })
                            }
                    }
                }
            },
        ) { padding ->
            LazyColumn(Modifier.fillMaxSize().padding(padding), state = listState,
                contentPadding = if (BuildConfig.MUSIC) PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                    else PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(if (BuildConfig.MUSIC) 10.dp else 14.dp)) {
                item {
                    UpdateBanner()
                    if (BuildConfig.MUSIC) {
                        MusicHeader(state, model)
                    } else {
                        Text(androidx.compose.ui.res.stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Jednorazowo", modifier = Modifier.weight(1f))
                            Switch(checked = state.privateSession, onCheckedChange = { model.togglePrivate() })
                        }
                        if (state.privateSession) Text("Nowe odtworzenia pomijają historię i uczenie poleceń.",
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (state.showPlayer && state.current != null) {
                    item {
                        if (!BuildConfig.MUSIC) {
                            AndroidView(factory = { context ->
                                PlayerView(context).apply { this.player = player }
                            }, update = { it.player = player },
                                onRelease = { it.player = null },
                                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9))
                        } else {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                MusicArtwork(state.current!!.thumbnail, state.preferences.grayscale,
                                    Modifier.widthIn(max = 360.dp).fillMaxWidth().aspectRatio(1f), corner = 24.dp)
                            }
                        }
                        Text(state.current!!.title, style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(top = 12.dp))
                        Text(state.current!!.channel)
                        if (state.loadingPlayer) LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 10.dp))
                        Slider(value = state.position.toFloat().coerceIn(0f, state.duration.coerceAtLeast(1).toFloat()),
                            onValueChange = { model.seek(it.toLong()) },
                            valueRange = 0f..state.duration.coerceAtLeast(1).toFloat(), enabled = state.duration > 0)
                        Text(time(state.position / 1000) + " / " + time(state.duration / 1000),
                            style = MaterialTheme.typography.bodySmall)
                        Row {
                            Button(onClick = model::playPause) { Text(if (state.playing) "Pauza" else "Odtwórz") }
                            TextButton(onClick = model::next) { Text("Następny") }
                            TextButton(onClick = model::retry) { Text("Ponów") }
                        }
                        TextButton(onClick = model::excludeCurrent, enabled = !state.currentPrivate) {
                            Text(if (state.currentPrivate) "Pomijane w algorytmie" else "Pomiń w algorytmie")
                        }
                    }
                }
                if (state.tab == "settings" && !state.showPlayer) {
                    item {
                        AccountPanel(account, onConnectAccount, model::disconnectAccount)
                        SettingsPanel(state.preferences, model)
                    }
                } else if (!state.showPlayer) {
                    if (state.tab == "library") item {
                        AccountPanel(account, onConnectAccount, model::disconnectAccount)
                        Row(modifier = if (BuildConfig.MUSIC) Modifier.horizontalScroll(rememberScrollState()) else Modifier,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("saved" to "Zapisane", "subscriptions" to "Subskrypcje", "playlists" to "Playlisty")
                                .forEach { (key, label) ->
                                    FilterChip(selected = state.libraryKind == key, onClick = { model.library(key) },
                                        label = { Text(label) })
                                }
                        }
                    }
                    if (state.tab == "search") item {
                        OutlinedTextField(value = state.query, onValueChange = model::query,
                            label = { Text(if (BuildConfig.MUSIC) "Utwór, wykonawca lub link" else "Szukaj lub wklej link") },
                            modifier = Modifier.fillMaxWidth(), singleLine = true)
                        Button(onClick = model::search, modifier = Modifier.padding(top = 8.dp)) { Text("Szukaj") }
                    }
                    if (state.tab == "home") {
                        if (BuildConfig.MUSIC) musicHome(state, model, pinColumns)
                        else item {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Dla Ciebie", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                                TextButton(onClick = model::home) { Text("Odśwież") }
                            }
                        }
                    }
                    if (state.busy) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                    val accountLibrary = state.tab == "library" && state.libraryKind != "saved"
                    if (accountLibrary) {
                        item {
                            if (accountDetail) {
                                TextButton(onClick = model::accountBack) {
                                    Text(if (state.returnToMusicHome) "Wróć na główną" else "Wróć do listy")
                                }
                                Text(state.accountTitle, style = MaterialTheme.typography.titleLarge)
                            }
                            if (state.accountBusy) LinearProgressIndicator(Modifier.fillMaxWidth())
                            if (account.connected && state.accountItems.isEmpty() && !state.accountBusy) {
                                Text("Brak elementów do wyświetlenia.", modifier = Modifier.padding(vertical = 12.dp))
                            }
                        }
                        items(state.accountItems, key = { it.id }) { item ->
                            if (accountDetail) {
                                if (BuildConfig.MUSIC) MusicTrackRow(item.clip(), state.preferences, false, model)
                                else ClipCard(item.clip(), state.preferences, false, model)
                            } else if (BuildConfig.MUSIC && state.libraryKind == "playlists") {
                                MusicLibraryPlaylistRow(item, state.preferences, model)
                            } else {
                                Card(Modifier.fillMaxWidth().clickable { model.openAccountItem(item) }) {
                                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Artwork(item.thumbnail, state.preferences.grayscale, Modifier.size(60.dp))
                                        Column(Modifier.padding(start = 12.dp).weight(1f)) {
                                            Text(item.title, fontWeight = FontWeight.SemiBold)
                                            item.count?.let { Text("$it nagrań", style = MaterialTheme.typography.bodySmall) }
                                        }
                                    }
                                }
                            }
                        }
                        if (state.accountNext.isNotBlank()) item {
                            OutlinedButton(onClick = model::accountMore, enabled = !state.accountBusy) { Text("Wczytaj kolejne") }
                        }
                    }
                    val clips = if (accountLibrary) emptyList() else if (state.tab == "library") state.preferences.saved else state.clips
                    if (clips.isEmpty() && !state.busy && !accountLibrary) item {
                        Text(if (state.tab == "library") "Tutaj pojawią się zapisane nagrania."
                        else "Wyszukaj coś lub zmień zainteresowania w ustawieniach.",
                            modifier = Modifier.padding(vertical = 24.dp))
                    }
                    items(clips, key = { it.id }) { clip ->
                        if (BuildConfig.MUSIC) MusicTrackRow(clip, state.preferences, state.tab == "home", model)
                        else ClipCard(clip, state.preferences, state.tab == "home", model)
                    }
                    if (state.hasMore && state.tab == "search") item {
                        OutlinedButton(onClick = model::more, enabled = !state.busy) { Text("Więcej wyników") }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountPanel(status: AccountStatus, connect: () -> Unit, disconnect: () -> Unit) {
    val links = androidx.compose.ui.platform.LocalUriHandler.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 12.dp)) {
        Text("Konto YouTube", style = MaterialTheme.typography.titleLarge)
        Text(status.message, style = MaterialTheme.typography.bodySmall)
        Text("Odczyt subskrypcji i playlist przez YouTube API. Polecenia pozostają lokalne.", style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = { links.openUri("https://github.com/TTCenjoyer/YT-Custom/blob/main/PRIVACY.md") }) {
            Text("Prywatność i dane konta")
        }
        if (status.connected) {
            TextButton(onClick = disconnect) { Text("Odłącz konto") }
        } else {
            Button(onClick = connect, enabled = !status.busy) { Text("Połącz konto Google") }
        }
    }
}

@Composable
private fun UpdateBanner() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val updater = (context.applicationContext as ClientApplication).updater
    val state by updater.state.collectAsStateWithLifecycle()
    if (state.phase == "ready") {
        Card(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Aktualizacja " + state.version + " jest gotowa", modifier = Modifier.weight(1f))
                TextButton(onClick = updater::install) { Text("Zainstaluj") }
            }
        }
    }
}

@Composable
internal fun Artwork(url: String, grayscale: Boolean, modifier: Modifier) {
    AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop,
        colorFilter = if (grayscale) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null,
        modifier = modifier)
}

@Composable
private fun ClipCard(clip: Clip, preferences: Preferences, recommendation: Boolean, model: MainViewModel) {
    Card(shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth()) {
            Artwork(clip.thumbnail, preferences.grayscale,
                Modifier.fillMaxWidth().aspectRatio(16f / 9).clickable { model.play(clip) })
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f).clickable { model.play(clip) }) {
                    Text(clip.title, maxLines = 3, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium)
                    Text(clip.channel + if (clip.duration > 0) " · " + time(clip.duration) else "",
                        style = MaterialTheme.typography.bodySmall)
                    if (recommendation) Text(RecommendationEngine.reason(clip, preferences),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                ClipActions(clip, preferences, model)
            }
        }
    }
}

@Composable
internal fun ClipActions(clip: Clip, preferences: Preferences, model: MainViewModel) {
    var expanded by remember(clip.id) { mutableStateOf(false) }
    Box {
        if (BuildConfig.MUSIC) {
            IconButton(onClick = { expanded = true }) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "Opcje utworu")
            }
        } else {
            TextButton(onClick = { expanded = true }) { Text("•••") }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            val actions = listOf(
                (if (preferences.saved.any { it.id == clip.id }) "Usuń z zapisanych" else "Zapisz") to { model.save(clip) },
                "Dodaj do kolejki" to { model.play(clip, true) },
                (if (clip.channelKey in preferences.followed) "Usuń priorytet kanału" else "Więcej z tego kanału") to { model.follow(clip) },
                "Nie polecaj kanału" to { model.block(clip) },
                "Zezwalaj na Shorts tego kanału" to { model.allowShorts(clip) },
            )
            actions.forEach { (label, action) ->
                DropdownMenuItem(text = { Text(label) }, onClick = {
                    expanded = false
                    action()
                })
            }
        }
    }
}

@Composable
private fun SettingsPanel(preferences: Preferences, model: MainViewModel) {
    var topics by remember(preferences.topics) { mutableStateOf(preferences.topics.joinToString(", ")) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        UpdatePanel()
        Text("Wygląd", style = MaterialTheme.typography.titleLarge)
        SettingSwitch("Tryb ciemny", preferences.darkMode) { checked ->
            model.preferences { it.copy(darkMode = checked) }
        }
        Text("Twoje polecenia", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(value = topics, onValueChange = { topics = it },
            label = { Text("Zainteresowania, oddzielone przecinkami") }, modifier = Modifier.fillMaxWidth())
        Button(onClick = {
            model.preferences { it.copy(topics = topics.split(',').map(String::trim).filter(String::isNotBlank).distinct().take(12)) }
            model.home()
        }) { Text("Zapisz zainteresowania") }
        SettingSwitch("Czarno-białe miniatury", preferences.grayscale) { checked ->
            model.preferences { it.copy(grayscale = checked) }
        }
        SettingSwitch("Ukrywaj Shorts poza wybranymi kanałami", preferences.hideShorts) { checked ->
            model.preferences { it.copy(hideShorts = checked) }
        }
        SettingSwitch("Mniej oznaczonych treści AI", preferences.hideAi) { checked ->
            model.preferences { it.copy(hideAi = checked) }
        }
        SettingSwitch("Blokuj lokalnie kanały AI poniżej 100 tys.", preferences.blockSmallAi) { checked ->
            model.preferences { it.copy(blockSmallAi = checked) }
        }
        SettingSwitch("Automatyczne następne nagranie", preferences.autoplay) { checked ->
            model.preferences { it.copy(autoplay = checked) }
        }
        Text("Polecenia korzystają z zainteresowań, priorytetów kanałów i odtworzeń trwających co najmniej 5–30 sekund. " +
            "Historia i ustawienia pozostają w tej aplikacji.", style = MaterialTheme.typography.bodySmall)
        Text("Oznaczenia AI pochodzą z YouTube lub deklaracji twórcy. Nieoznaczone materiały mogą pozostać widoczne.",
            style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = { model.preferences { it.copy(history = emptyList()) } }) {
            Text("Wyczyść historię i uczenie")
        }
        if (preferences.blocked.isNotEmpty()) {
            Text("Wyłączone kanały", style = MaterialTheme.typography.titleMedium)
            preferences.blocked.forEach { (key, name) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(name, modifier = Modifier.weight(1f))
                    TextButton(onClick = { model.preferences { it.copy(blocked = it.blocked - key) } }) { Text("Przywróć") }
                }
            }
        }
        Text("NewPipe Extractor · GPL-3.0-or-later", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun UpdatePanel() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val updater = (context.applicationContext as ClientApplication).updater
    val state by updater.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Aktualizacje · " + BuildConfig.VERSION_NAME, style = MaterialTheme.typography.titleLarge)
        SettingSwitch("Automatyczne aktualizacje przez Wi-Fi", state.automatic, updater::automatic)
        Text(state.message, style = MaterialTheme.typography.bodySmall)
        if (state.phase == "downloading") {
            LinearProgressIndicator(progress = { (state.progress ?: 0) / 100f }, modifier = Modifier.fillMaxWidth())
        }
        if (state.phase == "ready") {
            Button(onClick = updater::install) { Text("Zainstaluj " + state.version) }
        } else {
            OutlinedButton(onClick = { scope.launch { updater.check(manual = true) } },
                enabled = state.phase !in listOf("checking", "downloading")) {
                Text(if (state.phase == "wifi") "Pobierz teraz" else "Sprawdź teraz")
            }
        }
        HorizontalDivider()
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, change: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = change)
    }
}

internal fun time(seconds: Long): String = if (seconds >= 3600) {
    String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
} else String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)
