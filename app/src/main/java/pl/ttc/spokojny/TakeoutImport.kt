package pl.ttc.spokojny

import android.content.Context
import android.net.Uri
import android.util.JsonReader
import android.util.JsonToken
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.io.BufferedInputStream
import java.time.Instant
import java.util.zip.ZipInputStream

/** Reads only the watch-history JSON. The selected archive never leaves the device. */
object TakeoutImport {
    private const val MAX_BYTES = 64L * 1024 * 1024
    private const val MAX_EVENTS = 300

    fun read(context: Context, uri: Uri): List<WatchEntry> {
        val source = context.contentResolver.openInputStream(uri) ?: throw IOException("Nie można otworzyć pliku.")
        source.use { input ->
            val buffered = BufferedInputStream(input)
            buffered.mark(4)
            val signature = ByteArray(4)
            val size = buffered.read(signature)
            buffered.reset()
            return if (size == 4 && signature[0] == 'P'.code.toByte() && signature[1] == 'K'.code.toByte())
                readZip(buffered) else readJson(buffered)
        }
    }

    private fun readZip(input: InputStream): List<WatchEntry> {
        ZipInputStream(input).use { archive ->
            var entry = archive.nextEntry
            while (entry != null) {
                val name = entry.name.lowercase()
                if (!entry.isDirectory && name.substringAfterLast('/') == "watch-history.json") {
                    return readJson(archive)
                }
                entry = archive.nextEntry
            }
        }
        throw IOException("W archiwum nie ma watch-history.json. W Google Takeout wybierz format JSON historii YouTube.")
    }

    private fun readJson(input: InputStream): List<WatchEntry> {
        val events = ArrayList<WatchEntry>()
        JsonReader(InputStreamReader(LimitedStream(input, MAX_BYTES), Charsets.UTF_8)).use { reader ->
            reader.beginArray()
            while (reader.hasNext()) {
                readEvent(reader)?.let(events::add)
            }
            reader.endArray()
        }
        if (events.isEmpty()) throw IOException("Nie znaleziono oglądanych filmów. Wybierz historię oglądania w formacie JSON.")
        return events.sortedByDescending(WatchEntry::time).distinctBy { it.clip.id }.take(MAX_EVENTS)
    }

    private fun readEvent(reader: JsonReader): WatchEntry? {
        if (reader.peek() != JsonToken.BEGIN_OBJECT) { reader.skipValue(); return null }
        var title = ""
        var url = ""
        var channel = ""
        var channelUrl = ""
        var time = 0L
        val products = mutableListOf<String>()
        reader.beginObject()
        while (reader.hasNext()) when (reader.nextName()) {
            "title" -> title = reader.stringOrEmpty()
            "titleUrl" -> url = reader.stringOrEmpty()
            "time" -> time = runCatching { Instant.parse(reader.stringOrEmpty()).toEpochMilli() }.getOrDefault(0)
            "products" -> {
                if (reader.peek() == JsonToken.BEGIN_ARRAY) {
                    reader.beginArray()
                    while (reader.hasNext()) products.add(reader.stringOrEmpty())
                    reader.endArray()
                } else reader.skipValue()
            }
            "subtitles" -> {
                if (reader.peek() == JsonToken.BEGIN_ARRAY) {
                    reader.beginArray()
                    while (reader.hasNext()) {
                        if (reader.peek() != JsonToken.BEGIN_OBJECT) { reader.skipValue(); continue }
                        reader.beginObject()
                        var name = ""
                        var link = ""
                        while (reader.hasNext()) when (reader.nextName()) {
                            "name" -> name = reader.stringOrEmpty()
                            "url" -> link = reader.stringOrEmpty()
                            else -> reader.skipValue()
                        }
                        reader.endObject()
                        if (channel.isBlank() && name.isNotBlank()) { channel = name; channelUrl = link }
                    }
                    reader.endArray()
                } else reader.skipValue()
            }
            else -> reader.skipValue()
        }
        reader.endObject()
        val id = videoId(url) ?: return null // Also skips searches and deleted videos.
        if (!takeoutBelongsToClient(url, products, BuildConfig.MUSIC)) return null
        val cleanTitle = title.replace(Regex("^(Watched|Obejrzano|Oglądano)\\s+", RegexOption.IGNORE_CASE), "").trim()
        if (cleanTitle.isBlank()) return null
        val clip = Clip(id, cleanTitle, channel, channelUrl,
            "https://i.ytimg.com/vi/$id/hqdefault.jpg", sourceQuery = channel)
        return WatchEntry(clip, time)
    }

    private fun JsonReader.stringOrEmpty(): String = if (peek() == JsonToken.STRING) nextString()
        else { skipValue(); "" }

    private class LimitedStream(input: InputStream, private val limit: Long) : FilterInputStream(input) {
        private var count = 0L
        override fun read(): Int {
            val value = super.read()
            if (value != -1 && ++count > limit) throw IOException("Historia przekracza limit 64 MB. Wyeksportuj krótszy zakres.")
            return value
        }
        override fun read(bytes: ByteArray, offset: Int, length: Int): Int {
            val n = super.read(bytes, offset, length)
            if (n > 0 && (count + n).also { count = it } > limit)
                throw IOException("Historia przekracza limit 64 MB. Wyeksportuj krótszy zakres.")
            return n
        }
    }
}

internal fun takeoutBelongsToClient(url: String, products: List<String>, music: Boolean): Boolean {
    val isMusic = url.startsWith("https://music.youtube.com/") ||
        products.any { it.contains("YouTube Music", ignoreCase = true) }
    return isMusic == music
}

internal fun mergeTakeoutHistory(existing: List<WatchEntry>, imported: List<WatchEntry>): List<WatchEntry> =
    (existing + imported).sortedByDescending(WatchEntry::time).distinctBy { it.clip.id }.take(300)

internal fun mergeTakeoutTopics(existing: List<String>, imported: List<WatchEntry>): List<String> {
    val frequentChannels = imported.map { it.clip.channel.trim() }.filter(String::isNotBlank)
        .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }
        .filter { it.value >= 2 }.take(3).map { it.key }
    return (frequentChannels + existing).distinct().take(30)
}
