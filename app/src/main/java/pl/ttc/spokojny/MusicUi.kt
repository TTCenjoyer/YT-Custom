package pl.ttc.spokojny

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

internal fun musicColorScheme(dark: Boolean) = if (dark) {
    darkColorScheme(
        primary = Color(0xFFFF5367), onPrimary = Color(0xFF240006),
        primaryContainer = Color(0xFF561B27), onPrimaryContainer = Color(0xFFFFDADD),
        secondary = Color(0xFFC9C4C5), onSecondary = Color(0xFF241F20),
        secondaryContainer = Color(0xFF492027), onSecondaryContainer = Color(0xFFFFDADD),
        background = Color(0xFF0C0C0D), onBackground = Color(0xFFF7F4F4),
        surface = Color(0xFF151517), onSurface = Color(0xFFF7F4F4),
        surfaceVariant = Color(0xFF2D2A2C), onSurfaceVariant = Color(0xFFC5BFC0),
        surfaceDim = Color(0xFF0C0C0D), surfaceBright = Color(0xFF353233),
        surfaceContainerLowest = Color(0xFF101011), surfaceContainerLow = Color(0xFF171719),
        surfaceContainer = Color(0xFF1B1B1D), surfaceContainerHigh = Color(0xFF242426),
        surfaceContainerHighest = Color(0xFF2D2A2C),
        outline = Color(0xFF9B9294), outlineVariant = Color(0xFF423B3D),
        surfaceTint = Color.Transparent, inversePrimary = Color(0xFFB51A34),
    )
} else {
    lightColorScheme(
        primary = Color(0xFFB51A34), onPrimary = Color.White,
        primaryContainer = Color(0xFFFFDADD), onPrimaryContainer = Color(0xFF400713),
        secondary = Color(0xFF67575A), onSecondary = Color.White,
        secondaryContainer = Color(0xFFFFE1E4), onSecondaryContainer = Color(0xFF4B252C),
        background = Color(0xFFFAF8F8), onBackground = Color(0xFF201B1C),
        surface = Color.White, onSurface = Color(0xFF201B1C),
        surfaceVariant = Color(0xFFEEE5E6), onSurfaceVariant = Color(0xFF554B4D),
        surfaceDim = Color(0xFFE1D8D9), surfaceBright = Color.White,
        surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF7F3F3),
        surfaceContainer = Color(0xFFF1EEEE), surfaceContainerHigh = Color(0xFFECE6E7),
        surfaceContainerHighest = Color(0xFFE5DDDF),
        outline = Color(0xFF796D6F), outlineVariant = Color(0xFFCFC1C3),
        surfaceTint = Color.Transparent, inversePrimary = Color(0xFFFF5367),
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

private const val MUSIC_GRID_COLUMNS = 3
private const val MUSIC_PAGE_SIZE = MUSIC_GRID_COLUMNS * MUSIC_GRID_COLUMNS

internal sealed interface MusicHomeTile {
    data class Playlist(val id: String) : MusicHomeTile
    data class Track(val clip: Clip) : MusicHomeTile
    data object OpenPlaylists : MusicHomeTile
    data object Search : MusicHomeTile
    data object Empty : MusicHomeTile
}

internal fun musicHomePages(pinnedIds: List<String>, tracks: Sequence<Clip>): List<List<MusicHomeTile>> {
    val pins = pinnedIds.distinct()
    val remainder = pins.size % MUSIC_PAGE_SIZE
    val spaceForTracks = when {
        pins.isEmpty() -> MUSIC_PAGE_SIZE
        remainder == 0 -> 0
        else -> MUSIC_PAGE_SIZE - remainder
    }
    val tiles = buildList<MusicHomeTile> {
        pins.forEach { add(MusicHomeTile.Playlist(it)) }
        tracks.distinctBy(Clip::id).take(spaceForTracks).forEach { add(MusicHomeTile.Track(it)) }
    }
    return tiles.chunked(MUSIC_PAGE_SIZE).ifEmpty { listOf(emptyList()) }.map { page ->
        List(MUSIC_PAGE_SIZE) { index ->
            page.getOrNull(index) ?: when (index - page.size) {
                0 -> MusicHomeTile.OpenPlaylists
                1 -> MusicHomeTile.Search
                else -> MusicHomeTile.Empty
            }
        }
    }
}

internal fun LazyListScope.musicHome(
    pages: List<List<MusicHomeTile>>,
    state: ScreenState,
    model: MainViewModel,
) {
    item(key = "music-shortcuts") {
        MusicShortcutGrid(pages, state, model)
    }
    item(key = "music-random") {
        FilledTonalButton(
            onClick = model::playRandom,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Icon(painterResource(R.drawable.music_shuffle), contentDescription = null,
                modifier = Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
            Text("Losowy utwór", modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun MusicShortcutGrid(
    pages: List<List<MusicHomeTile>>,
    state: ScreenState,
    model: MainViewModel,
) {
    val browsePlaylists = {
        model.tab("library")
        model.library("playlists")
    }
    val pager = rememberPagerState { pages.size }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 540.dp).fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Na skróty", modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                TextButton(onClick = browsePlaylists) { Text("Playlisty") }
                IconButton(onClick = {
                    model.home()
                    model.refreshPinnedPlaylists()
                }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Odśwież ekran główny")
                }
            }
            HorizontalPager(state = pager, modifier = Modifier.fillMaxWidth()) { page ->
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    pages[page].chunked(MUSIC_GRID_COLUMNS).forEach { tiles ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            tiles.forEach { tile ->
                                MusicShortcutItem(tile, state, model, browsePlaylists, Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
            if (pages.size > 1) {
                val scope = rememberCoroutineScope()
                val index = pager.currentPage.coerceAtMost(pages.lastIndex)
                Row(Modifier.align(Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { scope.launch { pager.animateScrollToPage(index - 1) } }, enabled = index > 0) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Poprzednia strona kafelków",
                            modifier = Modifier.size(18.dp))
                    }
                    Text("${index + 1} z ${pages.size}", style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    IconButton(onClick = { scope.launch { pager.animateScrollToPage(index + 1) } },
                        enabled = index < pages.lastIndex) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Następna strona kafelków",
                            modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun MusicShortcutItem(
    tile: MusicHomeTile,
    state: ScreenState,
    model: MainViewModel,
    browsePlaylists: () -> Unit,
    modifier: Modifier,
) {
    when (tile) {
        is MusicHomeTile.Playlist -> {
            val playlist = state.pinnedPlaylistItems[tile.id]
            val title = playlist?.title?.takeIf(String::isNotBlank) ?: "Playlista"
            MusicShortcutTile(title, modifier, onClick = { model.openPinnedPlaylist(tile.id) }) {
                MusicArtwork(playlist?.thumbnail.orEmpty(), state.preferences.grayscale,
                    Modifier.matchParentSize(), corner = 0.dp, playlist = true)
                PinButton(title, pinned = true, onClick = { model.removePlaylistPin(tile.id) },
                    modifier = Modifier.align(Alignment.TopEnd))
            }
        }
        is MusicHomeTile.Track -> {
            MusicShortcutTile(tile.clip.title, modifier, onClick = { model.play(tile.clip) }) {
                MusicArtwork(tile.clip.thumbnail, state.preferences.grayscale, Modifier.matchParentSize(), corner = 0.dp)
                Box(Modifier.align(Alignment.BottomEnd).padding(6.dp)
                    .size(24.dp).background(Color.Black.copy(alpha = .76f), CircleShape),
                    contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null,
                        modifier = Modifier.size(16.dp), tint = Color.White)
                }
            }
        }
        MusicHomeTile.OpenPlaylists -> {
            MusicShortcutTile("Wybierz playlistę", modifier, browsePlaylists) {
                Icon(painterResource(R.drawable.music_pin), contentDescription = null,
                    modifier = Modifier.align(Alignment.Center).size(24.dp), tint = MaterialTheme.colorScheme.primary)
            }
        }
        MusicHomeTile.Search -> {
            MusicShortcutTile("Znajdź utwór", modifier, onClick = { model.tab("search") }) {
                Icon(Icons.Rounded.Search, contentDescription = null,
                    modifier = Modifier.align(Alignment.Center).size(24.dp), tint = MaterialTheme.colorScheme.primary)
            }
        }
        MusicHomeTile.Empty -> MusicShortcutTile("", modifier) {}
    }
}

@Composable
private fun MusicShortcutTile(
    title: String,
    modifier: Modifier,
    onClick: (() -> Unit)? = null,
    cover: @Composable BoxScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val action = if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick)
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(colors.surfaceContainerLow).then(action)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1.22f).background(colors.surfaceContainerHigh), content = cover)
        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
            minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp))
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
internal fun MusicTrackRow(clip: Clip, preferences: Preferences, recommendation: Boolean, model: MainViewModel,
                           onPlay: () -> Unit = { model.play(clip) }) {
    Surface(onClick = onPlay, modifier = Modifier.fillMaxWidth(),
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
