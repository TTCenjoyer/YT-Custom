package pl.ttc.spokojny

import kotlin.math.ln

object RecommendationEngine {
    fun visible(clip: Clip, prefs: Preferences): Boolean {
        if (clip.channelKey in prefs.blocked) return false
        val shortAllowed = listOf(clip.channelKey, normalized(clip.channel), normalized(clip.channelUrl.substringAfterLast('/')))
            .any { it in prefs.shortChannels }
        if (prefs.hideShorts && clip.short && !shortAllowed) return false
        if (prefs.hideAi && clip.ai) return false
        return true
    }

    fun queries(prefs: Preferences): List<String> {
        val recent = prefs.history.map { it.clip.sourceQuery }.filter { it.isNotBlank() }
            .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }
        return (prefs.topics + recent.take(2)).filter { it.isNotBlank() }.distinct().take(6)
    }

    fun rank(candidates: List<Clip>, prefs: Preferences): List<Clip> {
        val learned = prefs.history.groupingBy { normalized(it.clip.sourceQuery) }.eachCount()
        val watched = prefs.history.map { it.clip.id }.toSet()
        val sorted = candidates.distinctBy { it.id }.filter { visible(it, prefs) }
            .sortedWith(compareByDescending<Clip> { clip ->
                val text = normalized(clip.title + " " + clip.channel)
                val matches = prefs.topics.count { topic -> normalized(topic).split(' ').any { it.length > 2 && it in text } }
                matches * 2.0 + (if (clip.channelKey in prefs.followed) 5.0 else 0.0) +
                    ln(1.0 + (learned[normalized(clip.sourceQuery)] ?: 0)) -
                    (if (clip.id in watched) 4.0 else 0.0)
            }.thenBy { it.id })
        val channelCounts = mutableMapOf<String, Int>()
        return sorted.filter { clip ->
            val count = channelCounts[clip.channelKey] ?: 0
            channelCounts[clip.channelKey] = count + 1
            count < 2
        }
    }

    fun reason(clip: Clip, prefs: Preferences): String = when {
        clip.channelKey in prefs.followed -> "Wybrany przez Ciebie kanał"
        clip.sourceQuery in prefs.topics -> "Twoje zainteresowanie · " + clip.sourceQuery
        clip.sourceQuery.isNotBlank() -> "Na podstawie odtworzeń · " + clip.sourceQuery
        else -> "Podobne do wybranego nagrania"
    }
}
