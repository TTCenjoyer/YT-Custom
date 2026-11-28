package pl.ttc.spokojny

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class InterestSetupState(
    val mode: String = "choice",
    val loading: Boolean = false,
    val loaded: Boolean = false,
    val channels: List<AccountItem> = emptyList(),
    val selected: Set<String> = emptySet(),
    val error: String? = null,
)

class InterestSetupViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as ClientApplication
    private val mutable = MutableStateFlow(InterestSetupState())
    val state = mutable.asStateFlow()
    val account = app.account.state
    private var importJob: Job? = null

    init {
        viewModelScope.launch {
            app.account.state.collect { status ->
                if (!status.connected) {
                    importJob?.cancel()
                    mutable.update { it.copy(loading = false, loaded = false, channels = emptyList(), selected = emptySet()) }
                } else if (!app.preferences.state.value.interestSetupComplete && state.value.mode == "subscriptions" && !state.value.loaded) loadSubscriptions()
            }
        }
    }

    fun choose(mode: String) {
        if (BuildConfig.MUSIC && mode == "subscriptions") return
        importJob?.cancel()
        mutable.value = InterestSetupState(mode = mode)
        if (mode == "subscriptions" && account.value.connected) loadSubscriptions()
    }

    fun loadSubscriptions() {
        if (app.preferences.state.value.interestSetupComplete || !account.value.connected || state.value.loading) return
        importJob?.cancel()
        mutable.update { it.copy(loading = true, error = null) }
        importJob = viewModelScope.launch {
            try {
                val channels = subscriptionChoices { page -> app.account.load("subscriptions", page = page) }
                mutable.update { it.copy(loading = false, loaded = true, channels = channels,
                    selected = channels.map { channel -> channel.id }.toSet()) }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                mutable.update { it.copy(loading = false, error = error.message ?: "Nie udało się pobrać subskrypcji.") }
            }
        }
    }

    fun select(id: String, checked: Boolean) = mutable.update {
        it.copy(selected = if (checked) it.selected + id else it.selected - id)
    }

    fun saveManual(text: String) {
        val topics = text.split(',', '\n', ';').map(String::trim).filter(String::isNotBlank).distinct().take(30)
        if (topics.isEmpty()) return
        finish(topics)
    }

    fun saveSubscriptions() {
        val chosen = state.value.channels.filter { it.id in state.value.selected }
        if (!account.value.connected || chosen.isEmpty()) return
        val followed = chosen.associate { channelKey("https://www.youtube.com/channel/${it.id}") to it.title }
        app.preferences.update { it.copy(topics = chosen.map { channel -> channel.title }.distinct(),
            followed = it.followed + followed, interestSetupComplete = true) }
        importJob?.cancel()
        mutable.value = InterestSetupState()
    }

    fun skip() = finish(emptyList())

    fun useHomeSnapshot() = finish(HomeSnapshotProfile.topics)

    fun importTakeout(entries: List<WatchEntry>) {
        importJob?.cancel()
        app.preferences.update { it.copy(topics = mergeTakeoutTopics(it.topics, entries),
            history = mergeTakeoutHistory(it.history, entries), interestSetupComplete = true) }
        mutable.value = InterestSetupState()
    }

    private fun finish(topics: List<String>) {
        importJob?.cancel()
        app.preferences.update { it.copy(topics = topics, interestSetupComplete = true) }
        mutable.value = InterestSetupState()
    }
}

internal suspend fun subscriptionChoices(load: suspend (String) -> AccountPage): List<AccountItem> {
    val channels = linkedMapOf<String, AccountItem>()
    val visited = mutableSetOf<String>()
    var page = ""
    do {
        if (!visited.add(page)) throw java.io.IOException("YouTube zwrócił powtarzającą się stronę. Spróbuj ponownie.")
        val result = load(page)
        result.items.filter { it.id.isNotBlank() && it.title.isNotBlank() }.forEach { channels[it.id] = it }
        page = result.next
    } while (page.isNotEmpty())
    return channels.values.toList()
}
