package pl.ttc.spokojny

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.NumberFormat
import java.util.Locale

private val videoDark = darkColorScheme(
    primary = Color(0xFFFFCD87), onPrimary = Color(0xFF392500),
    primaryContainer = Color(0xFF513819), onPrimaryContainer = Color(0xFFFFDFAF),
    secondary = Color(0xFFACCAE3), secondaryContainer = Color(0xFF2B3C50),
    onSecondaryContainer = Color(0xFFD8E9F8),
    background = Color(0xFF111721), onBackground = Color(0xFFF2F4F7),
    surface = Color(0xFF171E2A), onSurface = Color(0xFFF2F4F7),
    surfaceVariant = Color(0xFF2B384A), onSurfaceVariant = Color(0xFFB6C0CE),
    surfaceContainerLow = Color(0xFF1A2330), surfaceContainer = Color(0xFF202B3A),
    surfaceContainerHigh = Color(0xFF283648), surfaceContainerHighest = Color(0xFF314156),
    outline = Color(0xFF8998AB), outlineVariant = Color(0xFF405063),
)

private val videoLight = lightColorScheme(
    primary = Color(0xFF774914), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDFAF), onPrimaryContainer = Color(0xFF392500),
    secondary = Color(0xFF3B5770), secondaryContainer = Color(0xFFDCE9F5),
    onSecondaryContainer = Color(0xFF243B50),
    background = Color(0xFFF8F5EE), onBackground = Color(0xFF222B37),
    surface = Color(0xFFFFFDF8), onSurface = Color(0xFF222B37),
    surfaceVariant = Color(0xFFE0E4E9), onSurfaceVariant = Color(0xFF515D6B),
    surfaceContainerLow = Color(0xFFFFFDF8), surfaceContainer = Color(0xFFF1EBE0),
    surfaceContainerHigh = Color(0xFFEAE3D6), surfaceContainerHighest = Color(0xFFE4DCCE),
    outline = Color(0xFF707C8A), outlineVariant = Color(0xFFC7CDD4),
)

private enum class VideoPage(val label: String) {
    Home("Główna"), Subscriptions("Subskrypcje"), Library("Biblioteka"),
    Search("Szukaj"), Settings("Ustawienia");
}

@Composable
internal fun VideoUi(model: MainViewModel, onConnectAccount: () -> Unit,
                     onChangeSubscription: (String, Boolean, (Result<String>) -> Unit) -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    val player by model.controller.collectAsStateWithLifecycle()
    val account by model.accountStatus.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scrollPositions = rememberSaveableStateHolder()
    val subscriptionLibrary = state.libraryKind in listOf("subscriptions", "channel")
    val accountDetail = state.libraryKind in listOf("channel", "playlist") && state.tab == "library"
    val page = when (state.tab) {
        "search" -> VideoPage.Search
        "settings" -> VideoPage.Settings
        "library" -> if (subscriptionLibrary) VideoPage.Subscriptions else VideoPage.Library
        else -> VideoPage.Home
    }
    val watching = state.showPlayer && state.current != null
    var fullscreen by rememberSaveable { mutableStateOf(false) }
    var searchOrigin by rememberSaveable { mutableStateOf(VideoPage.Home) }
    var focusSearch by remember { mutableStateOf(false) }
    var channelTarget by rememberSaveable { mutableStateOf("") }

    fun navigate(destination: VideoPage) {
        channelTarget = ""
        when (destination) {
            VideoPage.Home -> model.tab("home")
            VideoPage.Subscriptions -> {
                model.library("subscriptions")
                model.tab("library")
            }
            VideoPage.Library -> {
                model.library("saved")
                model.tab("library")
            }
            VideoPage.Search -> {
                searchOrigin = page
                focusSearch = true
                scrollPositions.removeState(VideoPage.Search.name)
                model.startVideoSearch()
            }
            VideoPage.Settings -> model.tab("settings")
        }
    }

    fun back() {
        when {
            fullscreen -> fullscreen = false
            channelTarget.isNotBlank() -> channelTarget = ""
            watching -> model.showPlayer(false)
            page == VideoPage.Search -> {
                if (searchOrigin in listOf(VideoPage.Library, VideoPage.Subscriptions)) model.tab("library")
                else navigate(searchOrigin)
            }
            accountDetail -> model.accountBack()
            page == VideoPage.Settings && !subscriptionLibrary -> model.tab("library")
            page == VideoPage.Settings -> navigate(VideoPage.Library)
            else -> navigate(VideoPage.Home)
        }
    }

    LaunchedEffect(watching) { if (!watching) fullscreen = false }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            model.clearMessage()
        }
    }
    BackHandler(channelTarget.isNotBlank() || watching || page != VideoPage.Home) { back() }
    VideoSystemBars(watching && fullscreen)
    MaterialTheme(colorScheme = if (state.preferences.darkMode) videoDark else videoLight) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = if (watching && fullscreen) WindowInsets(0, 0, 0, 0)
                else ScaffoldDefaults.contentWindowInsets,
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                if (channelTarget.isNotBlank()) VideoChannelHeader(::back)
                else if (!watching) VideoHeader(
                    page = page,
                    detailTitle = state.accountTitle.takeIf { accountDetail },
                    privateSession = state.privateSession,
                    onBack = ::back,
                    onSearch = { navigate(VideoPage.Search) },
                    onSettings = { navigate(VideoPage.Settings) },
                    onTogglePrivate = model::togglePrivate,
                )
            },
            bottomBar = {
                if ((channelTarget.isNotBlank() || !watching) && page in videoDestinations) {
                    VideoDock(state, page, model) { destination ->
                        if (destination != page || accountDetail) navigate(destination)
                    }
                }
            },
        ) { padding ->
            if (channelTarget.isNotBlank()) {
                VideoChannelPage(channelTarget, account.connected, state.preferences, model,
                    onConnectAccount, onChangeSubscription,
                    onPlay = { selected ->
                        channelTarget = ""
                        model.play(selected)
                    },
                    modifier = Modifier.padding(padding).consumeWindowInsets(padding))
            } else if (watching) {
                VideoWatch(
                    clip = requireNotNull(state.current),
                    state = state,
                    player = player,
                    model = model,
                    fullscreen = fullscreen,
                    onFullscreen = { fullscreen = !fullscreen },
                    onOpenChannel = { channelTarget = it },
                    modifier = Modifier.padding(padding).consumeWindowInsets(padding),
                )
            } else {
                Column(
                    Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (page == VideoPage.Search) {
                        VideoSearch(state, model, focusSearch) { focusSearch = false }
                    }
                    val scrollKey = if (page == VideoPage.Library || page == VideoPage.Subscriptions) {
                        page.name + ":" + state.libraryKind + ":" + state.accountId
                    } else page.name
                    scrollPositions.SaveableStateProvider(scrollKey) {
                        VideoBrowse(page, state, account, model, onConnectAccount)
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoHeader(
    page: VideoPage,
    detailTitle: String?,
    privateSession: Boolean,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    onTogglePrivate: () -> Unit,
) {
    val showBack = detailTitle != null || page == VideoPage.Search || page == VideoPage.Settings
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxWidth().statusBarsPadding().displayCutoutPadding(),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                Modifier.widthIn(max = 740.dp).fillMaxWidth().heightIn(min = 62.dp)
                    .padding(start = if (showBack) 6.dp else 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showBack) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Wróć") }
                } else if (page == VideoPage.Home) {
                    Box(
                        Modifier.size(35.dp).clip(CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp))
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, tint = MaterialTheme.colorScheme.onPrimary)
                    }
                    Spacer(Modifier.width(10.dp))
                }
                Text(
                    detailTitle?.ifBlank { page.label } ?: if (page == VideoPage.Home) stringResource(R.string.app_name) else page.label,
                    modifier = Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold, letterSpacing = (-0.45).sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (page != VideoPage.Search && privateSession) {
                    IconButton(onClick = onTogglePrivate) {
                        Icon(Icons.Rounded.Lock, "Wyłącz tryb jednorazowy", tint = MaterialTheme.colorScheme.primary)
                    }
                }
                if (page == VideoPage.Library && detailTitle == null) {
                    IconButton(onClick = onSettings) { Icon(Icons.Rounded.Settings, "Ustawienia") }
                }
                if (page in videoDestinations) {
                    IconButton(onClick = onSearch) { Icon(Icons.Rounded.Search, "Szukaj") }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

private val videoDestinations = listOf(VideoPage.Home, VideoPage.Subscriptions, VideoPage.Library)

@Composable
private fun VideoDock(state: ScreenState, page: VideoPage, model: MainViewModel, navigate: (VideoPage) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(color = scheme.surfaceContainer) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            HorizontalDivider(color = scheme.outlineVariant)
            state.current?.let { clip ->
                Surface(
                    color = scheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.widthIn(max = 740.dp).fillMaxWidth().padding(start = 12.dp, top = 8.dp, end = 12.dp),
                ) {
                    Column {
                        Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Row(
                                Modifier.weight(1f).clickable(role = Role.Button, onClickLabel = "Otwórz odtwarzacz") {
                                    model.showPlayer(true)
                                },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                VideoThumbnail(clip.thumbnail, state.preferences.grayscale,
                                    Modifier.size(width = 64.dp, height = 36.dp), corner = 6.dp)
                                Column(Modifier.padding(horizontal = 10.dp)) {
                                    Text(clip.title, style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (clip.channel.isNotBlank()) Text(clip.channel,
                                        style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            IconButton(onClick = model::playPause) { VideoPlayIcon(state.playing) }
                            IconButton(onClick = model::dismissVideo) { Icon(Icons.Rounded.Close, "Zamknij odtwarzacz") }
                        }
                        if (state.duration > 0) VideoProgress(state.position, state.duration)
                    }
                }
            }
            NavigationBar(
                modifier = Modifier.widthIn(max = 740.dp),
                containerColor = scheme.surfaceContainer, tonalElevation = 0.dp,
            ) {
                for (destination in videoDestinations) {
                    NavigationBarItem(
                        selected = page == destination, onClick = { navigate(destination) },
                        icon = {
                            Icon(when (destination) {
                                VideoPage.Home -> Icons.Rounded.Home
                                VideoPage.Subscriptions -> videoSubscriptionsIcon
                                else -> videoBookmarkIcon
                            }, contentDescription = null)
                        },
                        label = { Text(destination.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = scheme.primaryContainer,
                            selectedIconColor = scheme.onPrimaryContainer,
                            selectedTextColor = scheme.onSurface,
                            unselectedIconColor = scheme.onSurfaceVariant,
                            unselectedTextColor = scheme.onSurfaceVariant,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoSearch(state: ScreenState, model: MainViewModel, autofocus: Boolean, onFocused: () -> Unit) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val submit = {
        keyboard?.hide()
        model.search()
    }
    LaunchedEffect(autofocus) {
        if (autofocus) {
            focus.requestFocus()
            onFocused()
        }
    }
    Column(
        Modifier.widthIn(max = 740.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        OutlinedTextField(
            value = state.query, onValueChange = model::query,
            modifier = Modifier.fillMaxWidth().focusRequester(focus), singleLine = true,
            label = { Text(if (state.searchPlaylists) "Szukaj playlisty lub wklej link" else "Szukaj filmu lub wklej link") },
            shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { submit() }),
            trailingIcon = {
                IconButton(onClick = submit, enabled = state.query.isNotBlank()) { Icon(Icons.Rounded.Search, "Szukaj") }
            },
        )
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !state.searchPlaylists, onClick = { model.searchMode(false) }, label = { Text("Filmy") })
            FilterChip(selected = state.searchPlaylists, onClick = { model.searchMode(true) }, label = { Text("Playlisty") })
            FilterChip(selected = state.privateSession, onClick = model::togglePrivate,
                leadingIcon = { Icon(Icons.Rounded.Lock, null, Modifier.size(16.dp)) },
                label = { Text("Jednorazowo") })
        }
        if (state.privateSession) {
            Text("Odtworzenia w tym trybie nie trafiają do historii i poleceń.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun VideoBrowse(page: VideoPage, state: ScreenState, account: AccountStatus, model: MainViewModel,
                        onConnectAccount: () -> Unit) {
    val accountDetail = state.libraryKind in listOf("channel", "playlist")
    val accountList = page == VideoPage.Subscriptions || (page == VideoPage.Library && state.libraryKind != "saved")
    LazyColumn(
        Modifier.widthIn(max = 740.dp).fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (page != VideoPage.Search) item(key = "update") { UpdateBanner() }
        if (page == VideoPage.Settings) {
            item(key = "settings") {
                AccountPanel(account, onConnectAccount, model::disconnectAccount)
                SettingsPanel(state.preferences, model)
            }
        } else if (accountList) {
            if (page == VideoPage.Library && !accountDetail) item(key = "library-tabs") {
                VideoLibraryTabs(state.libraryKind, model)
            }
            if (!account.connected) item(key = "account") {
                AccountPanel(account, onConnectAccount, model::disconnectAccount)
            } else {
                if (state.accountBusy) item(key = "account-progress") { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                if (state.accountItems.isEmpty() && !state.accountBusy) item(key = "account-empty") {
                    val message = when {
                        accountDetail -> "Brak filmów do wyświetlenia."
                        page == VideoPage.Subscriptions -> "Brak subskrypcji na tym koncie."
                        else -> "Brak playlist na tym koncie."
                    }
                    VideoListMessage(message)
                }
                items(state.accountItems, key = { "account-" + it.id }) { item ->
                    if (accountDetail) VideoCard(item.clip(), state.preferences, model,
                        onPlay = { if (state.libraryKind == "playlist") model.playAccountPlaylistItem(item)
                            else model.play(item.clip()) })
                    else VideoAccountRow(item, state.preferences.grayscale, model)
                }
                if (state.accountNext.isNotBlank()) item(key = "account-more") {
                    OutlinedButton(onClick = model::accountMore, enabled = !state.accountBusy) { Text("Wczytaj kolejne") }
                }
            }
        } else {
            if (page == VideoPage.Home) item(key = "feed-title") {
                Row(Modifier.fillMaxWidth().padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Dla Ciebie", Modifier.weight(1f).semantics { heading() },
                        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    IconButton(onClick = model::home, enabled = !state.busy) {
                        Icon(Icons.Rounded.Refresh, "Odśwież polecenia")
                    }
                }
            }
            if (page == VideoPage.Library) item(key = "library-tabs") { VideoLibraryTabs("saved", model) }
            if (page != VideoPage.Library && state.busy) item(key = "browse-progress") {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            val clips = if (page == VideoPage.Library) state.preferences.saved else state.clips
            if (clips.isEmpty() && state.playlistHits.isEmpty() && (page == VideoPage.Library || !state.busy)) item(key = "browse-empty") {
                val message = when (page) {
                    VideoPage.Library -> "Filmy zapisane do obejrzenia później pojawią się tutaj."
                    VideoPage.Search -> if (state.searchPlaylists) "Wpisz nazwę playlisty lub wklej link."
                        else "Wpisz tytuł filmu, nazwę kanału lub wklej link."
                    else -> "Brak poleceń do wyświetlenia."
                }
                VideoListMessage(message)
            }
            items(clips, key = { "clip-" + it.id }) { clip ->
                VideoCard(clip, state.preferences, model)
            }
            if (page == VideoPage.Search && state.searchPlaylists) {
                items(state.playlistHits, key = { "playlist-" + it.id }) { hit ->
                    Surface(onClick = { model.playPublicPlaylist(hit) }, shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow) {
                        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            VideoThumbnail(hit.thumbnail, state.preferences.grayscale, Modifier.size(58.dp), corner = 8.dp)
                            Column(Modifier.padding(start = 12.dp)) {
                                Text(hit.title, style = MaterialTheme.typography.titleMedium)
                                Text(hit.channel, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
            if (page == VideoPage.Search && state.hasMore) item(key = "search-more") {
                OutlinedButton(onClick = model::more, enabled = !state.busy) { Text("Więcej wyników") }
            }
        }
    }
}

@Composable
private fun VideoLibraryTabs(libraryKind: String, model: MainViewModel) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = libraryKind == "saved", onClick = { model.library("saved") },
            label = { Text("Do obejrzenia później") })
        FilterChip(selected = libraryKind == "playlists", onClick = { model.library("playlists") },
            label = { Text("Playlisty") })
    }
}

@Composable
private fun VideoAccountRow(item: AccountItem, grayscale: Boolean, model: MainViewModel) {
    Surface(onClick = { model.openAccountItem(item) }, shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            VideoThumbnail(item.thumbnail, grayscale, Modifier.size(48.dp), corner = 10.dp)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                item.count?.let { Text("Liczba nagrań: $it", style = MaterialTheme.typography.bodySmall) }
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun VideoCard(clip: Clip, preferences: Preferences, model: MainViewModel,
                       onPlay: () -> Unit = { model.play(clip) }) {
    val saved = preferences.saved.any { it.id == clip.id }
    val views = remember(clip.views) { videoViews(clip.views) }
    val subtitle = listOf(clip.channel, views).filter(String::isNotBlank).joinToString(" · ")
    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            Column(
                Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Odtwórz film") { onPlay() }
                    .padding(horizontal = 6.dp),
            ) {
                Box {
                    VideoThumbnail(clip.thumbnail, preferences.grayscale, Modifier.fillMaxWidth().aspectRatio(16f / 9), corner = 13.dp)
                    if (clip.duration > 0) {
                        Surface(
                            modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
                            color = Color(0xEC10151D), contentColor = Color.White, shape = RoundedCornerShape(5.dp),
                        ) {
                            Text(time(clip.duration), Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                Text(clip.title, Modifier.padding(start = 7.dp, end = 7.dp, top = 10.dp),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Row(Modifier.fillMaxWidth().padding(start = 13.dp, end = 3.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(subtitle, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                IconButton(onClick = { model.save(clip) }) { VideoBookmark(saved) }
                ClipActions(clip, preferences, model)
            }
        }
    }
}

@Composable
internal fun VideoListMessage(message: String) {
    Text(message, Modifier.padding(horizontal = 4.dp, vertical = 10.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun VideoThumbnail(url: String, grayscale: Boolean, modifier: Modifier, corner: androidx.compose.ui.unit.Dp) {
    Box(modifier.clip(RoundedCornerShape(corner)).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center) {
        if (url.isBlank()) {
            Icon(Icons.Rounded.PlayArrow, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Artwork(url, grayscale, Modifier.matchParentSize())
        }
    }
}

@Composable
internal fun VideoBookmark(saved: Boolean, withDescription: Boolean = true) {
    val label = if (saved) "Usuń z listy Do obejrzenia później" else "Zapisz do obejrzenia później"
    Icon(if (saved) videoBookmarkedIcon else videoBookmarkIcon,
        contentDescription = label.takeIf { withDescription },
        tint = if (saved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
}

internal fun videoViews(views: Long): String {
    if (views < 0) return ""
    val label = when {
        views == 1L -> "wyświetlenie"
        views % 10 in 2L..4L && views % 100 !in 12L..14L -> "wyświetlenia"
        else -> "wyświetleń"
    }
    return NumberFormat.getIntegerInstance(Locale.forLanguageTag("pl-PL")).format(views) + " " + label
}

private fun videoLineIcon(name: String, filled: Boolean = false, draw: PathBuilder.() -> Unit): ImageVector {
    val ink = SolidColor(Color.Black)
    return ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .path(fill = ink.takeIf { filled }, stroke = ink, strokeLineWidth = 1.75f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round, pathBuilder = draw)
        .build()
}

private fun bookmarkOutline(): PathBuilder.() -> Unit = {
    moveTo(6f, 4f)
    lineTo(18f, 4f)
    lineTo(18f, 20f)
    lineTo(12f, 16f)
    lineTo(6f, 20f)
    close()
}

private val videoBookmarkIcon = videoLineIcon("Bookmark", draw = bookmarkOutline())
private val videoBookmarkedIcon = videoLineIcon("BookmarkFilled", filled = true, draw = bookmarkOutline())
private val videoSubscriptionsIcon = videoLineIcon("Subscriptions") {
    moveTo(4f, 8f)
    lineTo(20f, 8f)
    lineTo(20f, 20f)
    lineTo(4f, 20f)
    close()
    moveTo(7f, 4f)
    lineTo(17f, 4f)
    moveTo(10f, 11.5f)
    lineTo(14.5f, 14f)
    lineTo(10f, 16.5f)
    close()
}
