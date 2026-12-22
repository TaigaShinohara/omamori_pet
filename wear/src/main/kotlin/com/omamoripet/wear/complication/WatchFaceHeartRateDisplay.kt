package com.omamoripet.wear.complication

import androidx.annotation.StringRes
import com.omamoripet.shared.model.ActivityLevel
import com.omamoripet.shared.model.MonitoringPause
import com.omamoripet.shared.model.MotionState
import com.omamoripet.shared.model.OmamoriState
import com.omamoripet.shared.model.PetHeartRateColor
import com.omamoripet.wear.R

/**
 * 言葉の下に小さく添える、いまの動き。このとき言葉は動き出す前の状態なので、文字盤は薄い色で出す。
 * [code] は文字盤へ渡す値で、`watchface.xml` の条件と対になっている。
 */
internal enum class WatchFaceMovement(val code: Float, @StringRes val labelRes: Int?) {
    NONE(0f, null),
    MOVING(-1f, R.string.comp_context_moving),
    RECOVERING(-2f, R.string.comp_context_recovering)
}

/** [beatBpm] は文字盤のハートが打つ間隔。測れていないときは 0 で、ハートは止まる。 */
internal data class WatchFaceHeartRateDisplay(
    val bpmText: String,
    val contextLabelRes: Int,
    val beatBpm: Int = 0,
    val movement: WatchFaceMovement = WatchFaceMovement.NONE
)

private const val BEAT_BPM_MIN = 30
private const val BEAT_BPM_MAX = 200

/** 心拍が高めのときの言葉。心拍だけで気持ちは決められないので、言い切らない。 */
private fun elevatedLabel(color: PetHeartRateColor?): Int = when (color) {
    null -> R.string.comp_context_slightly_restless
    PetHeartRateColor.YELLOW -> R.string.comp_context_tense
    PetHeartRateColor.RED -> R.string.comp_context_very_tense
    PetHeartRateColor.PURPLE -> R.string.comp_context_take_a_breath
}

/** [state] と [petHeartRateColor] は、歩行・運動とその直後なら動き出す前のもの（`glanceJudgement`）。 */
internal fun resolveWatchFaceHeartRateDisplay(
    bpm: Int?,
    motion: MotionState,
    state: OmamoriState,
    pause: MonitoringPause = MonitoringPause.NONE,
    petHeartRateColor: PetHeartRateColor? = null,
    activity: ActivityLevel? = null
): WatchFaceHeartRateDisplay {
    // Off-body readings can be cached; never show them as a current measurement.
    if (bpm == null || bpm <= 0 || motion == MotionState.OFF_BODY) {
        // 灰色の顔の理由が分かっていれば、「待機中」の代わりにそれを出す
        val reason = when {
            motion == MotionState.OFF_BODY -> R.string.comp_context_waiting
            pause == MonitoringPause.NO_BACKGROUND_PERMISSION -> R.string.comp_context_needs_permission
            pause == MonitoringPause.QUIET_HOURS -> R.string.comp_context_quiet_hours
            else -> R.string.comp_context_waiting
        }
        return WatchFaceHeartRateDisplay("--", reason)
    }
    val label = when {
        state == OmamoriState.BREATHING -> R.string.comp_context_breathing
        state == OmamoriState.ELEVATED_AT_REST -> elevatedLabel(petHeartRateColor)
        else -> R.string.comp_context_calm
    }
    val movement = when {
        // 深呼吸中は、動いていても「いま」の言葉なので薄くしない
        motion != MotionState.RECENT_MOVEMENT || state == OmamoriState.BREATHING -> WatchFaceMovement.NONE
        activity == ActivityLevel.LIGHT -> WatchFaceMovement.NONE
        activity == ActivityLevel.RECOVERING -> WatchFaceMovement.RECOVERING
        else -> WatchFaceMovement.MOVING
    }
    return WatchFaceHeartRateDisplay(bpm.toString(), label, bpm.coerceIn(BEAT_BPM_MIN, BEAT_BPM_MAX), movement)
}
