package com.omamoripet.wear.sensor

import com.omamoripet.shared.model.MotionState
import com.omamoripet.wear.data.WatchUiState
import com.omamoripet.wear.data.forDisplay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HeartRateMonitorTest {
    @Test
    fun oneNewAccelerometerSampleCannotReviveExpiredReadings() {
        val window = MotionSampleWindow()
        repeat(4) { window.record(it.toLong(), 10.0) }
        assertEquals(0.0, window.variance(10, 100))
        window.record(1_000, 10.0)
        assertNull(window.variance(1_001, 100))
        repeat(3) { window.record(1_001L + it, 10.0) }
        assertEquals(0.0, window.variance(1_004, 100))
        window.clear()
        assertNull(window.variance(1_005, 100))
    }

    @Test
    fun failedRegistrationIsRetried() = runBlocking {
        var attempts = 0
        val reading = flow {
            attempts++
            if (attempts == 1) throw IllegalStateException("Temporary registration failure")
            emit(75)
        }.retryRegistration().first()
        assertEquals(75, reading)
        assertEquals(2, attempts)
    }

    @Test
    fun surfacesDiscardExpiredLiveReadingsAndRetainDemoReadings() {
        val state = WatchUiState()
        val sample = state.snapshot.copy(currentHeartRateBpm = 88, sampledAtEpochMs = 10_000,
            motionState = MotionState.STILL_CONFIRMED)
        val live = state.copy(snapshot = sample)
        assertEquals(88, live.forDisplay(39_999).snapshot.currentHeartRateBpm)
        assertNull(live.forDisplay(40_001).snapshot.currentHeartRateBpm)
        val demo = state.copy(snapshot = sample.copy(isSimulated = true))
        assertEquals(88, demo.forDisplay(60_000).snapshot.currentHeartRateBpm)
    }
}
