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

    private fun triggerLimit() {
        assertTrue(tick(0))
        repeat(20) { assertTrue(tick(17)) }
        repeat(4) { assertTrue(tick(33)) }
    }

    @Test
    fun slightlyEarlyTicksDoNotCostAnExtraFrame() {
        triggerLimit()
        repeat(10) {
            assertFalse(tick(15))
            assertTrue(tick(16))
        }
    }

    @Test
    fun lateCallbacksAreNotThrottledTwice() {
        triggerLimit()
        for (gap in listOf(26L, 27L, 28L, 27L, 45L)) {
            assertTrue(tick(gap))
        }
        assertFalse(tick(16))
        assertTrue(tick(17))
    }

    @Test
    fun highRefreshRateStillGroupsNormalCallbacks() {
        triggerLimit()
        repeat(2) { assertFalse(tick(11)) }
        assertTrue(tick(11))
        repeat(3) { assertFalse(tick(9)) }
        assertTrue(tick(9))
    }

    @Test
    fun stableCallbacksRestoreFullRateWithinTheSameCycle() {
        triggerLimit()
        repeat(23) {
            assertFalse(tick(16))
            assertTrue(tick(16))
        }
        repeat(12) { assertTrue(tick(16)) }
    }

    @Test
    fun stallsAndHoldsDoNotCountTowardsRecovery() {
        triggerLimit()
        for (pause in listOf(34L, 2_000L)) {
            repeat(20) {
                assertFalse(tick(16))
                assertTrue(tick(16))
            }
            assertTrue(tick(pause, changed = pause == 2_000L))
        }
        assertFalse(tick(16))
    }

    @Test
    fun phaseBoundariesDrawImmediatelyAndNextCycleResetsTheLimit() {
        triggerLimit()
        assertFalse(tick(16))
        assertTrue(tick(17))
        assertTrue(tick(16, changed = true))
        assertFalse(tick(16))
        assertTrue(tick(1, cycle = 2, changed = true))
        repeat(24) { assertTrue(tick(8, cycle = 2)) }
    }
}
