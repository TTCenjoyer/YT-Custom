package pl.ttc.spokojny

import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

class AiInspector(private val downloader: OkDownloader) {
    data class Facts(val ai: Boolean, val views: Long)
    private val cache = LinkedHashMap<String, Facts>()

    fun inspect(id: String): Facts? {
        synchronized(cache) { cache[id]?.let { return it } }
        val request = Request.Builder()
            .url("https://www.youtube.com/watch?v=$id&ucbcb=1&hl=en")
            .header("User-Agent", OkDownloader.USER_AGENT)
            .build()
        val result = downloader.client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val html = response.body?.string() ?: return null
            val details = jsonField(html, "videoDetails") ?: return null
            if (details.optString("videoId") != id) return null
            val initialStart = Regex("var ytInitialData\\s*=\\s*").find(html)?.range?.last?.plus(1)
            val initial = initialStart?.let { jsonObjectAt(html, it) }
            Facts(
                AiSignals.declared(details.optString("shortDescription")) ||
                    disclosed(initial?.optJSONArray("engagementPanels")),
                details.optString("viewCount").toLongOrNull() ?: -1,
            )
        }
        synchronized(cache) {
            if (cache.size >= 100) cache.remove(cache.keys.first())
            cache[id] = result
        }
        return result
    }

    private fun disclosed(value: Any?): Boolean = when (value) {
        is JSONArray -> (0 until value.length()).any { disclosed(value.opt(it)) }
        is JSONObject -> value.keys().asSequence().any { key ->
            val child = value.opt(key)
            if (key == "howThisWasMadeSectionViewModel" && child is JSONObject) {
                child.optJSONObject("bodyHeader")?.optString("content") in setOf(
                    "Made with AI", "AI-generated", "Altered or synthetic content",
                    "Utworzone przy pomocy AI", "Utworzone za pomocą AI",
                )
            } else if (key == "infoPanelContentRenderer" && child is JSONObject) {
                child.optJSONObject("title")?.optString("simpleText") in setOf(
                    "Altered or synthetic content", "Treści zmienione lub syntetyczne",
                    "Treści zmodyfikowane lub syntetyczne",
                )
            } else disclosed(child)
        }
        else -> false
    }
}

private fun jsonField(html: String, name: String): JSONObject? {
    val match = Regex("\"$name\"\\s*:\\s*(?=\\{)").find(html) ?: return null
    return jsonObjectAt(html, match.range.last + 1)
}

private fun jsonObjectAt(text: String, start: Int): JSONObject? {
    val first = text.indexOf('{', start)
    if (first < 0) return null
    var depth = 0
    var quoted = false
    var escaped = false
    for (index in first until text.length) {
        val char = text[index]
        if (quoted) {
            if (escaped) escaped = false
            else if (char == '\\') escaped = true
            else if (char == '"') quoted = false
        } else when (char) {
            '"' -> quoted = true
            '{' -> depth++
            '}' -> {
                depth--
                if (depth == 0) return runCatching { JSONObject(text.substring(first, index + 1)) }.getOrNull()
            }
        }
    }
    return null
}
