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
    fun hrvCountsAsOneSign() {
        assertEquals(ReserveLevel.LOWER, DayReserve(hrvLowPercent = 25).level)
        assertEquals(ReserveLevel.LOW, DayReserve(sleepShortMinutes = 100, hrvLowPercent = 25).level)
    }

    @Test
    fun skinTemperatureAndBreathingTogetherAreTreatedAsBodyChange() {
        val oneOnly = DayReserve(skinTempAboveC = 0.8)
        assertFalse(oneOnly.bodyChange)
        assertFalse(oneOnly.isNoteworthy)

        val both = DayReserve(sleepShortMinutes = 120, restingAboveBpm = 8, hrvLowPercent = 30,
            skinTempAboveC = 0.8, respiratoryAbove = 2.5)
        assertTrue(both.bodyChange)
        assertTrue(both.isNoteworthy)
        assertEquals(ReserveLevel.NORMAL, both.level)
        // 本人が記録した気持ちは、体調の日でも数える
        assertEquals(ReserveLevel.LOWER, both.copy(hardFeeling = true).level)
    }

    @Test
    fun nightValuesNeedEnoughDifferenceFromUsual() {
        val hrv = listOf(50.0, 48.0, 52.0, 50.0, 50.0)
        assertEquals(20, DayReserveRules.hrvLowPercent(40.0, hrv))
        assertNull(DayReserveRules.hrvLowPercent(40.5, hrv))
        assertNull(DayReserveRules.hrvLowPercent(10.0, hrv.take(4)))
        assertNull(DayReserveRules.hrvLowPercent(null, hrv))

        val skin = listOf(0.1, 0.0, 0.1, 0.2, 0.1)
        assertEquals(0.5, DayReserveRules.skinTempAboveC(0.6, skin)!!, 1e-6)
        assertNull(DayReserveRules.skinTempAboveC(0.5, skin))

        val breathing = listOf(14.0, 14.5, 14.0, 13.5, 14.0)
        assertEquals(2.0, DayReserveRules.respiratoryAbove(16.0, breathing)!!, 1e-6)
        assertNull(DayReserveRules.respiratoryAbove(15.9, breathing))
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
