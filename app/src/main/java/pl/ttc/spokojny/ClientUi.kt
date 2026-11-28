package pl.ttc.spokojny

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
fun ClientUi(model: MainViewModel, onConnectAccount: () -> Unit,
             onChangeSubscription: (String, Boolean, (Result<String>) -> Unit) -> Unit = { _, _, complete ->
                 complete(Result.failure(IllegalStateException("Subskrypcje są niedostępne.")))
             }) {
    if (!BuildConfig.MUSIC) {
        VideoUi(model, onConnectAccount, onChangeSubscription)
        return
    }
    val state by model.state.collectAsStateWithLifecycle()
    val account by model.accountStatus.collectAsStateWithLifecycle()
    MaterialTheme(colorScheme = musicColorScheme(state.preferences.darkMode)) {
        val snackbar = remember { SnackbarHostState() }
        LaunchedEffect(state.message) {
            state.message?.let { snackbar.showSnackbar(it); model.clearMessage() }
        }
        val libraryKind = state.libraryKind.takeIf { state.tab == "library" }
        val accountId = state.accountId.takeIf { libraryKind != null }
        val accountDetail = libraryKind == "playlist"
        val accountLibrary = accountDetail || libraryKind == "playlists"
        val listState = rememberLazyListState()
        val shortcutPages = if (state.tab == "home" && !state.showPlayer) {
            remember(state.preferences, state.clips) {
                val prefs = state.preferences
                val fallback = prefs.saved.asSequence() + prefs.history.asSequence().map(WatchEntry::clip)
                musicHomePages(prefs.pinnedPlaylistIds, state.clips.asSequence() +
                    fallback.filter { RecommendationEngine.visible(it, prefs) })
            }
        } else emptyList()
        val clips = when {
            accountLibrary -> emptyList()
            libraryKind == "saved" -> state.preferences.saved
            state.tab == "home" -> remember(state.clips, shortcutPages) {
                val shownIds = shortcutPages.flatten().filterIsInstance<MusicHomeTile.Track>().map { it.clip.id }.toSet()
                state.clips.filterNot { it.id in shownIds }
            }
            else -> state.clips
        }
        LaunchedEffect(state.tab, libraryKind, accountId, state.showPlayer) {
            listState.scrollToItem(0)
        }
        BackHandler(state.showPlayer || accountDetail || state.tab == "settings") {
            when {
                state.showPlayer -> model.showPlayer(false)
                state.tab == "settings" -> model.closeMusicSettings()
                else -> model.accountBack()
            }
        }
        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = { MusicBottomBar(state, model) },
        ) { padding ->
            LazyColumn(Modifier.fillMaxSize().padding(padding), state = listState,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    UpdateBanner()
                    MusicHeader(state, model)
                }
                if (state.showPlayer && state.current != null) {
                    item {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            MusicArtwork(state.current!!.thumbnail, state.preferences.grayscale,
                                Modifier.widthIn(max = 360.dp).fillMaxWidth().aspectRatio(1f), corner = 24.dp)
                        }
                        Text(state.current!!.title, style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(top = 12.dp))
                        Text(state.current!!.channel)
                        if (state.playlistTitle.isNotBlank()) Text("Z playlisty: ${state.playlistTitle}",
                            style = MaterialTheme.typography.bodySmall)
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
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = libraryKind == "saved", onClick = { model.library("saved") },
                                label = { Text("Zapisane") })
                            FilterChip(selected = accountLibrary, onClick = { model.library("playlists") },
                                label = { Text("Playlisty") })
                        }
                    }
                    if (state.tab == "search") item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = state.searchAll, onClick = { model.searchMode(false, all = true) },
                                label = { Text("Wszystko") })
                            FilterChip(selected = !state.searchAll && !state.searchPlaylists,
                                onClick = { model.searchMode(false) },
                                label = { Text("Utwory") })
                            FilterChip(selected = !state.searchAll && state.searchPlaylists,
                                onClick = { model.searchMode(true) },
                                label = { Text("Playlisty") })
                        }
                        OutlinedTextField(value = state.query, onValueChange = model::query,
                            label = { Text(when {
                                state.searchAll -> "Utwór, wykonawca lub playlista"
                                state.searchPlaylists -> "Nazwa playlisty lub link"
                                else -> "Utwór, wykonawca lub link"
                            }) },
                            modifier = Modifier.fillMaxWidth(), singleLine = true)
                        Button(onClick = model::search, modifier = Modifier.padding(top = 8.dp)) { Text("Szukaj") }
                    }
                    if (state.tab == "home") {
                        musicHome(shortcutPages, state, model)
                        if (clips.isNotEmpty()) item {
                            Text("Dla Ciebie", style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                    if (state.busy) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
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
                                MusicTrackRow(item.clip(), state.preferences, false, model,
                                    onPlay = { model.playAccountPlaylistItem(item) })
                            } else {
                                MusicLibraryPlaylistRow(item, state.preferences, model)
                            }
                        }
                        if (state.accountNext.isNotBlank()) item {
                            OutlinedButton(onClick = model::accountMore, enabled = !state.accountBusy) { Text("Wczytaj kolejne") }
                        }
                    }
                    if (clips.isEmpty() && state.playlistHits.isEmpty() && !state.busy && !accountLibrary && state.tab != "home") item {
                        Text(if (libraryKind == "saved") "Tutaj pojawią się zapisane nagrania."
                        else if (state.searchAll) "Wyszukaj utwór, wykonawcę lub playlistę."
                        else if (state.searchPlaylists) "Wyszukaj playlistę lub wklej jej link."
                        else "Wyszukaj utwór lub wykonawcę.",
                            modifier = Modifier.padding(vertical = 24.dp))
                    }
                    if (state.tab == "search" && state.playlistHits.isNotEmpty()) {
                        if (state.searchAll) item {
                            Text("Najlepsza playlista", style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold)
                        }
                        items(state.playlistHits, key = { "playlist-" + it.id }) { hit ->
                            Surface(onClick = { model.playPublicPlaylist(hit) }, modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    MusicArtwork(hit.thumbnail, state.preferences.grayscale, Modifier.size(55.dp), playlist = true)
                                    Column(Modifier.padding(start = 12.dp)) {
                                        Text(hit.title, style = MaterialTheme.typography.titleMedium)
                                        Text(hit.channel, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                    if (state.tab == "search" && state.searchAll && clips.isNotEmpty()) item {
                        Text("Utwory", style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold)
                    }
                    items(clips, key = { it.id }) { clip ->
                        MusicTrackRow(clip, state.preferences, state.tab == "home", model)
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
internal fun AccountPanel(status: AccountStatus, connect: () -> Unit, disconnect: () -> Unit) {
    val links = androidx.compose.ui.platform.LocalUriHandler.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 12.dp)) {
        Text("Konto YouTube", style = MaterialTheme.typography.titleLarge)
        Text(status.message, style = MaterialTheme.typography.bodySmall)
        val accountFeatures = if (BuildConfig.MUSIC) "Odczyt playlist przez YouTube API."
            else "Odczyt subskrypcji i playlist przez YouTube API."
        Text("$accountFeatures Polecenia pozostają lokalne.", style = MaterialTheme.typography.bodySmall)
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
internal fun UpdateBanner() {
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
internal fun ClipActions(clip: Clip, preferences: Preferences, model: MainViewModel) {
    var expanded by remember(clip.id) { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Rounded.MoreVert, contentDescription = if (BuildConfig.MUSIC) "Opcje utworu" else "Opcje filmu")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            val actions = buildList<Pair<String, () -> Unit>> {
                if (BuildConfig.MUSIC) {
                    val label = if (preferences.saved.any { it.id == clip.id }) "Usuń z zapisanych" else "Zapisz"
                    add(label to { model.save(clip) })
                } else {
                    add("Odtwórz jednorazowo" to { model.play(clip, once = true) })
                }
                add("Dodaj do kolejki" to { model.play(clip, queue = true) })
                val follow = if (clip.channelKey in preferences.followed) "Usuń priorytet kanału" else "Więcej z tego kanału"
                add(follow to { model.follow(clip) })
                add("Nie polecaj kanału" to { model.block(clip) })
                add("Zezwalaj na Shorts tego kanału" to { model.allowShorts(clip) })
            }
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
internal fun SettingsPanel(preferences: Preferences, model: MainViewModel) {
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
        OutlinedButton(onClick = {
            model.preferences { it.copy(topics = HomeSnapshotProfile.merge(it.topics), interestSetupComplete = true) }
            model.home()
        }) { Text("Wczytaj profil z mojej głównej") }
        TakeoutImportUi { entries ->
            model.preferences { it.copy(topics = mergeTakeoutTopics(it.topics, entries),
                history = mergeTakeoutHistory(it.history, entries)) }
            model.home()
        }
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
