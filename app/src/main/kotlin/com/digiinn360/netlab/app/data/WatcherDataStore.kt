package com.digiinn360.netlab.app.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.digiinn360.netlab.core.network.watcher.WatchTarget
import com.digiinn360.netlab.core.network.watcher.WatcherCodec
import com.digiinn360.netlab.core.network.watcher.WatcherRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.io.IOException

/** Keys owned by the Watcher tool. Not recents, so clearing recent hosts keeps the watch list. */
internal object WatcherPreferenceKeys {
    /** The watch list with each target's recent checks, as [WatcherCodec] JSON. */
    val TARGETS = stringPreferencesKey("watcher_targets_json")

    /** When the background worker last finished a run (epoch millis). */
    val LAST_BACKGROUND_RUN = longPreferencesKey("watcher_last_background_run")

    /** The user chose "Not now" on the alerts rationale card. */
    val ALERTS_PROMPT_DISMISSED = booleanPreferencesKey("watcher_alerts_prompt_dismissed")

    /** The user dismissed the battery-optimisation note. */
    val BATTERY_NOTE_DISMISSED = booleanPreferencesKey("watcher_battery_note_dismissed")
}

/**
 * DataStore-backed watch list. [update] runs inside one DataStore edit, so it is atomic.
 *
 * An empty list is stored as no value, so a stored value that decodes to no targets is damaged.
 * Reads and writes then throw [IOException] instead of treating it as empty: the screen shows its
 * error state and the damaged value is never overwritten by the next write.
 */
class WatcherDataStore(
    private val dataStore: DataStore<Preferences>,
) : WatcherRepository {
    override val targets: Flow<List<WatchTarget>> =
        dataStore.data.map { prefs -> decodeStoredWatchList(prefs[WatcherPreferenceKeys.TARGETS]) }

    override suspend fun update(transform: (List<WatchTarget>) -> List<WatchTarget>) {
        dataStore.edit { prefs ->
            val updated = transform(decodeStoredWatchList(prefs[WatcherPreferenceKeys.TARGETS]))
            if (updated.isEmpty()) {
                prefs.remove(WatcherPreferenceKeys.TARGETS)
            } else {
                prefs[WatcherPreferenceKeys.TARGETS] = WatcherCodec.encode(updated)
            }
        }
    }
}

/** Decodes the stored list, refusing a non-blank value that yields nothing. */
internal fun decodeStoredWatchList(raw: String?): List<WatchTarget> {
    val decoded = WatcherCodec.decode(raw)
    if (decoded.isEmpty() && !raw.isNullOrBlank()) throw IOException("The saved watch list could not be read")
    return decoded
}

/** Small Watcher settings that are not part of the list itself. */
interface WatcherSettingsStore {
    val lastBackgroundRunMillis: Flow<Long?>
    val alertsPromptDismissed: Flow<Boolean>
    val batteryNoteDismissed: Flow<Boolean>

    suspend fun setLastBackgroundRun(millis: Long)

    suspend fun setAlertsPromptDismissed(dismissed: Boolean)

    suspend fun setBatteryNoteDismissed(dismissed: Boolean)
}

class WatcherSettingsDataStore(
    private val dataStore: DataStore<Preferences>,
) : WatcherSettingsStore {
    override val lastBackgroundRunMillis: Flow<Long?> =
        dataStore.data.map { it[WatcherPreferenceKeys.LAST_BACKGROUND_RUN] }

    override val alertsPromptDismissed: Flow<Boolean> =
        dataStore.data.map { it[WatcherPreferenceKeys.ALERTS_PROMPT_DISMISSED] ?: false }

    override suspend fun setLastBackgroundRun(millis: Long) {
        dataStore.edit { it[WatcherPreferenceKeys.LAST_BACKGROUND_RUN] = millis }
    }

    override val batteryNoteDismissed: Flow<Boolean> =
        dataStore.data.map { it[WatcherPreferenceKeys.BATTERY_NOTE_DISMISSED] ?: false }

    override suspend fun setAlertsPromptDismissed(dismissed: Boolean) {
        dataStore.edit { it[WatcherPreferenceKeys.ALERTS_PROMPT_DISMISSED] = dismissed }
    }

    override suspend fun setBatteryNoteDismissed(dismissed: Boolean) {
        dataStore.edit { it[WatcherPreferenceKeys.BATTERY_NOTE_DISMISSED] = dismissed }
    }
}

/** Process-local settings for ViewModel tests. */
class InMemoryWatcherSettingsStore(
    lastRun: Long? = null,
    dismissed: Boolean = false,
    batteryDismissed: Boolean = false,
) : WatcherSettingsStore {
    private val lastRunState = MutableStateFlow(lastRun)
    private val dismissedState = MutableStateFlow(dismissed)
    private val batteryDismissedState = MutableStateFlow(batteryDismissed)

    override val lastBackgroundRunMillis: Flow<Long?> get() = lastRunState
    override val alertsPromptDismissed: Flow<Boolean> get() = dismissedState
    override val batteryNoteDismissed: Flow<Boolean> get() = batteryDismissedState

    override suspend fun setBatteryNoteDismissed(dismissed: Boolean) {
        batteryDismissedState.value = dismissed
    }

    override suspend fun setLastBackgroundRun(millis: Long) {
        lastRunState.value = millis
    }

    override suspend fun setAlertsPromptDismissed(dismissed: Boolean) {
        dismissedState.value = dismissed
    }
}
