package com.omamoripet.wear.complication

import com.omamoripet.shared.model.ActivityLevel
import com.omamoripet.shared.model.MonitoringPause
import com.omamoripet.shared.model.MotionState
import com.omamoripet.shared.model.OmamoriState
import com.omamoripet.shared.model.PetHeartRateColor
import com.omamoripet.wear.R
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
    fun `walking keeps the earlier words and only adds the movement`() {
        val words = mapOf(OmamoriState.CALM to R.string.comp_context_calm,
            OmamoriState.ELEVATED_AT_REST to R.string.comp_context_slightly_restless)
        val movements = mapOf(ActivityLevel.ACTIVE to WatchFaceMovement.MOVING,
            ActivityLevel.RECOVERING to WatchFaceMovement.RECOVERING,
            // 動きの強さが分からない間は、歩行と同じに扱う
            null to WatchFaceMovement.MOVING)
        for ((state, label) in words) for ((activity, movement) in movements) {
            assertEquals(WatchFaceHeartRateDisplay("123", label, 123, movement),
                resolveWatchFaceHeartRateDisplay(123, MotionState.RECENT_MOVEMENT, state, activity = activity))
        }
    }

    @Test
    fun `breathing while moving is a current state, so no movement is added`() {
        assertEquals(WatchFaceHeartRateDisplay("123", R.string.comp_context_breathing, 123),
            resolveWatchFaceHeartRateDisplay(123, MotionState.RECENT_MOVEMENT, OmamoriState.BREATHING, activity = ActivityLevel.ACTIVE))
    }

    /** 文字盤は動きを範囲の下限で受け取るので、値が食い違うと「活動中」が出なくなる。 */
    @Test
    fun `watch face handles every movement code`() {
        val face = File("../watchface/src/main/res/raw/watchface.xml").readText()
        for (movement in WatchFaceMovement.entries - WatchFaceMovement.NONE) {
            assertTrue(movement.name, face.contains("[COMPLICATION.RANGED_VALUE_MIN] == ${movement.code.toInt()}</Expression>"))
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

    /** 0.5 はハートを輪郭にする印。ペットが緑の間と深呼吸中、測れていないときは付けない。 */
    @Test
    fun `only a yellow red or purple pet marks the heart rate as high`() {
        fun valueOf(bpm: Int?, state: OmamoriState, color: PetHeartRateColor?) =
            resolveWatchFaceHeartRateDisplay(bpm, MotionState.STILL_CONFIRMED, state, petHeartRateColor = color).gaugeValue
        for (color in PetHeartRateColor.entries) {
            assertEquals(97.5f, valueOf(97, OmamoriState.ELEVATED_AT_REST, color))
            assertEquals(97f, valueOf(97, OmamoriState.BREATHING, color))
            assertEquals(0f, valueOf(null, OmamoriState.ELEVATED_AT_REST, color))
            // 範囲の上限 200 は越えない
            assertEquals(199.5f, valueOf(240, OmamoriState.ELEVATED_AT_REST, color))
        }
        assertEquals(97f, valueOf(97, OmamoriState.ELEVATED_AT_REST, null))
        assertEquals(68f, valueOf(68, OmamoriState.CALM, null))
    }

    @Test
    fun `words follow the pet color`() {
        val expectations = mapOf(null to R.string.comp_context_slightly_restless,
            PetHeartRateColor.YELLOW to R.string.comp_context_tense,
            PetHeartRateColor.RED to R.string.comp_context_very_tense,
            PetHeartRateColor.PURPLE to R.string.comp_context_take_a_breath)
        for ((color, label) in expectations) {
            fun labelOf(motion: MotionState, state: OmamoriState) =
                resolveWatchFaceHeartRateDisplay(97, motion, state, petHeartRateColor = color).contextLabelRes
            assertEquals(label, labelOf(MotionState.STILL_CONFIRMED, OmamoriState.ELEVATED_AT_REST))
            assertEquals(label, labelOf(MotionState.RECENT_MOVEMENT, OmamoriState.ELEVATED_AT_REST))
            // 深呼吸中の心拍から気持ちは言わない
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
    fun `light movement is judged as usual without a movement note`() {
        fun displayOf(state: OmamoriState, color: PetHeartRateColor? = null) = resolveWatchFaceHeartRateDisplay(
            97, MotionState.RECENT_MOVEMENT, state, petHeartRateColor = color, activity = ActivityLevel.LIGHT)
        assertEquals(WatchFaceHeartRateDisplay("97", R.string.comp_context_calm, 97), displayOf(OmamoriState.CALM))
        assertEquals(WatchFaceHeartRateDisplay("97", R.string.comp_context_tense, 97, high = true),
            displayOf(OmamoriState.ELEVATED_AT_REST, PetHeartRateColor.YELLOW))
    }
}
