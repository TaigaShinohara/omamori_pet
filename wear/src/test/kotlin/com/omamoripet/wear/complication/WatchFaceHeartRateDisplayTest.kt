package com.omamoripet.wear.complication

import com.omamoripet.shared.model.ActivityLevel
import com.omamoripet.shared.model.MonitoringPause
import com.omamoripet.shared.model.MotionState
import com.omamoripet.shared.model.OmamoriState
import com.omamoripet.shared.model.PetHeartRateColor
import com.omamoripet.wear.R
import org.junit.Assert.assertEquals
import org.junit.Test

class WatchFaceHeartRateDisplayTest {
    @Test
    fun `cached off body and missing measurements never display a live value or movement`() {
        for (motion in MotionState.entries) {
            for (bpm in listOf(null, 0, -1)) {
                assertEquals(WatchFaceHeartRateDisplay("--", R.string.comp_context_waiting),
                    resolveWatchFaceHeartRateDisplay(bpm, motion, OmamoriState.CALM))
            }
        }
        assertEquals(WatchFaceHeartRateDisplay("--", R.string.comp_context_waiting),
            resolveWatchFaceHeartRateDisplay(72, MotionState.OFF_BODY, OmamoriState.CALM))
    }

    @Test
    fun `movement context takes priority over a cached elevated or breathing state`() {
        for (state in OmamoriState.entries) {
            assertEquals(WatchFaceHeartRateDisplay("123", R.string.comp_context_moving, 123),
                resolveWatchFaceHeartRateDisplay(123, MotionState.RECENT_MOVEMENT, state))
        }
    }

    @Test
    fun `stationary readings separate numeric value from breathing and resting context`() {
        val expectations = mapOf(OmamoriState.CALM to R.string.comp_context_calm,
            OmamoriState.ELEVATED_AT_REST to R.string.comp_context_slightly_restless,
            OmamoriState.BREATHING to R.string.comp_context_breathing)
        for ((state, label) in expectations) {
            assertEquals(WatchFaceHeartRateDisplay("68", label, 68),
                resolveWatchFaceHeartRateDisplay(68, MotionState.STILL_CONFIRMED, state))
        }
    }

    @Test
    fun `words follow the pet color only while still`() {
        val expectations = mapOf(null to R.string.comp_context_slightly_restless,
            PetHeartRateColor.YELLOW to R.string.comp_context_tense,
            PetHeartRateColor.RED to R.string.comp_context_very_tense,
            PetHeartRateColor.PURPLE to R.string.comp_context_take_a_breath)
        for ((color, label) in expectations) {
            fun labelOf(motion: MotionState, state: OmamoriState) =
                resolveWatchFaceHeartRateDisplay(97, motion, state, petHeartRateColor = color).contextLabelRes
            assertEquals(label, labelOf(MotionState.STILL_CONFIRMED, OmamoriState.ELEVATED_AT_REST))
            // 動いた直後の心拍や、深呼吸中の心拍から気持ちは言わない
            assertEquals(R.string.comp_context_moving, labelOf(MotionState.RECENT_MOVEMENT, OmamoriState.ELEVATED_AT_REST))
            assertEquals(R.string.comp_context_breathing, labelOf(MotionState.STILL_CONFIRMED, OmamoriState.BREATHING))
        }
    }

    @Test
    fun `beat interval is clamped to a plausible range and stays off without a live reading`() {
        assertEquals(30, resolveWatchFaceHeartRateDisplay(12, MotionState.STILL_CONFIRMED, OmamoriState.CALM).beatBpm)
        assertEquals(200, resolveWatchFaceHeartRateDisplay(240, MotionState.STILL_CONFIRMED, OmamoriState.CALM).beatBpm)
        assertEquals(0, resolveWatchFaceHeartRateDisplay(72, MotionState.OFF_BODY, OmamoriState.CALM).beatBpm)
        assertEquals(0, resolveWatchFaceHeartRateDisplay(null, MotionState.STILL_CONFIRMED, OmamoriState.CALM).beatBpm)
    }

    @Test
    fun `a gray face names why monitoring is paused, and a live reading never shows the reason`() {
        val reasons = mapOf(
            MonitoringPause.NONE to R.string.comp_context_waiting,
            MonitoringPause.QUIET_HOURS to R.string.comp_context_quiet_hours,
            MonitoringPause.NO_BACKGROUND_PERMISSION to R.string.comp_context_needs_permission
        )
        for ((pause, label) in reasons) {
            assertEquals(WatchFaceHeartRateDisplay("--", label),
                resolveWatchFaceHeartRateDisplay(null, MotionState.RECENT_MOVEMENT, OmamoriState.RESTING, pause))
            // 手首から外しているときは、付ければ測れるかどうかがまだ分からないので「待機中」のまま
            assertEquals(WatchFaceHeartRateDisplay("--", R.string.comp_context_waiting),
                resolveWatchFaceHeartRateDisplay(null, MotionState.OFF_BODY, OmamoriState.RESTING, pause))
            // アプリを開いて測れている間と、最後の実測を保っている間は、いつもの言葉
            assertEquals(WatchFaceHeartRateDisplay("68", R.string.comp_context_calm, 68),
                resolveWatchFaceHeartRateDisplay(68, MotionState.STILL_CONFIRMED, OmamoriState.CALM, pause))
        }
    }

    @Test
    fun `light movement keeps the words and only walking or its recovery replaces them`() {
        fun labelOf(activity: ActivityLevel?, state: OmamoriState, color: PetHeartRateColor? = null) =
            resolveWatchFaceHeartRateDisplay(97, MotionState.RECENT_MOVEMENT, state, petHeartRateColor = color, activity = activity)
                .contextLabelRes
        assertEquals(R.string.comp_context_calm, labelOf(ActivityLevel.LIGHT, OmamoriState.CALM))
        assertEquals(R.string.comp_context_tense,
            labelOf(ActivityLevel.LIGHT, OmamoriState.ELEVATED_AT_REST, PetHeartRateColor.YELLOW))
        assertEquals(R.string.comp_context_breathing, labelOf(ActivityLevel.LIGHT, OmamoriState.BREATHING))
        assertEquals(R.string.comp_context_moving, labelOf(ActivityLevel.ACTIVE, OmamoriState.CALM))
        assertEquals(R.string.comp_context_recovering, labelOf(ActivityLevel.RECOVERING, OmamoriState.CALM))
    }
}
