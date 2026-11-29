package com.omamoripet.wear.sensor

/** Bounded accelerometer history shared by monitoring and one-minute calibration. */
internal class MotionSampleWindow(capacity: Int = 30) {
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

    @Synchronized
    fun variance(nowMs: Long, maxAgeMs: Long): Double? {
        var fresh = 0
        var mean = 0.0
        var sumOfSquares = 0.0
        for (i in 0 until count) {
            if (nowMs - times[i] !in 0..maxAgeMs) continue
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
