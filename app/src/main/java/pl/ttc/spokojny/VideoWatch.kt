package pl.ttc.spokojny

import android.content.Intent
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.ui.PlayerView
import androidx.media3.ui.R as MediaUi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

@Composable
internal fun VideoSystemBars(fullscreen: Boolean) {
    val activity = LocalActivity.current
    val view = LocalView.current
    if (fullscreen && activity != null) {
        DisposableEffect(activity, view) {
            val insets = WindowCompat.getInsetsController(activity.window, view)
            val previousBehavior = insets.systemBarsBehavior
            insets.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insets.hide(WindowInsetsCompat.Type.systemBars())
            onDispose {
                insets.systemBarsBehavior = previousBehavior
                insets.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }
}

@Composable
internal fun VideoWatch(
    clip: Clip,
    state: ScreenState,
    player: MediaController?,
    model: MainViewModel,
    fullscreen: Boolean,
    onFullscreen: () -> Unit,
    onOpenChannel: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val stageColor = Color(0xFF0B0F16)
    val stageWidth = (LocalConfiguration.current.screenHeightDp.dp * (0.55f * 16f / 9f)).coerceAtMost(1024.dp)
    Column(modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = if (fullscreen) Modifier.fillMaxSize().background(stageColor)
                else Modifier.fillMaxWidth().background(stageColor),
            contentAlignment = Alignment.Center,
        ) {
            VideoStage(
                state = state, player = player, model = model, fullscreen = fullscreen,
                onFullscreen = onFullscreen,
                modifier = if (fullscreen) Modifier.fillMaxSize()
                    else Modifier.widthIn(max = stageWidth).fillMaxWidth().aspectRatio(16f / 9f),
            )
        }
        if (!fullscreen) {
            key(clip.id) {
                VideoWatchList(clip, state, model, onOpenChannel,
                    Modifier.weight(1f).widthIn(max = 740.dp).fillMaxWidth())
            }
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun VideoStage(
    state: ScreenState, player: MediaController?, model: MainViewModel, fullscreen: Boolean,
    onFullscreen: () -> Unit, modifier: Modifier,
) {
    var controls by remember(state.current?.id) { mutableStateOf(true) }
    var scrub by remember(state.current?.id) { mutableStateOf<Float?>(null) }
    val activeScrub = scrub != null
    val fraction = scrub ?: playbackFraction(state.position, state.duration)
    LaunchedEffect(controls, state.playing, activeScrub, fullscreen) {
        if (controls && state.playing && !activeScrub) {
            delay(4000)
            controls = false
        }
    }

    Box(modifier) {
        AndroidView(
            factory = { viewContext -> PlayerView(viewContext).apply { useController = false } },
            update = { it.player = player },
            onRelease = { it.player = null },
            modifier = Modifier.matchParentSize(),
        )
        Box(Modifier.matchParentSize().clickable(
            interactionSource = null, indication = null, role = Role.Button,
            onClickLabel = if (controls) "Ukryj sterowanie" else "Pokaż sterowanie",
        ) { controls = !controls })

        if (controls) {
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                0f to Color(0xB80B0F16), 0.48f to Color(0x340B0F16), 1f to Color(0xD90B0F16),
            )))
            Box(Modifier.matchParentSize().displayCutoutPadding()) {
                Row(
                    Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (fullscreen) Spacer(Modifier.width(48.dp))
                    else IconButton(onClick = { model.showPlayer(false) }) {
                        Icon(Icons.Rounded.KeyboardArrowDown, "Zwiń odtwarzacz", tint = Color.White)
                    }
                    IconButton(onClick = onFullscreen) {
                        Icon(
                            painterResource(if (fullscreen) MediaUi.drawable.exo_icon_fullscreen_exit
                                else MediaUi.drawable.exo_icon_fullscreen_enter),
                            if (fullscreen) "Wyjdź z pełnego ekranu" else "Pełny ekran",
                            tint = Color.White,
                        )
                    }
                }
                Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    StageSkipButton(painterResource(MediaUi.drawable.exo_icon_previous), "Poprzedni lub początek",
                        player != null, model::previousVideo)
                    if (state.loadingPlayer) {
                        Box(Modifier.size(58.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(Modifier.size(28.dp), color = Color.White, strokeWidth = 2.dp)
                        }
                    } else {
                        FilledIconButton(
                            onClick = model::playPause, enabled = player != null,
                            modifier = Modifier.size(58.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = Color(0xFFFFCD87), contentColor = Color(0xFF392500),
                            ),
                        ) { VideoPlayIcon(state.playing) }
                    }
                    StageSkipButton(painterResource(MediaUi.drawable.exo_icon_next), "Następny film",
                        player != null, model::next)
                }
                Row(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 12.dp, end = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(time((fraction * state.duration).toLong() / 1000), style = MaterialTheme.typography.labelMedium,
                        color = Color.White)
                    Slider(
                        value = fraction, enabled = state.duration > 0,
                        onValueChange = { scrub = it },
                        onValueChangeFinished = {
                            scrub?.let { model.seek((it * state.duration).toLong()) }
                            scrub = null
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = Color(0xFFFFCD87), activeTrackColor = Color(0xFFFFCD87),
                            inactiveTrackColor = Color(0xFF758292),
                        ),
                        modifier = Modifier.weight(1f).height(42.dp),
                    )
                    Text(time(state.duration / 1000), style = MaterialTheme.typography.labelMedium, color = Color.White)
                }
            }
        } else {
            if (state.duration > 0 && !fullscreen) {
                Box(Modifier.align(Alignment.BottomCenter)) { VideoProgress(state.position, state.duration) }
            }
            if (state.loadingPlayer) {
                CircularProgressIndicator(Modifier.align(Alignment.Center).size(28.dp), color = Color.White, strokeWidth = 2.dp)
            }
        }
    }
}

@Composable
private fun StageSkipButton(icon: Painter, description: String, enabled: Boolean, onClick: () -> Unit) {
    FilledTonalIconButton(
        onClick = onClick, enabled = enabled,
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = Color(0xAE202B3A), contentColor = Color.White,
        ),
    ) { Icon(icon, description) }
}

@Composable
internal fun VideoPlayIcon(playing: Boolean) {
    Icon(painterResource(if (playing) MediaUi.drawable.exo_icon_pause else MediaUi.drawable.exo_icon_play),
        if (playing) "Pauza" else "Odtwórz")
}

private fun playbackFraction(position: Long, duration: Long): Float =
    (position.toFloat() / duration.coerceAtLeast(1)).coerceIn(0f, 1f)

@Composable
internal fun VideoProgress(position: Long, duration: Long) {
    Box(Modifier.fillMaxWidth().height(2.dp).background(MaterialTheme.colorScheme.outlineVariant)) {
        Box(Modifier.fillMaxWidth(playbackFraction(position, duration)).fillMaxHeight()
            .background(MaterialTheme.colorScheme.primary))
    }
}

private enum class RelatedFilter(val label: String) {
    Recommended("Dla Ciebie"), All("Wszystkie"), Channel("Z tego kanału");
}

@Composable
private fun VideoWatchList(clip: Clip, state: ScreenState, model: MainViewModel,
                           onOpenChannel: (String) -> Unit, modifier: Modifier) {
    var filter by rememberSaveable { mutableStateOf(RelatedFilter.Recommended) }
    var attempts by remember { mutableIntStateOf(0) }
    val related by produceState<Result<List<Clip>>?>(null, attempts) {
        value = null
        value = try {
            Result.success(model.videoSuggestions(clip))
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Result.failure(error)
        }
    }
    val candidates = related?.getOrNull()
    val suggestions = remember(candidates, filter, state.preferences, clip.channelKey) {
        val available = candidates.orEmpty()
        when (filter) {
            RelatedFilter.Recommended -> RecommendationEngine.rank(available, state.preferences)
            RelatedFilter.All -> available.filter { RecommendationEngine.visible(it, state.preferences) }
            RelatedFilter.Channel -> available.filter {
                it.channelKey == clip.channelKey && RecommendationEngine.visible(it, state.preferences)
            }
        }
    }

    LazyColumn(
        modifier, verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 20.dp),
    ) {
        item(key = "details") { VideoDetails(clip, state, model, onOpenChannel) }
        if (state.playlistTitle.isNotBlank()) {
            item(key = "playlist-heading") {
                Text(state.playlistTitle, Modifier.padding(start = 4.dp).semantics { heading() },
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("Kolejne filmy z playlisty odtworzą się automatycznie.",
                    style = MaterialTheme.typography.bodySmall)
            }
            itemsIndexed(state.playlistUpcoming, key = { index, _ -> "playlist-next-$index" }) { _, upcoming ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Artwork(upcoming.thumbnail, state.preferences.grayscale,
                        Modifier.size(width = 96.dp, height = 54.dp))
                    Text(upcoming.title, Modifier.padding(start = 12.dp),
                        style = MaterialTheme.typography.bodyMedium, maxLines = 2,
                        overflow = TextOverflow.Ellipsis)
                }
            }
        }
        item(key = "related-filters") {
            Column {
                Text(if (state.playlistTitle.isNotBlank()) "Podobne filmy" else "Następne filmy",
                    Modifier.padding(start = 4.dp).semantics { heading() },
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (option in RelatedFilter.entries) {
                        if (option != RelatedFilter.Channel || clip.channelKey.isNotBlank()) {
                            FilterChip(selected = option == filter, onClick = { filter = option }, label = { Text(option.label) })
                        }
                    }
                }
            }
        }
        when {
            related == null -> item(key = "related-loading") { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            related?.isFailure == true -> item(key = "related-error") {
                VideoListMessage("Nie udało się wczytać następnych filmów.")
                OutlinedButton(onClick = { attempts++ }) { Text("Spróbuj ponownie") }
            }
            suggestions.isEmpty() -> item(key = "related-empty") {
                VideoListMessage(if (filter == RelatedFilter.Channel) "Brak propozycji z tego kanału."
                    else "Brak filmów pasujących do ustawień.")
            }
            else -> items(suggestions, key = { "related-" + it.id }) { recommendation ->
                VideoCard(recommendation, state.preferences, model)
            }
        }
    }
}

@Composable
private fun VideoDetails(clip: Clip, state: ScreenState, model: MainViewModel,
                         onOpenChannel: (String) -> Unit) {
    val context = LocalContext.current
    val saved = state.preferences.saved.any { it.id == clip.id }
    val views = remember(clip.views) { videoViews(clip.views) }
    var showOptions by remember { mutableStateOf(false) }
    val avatar by produceState("", clip.channelUrl) {
        value = if (clip.channelUrl.isBlank()) "" else runCatching {
            model.videoChannelAvatar(clip.channelUrl)
        }.getOrDefault("")
    }
    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(clip.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold)
            if (clip.channel.isNotBlank() || views.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    if (clip.channel.isNotBlank()) VideoChannelAvatar(avatar, clip.channel,
                        Modifier.size(42.dp).clickable(
                            enabled = clip.channelUrl.isNotBlank(), role = Role.Button,
                            onClickLabel = "Otwórz kanał ${clip.channel}",
                        ) { onOpenChannel(clip.channelUrl) })
                    Column(Modifier.clickable(enabled = clip.channelUrl.isNotBlank(),
                        role = Role.Button) { onOpenChannel(clip.channelUrl) }) {
                        if (clip.channel.isNotBlank()) Text(clip.channel, style = MaterialTheme.typography.titleSmall,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (views.isNotBlank()) Text(views, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(onClick = { model.save(clip) }, contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier.weight(1f, fill = false)) {
                    VideoBookmark(saved, withDescription = false)
                    Spacer(Modifier.width(6.dp))
                    Text(if (saved) "Zapisano do obejrzenia później" else "Do obejrzenia później")
                }
                IconButton(onClick = {
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, clip.url)
                    context.startActivity(Intent.createChooser(send, null))
                }) { Icon(Icons.Rounded.Share, "Udostępnij film") }
                Box {
                    IconButton(onClick = { showOptions = true }) { Icon(Icons.Rounded.MoreVert, "Opcje odtwarzania") }
                    DropdownMenu(expanded = showOptions, onDismissRequest = { showOptions = false }) {
                        DropdownMenuItem(text = { Text("Ponów odtwarzanie") }, onClick = {
                            showOptions = false
                            model.retry()
                        })
                        DropdownMenuItem(text = { Text("Pomiń w historii i poleceniach") }, enabled = !state.currentPrivate,
                            onClick = {
                                showOptions = false
                                model.excludeCurrent()
                            })
                    }
                }
            }
            if (state.currentPrivate) Text("Odtworzenie jednorazowe",
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}
