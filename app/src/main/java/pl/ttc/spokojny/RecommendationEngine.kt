package pl.ttc.spokojny

import org.json.JSONArray
import org.json.JSONObject

object RecommendationEngine {
    fun visible(clip: Clip, prefs: Preferences): Boolean = RustCore.execute(JSONObject()
        .put("operation", "visible").put("clip", clip.rustJson())
        .put("preferences", prefs.rustJson())).getBoolean("data")

    fun queries(prefs: Preferences): List<String> {
        val result = RustCore.execute(JSONObject().put("operation", "queries")
            .put("preferences", prefs.rustJson())).getJSONArray("data")
        return (0 until result.length()).map { result.getString(it) }
    }

    fun rank(candidates: List<Clip>, prefs: Preferences): List<Clip> {
        val result = RustCore.execute(JSONObject().put("operation", "rank")
            .put("clips", JSONArray(candidates.map { it.rustJson() }))
            .put("preferences", prefs.rustJson())).getJSONArray("data")
        val byId = candidates.associateBy { it.id }
        return (0 until result.length()).mapNotNull { byId[result.getString(it)] }
    }

    fun reason(clip: Clip, prefs: Preferences): String = when {
        clip.channelKey in prefs.followed -> "Wybrany przez Ciebie kanał"
        clip.sourceQuery in prefs.topics -> "Twoje zainteresowanie · " + clip.sourceQuery
        clip.sourceQuery.isNotBlank() -> "Na podstawie odtworzeń · " + clip.sourceQuery
        else -> "Podobne do wybranego nagrania"
    }
}
