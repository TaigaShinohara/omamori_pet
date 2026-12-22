package com.omamoripet.wear.sensor

/** 直近の歩いた時刻だけを持ち、短い時間の歩数を数える。 */
internal class StepWindow(capacity: Int = 256) {
    private val times = LongArray(capacity)
    private var count = 0
    private var next = 0

    @Synchronized
    fun record(elapsedMs: Long) {
        times[next] = elapsedMs
        next = (next + 1) % times.size
        if (count < times.size) count++
    }

    /** [nowMs] までの [windowMs] の歩数。 */
    @Synchronized
    fun stepsWithin(nowMs: Long, windowMs: Long): Int =
        (0 until count).count { nowMs - times[it] in 0L until windowMs }

    @Synchronized
    fun clear() {
        count = 0
        next = 0
    }
}
