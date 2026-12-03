package com.omamoripet.wear.sensor

import kotlin.math.abs

/**
 * 起動からの経過時間で打たれたセンサー時刻を壁時計へ換算する差分。
 * 時刻補正には追従し、読み取りの揺れでは同じサンプルの時刻が変わらないようにする。
 */
internal class BootClockOffset(
    private val wallMs: () -> Long,
    private val elapsedMs: () -> Long
) {
    private var offset = wallMs() - elapsedMs()

    @Synchronized
    fun toEpochMs(sampleElapsedMs: Long): Long {
        val current = wallMs() - elapsedMs()
        if (abs(current - offset) > JITTER_MS) offset = current
        return offset + sampleElapsedMs
    }

    private companion object {
        const val JITTER_MS = 1_000L
    }
}
