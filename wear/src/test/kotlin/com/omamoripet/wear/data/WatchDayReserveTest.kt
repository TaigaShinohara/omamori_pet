package com.omamoripet.wear.data

import com.omamoripet.shared.model.AlertPreferences
import com.omamoripet.shared.model.AlertSuppressionReason
import com.omamoripet.shared.model.BaselineSource
import com.omamoripet.shared.model.BiometricSnapshot
import com.omamoripet.shared.model.MotionState
import com.omamoripet.shared.model.ReserveLevel
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class WatchDayReserveTest {

    private val now = System.currentTimeMillis()
    private val today = LocalDate.now().toEpochDay()

    private fun state(level: ReserveLevel, validUntil: Long = now + 60_000L) = WatchUiState(
        reserveLevel = level,
        reserveValidUntilEpochMs = validUntil
    )

    @Test
    fun reserveLowersThresholdOnlyWhileValid() {
        assertEquals(10, state(ReserveLevel.LOW).effectivePreferences(now).elevationThresholdBpm)
        assertEquals(12, state(ReserveLevel.LOWER).effectivePreferences(now).elevationThresholdBpm)
        assertEquals(15, state(ReserveLevel.LOW, validUntil = now).effectivePreferences(now).elevationThresholdBpm)
        assertEquals(15, state(ReserveLevel.LOW).preferences.elevationThresholdBpm)
    }

    @Test
    fun alertCountResetsOnAnotherDay() {
        val sent = WatchUiState(alertDay = today, alertsOnAlertDay = 3)
        assertEquals(3, sent.alertsSentOn(today))
        assertEquals(0, sent.alertsSentOn(today + 1))
    }

    @Test
    fun evaluationStopsAtDailyLimit() {
        val elevated = BiometricSnapshot(
            currentHeartRateBpm = 100,
            restingBaselineBpm = 65,
            baselineSource = BaselineSource.HEALTH_CONNECT,
            motionState = MotionState.STILL_CONFIRMED,
            isWatchOnBody = true,
            sustainedElevationSeconds = 100,
            sampledAtEpochMs = now
        )
        // おやすみ時間は実行時刻に左右されるので切ってから確かめる
        val preferences = AlertPreferences(quietHoursEnabled = false)
        val limited = WatchUiState(preferences = preferences, alertDay = today, alertsOnAlertDay = 3).evaluate(elevated)
        val first = WatchUiState(preferences = preferences).evaluate(elevated)

        assertEquals(AlertSuppressionReason.NONE, first.suppressionReason)
        assertEquals(AlertSuppressionReason.DAILY_LIMIT, limited.suppressionReason)
    }
}
