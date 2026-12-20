package com.omamoripet.mobile.ui.screens

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BreathFramePacerTest {
    private val pacer = BreathFramePacer()
    private var now = 0L

    private fun tick(ms: Long, cycle: Int = 1, changed: Boolean = false): Boolean {
        now += ms * 1_000_000
        return pacer.shouldDraw(now, cycle, changed)
    }

    @Test
    fun smoothFramesAndIsolatedStallsKeepFullRate() {
        assertTrue(tick(0))
        repeat(3) { assertTrue(tick(34)) }
        assertTrue(tick(2_000, changed = true))
        repeat(50) { assertTrue(tick(16)) }
    }

    @Test
    fun sustainedDelaysPaceOnlyUntilNextCycle() {
        assertTrue(tick(0))
        repeat(20) { assertTrue(tick(17)) }
        repeat(4) { assertTrue(tick(33)) }
        assertFalse(tick(16))
        assertTrue(tick(17))
        assertTrue(tick(16, changed = true))
        assertFalse(tick(16))
        assertTrue(tick(1, cycle = 2, changed = true))
        repeat(24) { assertTrue(tick(8, cycle = 2)) }
    }
}
