package com.omamoripet.wear.sensor

import org.junit.Assert.assertEquals
import org.junit.Test

class StepWindowTest {
    @Test
    fun `only steps inside the window are counted`() {
        val window = StepWindow(capacity = 8)
        (1L..6L).forEach { window.record(it * 10_000L) }
        assertEquals(3, window.stepsWithin(60_000L, 30_000L))
        // 遡って判定するときは、その時刻より後の歩数を数えない
        assertEquals(3, window.stepsWithin(40_000L, 30_000L))
        (7L..20L).forEach { window.record(it * 10_000L) }
        assertEquals(8, window.stepsWithin(200_000L, 1_000_000L))
        window.clear()
        assertEquals(0, window.stepsWithin(200_000L, 1_000_000L))
    }
}
