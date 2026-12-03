package com.omamoripet.wear.sensor

import org.junit.Assert.assertEquals
import org.junit.Test

class BootClockOffsetTest {
    @Test
    fun `follows wall clock corrections but ignores read jitter`() {
        var wall = 100_000L
        val clock = BootClockOffset({ wall }, { 10_000L })
        assertEquals(95_000L, clock.toEpochMs(5_000L))
        wall += 500L
        assertEquals(95_000L, clock.toEpochMs(5_000L))
        wall += 60_000L
        assertEquals(155_500L, clock.toEpochMs(5_000L))
    }
}
