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
    val hardFeeling: Boolean = false,
    /** 心拍変動がいつもより低い割合（%）。サインでなければ null。 */
    val hrvLowPercent: Int? = null,
    /** 夜の皮膚温がいつもより高い度数（℃）。単独ではサインにしない。 */
    val skinTempAboveC: Double? = null,
    /** 夜の呼吸数がいつもより多い回数（1分あたり）。単独ではサインにしない。 */
    val respiratoryAbove: Double? = null,
    /** 本人の記録と合わないため、段階に数えないサイン。 */
    val ignored: Set<ReserveSignal> = emptySet()
) {
    /**
     * 皮膚温と呼吸数がそろって高い日は「体調の変化かも」として分ける。
     * 体の数値の変化は体調で説明がつくので、通知を早める根拠にしない。
     */
    val bodyChange: Boolean
        get() = skinTempAboveC != null && respiratoryAbove != null

    val level: ReserveLevel
        get() {
            val bodySigns = if (bodyChange) {
                emptyList()
            } else {
                ReserveSignal.entries.map(::counts)
            }
            return when ((bodySigns + hardFeeling).count { it }) {
                0 -> ReserveLevel.NORMAL
                1 -> ReserveLevel.LOWER
                else -> ReserveLevel.LOW
            }
        }

    /** このサインが今日出ていて、数える対象か。 */
    fun counts(signal: ReserveSignal): Boolean = signal !in ignored && when (signal) {
        ReserveSignal.SLEEP -> sleepShortMinutes != null
        ReserveSignal.RESTING -> restingAboveBpm != null
        ReserveSignal.HRV -> hrvLowPercent != null
    }

    /** ホームで知らせることがあるか。 */
    val isNoteworthy: Boolean
        get() = bodyChange || level != ReserveLevel.NORMAL
}

object DayReserveRules {
    /** 「いつも」を出すのに必要な日数。足りないうちはサインにしない。 */
    const val MIN_COMPARISON_DAYS = 5
    const val SHORT_SLEEP_MINUTES = 90
    const val HIGH_RESTING_BPM = 5
    private const val LOW_HRV_RATIO = 0.8
    const val HIGH_SKIN_TEMP_C = 0.5
    const val HIGH_RESPIRATORY_RATE = 2.0
    private const val ROUNDING_SLACK = 1e-9

    private const val LOWER_OFFSET_BPM = 3
    private const val LOW_OFFSET_BPM = 5
    private const val MIN_THRESHOLD_BPM = 10

    fun median(values: List<Int>): Int? {
        if (values.isEmpty()) return null
        val sorted = values.sorted()
        val middle = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[middle] else ((sorted[middle - 1] + sorted[middle]) / 2.0).roundToInt()
    }

    fun medianValue(values: List<Double>): Double? {
        if (values.isEmpty()) return null
        val sorted = values.sorted()
        val middle = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[middle] else (sorted[middle - 1] + sorted[middle]) / 2.0
    }

    private fun typicalValue(previousDays: List<Double>): Double? =
        if (previousDays.size < MIN_COMPARISON_DAYS) null else medianValue(previousDays)

    fun hrvLowPercent(latest: Double?, previousDays: List<Double>): Int? {
        val usual = typicalValue(previousDays)?.takeIf { it > 0.0 } ?: return null
        if (latest == null || latest > usual * LOW_HRV_RATIO + ROUNDING_SLACK) return null
        return ((usual - latest) / usual * 100).roundToInt()
    }

    fun skinTempAboveC(latest: Double?, previousDays: List<Double>): Double? =
        aboveUsual(latest, previousDays, HIGH_SKIN_TEMP_C)

    fun respiratoryAbove(latest: Double?, previousDays: List<Double>): Double? =
        aboveUsual(latest, previousDays, HIGH_RESPIRATORY_RATE)

    private fun aboveUsual(latest: Double?, previousDays: List<Double>, margin: Double): Double? {
        val usual = typicalValue(previousDays) ?: return null
        return latest?.let { it - usual }?.takeIf { it >= margin - ROUNDING_SLACK }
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
