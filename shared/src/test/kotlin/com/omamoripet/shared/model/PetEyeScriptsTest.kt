package com.omamoripet.shared.model

import com.omamoripet.shared.model.PetEyeScripts.withDwellScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PetEyeScriptsTest {

    private val allStates: List<PetVisualState> = PetBodyTone.entries.flatMap { tone ->
        PetExpressionMode.entries.map { mode -> PetVisualState(tone, mode) }
    }

    @Test
    fun `every non-breathing state has a loop with positive hold times`() {
        for (state in allStates) {
            val loop = PetEyeScripts.loopFor(state, feeling = null)
            if (state.mode == PetExpressionMode.BREATHING) {
                assertTrue("breathing is interpolated, not looped: $state", loop.isEmpty())
            } else {
                assertTrue("loop must not be empty: $state", loop.isNotEmpty())
                assertTrue("hold must be positive: $state", loop.all { it.holdMs > 0L })
            }
        }
    }

    @Test
    fun `a recorded feeling takes priority over the mode unless breathing`() {
        val calmGreen = PetVisualState(PetBodyTone.GREEN, PetExpressionMode.CALM)
        val breathing = PetVisualState(PetBodyTone.GREEN, PetExpressionMode.BREATHING)
        for (feeling in Feeling.entries) {
            assertEquals(PetEyeScripts.feeling(feeling), PetEyeScripts.loopFor(calmGreen, feeling))
            assertTrue(PetEyeScripts.loopFor(breathing, feeling).isEmpty())
        }
    }

    @Test
    fun `every loop contains at least one blink so the face never looks frozen`() {
        val loops = listOf(PetEyeScripts.CALM, PetEyeScripts.SLEEPING) +
            PetBodyTone.entries.map { PetEyeScripts.elevated(it) } +
            Feeling.entries.map { PetEyeScripts.feeling(it) }
        for (loop in loops) {
            val blinkOrNarrow = loop.any { it.pose.leftHeightScale <= 0.3f || it.pose.rightHeightScale <= 0.3f }
            assertTrue("loop needs a blink or a narrowed-eye frame: $loop", blinkOrNarrow)
        }
    }

    @Test
    fun `dwell scale lengthens dwell frames but keeps blinks short`() {
        val scaled = PetEyeScripts.CALM.withDwellScale(PetEyeScripts.WEAR_DWELL_SCALE)
        assertEquals(PetEyeScripts.CALM.size, scaled.size)
        PetEyeScripts.CALM.zip(scaled).forEach { (original, result) ->
            assertEquals(original.pose, result.pose)
            if (original.holdMs <= PetEyeScripts.BLINK_MAX_HOLD_MS) {
                assertEquals(original.holdMs, result.holdMs)
            } else {
                assertEquals((original.holdMs * PetEyeScripts.WEAR_DWELL_SCALE).toLong(), result.holdMs)
            }
        }
        assertEquals(PetEyeScripts.CALM, PetEyeScripts.CALM.withDwellScale(1f))
    }

    @Test
    fun `static poses stay within the drawable range`() {
        val poses = allStates.map { PetEyeScripts.staticPose(it, null) } +
            Feeling.entries.map { PetEyeScripts.staticPose(PetVisualState(PetBodyTone.GREEN, PetExpressionMode.CALM), it) }
        for (pose in poses) {
            assertTrue(pose.gazeX in -1f..1f && pose.gazeY in -1f..1f)
            assertTrue(pose.leftHeightScale > 0f && pose.rightHeightScale > 0f && pose.widthScale > 0f)
            assertTrue(pose.cornerFactor in 0f..0.5f)
        }
    }

    @Test
    fun `breathing interpolation is monotonic between exhaled and inhaled`() {
        assertTrue(PetBreathingEye.heightScale(0f) < PetBreathingEye.heightScale(1f))
        assertTrue(PetBreathingEye.widthScale(0f) > PetBreathingEye.widthScale(1f))
        assertTrue(PetBreathingEye.bodyScale(0f) < PetBreathingEye.bodyScale(1f))
        assertTrue(PetBreathingEye.haloScale(0f) < PetBreathingEye.haloScale(1f))
        assertEquals(1f, PetBreathingEye.haloScale(0.4545f), 0.01f)
        assertTrue(PetBreathingEye.cornerFactor(1f) in 0f..0.5f)
    }
}
