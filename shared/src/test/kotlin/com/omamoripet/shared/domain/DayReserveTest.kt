package com.omamoripet.shared.domain

import com.omamoripet.shared.model.AlertPreferences
import com.omamoripet.shared.model.AlertSuppressionReason
import com.omamoripet.shared.model.BaselineSource
import com.omamoripet.shared.model.BiometricSnapshot
import com.omamoripet.shared.model.Feeling
import com.omamoripet.shared.model.MotionState
import com.omamoripet.shared.model.ReserveLevel
import com.omamoripet.shared.sync.OmamoriJson
import com.omamoripet.shared.sync.PhoneBaselinePayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DayReserveTest {

    private val usualNights = listOf(420, 430, 410, 440, 420)
    private val usualResting = listOf(60, 62, 61, 63, 62)

    @Test
    fun levelFollowsNumberOfSigns() {
        assertEquals(ReserveLevel.NORMAL, DayReserve().level)
        assertEquals(ReserveLevel.LOWER, DayReserve(sleepShortMinutes = 120).level)
        assertEquals(ReserveLevel.LOWER, DayReserve(hardFeeling = true).level)
        assertEquals(ReserveLevel.LOW, DayReserve(restingAboveBpm = 6, hardFeeling = true).level)
        assertEquals(ReserveLevel.LOW, DayReserve(100, 6, true).level)
    }

    @Test
    fun signsNeedEnoughDaysAndEnoughDifference() {
        assertEquals(90, DayReserveRules.sleepShortMinutes(330, usualNights))
        assertNull(DayReserveRules.sleepShortMinutes(331, usualNights))
        assertNull(DayReserveRules.sleepShortMinutes(60, usualNights.take(4)))
        assertNull(DayReserveRules.sleepShortMinutes(null, usualNights))
        assertEquals(5, DayReserveRules.restingAboveBpm(67, usualResting))
        assertNull(DayReserveRules.restingAboveBpm(66, usualResting))
        assertNull(DayReserveRules.restingAboveBpm(90, usualResting.take(4)))
    }

    @Test
    fun onlyGoodFeelingIsNotASign() {
        assertFalse(DayReserveRules.isHardFeeling(Feeling.GOOD))
        assertTrue(Feeling.entries.filter { it != Feeling.GOOD }.all(DayReserveRules::isHardFeeling))
    }

    @Test
    fun thresholdIsLoweredWithFloorAndNeverRaised() {
        assertEquals(15, DayReserveRules.effectiveThresholdBpm(15, ReserveLevel.NORMAL))
        assertEquals(12, DayReserveRules.effectiveThresholdBpm(15, ReserveLevel.LOWER))
        assertEquals(10, DayReserveRules.effectiveThresholdBpm(15, ReserveLevel.LOW))
        assertEquals(10, DayReserveRules.effectiveThresholdBpm(12, ReserveLevel.LOW))
        assertEquals(8, DayReserveRules.effectiveThresholdBpm(8, ReserveLevel.LOW))
    }

    @Test
    fun lowReserveAlertsAtSmallerDifference() {
        val snapshot = BiometricSnapshot(
            currentHeartRateBpm = 76,
            restingBaselineBpm = 65,
            baselineSource = BaselineSource.HEALTH_CONNECT,
            motionState = MotionState.STILL_CONFIRMED,
            isWatchOnBody = true,
            sustainedElevationSeconds = 100,
            sampledAtEpochMs = 10_000_000L
        )
        fun evaluate(level: ReserveLevel, sent: Int = 0) = CalmStateEvaluator.evaluate(
            snapshot, false, 0L, 12, AlertPreferences().forReserve(level), sent
        )

        assertFalse(evaluate(ReserveLevel.NORMAL).shouldTriggerAlert)
        assertTrue(evaluate(ReserveLevel.LOW).shouldTriggerAlert)
        assertTrue(evaluate(ReserveLevel.LOW, sent = 2).shouldTriggerAlert)
        assertEquals(AlertSuppressionReason.DAILY_LIMIT, evaluate(ReserveLevel.LOW, sent = 3).suppressionReason)
    }

    @Test
    fun payloadFromOlderPhoneHasNoReserve() {
        val old = """{"healthConnectRestingBpm":60,"restingMeasuredAtEpochMs":1,""" +
            """"latestAiAdviceText":null,"aiSourceLabel":null,"updatedAtEpochMs":2}"""
        val payload = OmamoriJson.decodeOrNull<PhoneBaselinePayload>(old)!!
        assertNull(payload.reserveLevel)
        assertNull(payload.reserveValidUntilEpochMs)
    }
}
