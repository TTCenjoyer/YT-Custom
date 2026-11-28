package pl.ttc.spokojny

import java.net.URI
import java.text.Normalizer

data class Clip(
    val id: String,
    val title: String,
    val channel: String,
    val channelUrl: String,
    val thumbnail: String,
    val duration: Long = 0,
    val views: Long = -1,
    val short: Boolean = false,
    val ai: Boolean = false,
    val sourceQuery: String = "",
) {
    val url: String get() = "https://www.youtube.com/watch?v=$id"
    val channelKey: String get() = channelKey(channelUrl.ifBlank { channel })
}

data class WatchEntry(val clip: Clip, val time: Long)

data class Preferences(
    val topics: List<String> = emptyList(),
    val interestSetupComplete: Boolean = false,
    val followed: Map<String, String> = emptyMap(),
    val blocked: Map<String, String> = emptyMap(),
    val saved: List<Clip> = emptyList(),
    val history: List<WatchEntry> = emptyList(),
    val shortChannels: Set<String> = setOf("pan doktor", "@pan_doktor", "uc3v0o7m2nzrunje1ffflq8a"),
    val hideShorts: Boolean = true,
    val grayscale: Boolean = true,
    val hideAi: Boolean = true,
    val blockSmallAi: Boolean = true,
    val autoplay: Boolean = BuildConfig.MUSIC,
    val darkMode: Boolean = true,
    val pinnedPlaylistIds: List<String> = emptyList(),
)

fun normalized(text: String): String = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
    .replace(Regex("\\p{M}+"), "").trim()

fun channelKey(value: String): String {
    val path = runCatching { URI(value).path }.getOrNull().orEmpty()
    return normalized(if (path.isBlank()) value else path.trimEnd('/'))
}

fun videoId(value: String): String? {
    val candidate = Regex("https?://[^\\s<>]+").find(value.trim())?.value ?: value.trim()
    val uri = runCatching { URI(candidate) }.getOrNull() ?: return null
    if (uri.scheme != "https" || uri.rawUserInfo != null || uri.port != -1) return null
    val host = uri.host?.lowercase() ?: return null
    val id = when (host) {
        "youtu.be" -> uri.path.trim('/').substringBefore('/')
        "youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com" -> {
            when {
                uri.path == "/watch" -> uri.rawQuery.orEmpty().split('&').firstOrNull { it.startsWith("v=") }?.substringAfter('=')
                uri.path.startsWith("/shorts/") || uri.path.startsWith("/live/") -> uri.path.split('/').getOrNull(2)
                else -> null
            }
        }
        else -> null
    }
    return id?.takeIf { Regex("[A-Za-z0-9_-]{11}").matches(it) }
}

fun playlistId(value: String): String? {
    val uri = runCatching { URI(value.trim()) }.getOrNull() ?: return null
    if (uri.scheme != "https" || uri.rawUserInfo != null || uri.port != -1 ||
        uri.host?.lowercase() !in setOf("youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com")) return null
    if (uri.path !in setOf("/playlist", "/watch")) return null
    val id = uri.rawQuery.orEmpty().split('&').firstOrNull { it.startsWith("list=") }?.substringAfter('=')
    return id?.takeIf { it.length in 2..128 && it.all { char -> char.isLetterOrDigit() || char == '_' || char == '-' } }
}

object AiSignals {
    private val declaration = Regex(
        "(?:this|the|entire|whole) (?:video|film|music|song|animation) (?:was |is |has been )?" +
            "(?:(?:entirely|fully|completely|100%) )?(?:generated|created|made|produced) (?:with|using|by) (?:AI|artificial intelligence)" +
            "|(?:this|the) (?:video|film|music|song) (?:is|was) (?:entirely |fully )?AI[- ]generated" +
            "|(?:film|materiał|teledysk|utwór) (?:został |jest )?(?:w całości )?(?:wygenerowany|stworzony) (?:przez|za pomocą|przy użyciu) (?:AI|sztucznej inteligencji)",
        RegexOption.IGNORE_CASE,
    )
    fun declared(description: String): Boolean = description.lineSequence().any { line ->
        !Regex("\\b(?:not|never|no|without|nie|bez)\\b|tutorial|poradnik", RegexOption.IGNORE_CASE).containsMatchIn(line) &&
            declaration.containsMatchIn(line)
    }
}
