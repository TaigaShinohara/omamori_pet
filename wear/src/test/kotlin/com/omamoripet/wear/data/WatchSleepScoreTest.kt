package com.omamoripet.wear.data

import com.omamoripet.shared.sync.OmamoriJson
import com.omamoripet.shared.sync.PhoneBaselinePayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WatchSleepScoreTest {
    @Test
    fun `score is shown only until its day ends`() {
        val state = WatchUiState(sleepScore = 82, sleepScoreValidUntilEpochMs = 1_000L)
        assertEquals(82, state.currentSleepScore(999L))
        assertNull(state.currentSleepScore(1_000L))
        assertNull(WatchUiState().currentSleepScore(0L))
        assertEquals(100, state.copy(sleepScore = 140).currentSleepScore(0L))
    }

    @Test
    fun `payload from an older phone has no score`() {
        val old = """{"healthConnectRestingBpm":60,"restingMeasuredAtEpochMs":1,"latestAiAdviceText":null,"aiSourceLabel":null,"updatedAtEpochMs":2}"""
        assertNull(OmamoriJson.decodeOrNull<PhoneBaselinePayload>(old)!!.sleepScore)
        assertEquals(false, OmamoriJson.decodeOrNull<PhoneBaselinePayload>(old)!!.sleepShort)
        val sent = PhoneBaselinePayload(60, 1L, null, null, 2L, sleepScore = 82, sleepScoreValidUntilEpochMs = 3L, sleepShort = true)
        assertEquals(sent, OmamoriJson.decodeOrNull<PhoneBaselinePayload>(OmamoriJson.encode(sent)))
    }
}
