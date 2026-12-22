package com.omamoripet.shared.domain

import com.omamoripet.shared.model.AlertPreferences
import com.omamoripet.shared.model.BaselineSource
import com.omamoripet.shared.model.MotionState
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/**
 * 実際に観測した心拍サンプルの時刻だけで「閾値超過がどれだけ続いたか」を数える。
 *
 * - サンプルが届かない評価ティック（passive の遅延到着や Doze）では リセットしない（[current]）。
 * - 観測していない時間は継続時間に含めない。継続時間は「最初の超過サンプル〜最後の超過サンプル」で、
 *   連続する超過サンプルの間隔が [maxObservationGapMs] を超えたら、そこから数え直す。
 * - 最後の超過サンプルから [maxObservationGapMs] を過ぎたら、超過は途切れたとみなす。
 */
class SustainedElevationTracker(
    private val maxObservationGapMs: Long = DEFAULT_MAX_OBSERVATION_GAP_MS
) {
    companion object {
        const val DEFAULT_MAX_OBSERVATION_GAP_MS = 75_000L
    }

    private var startedAtMs: Long? = null
    private var lastAboveAtMs: Long? = null

    /** 1件の実測サンプル（[observedAtMs] はサンプルの計測時刻）を記録し、継続秒数を返す。 */
    fun record(aboveThreshold: Boolean, observedAtMs: Long): Int {
        if (!aboveThreshold) {
            reset()
            return 0
        }
        val last = lastAboveAtMs
        if (last != null && observedAtMs <= last) return sustainedSeconds()
        if (startedAtMs == null || last == null || observedAtMs - last > maxObservationGapMs) {
            startedAtMs = observedAtMs
        }
        lastAboveAtMs = observedAtMs
        return sustainedSeconds()
    }

    /** 新しいサンプルがないティックで呼ぶ。最後の超過サンプルが古すぎれば途切れとしてリセットする。 */
    fun current(nowMs: Long): Int {
        val last = lastAboveAtMs ?: return 0
        if (nowMs - last > maxObservationGapMs || nowMs < last - maxObservationGapMs) {
            reset()
            return 0
        }
        return sustainedSeconds()
    }

    private fun sustainedSeconds(): Int {
        val start = startedAtMs ?: return 0
        val last = lastAboveAtMs ?: return 0
        return ((last - start) / 1_000L).toInt()
    }

    fun reset() {
        startedAtMs = null
        lastAboveAtMs = null
    }

    /**
     * 1回の評価ティックで届いた実測サンプル（[readings]、古い順）をまとめて記録し、継続秒数を返す。
     * 静止して装着中でなければ途切れとして扱う。サンプルがないティックでは直前の判定を保つ。
     */
    fun recordReadings(
        readings: List<HeartRateReading>,
        isStillOnBody: Boolean,
        baselineBpm: Int,
        thresholdBpm: Int,
        nowMs: Long
    ): Int {
        if (!isStillOnBody) {
            reset()
            return 0
        }
        readings.forEach { record(it.bpm - baselineBpm >= thresholdBpm, it.measuredAtElapsedMs) }
        return current(nowMs)
    }
}

/**
 * 手首の加速度分散と歩数増分から「直近 N 秒間（デフォルト180秒）連続して動いていない平常時」かを追跡する。
 * 階段を登った直後に立ち止まっても、数分間は心拍が高いまま残るため誤検知を防ぐ。
 */
class MotionStillnessTracker(
    private val requiredStillMs: Long = 180_000L,
    private val accelVarianceThreshold: Double = 0.35,
    private val maxSampleGapMs: Long = DEFAULT_MAX_SAMPLE_GAP_MS
) {
    companion object {
        /** TickGapPolicy.MAX_STILLNESS_GAP_MS と同じ。Doze の遅延はこの範囲なら静止判定を保つ。 */
        const val DEFAULT_MAX_SAMPLE_GAP_MS = 300_000L
    }

    private var lastMovementEpochMs: Long? = null
    private var firstSampleEpochMs: Long? = null
    private var lastSampleEpochMs: Long? = null
    private var lastState: MotionState = MotionState.RECENT_MOVEMENT
    private var lastKnownSteps: Long? = null

    fun recordSample(
        epochMs: Long,
        accelMagnitudeVariance: Double?,
        cumulativeSteps: Long? = null
    ): MotionState {
        val lastSample = lastSampleEpochMs
        val gapExceeded = lastSample == null || epochMs - lastSample > maxSampleGapMs || epochMs < lastSample
        if (accelMagnitudeVariance == null) {
            // 加速度がまとめて遅れて届くだけの短い欠測では判定を保ち、長い欠測だけ静止の確認をやり直す
            if (gapExceeded) {
                reset()
                return MotionState.RECENT_MOVEMENT
            }
            return lastState
        }
        if (gapExceeded) {
            // 観測していない時間を静止時間に数えないよう、長い欠測のあとは静止の確認をやり直す
            lastMovementEpochMs = null
            firstSampleEpochMs = epochMs
        }
        lastSampleEpochMs = epochMs
        if (firstSampleEpochMs == null) {
            firstSampleEpochMs = epochMs
        }

        val stepsIncreased = if (cumulativeSteps != null) {
            val previous = lastKnownSteps
            lastKnownSteps = cumulativeSteps
            previous != null && cumulativeSteps > previous
        } else {
            false
        }

        if (accelMagnitudeVariance > accelVarianceThreshold || stepsIncreased) {
            lastMovementEpochMs = epochMs
            lastState = MotionState.RECENT_MOVEMENT
            return lastState
        }

        val anchor = lastMovementEpochMs ?: firstSampleEpochMs ?: epochMs
        lastState = if ((epochMs - anchor) >= requiredStillMs) {
            MotionState.STILL_CONFIRMED
        } else {
            MotionState.RECENT_MOVEMENT
        }
        return lastState
    }

    fun reset() {
        lastMovementEpochMs = null
        firstSampleEpochMs = null
        lastSampleEpochMs = null
        lastState = MotionState.RECENT_MOVEMENT
        lastKnownSteps = null
    }
}

data class ResolvedBaseline(
    val bpm: Int,
    val source: BaselineSource
)

/** 学習した静止時心拍の 1 日分。[counts] は心拍（bpm）ごとの件数。 */
@Serializable
data class LearnedDay(
    val epochDay: Long,
    val counts: Map<Int, Int>
)

/** 保存する学習の中身。日ごとの件数だけを持ち、時刻や生の並びは持たない。 */
@Serializable
data class LearnedBaseline(
    val days: List<LearnedDay> = emptyList(),
    /** 軽く動いているときの心拍（[LightActivityBaselineLearner]）。 */
    val lightDays: List<LearnedDay> = emptyList()
)

/** 心拍の件数を日ごとに [daysKept] 日ぶんだけ持つ。 */
internal class DailyHeartRates(private val daysKept: Int, private val zone: () -> ZoneId) {
    private val days = sortedMapOf<Long, MutableMap<Int, Int>>()

    fun load(saved: List<LearnedDay>) {
        days.clear()
        saved.forEach { day ->
            val counts = day.counts.filter { (bpm, count) -> bpm in LEARNABLE_BPM && count > 0 }
            if (counts.isNotEmpty()) days[day.epochDay] = counts.toMutableMap()
        }
    }

    /** 学習した場合は true。範囲外の値だけを捨てる。 */
    fun record(bpm: Int, atEpochMs: Long): Boolean {
        if (bpm !in LEARNABLE_BPM) return false
        val day = epochDay(atEpochMs)
        val counts = days.getOrPut(day) { mutableMapOf() }
        counts[bpm] = (counts[bpm] ?: 0) + 1
        days.headMap(day - daysKept + 1).clear()
        return true
    }

    fun snapshot(): List<LearnedDay> = days.map { (day, counts) -> LearnedDay(day, counts.toMap()) }

    fun sampleCount(nowEpochMs: Long): Int = recent(nowEpochMs).sumOf { it.values.sum() }

    /**
     * 件数が [minSamplesPerDay] 以上ある日の [percentile] を出し、日をまたいだ中央値を返す。
     * 足りる日がまだなければ null。
     */
    fun typicalBpm(percentile: Double, minSamplesPerDay: Int, nowEpochMs: Long): Int? =
        DayReserveRules.median(
            recent(nowEpochMs).filter { it.values.sum() >= minSamplesPerDay }.mapNotNull { percentileOf(it, percentile) }
        )

    /** 日を分けずに、いまある件数だけで出す値。1 件もなければ null。 */
    fun pooledBpm(percentile: Double, nowEpochMs: Long): Int? {
        val pooled = mutableMapOf<Int, Int>()
        recent(nowEpochMs).forEach { day -> day.forEach { (bpm, count) -> pooled.merge(bpm, count, Int::plus) } }
        return percentileOf(pooled, percentile)
    }

    private fun recent(nowEpochMs: Long): Collection<Map<Int, Int>> {
        val today = epochDay(nowEpochMs)
        return days.subMap(today - daysKept + 1, today + 1).values
    }

    private fun percentileOf(counts: Map<Int, Int>, percentile: Double): Int? {
        val index = ((counts.values.sum() - 1) * percentile).toInt()
        var seen = 0
        for ((bpm, count) in counts.toSortedMap()) {
            seen += count
            if (seen > index) return bpm
        }
        return null
    }

    private fun epochDay(epochMs: Long): Long = Instant.ofEpochMilli(epochMs).atZone(zone()).toLocalDate().toEpochDay()

    private companion object {
        val LEARNABLE_BPM = 38..140
    }
}

/**
 * 起きて静止しているときの、本人の「いつもの心拍」をウォッチで学習する。
 *
 * - 静止時の心拍を日ごとに集め、日ごとに 30 パーセンタイル（高めの値を除いた落ち着いた値）を出し、
 *   直近 [DAYS_KEPT] 日の中央値を基準にする。今日は 1 日分の重みしか持たないので、
 *   その日のうちに続いた緊張やゆっくりした高まりで基準がずり上がらない。
 * - 値の大きさで学習を拒まない。拒むと、基準が実際より低いときに二度と直らなくなる
 *   （初期値 65 bpm より静止時心拍が高い人は学習できず、ずっと「高め」になっていた）。
 *   高い値の影響は、日ごとの 30 パーセンタイルと日をまたいだ中央値で抑える。
 * - Health Connect の安静時心拍は睡眠中に近い値で、起きて静止しているときより低く出やすい。
 *   比べる条件が違うので、ウォッチで学習した日がまだないときの仮の基準にだけ使う。
 * - 学習した日がまだない間も、測るたびに仮の基準を本人の値へ寄せる（[minSamplesPerDay] 件で置き換わる）。
 */
class RestingBaselineLearner(
    private val defaultFallbackBpm: Int = 65,
    private val minSamplesPerDay: Int = MIN_LEARNED_SAMPLES,
    private val daysKept: Int = DAYS_KEPT,
    private val zone: () -> ZoneId = ZoneId::systemDefault
) {
    companion object {
        /** 1 日分として数えるのに要る静止時心拍の件数。1 分間の計測で基準を作れる数にする。 */
        const val MIN_LEARNED_SAMPLES = 5
        /** 基準に使う日数（今日を含む）。 */
        const val DAYS_KEPT = 14
        private const val DAY_PERCENTILE = 0.30
    }

    private val days = DailyHeartRates(daysKept, zone)
    private var healthConnectBaselineBpm: Int? = null
    private var healthConnectMeasuredAtMs: Long? = null

    fun loadInitial(learned: LearnedBaseline, healthConnectBpm: Int?, measuredAtEpochMs: Long? = null) {
        days.load(learned.days)
        updateHealthConnectBaseline(healthConnectBpm, measuredAtEpochMs)
    }

    /** 以前の形式（直近の静止時心拍の並び）を、[atEpochMs] の日の分として読み込む。 */
    fun loadLegacySamples(samples: List<Int>, atEpochMs: Long = System.currentTimeMillis()) {
        samples.forEach { recordStillSample(it, atEpochMs) }
    }

    /** 学習した場合は true。範囲外の値だけを捨てる。 */
    fun recordStillSample(bpm: Int, atEpochMs: Long = System.currentTimeMillis()): Boolean =
        days.record(bpm, atEpochMs)

    fun updateHealthConnectBaseline(bpm: Int?, measuredAtEpochMs: Long? = System.currentTimeMillis()) {
        healthConnectBaselineBpm = bpm?.takeIf { it in 38..120 }
        healthConnectMeasuredAtMs = measuredAtEpochMs.takeIf { healthConnectBaselineBpm != null }
    }

    /** 受け取った Health Connect の安静時心拍と計測時刻。基準に使っているかどうかは問わない。 */
    fun healthConnectBaseline(): Pair<Int, Long>? {
        val bpm = healthConnectBaselineBpm ?: return null
        val measuredAt = healthConnectMeasuredAtMs ?: return null
        return bpm to measuredAt
    }

    /** 保存用の中身。 */
    fun snapshot(): LearnedBaseline = LearnedBaseline(days.snapshot())

    fun resolveBaseline(nowEpochMs: Long = System.currentTimeMillis()): ResolvedBaseline {
        days.typicalBpm(DAY_PERCENTILE, minSamplesPerDay, nowEpochMs)?.let {
            return ResolvedBaseline(bpm = it, source = BaselineSource.WATCH_LEARNED)
        }
        val hc = healthConnectBaselineBpm?.takeIf {
            MeasurementFreshness.isFresh(healthConnectMeasuredAtMs, nowEpochMs, MeasurementFreshness.HEALTH_CONNECT_MAX_AGE_MS)
        }
        return ResolvedBaseline(
            bpm = refineProvisional(hc ?: defaultFallbackBpm, nowEpochMs),
            source = if (hc != null) BaselineSource.HEALTH_CONNECT else BaselineSource.DEFAULT_FALLBACK
        )
    }

    /** 仮の基準 [provisionalBpm] を、これまでに測れた件数のぶんだけ本人の値へ寄せる。 */
    private fun refineProvisional(provisionalBpm: Int, nowEpochMs: Long): Int {
        val measured = days.pooledBpm(DAY_PERCENTILE, nowEpochMs) ?: return provisionalBpm
        val weight = (days.sampleCount(nowEpochMs).toDouble() / minSamplesPerDay).coerceAtMost(1.0)
        return (provisionalBpm + (measured - provisionalBpm) * weight).roundToInt()
    }
}

/**
 * 基準を学習してよい時刻か。睡眠中の心拍は起きているときより低く、混ぜると基準が下がって
 * 日中に「高め」が出やすくなるので、夜（23〜7 時）と、本人が決めた通知を止める時間は学習しない。
 */
object BaselineLearningHours {
    const val NIGHT_START_HOUR = 23
    const val NIGHT_END_HOUR = 7

    fun isLearningHour(hour: Int, preferences: AlertPreferences): Boolean =
        !CalmStateEvaluator.isWithinQuietHours(hour, NIGHT_START_HOUR, NIGHT_END_HOUR) &&
            !(preferences.quietHoursEnabled && CalmStateEvaluator.isWithinQuietHours(
                hour, preferences.quietHoursStartHour, preferences.quietHoursEndHour
            ))
}
