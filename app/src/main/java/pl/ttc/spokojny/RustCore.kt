package pl.ttc.spokojny

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

object RustCore {
    init {
        val hostLibrary = System.getProperty("spokojny.native")
        if (hostLibrary != null) System.load(hostLibrary)
        else System.loadLibrary("spokojny_core")
    }
    @JvmStatic
    private external fun request(input: String): String

    fun execute(input: JSONObject): JSONObject {
        val response = JSONObject(request(input.toString()))
        if (!response.optBoolean("ok")) throw IOException(response.optString("error", "Błąd modułu Rust."))
        return response
    }
}

fun Clip.rustJson(): JSONObject = json().put("channelKey", channelKey)

fun Preferences.rustJson(): JSONObject = JSONObject().apply {
    put("topics", JSONArray(topics))
    put("followed", JSONArray(followed.keys.toList()))
    put("blocked", JSONArray(blocked.keys.toList()))
    put("shortChannels", JSONArray(shortChannels.toList()))
    put("history", JSONArray(history.map { it.clip.rustJson() }))
    put("hideShorts", hideShorts)
    put("hideAi", hideAi)
}
