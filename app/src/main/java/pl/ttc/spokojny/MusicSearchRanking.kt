package pl.ttc.spokojny

import java.util.Locale

internal fun bestMusicPlaylist(query: String, hits: List<PlaylistHit>): PlaylistHit? {
    val phrase = query.trim().lowercase(Locale.ROOT)
    if (phrase.isEmpty()) return null
    return hits.mapIndexedNotNull { index, hit ->
        val title = hit.title.trim().lowercase(Locale.ROOT)
        val start = title.indexOf(phrase)
        val end = start + phrase.length
        val match = when {
            title == phrase -> 0
            title.startsWith(phrase) && (end == title.length || !title[end].isLetterOrDigit()) -> 1
            start >= 0 && (start == 0 || !title[start - 1].isLetterOrDigit()) &&
                (end == title.length || !title[end].isLetterOrDigit()) -> 2
            else -> return@mapIndexedNotNull null
        }
        Triple(hit, match, index)
    }.minWithOrNull(compareBy<Triple<PlaylistHit, Int, Int>> { it.second }.thenBy { it.third })?.first
}
