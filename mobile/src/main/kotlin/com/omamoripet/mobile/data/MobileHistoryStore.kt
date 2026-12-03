package com.omamoripet.mobile.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.omamoripet.shared.model.BreathingSessionRecord
import com.omamoripet.shared.model.CalmEventRecord
import com.omamoripet.shared.sync.OmamoriJson
import com.omamoripet.shared.sync.decodeStoredList

internal data class MobileHistory(
    val sessions: List<BreathingSessionRecord>,
    val events: List<CalmEventRecord>,
    val firstBreathingDone: Boolean
)

/** Merges against disk inside one transaction, never against an uninitialized UI list. */
internal class MobileHistoryStore(private val dataStore: DataStore<Preferences>) {
    companion object {
        val SESSIONS = stringPreferencesKey("breath_sessions_json")
        val EVENTS = stringPreferencesKey("calm_events_json")
        /** 読めなかった保存内容は上書き前にここへ退避する。 */
        val UNREADABLE_SESSIONS = stringSetPreferencesKey("breath_sessions_unreadable")
        val UNREADABLE_EVENTS = stringSetPreferencesKey("calm_events_unreadable")
        val FIRST_DONE = booleanPreferencesKey("first_breathing_completed")

        fun read(prefs: Preferences): MobileHistory {
            val sessions = decodeStoredList<BreathingSessionRecord>(prefs[SESSIONS]).items
            val events = decodeStoredList<CalmEventRecord>(prefs[EVENTS]).items
            return MobileHistory(sessions, events, prefs[FIRST_DONE] == true || sessions.any { !it.isSimulated })
        }
    }

    private fun preserveUnreadableSessions(prefs: MutablePreferences) {
        val raw = prefs[SESSIONS] ?: return
        if (decodeStoredList<BreathingSessionRecord>(raw).lossy) {
            prefs[UNREADABLE_SESSIONS] = prefs[UNREADABLE_SESSIONS].orEmpty() + raw
        }
    }

    private fun preserveUnreadableEvents(prefs: MutablePreferences) {
        val raw = prefs[EVENTS] ?: return
        if (decodeStoredList<CalmEventRecord>(raw).lossy) {
            prefs[UNREADABLE_EVENTS] = prefs[UNREADABLE_EVENTS].orEmpty() + raw
        }
    }

    suspend fun recordSession(record: BreathingSessionRecord): MobileHistory {
        val prefs = dataStore.edit { prefs ->
            preserveUnreadableSessions(prefs)
            val sessions = (listOf(record) + read(prefs).sessions)
                .distinctBy { it.id }.sortedByDescending { it.startedAtEpochMs }.take(50)
            prefs[SESSIONS] = OmamoriJson.encode(sessions)
            if (!record.isSimulated) prefs[FIRST_DONE] = true
        }
        return read(prefs)
    }

    suspend fun recordEvent(record: CalmEventRecord): MobileHistory {
        val prefs = dataStore.edit { prefs ->
            preserveUnreadableEvents(prefs)
            val events = (listOf(record) + read(prefs).events)
                .distinctBy { it.id }.sortedByDescending { it.timestampEpochMs }.take(50)
            prefs[EVENTS] = OmamoriJson.encode(events)
        }
        return read(prefs)
    }

    suspend fun clearSimulated(): MobileHistory {
        val prefs = dataStore.edit { prefs ->
            preserveUnreadableSessions(prefs)
            preserveUnreadableEvents(prefs)
            val history = read(prefs)
            prefs[SESSIONS] = OmamoriJson.encode(history.sessions.filterNot { it.isSimulated })
            prefs[EVENTS] = OmamoriJson.encode(history.events.filterNot { it.isSimulated })
        }
        return read(prefs)
    }
}
