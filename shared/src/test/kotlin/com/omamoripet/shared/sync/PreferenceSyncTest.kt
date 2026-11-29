package com.omamoripet.shared.sync

import com.omamoripet.shared.model.AlertPreferences
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class PreferenceSyncTest {
    private class Peer(val name: String) {
        var stored = initialPreferences(AlertPreferences(), name)
        var outgoing = stored
        val sync = PreferenceSync(name, { stored }, { stored = it }, {}, { outgoing = it })
    }

    @Test
    fun disconnectedChangesMergeOnBothDevicesAndSurviveReplay() = runBlocking {
        val phone = Peer("phone")
        val watch = Peer("watch")
        val defaults = AlertPreferences()
        phone.sync.edit(defaults, defaults.copy(elevationThresholdBpm = 22))
        watch.sync.edit(defaults, defaults.copy(snoozedUntilEpochMs = 3600000))
        val p = phone.outgoing
        val w = watch.outgoing
        phone.sync.receive(w)
        watch.sync.receive(p)
        val expected = defaults.copy(elevationThresholdBpm = 22, snoozedUntilEpochMs = 3600000)
        assertEquals(expected, phone.stored.preferences)
        assertEquals(phone.stored, watch.stored)
        watch.sync.receive(PreferencesSyncPayload(defaults, 1L))
        assertEquals(expected, watch.stored.preferences)
    }

    @Test
    fun simultaneousConflictingEditsAndLegacyMessagesHaveDeterministicWinners() {
        val defaults = AlertPreferences()
        val left = PreferencesSyncPayload(defaults.copy(elevationThresholdBpm = 20), 100,
            mapOf("elevationThresholdBpm" to PreferenceRevision(100, "watch")))
        val right = PreferencesSyncPayload(defaults.copy(elevationThresholdBpm = 23), 100,
            mapOf("elevationThresholdBpm" to PreferenceRevision(100, "phone")))
        assertEquals(left.merge(right), right.merge(left))
        val legacy = OmamoriJson.decodeOrNull<PreferencesSyncPayload>(
            """{"preferences":{"alertsEnabled":false},"updatedAtEpochMs":200}"""
        )!!
        assertEquals(false, left.merge(legacy).preferences.alertsEnabled)
    }
}
