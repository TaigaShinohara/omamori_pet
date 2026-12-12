package com.omamoripet.shared.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class PetBodyScriptsTest {

    private val allStates: List<PetVisualState> = PetBodyTone.entries.flatMap { tone ->
        PetExpressionMode.entries.map { mode -> PetVisualState(tone, mode) }
    }
    private val calmGreen = PetVisualState(PetBodyTone.GREEN, PetExpressionMode.CALM)
    private val eps = 1e-4f

    private fun scriptsWithFeelings(): List<Pair<String, PetBodyScript>> =
        allStates.map { "$it" to PetBodyScripts.scriptFor(it, null) } +
            Feeling.entries.map { "$it" to PetBodyScripts.scriptFor(calmGreen, it) }

    private fun PetBodyScript.frames() = intro + loop

    @Test
    fun `idle motion stays within the art direction limits`() {
        for ((name, script) in scriptsWithFeelings()) {
            val frames = script.frames()
            assertTrue("hold must be positive: $name", frames.all { it.holdMs > 0L })
            assertTrue("idle never bounces: $name", frames.none { it.ease == PetBodyEase.BOUNCY })
            val ys = frames.map { it.pose.offsetY }
            if (ys.isNotEmpty()) {
                assertTrue("up/down range: $name", ys.max() - ys.min() <= PetBodyScripts.MAX_IDLE_BOB + eps)
                assertTrue("never sinks deeper than the low feeling: $name", ys.max() <= PetBodyScripts.MAX_SINK + eps)
            }
            for (f in frames) {
                val p = f.pose
                assertTrue("shiver: $name", abs(p.offsetX) * 2 <= PetBodyScripts.MAX_SHIVER + eps)
                assertTrue("shake: $name", abs(p.tiltDeg) <= PetBodyScripts.MAX_IRRITATED_SHAKE_DEG + eps)
                assertTrue("shrink only: $name", p.scaleX <= 1f + eps && p.scaleY <= 1f + eps)
                assertTrue("shrink limit: $name", 1f - p.scaleX <= PetBodyScripts.MAX_SHRINK + eps)
                assertEquals("idle keeps the aura: $name", 1f, p.haloScale, eps)
            }
        }
    }

    @Test
    fun `calm bobs every three to five seconds and follows the gaze`() {
        val script = PetBodyScripts.scriptFor(calmGreen, null)
        assertTrue(script.followsGaze)
        assertTrue(script.intro.isEmpty())
        assertEquals(PetBodyPose.REST, script.loop.first().pose)
        assertTrue(script.loop.sumOf { it.holdMs } in 3_000L..5_000L)
        assertEquals(PetBodyScripts.MAX_GAZE_TILT_DEG, PetBodyScripts.gazeTiltDeg(1f), eps)
        assertEquals(-PetBodyScripts.MAX_GAZE_TILT_DEG, PetBodyScripts.gazeTiltDeg(-1f), eps)
        val defaultTilt = PetBodyScripts.gazeTiltDeg(PetEyeScripts.DEFAULT_POSE.gazeX)
        assertTrue("default gaze leans 2-3 degrees: $defaultTilt", defaultTilt in 2f..3f)
        // 視線に合わせて傾くのはおだやかだけ
        for ((name, s) in scriptsWithFeelings()) {
            if (name != "$calmGreen") {
                val isCalmMode = name.contains("mode=CALM") && !name.contains("DATA_MISSING")
                assertEquals(name, isCalmMode, s.followsGaze)
            }
        }
    }

    @Test
    fun `each mood moves in its own direction`() {
        fun loopOf(feeling: Feeling) = PetBodyScripts.scriptFor(calmGreen, feeling).frames()
        assertTrue(loopOf(Feeling.LOW).all { it.pose.offsetY > 0f })
        assertEquals(PetBodyScripts.MAX_SINK, loopOf(Feeling.LOW).maxOf { it.pose.offsetY }, eps)
        assertEquals(1f - PetBodyScripts.MAX_SHRINK, loopOf(Feeling.ANXIOUS).minOf { it.pose.scaleX }, eps)
        val irritated = PetBodyScripts.scriptFor(calmGreen, Feeling.IRRITATED)
        assertTrue("irritated shakes once then stops", irritated.loop.isEmpty())
        assertEquals(PetBodyPose.REST, irritated.intro.last().pose)
        assertTrue(irritated.intro.sumOf { it.holdMs } <= 600L)
        val good = loopOf(Feeling.GOOD)
        assertTrue(good.any { it.pose.offsetY != 0f })
        val yellow = PetBodyScripts.scriptFor(PetVisualState(PetBodyTone.YELLOW, PetExpressionMode.ELEVATED), null)
        assertTrue(yellow.loop.any { it.pose.offsetX != 0f })
        for (tone in listOf(PetBodyTone.RED, PetBodyTone.PURPLE)) {
            val s = PetBodyScripts.scriptFor(PetVisualState(tone, PetExpressionMode.ELEVATED), null)
            assertEquals(1f - PetBodyScripts.MAX_SHRINK, s.frames().minOf { it.pose.scaleX }, eps)
        }
        val sleepy = PetBodyScripts.scriptFor(PetVisualState(PetBodyTone.DATA_MISSING, PetExpressionMode.SLEEPING), null)
        val ys = sleepy.loop.map { it.pose.offsetY }
        assertEquals(PetBodyScripts.MAX_SLEEPY_BOB, ys.max() - ys.min(), eps)
    }

    @Test
    fun `breathing body is driven by the breath, not a script`() {
        for (tone in PetBodyTone.entries) {
            val s = PetBodyScripts.scriptFor(PetVisualState(tone, PetExpressionMode.BREATHING), Feeling.LOW)
            assertTrue(s.frames().isEmpty())
        }
        assertTrue(PetBodyScripts.breathOffsetY(1f) < 0f)
        assertTrue(PetBodyScripts.breathOffsetY(0f) > 0f)
        assertEquals(0f, PetBodyScripts.breathOffsetY(0.5f), eps)
        assertEquals(
            PetBodyScripts.BREATH_LIFT,
            PetBodyScripts.breathOffsetY(0f) - PetBodyScripts.breathOffsetY(1f),
            eps
        )
    }

    @Test
    fun `first tap squashes and stretches within limits and returns to rest`() {
        val tap = PetBodyScripts.tapReaction(1)
        assertEquals(PetBodyScripts.TAP_DURATION_MS, tap.sumOf { it.holdMs })
        assertEquals(PetBodyPose.REST, tap.last().pose)
        assertTrue(tap.any { it.pose.scaleX > 1f && it.pose.scaleY < 1f })
        assertTrue(tap.any { it.pose.scaleX < 1f && it.pose.scaleY > 1f })
        assertTrue(tap.any { it.pose.haloScale > 1f })
        for (f in tap) {
            assertTrue(abs(f.pose.scaleX - 1f) <= PetBodyScripts.MAX_TAP_STRETCH + eps)
            assertTrue(abs(f.pose.scaleY - 1f) <= PetBodyScripts.MAX_TAP_STRETCH + eps)
        }
        assertTrue(PetBodyScripts.tapWinks(1))
    }

    @Test
    fun `repeated taps sway and then quiet down`() {
        for (streak in PetBodyScripts.TAP_STREAK_SWAY_FROM until PetBodyScripts.TAP_STREAK_QUIET_FROM) {
            val sway = PetBodyScripts.tapReaction(streak)
            assertEquals(PetBodyScripts.TAP_SWAY_DEG, sway.maxOf { abs(it.pose.tiltDeg) }, eps)
            assertTrue(PetBodyScripts.tapWinks(streak))
        }
        val first = PetBodyScripts.tapReaction(1)
        for (streak in PetBodyScripts.TAP_STREAK_QUIET_FROM..8) {
            val quiet = PetBodyScripts.tapReaction(streak)
            assertFalse(PetBodyScripts.tapWinks(streak))
            assertTrue(quiet.none { it.ease == PetBodyEase.BOUNCY })
            assertTrue(quiet.all { it.pose.haloScale == 1f && it.pose.tiltDeg == 0f })
            val strength = quiet.maxOf { abs(it.pose.scaleX - 1f) }
            assertTrue(strength < first.maxOf { abs(it.pose.scaleX - 1f) })
            assertEquals(PetBodyPose.REST, quiet.last().pose)
        }
        assertNull(PetEyeScripts.reactionEye(PetReaction.TAP, PetBodyScripts.TAP_STREAK_QUIET_FROM, isBreathing = false))
    }

    @Test
    fun `tap streak counts quick taps and resets after a pause`() {
        val streak = PetTapStreak()
        assertEquals(0, streak.count)
        assertEquals(1, streak.register(1_000L))
        assertEquals(2, streak.register(1_400L))
        assertEquals(3, streak.register(1_400L + PetBodyScripts.TAP_STREAK_WINDOW_MS))
        assertEquals(1, streak.register(1_401L + 2 * PetBodyScripts.TAP_STREAK_WINDOW_MS + 1))
    }

    @Test
    fun `celebration hops twice and settles in one point two seconds`() {
        val c = PetBodyScripts.CELEBRATE
        assertEquals(PetBodyScripts.CELEBRATE_DURATION_MS, c.sumOf { it.holdMs })
        assertEquals(PetBodyPose.REST, c.last().pose)
        val hops = c.count { it.pose.offsetY < 0f }
        assertEquals(2, hops)
        // ばねの行き過ぎを含めても跳ねは上限 6% に収まる
        assertTrue(PetBodyScripts.celebratePeakWithOvershoot() <= PetBodyScripts.CELEBRATE_HOP)
        assertEquals(-PetBodyScripts.CELEBRATE_HOP_TARGET, c.minOf { it.pose.offsetY }, eps)
        assertTrue(c.count { it.pose.haloScale > 1.06f } == 1)
        for (f in c) {
            assertTrue(abs(f.pose.scaleX - 1f) <= PetBodyScripts.MAX_TAP_STRETCH + eps)
            assertTrue(abs(f.pose.scaleY - 1f) <= PetBodyScripts.MAX_TAP_STRETCH + eps)
        }
        val smile = PetEyeScripts.reactionEye(PetReaction.CELEBRATE, 0, isBreathing = false)
        assertEquals(PetEyeScripts.SMILE_POSE, smile?.pose)
        assertEquals(PetBodyScripts.CELEBRATE_DURATION_MS, smile?.holdMs)
        assertNull(PetEyeScripts.reactionEye(PetReaction.CELEBRATE, 0, isBreathing = true))
    }

    @Test
    fun `celebration is softened to half when the heart rate is high`() {
        val soft = PetBodyScripts.CELEBRATE_SOFT
        val full = PetBodyScripts.CELEBRATE
        assertEquals(full.size, soft.size)
        assertEquals(PetBodyScripts.CELEBRATE_DURATION_MS, soft.sumOf { it.holdMs })
        assertEquals(2, soft.count { it.pose.offsetY < 0f })
        assertEquals(full.minOf { it.pose.offsetY } * PetBodyScripts.CELEBRATE_SOFT_SCALE, soft.minOf { it.pose.offsetY }, eps)
        // オーラと長さはそのまま、伸縮だけ半分
        full.zip(soft).forEach { (f, s) ->
            assertEquals(f.pose.haloScale, s.pose.haloScale, eps)
            assertEquals(f.holdMs, s.holdMs)
            assertEquals((f.pose.scaleX - 1f) * PetBodyScripts.CELEBRATE_SOFT_SCALE, s.pose.scaleX - 1f, eps)
        }
        assertEquals(soft, PetBodyScripts.celebrateFor(PetBodyTone.RED))
        assertEquals(soft, PetBodyScripts.celebrateFor(PetBodyTone.PURPLE))
        assertEquals(full, PetBodyScripts.celebrateFor(PetBodyTone.GREEN))
        assertEquals(full, PetBodyScripts.celebrateFor(PetBodyTone.YELLOW))
        assertEquals(full, PetBodyScripts.celebrateFor(PetBodyTone.DATA_MISSING))
        assertEquals(soft, PetBodyScripts.reaction(PetReaction.CELEBRATE, 0, PetBodyTone.RED))
    }

    @Test
    fun `wear dwell scale stretches only the long holds`() {
        val s = PetBodyScripts.scriptFor(PetVisualState(PetBodyTone.YELLOW, PetExpressionMode.ELEVATED), null)
        val scaled = s.withDwellScale(PetEyeScripts.WEAR_DWELL_SCALE)
        s.loop.zip(scaled.loop).forEach { (a, b) ->
            assertEquals(a.pose, b.pose)
            if (a.holdMs <= PetEyeScripts.BLINK_MAX_HOLD_MS) assertEquals(a.holdMs, b.holdMs)
            else assertEquals((a.holdMs * PetEyeScripts.WEAR_DWELL_SCALE).toLong(), b.holdMs)
        }
        assertEquals(s, s.withDwellScale(1f))
    }

    @Test
    fun `calm blinks at irregular two to five second gaps and sometimes twice`() {
        var doubles = 0
        val gaps = mutableSetOf<Long>()
        for (seed in 1..30) {
            val frames = PetEyeScripts.calmFrames(Random(seed)).take(300).toList()
            var sinceBlink = 0L
            var first = true
            var i = 0
            while (i < frames.size) {
                val f = frames[i]
                val closed = f.pose.leftHeightScale <= 0.15f && f.pose.rightHeightScale <= 0.15f
                if (closed) {
                    if (!first) {
                        assertTrue("gap $sinceBlink", sinceBlink >= PetEyeScripts.BLINK_GAP_MIN_MS)
                        // 片目ウインクの最中は割り込まないので、その分だけ遅れうる
                        assertTrue("gap $sinceBlink", sinceBlink <= PetEyeScripts.BLINK_GAP_MAX_MS + 480L)
                        gaps += sinceBlink
                    } else {
                        assertTrue(sinceBlink in PetEyeScripts.BLINK_GAP_MIN_MS..PetEyeScripts.BLINK_GAP_MAX_MS + 480L)
                    }
                    first = false
                    assertEquals(PetEyeScripts.BLINK_MS, f.holdMs)
                    // 2 回連続
                    if (i + 2 < frames.size && frames[i + 1].holdMs == PetEyeScripts.DOUBLE_BLINK_OPEN_MS &&
                        frames[i + 2].pose.leftHeightScale <= 0.15f
                    ) {
                        doubles++
                        i += 3
                    } else {
                        i += 1
                    }
                    sinceBlink = 0L
                    continue
                }
                assertTrue(f.holdMs > 0L)
                sinceBlink += f.holdMs
                i++
            }
        }
        assertTrue("double blinks happen sometimes: $doubles", doubles > 0)
        assertTrue("intervals vary: $gaps", gaps.size > 10)
        assertEquals(PetEyeScripts.DEFAULT_POSE, PetEyeScripts.calmFrames(Random(1)).first().pose)
    }

    @Test
    fun `gaze tilt and tap sway never exceed the sway limit together`() {
        for (gaze in listOf(-1f, -0.34f, 0f, 0.34f, 1f)) {
            for (sway in listOf(-PetBodyScripts.TAP_SWAY_DEG, 0f, PetBodyScripts.TAP_SWAY_DEG)) {
                for (w in listOf(0f, 0.5f, 1f, 2f)) {
                    val t = PetBodyScripts.totalTiltDeg(sway, gaze, w)
                    assertTrue("tilt $t", abs(t) <= PetBodyScripts.TAP_SWAY_DEG + eps)
                }
            }
        }
        assertEquals(0f, PetBodyScripts.totalTiltDeg(0f, 0.34f, 0f), eps)
        assertEquals(PetBodyScripts.gazeTiltDeg(0.34f), PetBodyScripts.totalTiltDeg(0f, 0.34f, 1f), eps)
    }
}
