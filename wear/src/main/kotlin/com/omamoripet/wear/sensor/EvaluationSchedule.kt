package com.omamoripet.wear.sensor

import com.omamoripet.shared.domain.MeasurementFreshness

/** 評価ループをいつ起こすか。画面オフの passive では心拍の受信をきっかけにし、定期 tick は間引く。 */
internal object EvaluationSchedule {
    /** 静止判定を行う間隔。 */
    const val MOTION_STEP_MS = 15_000L
    /** 画面オフで非アクティブなときのフォールバック tick。 */
    const val IDLE_FALLBACK_MS = 60_000L
    /** これより長い空白は CPU サスペンドとみなし、遡らない（TickGapPolicy に任せる）。 */
    const val MAX_CATCH_UP_GAP_MS = 75_000L

    /** SPOT は約1秒ごとに届くため対象外（画面表示中・呼吸・計測は 5 秒 tick で足りる）。 */
    fun shouldWakeForSamples(mode: HeartRateMode, isScreenInteractive: Boolean, isOnBody: Boolean): Boolean =
        mode == HeartRateMode.PASSIVE && !isScreenInteractive && isOnBody

    /**
     * 表示中の心拍が古くなる時刻には必ず起きて、値を消す。
     * スマホへの heartbeat が [untilHeartbeatMs] 後に必要なら、その時刻にも起きて期限切れを防ぐ
     * （送信に失敗して期限を過ぎていても、[MOTION_STEP_MS] より短い間隔では繰り返さない）。
     */
    fun idleDelayMs(nowElapsedMs: Long, readingMeasuredAtElapsedMs: Long?, untilHeartbeatMs: Long): Long {
        val fallbackMs = untilHeartbeatMs.coerceIn(MOTION_STEP_MS, IDLE_FALLBACK_MS)
        if (readingMeasuredAtElapsedMs == null) return fallbackMs
        val untilStaleMs = readingMeasuredAtElapsedMs + MeasurementFreshness.HEART_RATE_MAX_AGE_MS + 1L - nowElapsedMs
        return untilStaleMs.coerceIn(1_000L, fallbackMs)
    }

    /** 前回の評価から今回までの間で、静止判定を遡って行う時刻（古い順、今回の時刻は含まない）。 */
    fun motionCatchUpPoints(lastEvaluationElapsedMs: Long, nowElapsedMs: Long): List<Long> {
        val gapMs = nowElapsedMs - lastEvaluationElapsedMs
        if (lastEvaluationElapsedMs <= 0L || gapMs !in 0L..MAX_CATCH_UP_GAP_MS) return emptyList()
        return generateSequence(lastEvaluationElapsedMs + MOTION_STEP_MS) { it + MOTION_STEP_MS }
            .takeWhile { it < nowElapsedMs }
            .toList()
    }
}
