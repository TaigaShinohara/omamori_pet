package com.omamoripet.shared.model

import kotlinx.serialization.Serializable

const val FEELING_MINUTE_MS = 60_000L
const val FEELING_MINUTES_BEFORE = 30
const val FEELING_MINUTES_AFTER = 15
const val FEELING_MINUTE_COUNT = FEELING_MINUTES_BEFORE + FEELING_MINUTES_AFTER

@Serializable
data class FeelingMinute(
    val medianBpm: Int? = null,
    val sampleCount: Int = 0,
    val motion: MotionState? = null
)

/** 気持ちの記録の前後。ウォッチからスマホへ渡す。気持ちの名前や機器の識別子は持たない。 */
@Serializable
data class FeelingContext(
    val recordedAtEpochMs: Long,
    val baselineBpm: Int?,
    val baselineSource: BaselineSource?,
    val minutes: List<FeelingMinute>
) {
    fun hasObservations(): Boolean = minutes.any { it.sampleCount > 0 || it.motion != null }

    /** 受け取った側が保存してよい形かを確かめる。分の数、心拍の範囲、数値と件数の対応を見る。 */
    fun isValid(): Boolean =
        minutes.size == FEELING_MINUTE_COUNT &&
            (baselineBpm == null) == (baselineSource == null) &&
            (baselineBpm == null || baselineBpm in PLAUSIBLE_BPM) &&
            minutes.all { minute ->
                minute.sampleCount >= 0 &&
                    (minute.medianBpm == null) == (minute.sampleCount == 0) &&
                    (minute.medianBpm == null || minute.medianBpm in PLAUSIBLE_BPM)
            } &&
            hasObservations()

    private companion object {
        val PLAUSIBLE_BPM = 35..220
    }
}
