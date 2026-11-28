package pl.ttc.spokojny

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import java.text.NumberFormat
import java.util.Locale

@Composable
internal fun VideoChannelHeader(onBack: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxWidth().statusBarsPadding().displayCutoutPadding()) {
            Row(Modifier.fillMaxWidth().heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Wróć do filmu") }
                Text("Kanał", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
internal fun VideoChannelAvatar(url: String, name: String, modifier: Modifier = Modifier) {
    Box(modifier.clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center) {
        Text(name.take(1).uppercase(Locale.getDefault()), color = MaterialTheme.colorScheme.onSecondaryContainer,
            style = MaterialTheme.typography.titleMedium)
        if (url.isNotBlank()) AsyncImage(url, contentDescription = null, modifier = Modifier.matchParentSize(),
            contentScale = ContentScale.Crop)
    }
}

@Composable
internal fun VideoChannelPage(
    url: String, connected: Boolean, preferences: Preferences, model: MainViewModel,
    onConnectAccount: () -> Unit,
    onChangeSubscription: (String, Boolean, (Result<String>) -> Unit) -> Unit,
    onPlay: (Clip) -> Unit,
    modifier: Modifier = Modifier,
) {
    var channel by remember(url) { mutableStateOf<VideoChannel?>(null) }
    var loading by remember(url) { mutableStateOf(true) }
    var error by remember(url) { mutableStateOf("") }
    var subscriptionId by remember(url, connected) { mutableStateOf<String?>(null) }
    var subscriptionError by remember(url, connected) { mutableStateOf(false) }
    var statusAttempt by remember(url) { mutableIntStateOf(0) }
    var subscriptionBusy by remember(url) { mutableStateOf(false) }

    LaunchedEffect(url) {
        try {
            channel = model.videoChannel(url)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            error = networkMessage(failure)
        } finally {
            loading = false
        }
    }
    LaunchedEffect(channel?.id, connected, statusAttempt) {
        val id = channel?.id ?: return@LaunchedEffect
        if (!connected) return@LaunchedEffect
        subscriptionId = try {
            subscriptionError = false
            model.channelSubscriptionId(id)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            subscriptionError = true
            null
        }
    }
    LazyColumn(
        modifier.widthIn(max = 740.dp).fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        if (error.isNotBlank()) item { VideoListMessage(error) }
        channel?.let { info ->
            item(key = "channel") {
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column {
                        if (info.banner.isNotBlank()) AsyncImage(info.banner, contentDescription = null,
                            modifier = Modifier.fillMaxWidth().height(100.dp), contentScale = ContentScale.Crop)
                        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            VideoChannelAvatar(info.avatar, info.name, Modifier.size(64.dp))
                            Column(Modifier.weight(1f)) {
                                Text(info.name, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold)
                                if (info.subscribers >= 0) Text(
                                    NumberFormat.getIntegerInstance(Locale.forLanguageTag("pl-PL")).format(info.subscribers) +
                                        " subskrybentów", style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (info.description.isNotBlank()) Text(info.description,
                            Modifier.padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
                            maxLines = 4, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium)
                        Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!connected) {
                                Button(onClick = onConnectAccount) { Text("Połącz konto, aby subskrybować") }
                            } else if (subscriptionError) {
                                OutlinedButton(onClick = { statusAttempt++ }) { Text("Sprawdź subskrypcję ponownie") }
                            } else if (subscriptionId == null) {
                                Text("Sprawdzanie subskrypcji…", style = MaterialTheme.typography.bodySmall)
                            } else {
                                val subscribed = subscriptionId.orEmpty().isNotBlank()
                                Button(onClick = {
                                    subscriptionBusy = true
                                    onChangeSubscription(info.id, !subscribed) { result ->
                                        subscriptionBusy = false
                                        result.onSuccess { subscriptionId = it }
                                            .onFailure { error = it.message ?: "Nie udało się zmienić subskrypcji." }
                                    }
                                }, enabled = !subscriptionBusy) {
                                    Text(if (subscribed) "Anuluj subskrypcję" else "Subskrybuj")
                                }
                            }
                            val followed = channelKey(info.url) in preferences.followed
                            OutlinedButton(onClick = {
                                model.preferences { current ->
                                    val key = channelKey(info.url)
                                    current.copy(followed = if (followed) current.followed - key
                                        else current.followed + (key to info.name))
                                }
                            }) { Text(if (followed) "Usuń priorytet" else "Polecaj częściej") }
                        }
                    }
                }
            }
            item(key = "channel-videos-title") {
                Text("Filmy", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            }
            if (info.clips.isEmpty()) item { VideoListMessage("Brak publicznych filmów do wyświetlenia.") }
            items(info.clips, key = { it.id }) { clip ->
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { onPlay(clip) }.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(120.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.PlayArrow, null)
                            Artwork(clip.thumbnail, preferences.grayscale, Modifier.matchParentSize())
                        }
                        Column(Modifier.padding(start = 12.dp)) {
                            Text(clip.title, style = MaterialTheme.typography.titleSmall,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(if (clip.duration > 0) time(clip.duration) else info.name,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
