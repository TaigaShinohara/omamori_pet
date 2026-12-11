package com.omamoripet.shared.model

import com.omamoripet.shared.model.PetEyeScripts.withDwellScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PetEyeScriptsTest {

    private val allStates: List<PetVisualState> = PetBodyTone.entries.flatMap { tone ->
        PetExpressionMode.entries.map { mode -> PetVisualState(tone, mode) }
    }

    @Test
    fun `every non-breathing state has a loop with positive hold times`() {
        for (state in allStates) {
            val loop = PetEyeScripts.frames(state, feeling = null, random = Random(1)).take(40).toList()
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
            val loop = PetEyeScripts.feeling(feeling)
            assertEquals(loop, PetEyeScripts.frames(calmGreen, feeling, Random(1)).take(loop.size).toList())
            assertTrue(PetEyeScripts.frames(breathing, feeling, Random(1)).none())
        }
    }

    @Test
    fun `every loop contains at least one blink so the face never looks frozen`() {
        val loops = listOf(PetEyeScripts.calmFrames(Random(3)).take(40).toList(), PetEyeScripts.SLEEPING) +
            PetBodyTone.entries.map { PetEyeScripts.elevated(it) } +
            Feeling.entries.map { PetEyeScripts.feeling(it) }
        for (loop in loops) {
            val blinkOrNarrow = loop.any { it.pose.leftHeightScale <= 0.3f || it.pose.rightHeightScale <= 0.3f }
            assertTrue("loop needs a blink or a narrowed-eye frame: $loop", blinkOrNarrow)
        }
    }

    @Test
    fun `dwell scale lengthens dwell frames but keeps blinks short`() {
        val calm = PetEyeScripts.elevated(PetBodyTone.YELLOW)
        val scaled = calm.withDwellScale(PetEyeScripts.WEAR_DWELL_SCALE)
        assertEquals(calm.size, scaled.size)
        val yellow = PetVisualState(PetBodyTone.YELLOW, PetExpressionMode.ELEVATED)
        assertEquals(
            scaled,
            PetEyeScripts.frames(yellow, null, Random(5), PetEyeScripts.WEAR_DWELL_SCALE).take(scaled.size).toList()
        )
        calm.zip(scaled).forEach { (original, result) ->
            assertEquals(original.pose, result.pose)
            if (original.holdMs <= PetEyeScripts.BLINK_MAX_HOLD_MS) {
                assertEquals(original.holdMs, result.holdMs)
            } else {
                assertEquals((original.holdMs * PetEyeScripts.WEAR_DWELL_SCALE).toLong(), result.holdMs)
            }
        }
        assertEquals(calm, calm.withDwellScale(1f))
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

    @Test
    fun `wear stretches calm looks and blink gaps by the same factor`() {
        val scale = PetEyeScripts.WEAR_DWELL_SCALE
        val frames = PetEyeScripts.calmFrames(Random(9), scale).take(400).toList()
        var since = 0L
        var seen = 0
        var i = 0
        while (i < frames.size) {
            val f = frames[i]
            if (f.pose.leftHeightScale <= 0.15f && f.pose.rightHeightScale <= 0.15f) {
                assertEquals(PetEyeScripts.BLINK_MS, f.holdMs)
                if (seen > 0) {
                    assertTrue("gap $since", since >= (PetEyeScripts.BLINK_GAP_MIN_MS * scale).toLong() - 1)
                    assertTrue("gap $since", since <= ((PetEyeScripts.BLINK_GAP_MAX_MS + 480L) * scale).toLong() + 1)
                }
                seen++
                val double = i + 2 < frames.size && frames[i + 1].holdMs == PetEyeScripts.DOUBLE_BLINK_OPEN_MS
                i += if (double) 3 else 1
                since = 0L
                continue
            }
            since += f.holdMs
            i++
        }
        assertTrue(seen > 5)
    }
}
