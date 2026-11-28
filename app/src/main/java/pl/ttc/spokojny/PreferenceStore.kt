package pl.ttc.spokojny

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

class PreferenceStore(context: Context) {
    private val disk = context.getSharedPreferences("preferences-v1", Context.MODE_PRIVATE)
    private val mutable = MutableStateFlow(read())
    val state = mutable.asStateFlow()

    @Synchronized
    fun update(change: (Preferences) -> Preferences) {
        val next = change(mutable.value)
        disk.edit().putString("data", serialize(next).toString()).apply()
        mutable.value = next
    }

    fun block(clip: Clip) = update { it.copy(blocked = it.blocked + (clip.channelKey to clip.channel)) }

    fun record(clip: Clip) = update { prefs ->
        prefs.copy(history = (listOf(WatchEntry(clip, System.currentTimeMillis())) +
            prefs.history.filterNot { it.clip.id == clip.id }).take(300))
    }

    fun forget(id: String) = update { prefs -> prefs.copy(history = prefs.history.filterNot { it.clip.id == id }) }

    private fun read(): Preferences = runCatching {
        val existingInstall = disk.contains("data")
        val parsed = preferencesFromJson(JSONObject(disk.getString("data", "{}") ?: "{}"))
        if (existingInstall && !disk.getBoolean("home-snapshot-profile-2026-11", false)) {
            val personalized = parsed.copy(topics = HomeSnapshotProfile.merge(parsed.topics),
                interestSetupComplete = true)
            disk.edit().putBoolean("home-snapshot-profile-2026-11", true)
                .putString("data", serialize(personalized).toString()).apply()
            personalized
        } else parsed
    }.getOrElse { Preferences() }

    private fun serialize(prefs: Preferences) = JSONObject().apply {
        put("topics", JSONArray(prefs.topics))
        put("interestSetupComplete", prefs.interestSetupComplete)
        put("followed", JSONObject(prefs.followed))
        put("blocked", JSONObject(prefs.blocked))
        put("saved", JSONArray(prefs.saved.map { it.json() }))
        put("history", JSONArray(prefs.history.map {
            JSONObject().put("clip", it.clip.json()).put("time", it.time)
        }))
        put("shortChannels", JSONArray(prefs.shortChannels.toList()))
        put("hideShorts", prefs.hideShorts)
        put("grayscale", prefs.grayscale)
        put("hideAi", prefs.hideAi)
        put("blockSmallAi", prefs.blockSmallAi)
        put("autoplay", prefs.autoplay)
        put("darkMode", prefs.darkMode)
        if (BuildConfig.MUSIC) put("pinnedPlaylistIds", JSONArray(prefs.pinnedPlaylistIds))
        if (BuildConfig.MUSIC) put("musicSubscriptionsSeparated", true)
    }
}

internal fun preferencesFromJson(data: JSONObject): Preferences {
    val defaults = Preferences()
    val storedTopics = data.optJSONArray("topics")?.strings().orEmpty()
    // Recognize only untouched defaults from versions before onboarding existed.
    val legacyDefault = !data.has("interestSetupComplete") && storedTopics in listOf(
        listOf("jazz", "lofi", "rock"), listOf("nauka", "historia", "technologia"))
    val topics = if (legacyDefault) emptyList() else storedTopics
    val storedFollowed = data.optJSONObject("followed")?.stringMap().orEmpty()
    // The old Music onboarding copied every chosen subscription name into topics and followed.
    val oldMusicSubscriptions = BuildConfig.MUSIC && !data.has("musicSubscriptionsSeparated") &&
        topics.isNotEmpty() && storedFollowed.isNotEmpty() &&
        topics.toSet() == storedFollowed.values.toSet()
    return defaults.copy(
            topics = if (oldMusicSubscriptions) emptyList() else topics,
            interestSetupComplete = if (oldMusicSubscriptions) false else
                data.optBoolean("interestSetupComplete", topics.isNotEmpty()),
            followed = if (oldMusicSubscriptions) emptyMap() else storedFollowed,
            blocked = data.optJSONObject("blocked")?.stringMap().orEmpty(),
            saved = data.optJSONArray("saved")?.clips().orEmpty(),
            history = data.optJSONArray("history")?.let { history ->
                (0 until history.length()).map { index ->
                    val entry = history.getJSONObject(index)
                    WatchEntry(entry.getJSONObject("clip").toClip(), entry.optLong("time"))
                }
            }.orEmpty(),
            shortChannels = data.optJSONArray("shortChannels")?.strings()?.toSet() ?: defaults.shortChannels,
            hideShorts = data.optBoolean("hideShorts", defaults.hideShorts),
            grayscale = data.optBoolean("grayscale", defaults.grayscale),
            hideAi = data.optBoolean("hideAi", defaults.hideAi),
            blockSmallAi = data.optBoolean("blockSmallAi", defaults.blockSmallAi),
            autoplay = data.optBoolean("autoplay", defaults.autoplay),
            darkMode = data.optBoolean("darkMode", defaults.darkMode),
            pinnedPlaylistIds = data.optJSONArray("pinnedPlaylistIds")?.let { ids ->
                (0 until ids.length()).mapNotNull { index ->
                    (ids.opt(index) as? String)?.takeIf(String::isNotBlank)
                }.distinct()
            }.orEmpty(),
        )
}

fun Clip.json(): JSONObject = JSONObject().apply {
    put("id", id); put("title", title); put("channel", channel); put("channelUrl", channelUrl)
    put("thumbnail", thumbnail); put("duration", duration); put("views", views)
    put("short", short); put("ai", ai); put("sourceQuery", sourceQuery)
}

fun JSONObject.toClip() = Clip(
    getString("id"), optString("title"), optString("channel"), optString("channelUrl"),
    optString("thumbnail"), optLong("duration"), optLong("views", -1),
    optBoolean("short"), optBoolean("ai"), optString("sourceQuery"),
)

private fun JSONArray.strings() = (0 until length()).map { getString(it) }
private fun JSONArray.clips() = (0 until length()).map { getJSONObject(it).toClip() }
private fun JSONObject.stringMap() = keys().asSequence().associateWith { getString(it) }
