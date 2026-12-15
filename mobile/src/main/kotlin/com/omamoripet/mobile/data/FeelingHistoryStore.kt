package com.omamoripet.mobile.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.omamoripet.shared.model.FeelingContext
import com.omamoripet.shared.sync.OmamoriJson
import java.io.IOException
import kotlinx.coroutines.flow.map

internal class FeelingHistoryStore(private val dataStore: DataStore<Preferences>) {
    val records = dataStore.data.map(::read)

    suspend fun record(entry: FeelingRecord): List<FeelingRecord> {
        val updated = dataStore.edit { prefs ->
            val records = (listOf(entry) + read(prefs))
                .distinctBy { it.id }
                .sortedByDescending { it.recordedAtEpochMs }
                .take(MAX_RECORDS)
            prefs[RECORDS] = OmamoriJson.encode(records)
        }
        return read(updated)
    }

    suspend fun delete(id: String): List<FeelingRecord> {
        val updated = dataStore.edit { prefs ->
            prefs[RECORDS] = OmamoriJson.encode(read(prefs).filterNot { it.id == id })
        }
        return read(updated)
    }

    suspend fun removeContext(id: String): List<FeelingRecord> = updateRecord(id) { it.copy(context = null) }

    /**
     * ウォッチから届いた前後の記録を、同じ時刻の気持ちの記録に添える。取り消しや削除で
     * 記録がなくなっていれば何もしない。
     */
    suspend fun attachContext(context: FeelingContext): List<FeelingRecord> {
        val updated = dataStore.edit { prefs ->
            val records = read(prefs)
            if (records.none { it.recordedAtEpochMs == context.recordedAtEpochMs }) return@edit
            prefs[RECORDS] = OmamoriJson.encode(records.map {
                if (it.recordedAtEpochMs == context.recordedAtEpochMs) it.copy(context = context) else it
            })
        }
        return read(updated)
    }

    suspend fun updateHealth(id: String, health: FeelingHealth): List<FeelingRecord> =
        updateRecord(id) { it.copy(health = it.health?.withUpdates(health) ?: health) }

    suspend fun updatePressure(id: String, pressure: FeelingPressure): List<FeelingRecord> =
        updateRecord(id) { it.copy(pressure = pressure) }

    private suspend fun updateRecord(id: String, update: (FeelingRecord) -> FeelingRecord): List<FeelingRecord> {
        val updated = dataStore.edit { prefs ->
            val records = read(prefs)
            val target = records.firstOrNull { it.id == id } ?: return@edit
            val updatedRecord = update(target)
            if (target == updatedRecord) return@edit
            prefs[RECORDS] = OmamoriJson.encode(records.map {
                if (it.id == id) updatedRecord else it
            })
        }
        return read(updated)
    }

    private fun read(prefs: Preferences): List<FeelingRecord> {
        val saved = prefs[RECORDS] ?: return emptyList()
        return OmamoriJson.decodeOrNull<List<FeelingRecord>>(saved) ?: throw IOException("Invalid feeling records")
    }

    companion object {
        const val MAX_RECORDS = 200
        private val RECORDS = stringPreferencesKey("feeling_records")
    }
}
