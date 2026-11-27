package pl.ttc.spokojny

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal fun musicColorScheme(dark: Boolean) = if (dark) {
    darkColorScheme(
        primary = Color(0xFFE4C5FA), onPrimary = Color(0xFF3A2350),
        primaryContainer = Color(0xFF493658), onPrimaryContainer = Color(0xFFF1DEFE),
        secondary = Color(0xFFCEBEDD), onSecondary = Color(0xFF332842),
        secondaryContainer = Color(0xFF3D304F), onSecondaryContainer = Color(0xFFEDDDFA),
        background = Color(0xFF17131E), onBackground = Color(0xFFF4ECF8),
        surface = Color(0xFF1E1826), onSurface = Color(0xFFF4ECF8),
        surfaceVariant = Color(0xFF413648), onSurfaceVariant = Color(0xFFCFC3D5),
        surfaceContainerLow = Color(0xFF221B2B), surfaceContainer = Color(0xFF282032),
        surfaceContainerHigh = Color(0xFF31273D), surfaceContainerHighest = Color(0xFF3B3048),
        outline = Color(0xFFAC9BB3), outlineVariant = Color(0xFF52455B),
    )
} else {
    lightColorScheme(
        primary = Color(0xFF684386), onPrimary = Color.White,
        primaryContainer = Color(0xFFF0DBFC), onPrimaryContainer = Color(0xFF351744),
        secondary = Color(0xFF665273), onSecondary = Color.White,
        secondaryContainer = Color(0xFFEEDFF6), onSecondaryContainer = Color(0xFF34243E),
        background = Color(0xFFFCF8FE), onBackground = Color(0xFF251A2D),
        surface = Color(0xFFFFFBFF), onSurface = Color(0xFF251A2D),
        surfaceVariant = Color(0xFFE9DFF0), onSurfaceVariant = Color(0xFF514658),
        surfaceContainerLow = Color(0xFFF7F0F9), surfaceContainer = Color(0xFFF2EAF5),
        surfaceContainerHigh = Color(0xFFECE2F0), surfaceContainerHighest = Color(0xFFE6DBEA),
        outline = Color(0xFF796A82), outlineVariant = Color(0xFFCEC1D4),
    )
}

@Composable
internal fun MusicHeader(state: ScreenState, model: MainViewModel) {
    val title = when {
        state.showPlayer -> "Teraz odtwarzane"
        state.tab == "settings" -> "Ustawienia"
        state.tab == "search" -> "Szukaj"
        state.tab == "library" -> "Biblioteka"
        else -> stringResource(R.string.app_name)
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (state.showPlayer || state.tab == "settings") {
            IconButton(onClick = {
                if (state.showPlayer) model.showPlayer(false) else model.closeMusicSettings()
            }) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Wróć")
            }
        } else if (state.tab == "home") {
            Image(painterResource(R.drawable.ic_launcher), contentDescription = null,
                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)))
            Spacer(Modifier.width(12.dp))
        }
        Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
        IconToggleButton(checked = state.privateSession, onCheckedChange = { model.togglePrivate() },
            colors = IconButtonDefaults.iconToggleButtonColors(
                checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )) {
            val icon = if (state.privateSession) Icons.Rounded.Lock else Icons.Outlined.Lock
            Icon(icon, contentDescription = "Tryb jednorazowy", modifier = Modifier.size(22.dp))
        }
        if (state.tab != "settings" && !state.showPlayer) {
            IconButton(onClick = { model.tab("settings") }) {
                Icon(Icons.Rounded.Settings, contentDescription = "Ustawienia")
            }
        }
    }
    if (state.privateSession) {
        Text("Tryb jednorazowy jest włączony", style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
internal fun MusicBottomBar(state: ScreenState, model: MainViewModel) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column {
            if (!state.showPlayer) state.current?.let { clip ->
                Surface(onClick = { model.showPlayer(true) }, color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp)) {
                    Column {
                        Row(Modifier.padding(start = 8.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            MusicArtwork(clip.thumbnail, state.preferences.grayscale,
                                Modifier.size(44.dp), corner = 10.dp)
                            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                Text(clip.title, style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (clip.channel.isNotBlank()) Text(clip.channel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = model::playPause) {
                                if (state.playing) {
                                    Icon(painterResource(R.drawable.music_pause), "Pauza",
                                        Modifier.size(22.dp))
                                } else {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Odtwórz")
                                }
                            }
                            IconButton(onClick = model::next) {
                                Icon(painterResource(R.drawable.music_next), "Następny utwór",
                                    Modifier.size(22.dp))
                            }
                        }
                        if (state.duration > 0) {
                            LinearProgressIndicator(
                                progress = { (state.position.toFloat() / state.duration).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(2.dp))
                        }
                    }
                }
            }
            NavigationBar(containerColor = Color.Transparent, tonalElevation = 0.dp) {
                val tabs = listOf(
                    Triple("home", "Główna", Icons.Rounded.Home),
                    Triple("search", "Szukaj", Icons.Rounded.Search),
                    Triple("library", "Biblioteka", Icons.AutoMirrored.Rounded.List),
                )
                tabs.forEach { (tab, label, icon) ->
                    NavigationBarItem(selected = state.tab == tab, onClick = {
                        model.showPlayer(false)
                        model.tab(tab)
                    }, icon = { Icon(icon, contentDescription = null) }, label = { Text(label) })
                }
            }
        }
    }
}

internal fun LazyListScope.musicHome(state: ScreenState, model: MainViewModel, columns: Int) {
    val pins = state.preferences.pinnedPlaylistIds
    val browsePlaylists = {
        model.tab("library")
        model.library("playlists")
    }

    item(key = "music-random") {
        Button(onClick = model::playRandom, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
            shape = RoundedCornerShape(18.dp), contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp)) {
            Icon(painterResource(R.drawable.music_shuffle), contentDescription = null, modifier = Modifier.size(22.dp))
            Text("Losowy utwór", modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
        }
    }
    item(key = "pinned-heading") {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Przypięte playlisty", modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (pins.isNotEmpty()) TextButton(onClick = browsePlaylists) { Text("Playlisty") }
        }
    }
    if (pins.isEmpty()) {
        item(key = "pinned-empty") {
            Surface(onClick = browsePlaylists, shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                        Icon(painterResource(R.drawable.music_pin), contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Otwórz playlisty", style = MaterialTheme.typography.titleMedium)
                        Text("Dotknij pinezki obok playlisty w bibliotece.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
    pins.chunked(columns).forEach { row ->
        item(key = "pinned-row-${row.first()}") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { id ->
                    PinnedPlaylistCard(id, state.pinnedPlaylistItems[id], state.preferences.grayscale,
                        model, Modifier.weight(1f))
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
    item(key = "music-recommendations") {
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Dla Ciebie", modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            IconButton(onClick = { model.home(); model.refreshPinnedPlaylists() }) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Odśwież ekran główny")
            }
        }
    }
}

@Composable
private fun PinnedPlaylistCard(id: String, item: AccountItem?, grayscale: Boolean,
                               model: MainViewModel, modifier: Modifier) {
    val title = item?.title?.takeIf(String::isNotBlank) ?: "Playlista"
    Surface(onClick = { model.openPinnedPlaylist(id) }, modifier = modifier, shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer) {
        Column {
            Box {
                MusicArtwork(item?.thumbnail.orEmpty(), grayscale, Modifier.fillMaxWidth().aspectRatio(1.45f),
                    corner = 0.dp, playlist = true)
                PinButton(title, pinned = true, onClick = { model.removePlaylistPin(id) },
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp))
            }
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 11.dp))
        }
    }
}

@Composable
internal fun MusicLibraryPlaylistRow(item: AccountItem, preferences: Preferences, model: MainViewModel) {
    Surface(onClick = { model.openAccountItem(item) }, modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.padding(start = 10.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically) {
            MusicArtwork(item.thumbnail, preferences.grayscale, Modifier.size(50.dp), playlist = true)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(item.title, style = MaterialTheme.typography.titleMedium,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (item.channel.isNotBlank()) Text(item.channel, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            PinButton(item.title, item.id in preferences.pinnedPlaylistIds, { model.togglePlaylistPin(item) })
        }
    }
}

@Composable
private fun PinButton(title: String, pinned: Boolean, onClick: () -> Unit,
                      modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier) {
        val colors = MaterialTheme.colorScheme
        Box(Modifier.size(34.dp).clip(CircleShape)
            .background(if (pinned) colors.primaryContainer else Color.Transparent),
            contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.music_pin),
                contentDescription = if (pinned) "Odepnij playlistę $title" else "Przypnij playlistę $title",
                modifier = Modifier.size(19.dp),
                tint = if (pinned) colors.onPrimaryContainer else colors.onSurfaceVariant)
        }
    }
}

@Composable
internal fun MusicTrackRow(clip: Clip, preferences: Preferences, recommendation: Boolean, model: MainViewModel) {
    Surface(onClick = { model.play(clip) }, modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.padding(start = 10.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically) {
            MusicArtwork(clip.thumbnail, preferences.grayscale, Modifier.size(50.dp))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(clip.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val subtitle = listOfNotNull(clip.channel.takeIf(String::isNotBlank),
                    if (clip.duration > 0) time(clip.duration) else null).joinToString(" · ")
                if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (recommendation) Text(RecommendationEngine.reason(clip, preferences),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            ClipActions(clip, preferences, model)
        }
    }
}

@Composable
internal fun MusicArtwork(url: String, grayscale: Boolean, modifier: Modifier,
                          corner: androidx.compose.ui.unit.Dp = 12.dp, playlist: Boolean = false) {
    Box(modifier.clip(RoundedCornerShape(corner)).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center) {
        Icon(if (playlist) Icons.AutoMirrored.Rounded.List else Icons.Rounded.PlayArrow, contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant)
        if (url.isNotBlank()) Artwork(url, grayscale, Modifier.matchParentSize())
    }
}
