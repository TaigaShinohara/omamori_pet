package com.omamoripet.shared.domain

import com.omamoripet.shared.model.ActivityLevel
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * 手首の加速度の分散と歩数から、動きの強さを決める。
 *
 * 手首が少し動いただけの時間（机仕事・家事・会話）と、歩行・運動を分けて、前者では判断を続ける。
 * 歩行・運動のあとは、心拍が落ち着くか、動いていた長さに見合う時間がたつまで待つ。
 */
class ActivityLevelTracker {
    companion object {
        /** この秒数に [ACTIVE_STEPS] 歩以上なら歩いているとみなす（家の中の数歩は軽い動きのまま）。 */
        const val STEP_WINDOW_MS = 30_000L
        const val ACTIVE_STEPS = 20
        /** 歩数に出ない激しい動き。歩数を数えられない端末では、歩行も分散だけで見分ける。 */
        const val ACTIVE_VARIANCE = 6.0
        const val ACTIVE_VARIANCE_WITHOUT_STEPS = 2.5
        const val MIN_SETTLE_MS = 30_000L
        const val MIN_RECOVERY_MS = 180_000L
        const val MAX_RECOVERY_MS = 600_000L
        private const val MAX_SAMPLE_GAP_MS = MotionStillnessTracker.DEFAULT_MAX_SAMPLE_GAP_MS
    }

    private var level: ActivityLevel? = null
    private var activeSinceMs: Long? = null
    private var lastActiveMs = 0L
    private var lastSampleMs: Long? = null

    /** 気持ちを判断できる状態（じっとしている・軽い動き）になった時刻。それより前の心拍は比べない。 */
    var judgeableSinceMs: Long? = null
        private set

    /**
     * [recentSteps] は直近 [STEP_WINDOW_MS] の歩数（数えられない端末は null）。
     * [bpm] と [lightBaselineBpm] は、運動のあとに心拍が落ち着いたかを見るのに使う。
     */
    fun record(
        atMs: Long,
        accelVariance: Double?,
        recentSteps: Int?,
        isStillConfirmed: Boolean,
        bpm: Int?,
        lightBaselineBpm: Int
    ): ActivityLevel? {
        val last = lastSampleMs
        if (last != null && atMs - last !in 0L..MAX_SAMPLE_GAP_MS) reset()
        // 加速度が遅れて届くだけの間は、直前の判定を保つ
        if (accelVariance == null) return level
        lastSampleMs = atMs

        val activeVariance = if (recentSteps == null) ACTIVE_VARIANCE_WITHOUT_STEPS else ACTIVE_VARIANCE
        val next = when {
            accelVariance > activeVariance || (recentSteps ?: 0) >= ACTIVE_STEPS -> {
                if (activeSinceMs == null) activeSinceMs = atMs
                lastActiveMs = atMs
                ActivityLevel.ACTIVE
            }
            isStillConfirmed -> ActivityLevel.STILL
            isRecovering(atMs, bpm, lightBaselineBpm) -> ActivityLevel.RECOVERING
            else -> ActivityLevel.LIGHT
        }
        if (next == ActivityLevel.STILL || next == ActivityLevel.LIGHT) {
            activeSinceMs = null
            if (judgeableSinceMs == null) judgeableSinceMs = atMs
        } else {
            judgeableSinceMs = null
        }
        level = next
        return next
    }

    private fun isRecovering(atMs: Long, bpm: Int?, lightBaselineBpm: Int): Boolean {
        val since = activeSinceMs ?: return false
        val waitedMs = atMs - lastActiveMs
        val settled = bpm != null && waitedMs >= MIN_SETTLE_MS &&
            bpm - lightBaselineBpm < CalmStateEvaluator.LIGHT_ELEVATION_THRESHOLD_BPM
        return !settled && waitedMs < (lastActiveMs - since).coerceIn(MIN_RECOVERY_MS, MAX_RECOVERY_MS)
    }

    fun reset() {
        level = null
        activeSinceMs = null
        lastActiveMs = 0L
        lastSampleMs = null
        judgeableSinceMs = null
    }
}

/**
 * 軽く動いているときの、本人の「いつもの心拍」。
 *
 * 最初の 1 件を待たずに、安静時の基準に [PROVISIONAL_MARGIN_BPM] を足した仮の値から始める。
 * 1 件測るごとに実測の重みを増やすので、使うほど本人の値に近づく（[PRIOR_SAMPLES] 件で半々）。
 */
class LightActivityBaselineLearner(zone: () -> ZoneId = ZoneId::systemDefault) {
    companion object {
        const val PROVISIONAL_MARGIN_BPM = 10
        const val PRIOR_SAMPLES = 15
        private const val DAY_PERCENTILE = 0.50
        /** 緊張の続いた日や計測の乱れで、基準が安静時からかけ離れないようにする。 */
        private val MARGIN_RANGE_BPM = 3..30

        fun provisionalBpm(restingBpm: Int): Int = restingBpm + PROVISIONAL_MARGIN_BPM
    }

    private val days = DailyHeartRates(RestingBaselineLearner.DAYS_KEPT, zone)

    fun load(saved: List<LearnedDay>) = days.load(saved)

    fun snapshot(): List<LearnedDay> = days.snapshot()

    fun record(bpm: Int, atEpochMs: Long = System.currentTimeMillis()): Boolean = days.record(bpm, atEpochMs)

    fun resolve(restingBpm: Int, nowEpochMs: Long = System.currentTimeMillis()): Int {
        val provisional = provisionalBpm(restingBpm)
        val measured = days.typicalBpm(DAY_PERCENTILE, RestingBaselineLearner.MIN_LEARNED_SAMPLES, nowEpochMs)
            ?: days.pooledBpm(DAY_PERCENTILE, nowEpochMs)
            ?: return provisional
        val count = days.sampleCount(nowEpochMs)
        val blended = (provisional * PRIOR_SAMPLES + measured.toDouble() * count) / (PRIOR_SAMPLES + count)
        return blended.roundToInt().coerceIn(restingBpm + MARGIN_RANGE_BPM.first, restingBpm + MARGIN_RANGE_BPM.last)
    }
}
