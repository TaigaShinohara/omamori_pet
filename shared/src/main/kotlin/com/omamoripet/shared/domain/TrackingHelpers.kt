package com.omamoripet.shared.domain

import com.omamoripet.shared.model.BaselineSource
import com.omamoripet.shared.model.MotionState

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

/**
 * Watch 単体で静止時心拍サンプルから安静時ベースラインを学習し、
 * Health Connect の安静時心拍レコードがあればそれと安全に統合する。
 */
class RestingBaselineLearner(
    private val defaultFallbackBpm: Int = 65,
    private val maxSamples: Int = 60,
    private val minSamplesForLearned: Int = MIN_LEARNED_SAMPLES
) {
    companion object {
        const val MIN_LEARNED_SAMPLES = 5
        /** 学習済みの値より、これを超えて高い静止時サンプルは学習しない（緊張の持続で基準がずり上がるのを防ぐ）。 */
        const val MAX_LEARNING_ABOVE_LEARNED_BPM = 5
    }

    private val stillHrSamples = ArrayDeque<Int>()
    private var healthConnectBaselineBpm: Int? = null
    private var healthConnectMeasuredAtMs: Long? = null
    private var cachedLearnedBaseline: ResolvedBaseline? = null

    fun loadInitial(samples: List<Int>, healthConnectBpm: Int?, measuredAtEpochMs: Long? = null) {
        stillHrSamples.clear()
        samples.takeLast(maxSamples).forEach { bpm ->
            if (bpm in 38..140) stillHrSamples.addLast(bpm)
        }
        cachedLearnedBaseline = null
        updateHealthConnectBaseline(healthConnectBpm, measuredAtEpochMs)
    }

    /** 学習した場合は true。学習済みの値より大きく高いサンプルは捨てる。 */
    fun recordStillSample(bpm: Int): Boolean {
        if (bpm !in 38..140) return false
        val learned = learnedBpmOrNull()
        if (learned != null && bpm > learned + MAX_LEARNING_ABOVE_LEARNED_BPM) return false
        if (stillHrSamples.size >= maxSamples) {
            stillHrSamples.removeFirst()
        }
        stillHrSamples.addLast(bpm)
        cachedLearnedBaseline = null
        return true
    }

    private fun learnedBpmOrNull(): Int? {
        if (stillHrSamples.size < minSamplesForLearned) return null
        val sorted = stillHrSamples.sorted()
        // ストレス時の高い値を除いた 30パーセンタイル付近を個人の安静時目安とする
        val index = ((sorted.size - 1) * 0.30).toInt().coerceIn(0, sorted.lastIndex)
        return sorted[index]
    }

    fun updateHealthConnectBaseline(bpm: Int?, measuredAtEpochMs: Long? = System.currentTimeMillis()) {
        healthConnectBaselineBpm = bpm?.takeIf { it in 38..120 }
        healthConnectMeasuredAtMs = measuredAtEpochMs.takeIf { healthConnectBaselineBpm != null }
    }

    fun getCurrentSamples(): List<Int> = stillHrSamples.toList()

    fun resolveBaseline(nowEpochMs: Long = System.currentTimeMillis()): ResolvedBaseline {
        val hc = healthConnectBaselineBpm?.takeIf {
            MeasurementFreshness.isFresh(healthConnectMeasuredAtMs, nowEpochMs, MeasurementFreshness.HEALTH_CONNECT_MAX_AGE_MS)
        }
        if (hc != null) {
            return ResolvedBaseline(bpm = hc, source = BaselineSource.HEALTH_CONNECT)
        }
        cachedLearnedBaseline?.let { return it }
        val resolved = learnedBpmOrNull()?.let { ResolvedBaseline(bpm = it, source = BaselineSource.WATCH_LEARNED) }
            ?: ResolvedBaseline(bpm = defaultFallbackBpm, source = BaselineSource.DEFAULT_FALLBACK)
        cachedLearnedBaseline = resolved
        return resolved
    }
}
