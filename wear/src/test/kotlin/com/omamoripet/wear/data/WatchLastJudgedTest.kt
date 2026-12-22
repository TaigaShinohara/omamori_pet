package com.omamoripet.wear.data

import com.omamoripet.shared.model.ActivityLevel
import com.omamoripet.shared.model.BaselineSource
import com.omamoripet.shared.model.BiometricSnapshot
import com.omamoripet.shared.model.MonitoringPause
import com.omamoripet.shared.model.MotionState
import com.omamoripet.shared.model.OmamoriState
import com.omamoripet.shared.model.PetHeartRateColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 歩いている間も、文字盤が動き出す前の状態を保つこと。 */
class WatchLastJudgedTest {
    private val tense = JudgedState(OmamoriState.ELEVATED_AT_REST, PetHeartRateColor.YELLOW)
    private val calm = JudgedState(OmamoriState.CALM)

    private fun snapshot(
        bpm: Int?,
        motion: MotionState,
        activity: ActivityLevel? = null,
        elevatedSeconds: Int = 0,
        onBody: Boolean = true,
        simulated: Boolean = false
    ) = BiometricSnapshot(
        currentHeartRateBpm = bpm,
        restingBaselineBpm = 64,
        baselineSource = BaselineSource.WATCH_LEARNED,
        motionState = motion,
        isWatchOnBody = onBody,
        sustainedElevationSeconds = elevatedSeconds,
        sampledAtEpochMs = 100_000L,
        isSimulated = simulated,
        sustainedPetElevationSeconds = elevatedSeconds,
        activityLevel = activity
    )

    /** repository の updateSensorSnapshot と同じ順で受け取る。 */
    private fun WatchUiState.receive(next: BiometricSnapshot): WatchUiState {
        val evaluation = evaluate(next)
        return copy(snapshot = next, evaluation = evaluation, lastJudged = lastJudgedAfter(next, evaluation))
    }

    private val tenseAtRest = WatchUiState().receive(snapshot(76, MotionState.STILL_CONFIRMED, elevatedSeconds = 60))
    private val walking = snapshot(118, MotionState.RECENT_MOVEMENT, ActivityLevel.ACTIVE)
    private val recovering = snapshot(104, MotionState.RECENT_MOVEMENT, ActivityLevel.RECOVERING)

    @Test
    fun `walking and recovering keep the state from before the walk`() {
        assertEquals(tense, tenseAtRest.glanceJudgement())
        val walked = tenseAtRest.receive(walking)
        assertEquals(OmamoriState.CALM, walked.evaluation.state)
        assertEquals(tense, walked.glanceJudgement())
        assertEquals(tense, walked.receive(recovering).glanceJudgement())
    }

    @Test
    fun `the state is judged again as soon as movement is light or stops`() {
        val walked = tenseAtRest.receive(walking)
        assertEquals(calm, walked.receive(snapshot(70, MotionState.RECENT_MOVEMENT, ActivityLevel.LIGHT)).glanceJudgement())
        assertEquals(calm, walked.receive(snapshot(66, MotionState.STILL_CONFIRMED)).glanceJudgement())
    }

    @Test
    fun `without an earlier state walking shows calm`() {
        assertEquals(calm, WatchUiState().receive(walking).glanceJudgement())
    }

    @Test
    fun `a missing reading while walking waits, then returns to the earlier state`() {
        val missed = tenseAtRest.receive(walking).receive(walking.copy(currentHeartRateBpm = null))
        assertEquals(OmamoriState.RESTING, missed.glanceJudgement().state)
        assertEquals(tense, missed.receive(walking).glanceJudgement())
    }

    @Test
    fun `breathing is shown as it is and does not replace the earlier state`() {
        val breathing = tenseAtRest.copy(isBreathingActive = true).receive(walking)
        assertEquals(OmamoriState.BREATHING, breathing.glanceJudgement().state)
        assertEquals(tense, breathing.copy(isBreathingActive = false).receive(walking).glanceJudgement())
    }

    @Test
    fun `taking the watch off, pausing, or switching to a demo drops the earlier state`() {
        assertNull(tenseAtRest.receive(snapshot(null, MotionState.OFF_BODY, onBody = false)).lastJudged)
        assertNull(tenseAtRest.copy(monitoringPause = MonitoringPause.QUIET_HOURS)
            .receive(walking.copy(currentHeartRateBpm = null)).lastJudged)
        assertNull(tenseAtRest.receive(walking.copy(isSimulated = true)).lastJudged)
    }
}
