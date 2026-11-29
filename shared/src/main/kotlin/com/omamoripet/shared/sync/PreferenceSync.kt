package com.omamoripet.shared.sync

import com.omamoripet.shared.model.AlertPreferences
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject

@Serializable
data class PreferenceRevision(val time: Long, val writer: String) : Comparable<PreferenceRevision> {
    override fun compareTo(other: PreferenceRevision) =
        compareValuesBy(this, other, PreferenceRevision::time, PreferenceRevision::writer)
}

private fun AlertPreferences.fields() = OmamoriJson.codec.encodeToJsonElement(this).jsonObject

/** Older peers sent a complete snapshot with a single timestamp. */
private fun PreferencesSyncPayload.stamps(): Map<String, PreferenceRevision> =
    revisions ?: preferences.fields().keys.associateWith { PreferenceRevision(updatedAtEpochMs, "legacy") }

fun initialPreferences(preferences: AlertPreferences, writer: String): PreferencesSyncPayload {
    val defaults = AlertPreferences().fields()
    val stamps = preferences.fields().filter { (key, value) -> defaults[key] != value }
        .mapValues { PreferenceRevision(1, writer) }
    return PreferencesSyncPayload(preferences, 1, stamps)
}

fun PreferencesSyncPayload.merge(incoming: PreferencesSyncPayload): PreferencesSyncPayload {
    val values = preferences.fields().toMutableMap()
    val revisions = stamps().toMutableMap()
    val other = incoming.preferences.fields()
    for ((key, version) in incoming.stamps()) {
        val value = other[key] ?: continue
        val current = revisions[key]
        if (current == null || version > current ||
            (version == current && value.toString() > values[key].toString())
        ) {
            values[key] = value
            revisions[key] = version
        }
    }
    return PreferencesSyncPayload(
        OmamoriJson.codec.decodeFromJsonElement(JsonObject(values)),
        maxOf(updatedAtEpochMs, incoming.updatedAtEpochMs), revisions
    )
}

/** Serialize durable edits and delivery so rapid slider updates cannot reach disk in reverse order. */
class PreferenceSync(
    private val writer: String,
    private val read: suspend () -> PreferencesSyncPayload,
    private val save: suspend (PreferencesSyncPayload) -> Unit,
    private val applied: (AlertPreferences) -> Unit,
    private val publish: suspend (PreferencesSyncPayload) -> Unit
) {
    private val mutex = Mutex()

    suspend fun edit(
        before: AlertPreferences,
        after: AlertPreferences,
        persist: suspend (PreferencesSyncPayload) -> Unit = save
    ) = mutex.withLock {
        val current = read()
        val time = maxOf(System.currentTimeMillis(), current.updatedAtEpochMs + 1)
        val oldValues = before.fields()
        val changes = after.fields().filter { (key, value) -> oldValues[key] != value }
            .mapValues { PreferenceRevision(time, writer) }
        val merged = if (changes.isEmpty()) current else current.merge(PreferencesSyncPayload(after, time, changes))
        persist(merged)
        applied(merged.preferences)
        if (changes.isNotEmpty()) publish(merged)
    }

    suspend fun receive(incoming: PreferencesSyncPayload) = mutex.withLock {
        val current = read()
        val merged = current.merge(incoming)
        if (merged != current) {
            save(merged)
            applied(merged.preferences)
        }
    }

    suspend fun republish() = mutex.withLock {
        val snapshot = read()
        if (!snapshot.revisions.isNullOrEmpty()) publish(snapshot)
    }
}
