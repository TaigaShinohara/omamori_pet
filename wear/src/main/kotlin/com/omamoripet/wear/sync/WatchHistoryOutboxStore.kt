package com.omamoripet.wear.sync

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.omamoripet.shared.sync.HistoryOutboxStore
import com.omamoripet.shared.sync.OmamoriJson
import com.omamoripet.shared.sync.PendingHistoryItem
import com.omamoripet.shared.sync.decodeStoredList
import kotlinx.coroutines.flow.first

internal val Context.historyOutboxDataStore by preferencesDataStore(name = "omamori_history_outbox")

internal class WatchHistoryOutboxStore(private val dataStore: DataStore<Preferences>) : HistoryOutboxStore {
    private val key = stringPreferencesKey("pending_history")
    private val unreadableKey = stringSetPreferencesKey("pending_history_unreadable")

    override suspend fun enqueue(item: PendingHistoryItem) {
        dataStore.edit { prefs ->
            preserveUnreadable(prefs)
            val items = decode(prefs).filterNot { it.path == item.path } + item
            prefs[key] = OmamoriJson.encode(items)
        }
    }

    override suspend fun pending(): List<PendingHistoryItem> = decode(dataStore.data.first())

    override suspend fun remove(path: String) {
        dataStore.edit { prefs ->
            preserveUnreadable(prefs)
            prefs[key] = OmamoriJson.encode(decode(prefs).filterNot { it.path == path })
        }
    }

    private fun decode(prefs: Preferences): List<PendingHistoryItem> =
        decodeStoredList<PendingHistoryItem>(prefs[key]).items

    private fun preserveUnreadable(prefs: MutablePreferences) {
        val raw = prefs[key] ?: return
        if (decodeStoredList<PendingHistoryItem>(raw).lossy) {
            prefs[unreadableKey] = prefs[unreadableKey].orEmpty() + raw
        }
    }
}
