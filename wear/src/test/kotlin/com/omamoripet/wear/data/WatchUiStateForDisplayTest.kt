package com.omamoripet.wear.data

import com.omamoripet.shared.domain.MeasurementFreshness
import com.omamoripet.shared.model.BaselineSource
import com.omamoripet.shared.model.BiometricSnapshot
import com.omamoripet.shared.model.MotionState
import com.omamoripet.shared.model.OmamoriState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WatchUiStateForDisplayTest {
    @Test
    fun `forDisplay keeps live heart rate while fresh`() {
        val sampledAt = 100_000L
        val state = WatchUiState(
            snapshot = BiometricSnapshot(
                currentHeartRateBpm = 84,
                restingBaselineBpm = 64,
                baselineSource = BaselineSource.WATCH_LEARNED,
                motionState = MotionState.STILL_CONFIRMED,
                isWatchOnBody = true,
                sustainedElevationSeconds = 45,
                sampledAtEpochMs = sampledAt,
                isSimulated = false
            )
        )

        val displayed = state.forDisplay(now = sampledAt + MeasurementFreshness.HEART_RATE_MAX_AGE_MS)
        assertEquals(84, displayed.snapshot.currentHeartRateBpm)
    }

    @Test
    fun `forDisplay clears stale live heart rate so breathing does not record expired bpm`() {
        val sampledAt = 100_000L
        val state = WatchUiState(
            snapshot = BiometricSnapshot(
                currentHeartRateBpm = 92,
                restingBaselineBpm = 64,
                baselineSource = BaselineSource.WATCH_LEARNED,
                motionState = MotionState.STILL_CONFIRMED,
                isWatchOnBody = true,
                sustainedElevationSeconds = 60,
                sampledAtEpochMs = sampledAt,
                isSimulated = false
            )
        )

        val displayed = state.forDisplay(now = sampledAt + MeasurementFreshness.HEART_RATE_MAX_AGE_MS + 1L)
        assertNull(displayed.snapshot.currentHeartRateBpm)
        assertEquals(0, displayed.snapshot.sustainedElevationSeconds)
    }

    @Test
    fun `forDisplay preserves simulated heart rate regardless of age`() {
        val sampledAt = 100_000L
        val state = WatchUiState(
            snapshot = BiometricSnapshot(
                currentHeartRateBpm = 96,
                restingBaselineBpm = 64,
                baselineSource = BaselineSource.WATCH_LEARNED,
                motionState = MotionState.STILL_CONFIRMED,
                isWatchOnBody = true,
                sustainedElevationSeconds = 120,
                sampledAtEpochMs = sampledAt,
                isSimulated = true
            )
        )

        val displayed = state.forDisplay(now = sampledAt + MeasurementFreshness.HEART_RATE_MAX_AGE_MS + 60_000L)
        assertEquals(96, displayed.snapshot.currentHeartRateBpm)
    }

    private fun live(bpm: Int?, sampledAt: Long, onBody: Boolean = true, motion: MotionState = MotionState.RECENT_MOVEMENT) =
        BiometricSnapshot(
            currentHeartRateBpm = bpm,
            restingBaselineBpm = 64,
            baselineSource = BaselineSource.WATCH_LEARNED,
            motionState = motion,
            isWatchOnBody = onBody,
            sustainedElevationSeconds = 0,
            sampledAtEpochMs = sampledAt,
            isSimulated = false
        )

    /** 評価ループと同じ順で、実測のあとに値のない snapshot を受け取った状態。 */
    private fun afterReadingThenGap(gap: BiometricSnapshot): WatchUiState {
        val reading = live(72, 100_000L)
        val measured = WatchUiState().let { it.copy(snapshot = reading, lastReading = it.lastReadingAfter(reading)) }
        return measured.copy(snapshot = gap, evaluation = measured.evaluate(gap), lastReading = measured.lastReadingAfter(gap))
    }

    @Test
    fun `forGlance keeps the last reading on the watch face after it goes stale`() {
        val state = afterReadingThenGap(live(null, 131_000L))
        assertEquals(OmamoriState.RESTING, state.evaluation.state)

        val shown = state.forGlance(now = 100_000L + MeasurementFreshness.GLANCE_HOLD_MS)
        assertEquals(72, shown.snapshot.currentHeartRateBpm)
        assertEquals(OmamoriState.CALM, shown.evaluation.state)
        assertEquals(100_000L + MeasurementFreshness.GLANCE_HOLD_MS, shown.glanceExpiresAt)
        // 画面内の表示と深呼吸の記録は従来どおり 30 秒で消える
        assertNull(state.forDisplay(now = 131_000L).snapshot.currentHeartRateBpm)
    }

    @Test
    fun `forGlance shows waiting once the hold has passed`() {
        val state = afterReadingThenGap(live(null, 131_000L))
        val shown = state.forGlance(now = 100_000L + MeasurementFreshness.GLANCE_HOLD_MS + 1L)
        assertNull(shown.snapshot.currentHeartRateBpm)
        assertEquals(OmamoriState.RESTING, shown.evaluation.state)
        assertNull(shown.glanceExpiresAt)
    }

    @Test
    fun `forGlance drops the last reading when the watch is taken off`() {
        val offBody = afterReadingThenGap(live(null, 131_000L, onBody = false, motion = MotionState.OFF_BODY))
        assertNull(offBody.lastReading)
        assertEquals(OmamoriState.RESTING, offBody.forGlance(now = 132_000L).evaluation.state)

        // 着け直しても、外す前の値は戻さない
        val wornAgain = live(null, 140_000L)
        val state = offBody.copy(snapshot = wornAgain, lastReading = offBody.lastReadingAfter(wornAgain))
        assertNull(state.forGlance(now = 141_000L).snapshot.currentHeartRateBpm)
    }

    @Test
    fun `forGlance prefers a fresh reading and follows the current baseline`() {
        val fresh = live(90, 200_000L)
        val state = afterReadingThenGap(live(null, 131_000L)).let {
            it.copy(snapshot = fresh, lastReading = it.lastReadingAfter(fresh))
        }
        assertEquals(90, state.forGlance(now = 201_000L).snapshot.currentHeartRateBpm)

        val rebased = afterReadingThenGap(live(null, 131_000L).copy(restingBaselineBpm = 70))
        assertEquals(70, rebased.forGlance(now = 140_000L).snapshot.restingBaselineBpm)
    }

    @Test
    fun `simulated snapshots do not leave a held reading behind`() {
        val demo = live(96, 150_000L).copy(isSimulated = true)
        assertNull(afterReadingThenGap(live(null, 131_000L)).lastReadingAfter(demo))
    }
}
