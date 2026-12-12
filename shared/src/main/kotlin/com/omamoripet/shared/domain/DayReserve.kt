package com.omamoripet.shared.domain

import com.omamoripet.shared.model.AlertPreferences
import com.omamoripet.shared.model.Feeling
import com.omamoripet.shared.model.ReserveLevel
import kotlin.math.roundToInt

/**
 * 「今日の余裕」。本人の「いつも」と比べたサインの数だけで決め、気持ちや体調の診断はしない。
 * 余裕が少ない日は、静止中の心拍に気づく目安を少し早める。
 * 目安の数値は仮置きで、医学的な根拠を持つ値ではない。
 */
data class DayReserve(
    /** 前夜の睡眠がいつもより短い分数。サインでなければ null。 */
    val sleepShortMinutes: Int? = null,
    /** 安静時心拍がいつもより高い bpm。サインでなければ null。 */
    val restingAboveBpm: Int? = null,
    /** 今日、よくない気持ちを記録した。 */
    val hardFeeling: Boolean = false
) {
    val level: ReserveLevel
        get() = when (listOf(sleepShortMinutes != null, restingAboveBpm != null, hardFeeling).count { it }) {
            0 -> ReserveLevel.NORMAL
            1 -> ReserveLevel.LOWER
            else -> ReserveLevel.LOW
        }
}

object DayReserveRules {
    /** 「いつも」を出すのに必要な日数。足りないうちはサインにしない。 */
    const val MIN_COMPARISON_DAYS = 5
    const val SHORT_SLEEP_MINUTES = 90
    const val HIGH_RESTING_BPM = 5

    private const val LOWER_OFFSET_BPM = 3
    private const val LOW_OFFSET_BPM = 5
    private const val MIN_THRESHOLD_BPM = 10

    fun median(values: List<Int>): Int? {
        if (values.isEmpty()) return null
        val sorted = values.sorted()
        val middle = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[middle] else ((sorted[middle - 1] + sorted[middle]) / 2.0).roundToInt()
    }

    fun typical(previousDays: List<Int>): Int? =
        if (previousDays.size < MIN_COMPARISON_DAYS) null else median(previousDays)

    fun sleepShortMinutes(lastNight: Int?, previousNights: List<Int>): Int? {
        val usual = typical(previousNights) ?: return null
        return lastNight?.let { usual - it }?.takeIf { it >= SHORT_SLEEP_MINUTES }
    }

    fun restingAboveBpm(latest: Int?, previousDays: List<Int>): Int? {
        val usual = typical(previousDays) ?: return null
        return latest?.let { it - usual }?.takeIf { it >= HIGH_RESTING_BPM }
    }

    fun isHardFeeling(feeling: Feeling): Boolean = feeling != Feeling.GOOD

    /** 本人が設定した目安は書き換えず、判定に使う値だけを下げる。 */
    fun effectiveThresholdBpm(userThresholdBpm: Int, level: ReserveLevel): Int {
        val offset = when (level) {
            ReserveLevel.NORMAL -> 0
            ReserveLevel.LOWER -> LOWER_OFFSET_BPM
            ReserveLevel.LOW -> LOW_OFFSET_BPM
        }
        return maxOf(userThresholdBpm - offset, minOf(userThresholdBpm, MIN_THRESHOLD_BPM))
    }
}

fun AlertPreferences.forReserve(level: ReserveLevel): AlertPreferences =
    copy(elevationThresholdBpm = DayReserveRules.effectiveThresholdBpm(elevationThresholdBpm, level))
