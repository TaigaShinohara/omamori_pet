package com.omamoripet.shared.domain

object MeasurementFreshness {
    const val HEART_RATE_MAX_AGE_MS = 30_000L
    /**
     * 文字盤とタイルが、装着中に最後に測れた値を出し続ける時間。
     * 画面を開いていない間の心拍は数分おきにまとめて届くため、[HEART_RATE_MAX_AGE_MS] では届くたびに消えてしまう。
     * 通知の判定には使わない。
     */
    const val GLANCE_HOLD_MS = 600_000L
    /** watch の画面オフ中 heartbeat（180秒）に、判定周期と配送の遅れを見込んだ余裕を足した値。 */
    const val WATCH_STATE_MAX_AGE_MS = 240_000L
    const val HEALTH_CONNECT_MAX_AGE_MS = 14 * 24 * 60 * 60_000L

    /** watch と phone の時計のずれとして許す幅。 */
    const val DEVICE_CLOCK_TOLERANCE_MS = 60_000L

    fun isFresh(timestampMs: Long?, nowMs: Long, maxAgeMs: Long): Boolean =
        timestampMs != null && timestampMs >= 0L && (nowMs - timestampMs) in 0L..maxAgeMs

    /** [timestampMs] が相手の端末の時計で打たれた場合の鮮度。ずれは前後どちらにも許す。 */
    fun isFreshAcrossDevices(
        timestampMs: Long?,
        nowMs: Long,
        maxAgeMs: Long,
        toleranceMs: Long = DEVICE_CLOCK_TOLERANCE_MS
    ): Boolean = timestampMs != null && timestampMs >= 0L &&
        (nowMs - timestampMs) in -toleranceMs..(maxAgeMs + toleranceMs)
}

data class HeartRateReading(val bpm: Int, val measuredAtElapsedMs: Long)

/** Uses sensor timestamps, so a delayed batch or a repeated tick cannot renew a reading. */
class FreshHeartRateTracker(
    private val maxPendingReadings: Int = 120
) {
    private var latest: HeartRateReading? = null
    private var lastLearnedAtElapsedMs: Long? = null
    private val pending = ArrayDeque<HeartRateReading>()

    @Synchronized
    fun record(bpm: Int, measuredAtElapsedMs: Long) {
        if (bpm !in 35..220 || measuredAtElapsedMs < 0L) return
        if (latest?.let { measuredAtElapsedMs <= it.measuredAtElapsedMs } == true) return
        val reading = HeartRateReading(bpm, measuredAtElapsedMs)
        latest = reading
        if (pending.size >= maxPendingReadings) pending.removeFirst()
        pending.addLast(reading)
    }

    /**
     * 前回の呼び出し以降に記録した実測サンプルを古い順にすべて返す。
     * passive でまとめて届いた分も1件ずつ継続判定に使えるようにする。
     */
    @Synchronized
    fun drainNew(): List<HeartRateReading> = pending.toList().also { pending.clear() }

    @Synchronized
    fun current(nowElapsedMs: Long): HeartRateReading? = latest?.takeIf {
        MeasurementFreshness.isFresh(it.measuredAtElapsedMs, nowElapsedMs, MeasurementFreshness.HEART_RATE_MAX_AGE_MS)
    }

    @Synchronized
    fun takeForLearning(nowElapsedMs: Long, minIntervalMs: Long = 0L): HeartRateReading? {
        val reading = current(nowElapsedMs) ?: return null
        val lastLearned = lastLearnedAtElapsedMs
        if (reading.measuredAtElapsedMs == lastLearned) return null
        if (lastLearned != null && reading.measuredAtElapsedMs > lastLearned &&
            reading.measuredAtElapsedMs - lastLearned < minIntervalMs
        ) return null
        lastLearnedAtElapsedMs = reading.measuredAtElapsedMs
        return reading
    }

    @Synchronized
    fun clear() {
        latest = null
        pending.clear()
    }
}
