package com.omamoripet.shared.domain

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 睡眠ステージの内訳（分）。Health Connect の SleepSessionRecord.stages から集計する。
 * ステージ未記録のセッションでは [hasStages] が false になる。
 */
@Serializable
data class SleepStages(
    val deepMinutes: Int = 0,
    val lightMinutes: Int = 0,
    val remMinutes: Int = 0,
    val awakeMinutes: Int = 0
) {
    val totalStageMinutes: Int
        get() = deepMinutes.coerceAtLeast(0) +
            lightMinutes.coerceAtLeast(0) +
            remMinutes.coerceAtLeast(0) +
            awakeMinutes.coerceAtLeast(0)

    val hasStages: Boolean
        get() = totalStageMinutes > 0
}

/**
 * 睡眠スコア算出に使う 1 夜分の入力。
 * 就寝・起床時刻は「18:00 を 0 分とした経過分」（例: 23:00 → 300、翌 07:00 → 780）で渡す。
 * 日付をまたぐ就寝時刻（23:30 と 00:30 など）の中央値と差分をそのまま計算するため。
 */
data class SleepScoreInput(
    /** 総睡眠時間（分）。0 以下のときはスコアを出さない。 */
    val totalMinutes: Int,
    /** 過去 14 日分の総睡眠時間（分）。比較には 5 日以上必要。 */
    val previousTotalMinutes: List<Int> = emptyList(),
    /** 睡眠ステージの内訳。未記録なら null または各 0 分。 */
    val stages: SleepStages? = null,
    /** 当夜の安静時心拍（bpm）。 */
    val restingHeartRateBpm: Int? = null,
    /** 過去 14 日分の安静時心拍（bpm）。 */
    val previousRestingHeartRateBpm: List<Int> = emptyList(),
    /** 当夜の心拍の揺らぎ（HRV, ms）。 */
    val hrvMillis: Double? = null,
    /** 過去 14 日分の HRV（ms）。 */
    val previousHrvMillis: List<Double> = emptyList(),
    /** 就寝時刻（18:00 起点の分）。 */
    val bedtimeOffsetMinutes: Int? = null,
    /** 過去 14 日分の就寝時刻（18:00 起点の分）。 */
    val previousBedtimeOffsetMinutes: List<Int> = emptyList(),
    /** 起床時刻（18:00 起点の分）。 */
    val wakeTimeOffsetMinutes: Int? = null,
    /** 過去 14 日分の起床時刻（18:00 起点の分）。 */
    val previousWakeTimeOffsetMinutes: List<Int> = emptyList()
)

/**
 * Health Connect の記録から算出した睡眠スコアと内訳。
 * 数値は目安であり、医学的な診断や評価を行うものではない。
 */
@Serializable
data class SleepScoreSummary(
    /** 総合スコア（0〜100）。 */
    val score: Int,
    /** 総睡眠時間（分）。 */
    val totalMinutes: Int,
    /** 睡眠ステージの内訳。未記録のときは null。 */
    val stages: SleepStages? = null,
    /** 睡眠時間の得点（0〜40）。 */
    val durationPoints: Int,
    /** 睡眠の質・効率の得点（0〜30）。ステージ未記録のときは null。 */
    val qualityPoints: Int? = null,
    /** 回復度（夜間バイタル）の得点（0〜20、片方のみ有効なら 0〜10）。未利用のときは null。 */
    val recoveryPoints: Int? = null,
    /** 規則性の得点（0〜10、片方のみ有効なら 0〜5）。未利用のときは null。 */
    val regularityPoints: Int? = null
) {
    val hasStages: Boolean get() = stages?.hasStages == true
    /** 睡眠時間が本人の目標より短い。 */
    fun isShorterThan(goalMinutes: Int): Boolean = totalMinutes < goalMinutes
    val usedVitals: Boolean get() = recoveryPoints != null
    val usedRegularity: Boolean get() = regularityPoints != null
}

/**
 * ハイブリッド配点（時間 40・質 30・回復度 20・規則性 10）で睡眠スコアを算出する。
 * ステージや夜間バイタルが取得できない日は、有効な項目だけで 100 点満点に正規化する。
 */
object SleepScoreCalculator {
    /** 睡眠時間の目標の初期値（7時間）。睡眠時間の得点が満点になる下限と同じ。 */
    const val DEFAULT_GOAL_MINUTES = 420

    const val MAX_DURATION_POINTS = 40.0
    const val MAX_QUALITY_POINTS = 30.0
    const val MAX_VITAL_EACH_POINTS = 10.0
    const val MAX_REGULARITY_EACH_POINTS = 5.0

    private const val IDEAL_SLEEP_MIN_MINUTES = DEFAULT_GOAL_MINUTES.toDouble()
    private const val IDEAL_SLEEP_MAX_MINUTES = 480.0
    private const val ZERO_SLEEP_MINUTES = 240.0
    private const val LONG_SLEEP_FLOOR_MINUTES = 660.0
    private const val LONG_SLEEP_FLOOR_RATIO = 0.5

    private const val DURATION_ABSOLUTE_WEIGHT = 0.7
    private const val DURATION_PERSONAL_WEIGHT = 0.3
    private const val PERSONAL_SHORT_FULL_MARGIN_MIN = 30.0
    private const val PERSONAL_SHORT_ZERO_MIN = 180.0

    private const val DEEP_IDEAL_MIN = 0.15
    private const val DEEP_IDEAL_MAX = 0.25
    private const val DEEP_HIGH_CAP = 0.45
    private const val REM_IDEAL_MIN = 0.20
    private const val REM_IDEAL_MAX = 0.28
    private const val REM_HIGH_CAP = 0.45
    private const val STAGE_HIGH_FLOOR_RATIO = 0.7
    private const val EFFICIENCY_FULL = 0.85
    private const val EFFICIENCY_ZERO = 0.55

    private const val RESTING_FULL_DELTA_BPM = 2.0
    private const val RESTING_ZERO_DELTA_BPM = 10.0
    private const val HRV_FULL_DROP_RATIO = 0.05
    private const val HRV_ZERO_DROP_RATIO = 0.35

    private const val REGULARITY_FULL_DIFF_MIN = 30.0
    private const val REGULARITY_ZERO_DIFF_MIN = 120.0

    fun calculate(input: SleepScoreInput): SleepScoreSummary? {
        if (input.totalMinutes <= 0) return null

        var earned = 0.0
        var maxPossible = 0.0

        val durationEarned = durationPoints(input.totalMinutes, input.previousTotalMinutes)
        earned += durationEarned
        maxPossible += MAX_DURATION_POINTS

        val validStages = input.stages?.takeIf { it.hasStages }
        val qualityEarned = validStages?.let { qualityPoints(it) }
        if (qualityEarned != null) {
            earned += qualityEarned
            maxPossible += MAX_QUALITY_POINTS
        }

        val restingEarned = restingHeartRatePoints(input.restingHeartRateBpm, input.previousRestingHeartRateBpm)
        val hrvEarned = hrvPoints(input.hrvMillis, input.previousHrvMillis)
        val recoveryEarned = sumOptional(restingEarned, hrvEarned)
        if (restingEarned != null) {
            earned += restingEarned
            maxPossible += MAX_VITAL_EACH_POINTS
        }
        if (hrvEarned != null) {
            earned += hrvEarned
            maxPossible += MAX_VITAL_EACH_POINTS
        }

        val bedtimeEarned = regularityPoints(input.bedtimeOffsetMinutes, input.previousBedtimeOffsetMinutes)
        val wakeEarned = regularityPoints(input.wakeTimeOffsetMinutes, input.previousWakeTimeOffsetMinutes)
        val regularityEarned = sumOptional(bedtimeEarned, wakeEarned)
        if (bedtimeEarned != null) {
            earned += bedtimeEarned
            maxPossible += MAX_REGULARITY_EACH_POINTS
        }
        if (wakeEarned != null) {
            earned += wakeEarned
            maxPossible += MAX_REGULARITY_EACH_POINTS
        }

        val normalizedScore = ((earned / maxPossible) * 100.0).roundToInt().coerceIn(0, 100)
        return SleepScoreSummary(
            score = normalizedScore,
            totalMinutes = input.totalMinutes,
            stages = validStages,
            durationPoints = durationEarned.roundToInt(),
            qualityPoints = qualityEarned?.roundToInt(),
            recoveryPoints = recoveryEarned?.roundToInt(),
            regularityPoints = regularityEarned?.roundToInt()
        )
    }

    internal fun durationPoints(totalMinutes: Int, previousMinutes: List<Int>): Double {
        val m = totalMinutes.toDouble()
        val absoluteRatio = when {
            m in IDEAL_SLEEP_MIN_MINUTES..IDEAL_SLEEP_MAX_MINUTES -> 1.0
            m < IDEAL_SLEEP_MIN_MINUTES ->
                ((m - ZERO_SLEEP_MINUTES) / (IDEAL_SLEEP_MIN_MINUTES - ZERO_SLEEP_MINUTES)).coerceIn(0.0, 1.0)
            else -> {
                val excessRatio = ((m - IDEAL_SLEEP_MAX_MINUTES) / (LONG_SLEEP_FLOOR_MINUTES - IDEAL_SLEEP_MAX_MINUTES))
                    .coerceIn(0.0, 1.0)
                1.0 - excessRatio * (1.0 - LONG_SLEEP_FLOOR_RATIO)
            }
        }
        val usual = DayReserveRules.typical(previousMinutes) ?: return absoluteRatio * MAX_DURATION_POINTS
        val shortBy = (usual - totalMinutes).toDouble()
        val personalRatio = when {
            shortBy <= PERSONAL_SHORT_FULL_MARGIN_MIN -> 1.0
            shortBy >= PERSONAL_SHORT_ZERO_MIN -> 0.0
            else -> (PERSONAL_SHORT_ZERO_MIN - shortBy) / (PERSONAL_SHORT_ZERO_MIN - PERSONAL_SHORT_FULL_MARGIN_MIN)
        }
        return (absoluteRatio * DURATION_ABSOLUTE_WEIGHT + personalRatio * DURATION_PERSONAL_WEIGHT) *
            MAX_DURATION_POINTS
    }

    internal fun qualityPoints(stages: SleepStages): Double {
        val total = stages.totalStageMinutes.toDouble()
        if (total <= 0.0) return 0.0

        val deepRatio = stages.deepMinutes.coerceAtLeast(0) / total
        val remRatio = stages.remMinutes.coerceAtLeast(0) / total
        val efficiency = (total - stages.awakeMinutes.coerceAtLeast(0)).coerceAtLeast(0.0) / total

        val deepScore = stageBandRatio(deepRatio, DEEP_IDEAL_MIN, DEEP_IDEAL_MAX, DEEP_HIGH_CAP) * 10.0
        val remScore = stageBandRatio(remRatio, REM_IDEAL_MIN, REM_IDEAL_MAX, REM_HIGH_CAP) * 10.0
        val efficiencyScore = when {
            efficiency >= EFFICIENCY_FULL -> 1.0
            efficiency <= EFFICIENCY_ZERO -> 0.0
            else -> (efficiency - EFFICIENCY_ZERO) / (EFFICIENCY_FULL - EFFICIENCY_ZERO)
        } * 10.0

        return deepScore + remScore + efficiencyScore
    }

    internal fun restingHeartRatePoints(latestBpm: Int?, previousBpm: List<Int>): Double? {
        if (latestBpm == null) return null
        val usual = DayReserveRules.typical(previousBpm) ?: return null
        val delta = (latestBpm - usual).toDouble()
        val ratio = when {
            delta <= RESTING_FULL_DELTA_BPM -> 1.0
            delta >= RESTING_ZERO_DELTA_BPM -> 0.0
            else -> (RESTING_ZERO_DELTA_BPM - delta) / (RESTING_ZERO_DELTA_BPM - RESTING_FULL_DELTA_BPM)
        }
        return ratio * MAX_VITAL_EACH_POINTS
    }

    internal fun hrvPoints(latestHrv: Double?, previousHrv: List<Double>): Double? {
        if (latestHrv == null || latestHrv <= 0.0) return null
        if (previousHrv.size < DayReserveRules.MIN_COMPARISON_DAYS) return null
        val usual = DayReserveRules.medianValue(previousHrv)?.takeIf { it > 0.0 } ?: return null
        val dropRatio = (usual - latestHrv) / usual
        val ratio = when {
            dropRatio <= HRV_FULL_DROP_RATIO -> 1.0
            dropRatio >= HRV_ZERO_DROP_RATIO -> 0.0
            else -> (HRV_ZERO_DROP_RATIO - dropRatio) / (HRV_ZERO_DROP_RATIO - HRV_FULL_DROP_RATIO)
        }
        return ratio * MAX_VITAL_EACH_POINTS
    }

    internal fun regularityPoints(currentOffsetMinutes: Int?, previousOffsets: List<Int>): Double? {
        if (currentOffsetMinutes == null) return null
        val usual = DayReserveRules.typical(previousOffsets) ?: return null
        val diff = abs(currentOffsetMinutes - usual).toDouble()
        val ratio = when {
            diff <= REGULARITY_FULL_DIFF_MIN -> 1.0
            diff >= REGULARITY_ZERO_DIFF_MIN -> 0.0
            else -> (REGULARITY_ZERO_DIFF_MIN - diff) / (REGULARITY_ZERO_DIFF_MIN - REGULARITY_FULL_DIFF_MIN)
        }
        return ratio * MAX_REGULARITY_EACH_POINTS
    }

    private fun stageBandRatio(value: Double, idealMin: Double, idealMax: Double, highCap: Double): Double = when {
        value in idealMin..idealMax -> 1.0
        value < idealMin -> (value / idealMin).coerceIn(0.0, 1.0)
        else -> {
            val excess = ((value - idealMax) / (highCap - idealMax)).coerceIn(0.0, 1.0)
            1.0 - excess * (1.0 - STAGE_HIGH_FLOOR_RATIO)
        }
    }

    private fun sumOptional(a: Double?, b: Double?): Double? = when {
        a == null && b == null -> null
        else -> (a ?: 0.0) + (b ?: 0.0)
    }
}
