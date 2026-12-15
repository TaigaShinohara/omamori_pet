package com.omamoripet.mobile.data

import com.omamoripet.shared.model.BaselineSource
import com.omamoripet.shared.model.MotionState
import com.omamoripet.shared.model.OmamoriState
import com.omamoripet.shared.sync.WatchLivePayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchSetupTest {
    @Test
    fun `next step follows what the phone can see`() {
        assertEquals(WatchSetupStep.CHECKING, resolveWatchSetupStep(null, false, false))
        assertEquals(WatchSetupStep.PAIR_WATCH, resolveWatchSetupStep(false, false, false))
        assertEquals(WatchSetupStep.INSTALL_APP, resolveWatchSetupStep(true, false, false))
        assertEquals(WatchSetupStep.ALLOW_ON_WATCH, resolveWatchSetupStep(true, true, false))
        // ウォッチ版に届くなら、端末の一覧を確かめる前でも次へ進める
        assertEquals(WatchSetupStep.ALLOW_ON_WATCH, resolveWatchSetupStep(null, true, false))
        assertEquals(WatchSetupStep.CONNECTED, resolveWatchSetupStep(true, true, true))
        assertEquals(WatchSetupStep.CONNECTED, resolveWatchSetupStep(null, false, true))
    }

    @Test
    fun `setup entry stays until a heart rate has arrived once`() {
        assertTrue(MobileUiState().needsWatchSetup)
        assertTrue(MobileUiState(isWatchPaired = true, isWatchConnected = true).needsWatchSetup)
        assertFalse(MobileUiState(hasLiveWatchHeartRate = true).needsWatchSetup)
        // 一度届いたあとは、ウォッチを外していても案内を繰り返さない
        assertFalse(MobileUiState(isWatchPaired = false, watchSetupCompleted = true).needsWatchSetup)
        assertTrue(MobileUiState(watchSetupCompleted = true).hasWatchForAlerts)
    }

    @Test
    fun `an old or missing heart rate is not a connection`() {
        val payload = WatchLivePayload(
            currentHeartRateBpm = 70, restingBaselineBpm = 65, baselineSource = BaselineSource.WATCH_LEARNED,
            motionState = MotionState.STILL_CONFIRMED, omamoriState = OmamoriState.CALM,
            calmScore = 90, isWatchOnBody = true, isSimulated = false,
            updatedAtEpochMs = 1_000L, publishedAtEpochMs = 11_000L
        )
        assertTrue(payload.hasCurrentHeartRate)
        assertFalse(payload.copy(currentHeartRateBpm = null).hasCurrentHeartRate)
        assertFalse(payload.copy(publishedAtEpochMs = 900_000L).hasCurrentHeartRate)
    }
}
