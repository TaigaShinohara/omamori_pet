package com.omamoripet.wear.sensor

/** Bounded accelerometer history shared by monitoring and one-minute calibration. */
internal class MotionSampleWindow(capacity: Int = 2_048) {
    private val times = LongArray(capacity)
    private val magnitudes = DoubleArray(capacity)
    private var count = 0
    private var next = 0

    @Synchronized
    fun record(elapsedMs: Long, magnitude: Double) {
        if (!magnitude.isFinite()) return
        times[next] = elapsedMs
        magnitudes[next] = magnitude
        next = (next + 1) % times.size
        if (count < times.size) count++
    }

    /** [nowMs] 以前 [maxAgeMs] 以内のサンプルのうち、新しい順に最大 [maxSamples] 件の分散。 */
    @Synchronized
    fun variance(nowMs: Long, maxAgeMs: Long, maxSamples: Int = 30): Double? {
        var fresh = 0
        var mean = 0.0
        var sumOfSquares = 0.0
        val size = times.size
        for (back in 1..count) {
            if (fresh >= maxSamples) break
            val i = (next - back + size) % size
            val age = nowMs - times[i]
            if (age < 0L) continue
            // サンプルは時系列順に記録されるため、maxAgeMs を超えたらそれより古い要素は全て範囲外
            if (age > maxAgeMs) break
            fresh++
            val delta = magnitudes[i] - mean
            mean += delta / fresh
            sumOfSquares += delta * (magnitudes[i] - mean)
        }
        return if (fresh >= 4) sumOfSquares / fresh else null
    }

    @Synchronized
    fun clear() {
        next = 0
        count = 0
    }
}
