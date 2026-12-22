package com.omamoripet.shared.domain

import com.omamoripet.shared.model.ActivityLevel
import com.omamoripet.shared.sync.OmamoriJson
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivityLevelTrackerTest {
    private val tracker = ActivityLevelTracker()

    private fun at(
        second: Long, variance: Double? = 0.1, steps: Int? = 0, still: Boolean = false, bpm: Int? = 110
    ) = tracker.record(second * 1_000, variance, steps, still, bpm, lightBaselineBpm = 75)

    @Test
    fun `small wrist movements keep the state judgeable`() {
        // 机仕事のように手首が動き続けても、数え直しにならない
        for (second in 0L..600L step 15) {
            assertEquals(ActivityLevel.LIGHT, at(second, variance = if (second % 30 == 0L) 1.5 else 0.1, steps = 3))
        }
        assertEquals(0L, tracker.judgeableSinceMs)
        assertEquals(ActivityLevel.STILL, at(615, still = true))
        assertEquals(0L, tracker.judgeableSinceMs)
    }

    @Test
    fun `walking is found by steps even when the arm barely swings`() {
        assertEquals(ActivityLevel.LIGHT, at(0))
        assertEquals(ActivityLevel.ACTIVE, at(15, variance = 0.3, steps = 25))
        assertNull(tracker.judgeableSinceMs)
        assertEquals(ActivityLevel.ACTIVE, at(30, variance = 9.0, steps = 0))
    }

    @Test
    fun `without a step sensor walking is found by the acceleration alone`() {
        assertEquals(ActivityLevel.LIGHT, at(0, variance = 1.5, steps = null))
        assertEquals(ActivityLevel.ACTIVE, at(15, variance = 3.0, steps = null))
    }

    @Test
    fun `recovery ends early once the heart rate settles`() {
        at(0, steps = 40)
        at(120, steps = 40)
        assertEquals(ActivityLevel.RECOVERING, at(135, bpm = 80)) // まだ 15 秒
        assertEquals(ActivityLevel.RECOVERING, at(150, bpm = 95))
        assertEquals(ActivityLevel.LIGHT, at(165, bpm = 84))
        assertEquals(165_000L, tracker.judgeableSinceMs)
    }

    @Test
    fun `a heart rate that stays high is judged after a wait matched to the exercise`() {
        at(0, steps = 40)
        at(60, steps = 40)
        assertEquals(ActivityLevel.RECOVERING, at(225))
        assertEquals(ActivityLevel.LIGHT, at(240))

        // 8 分動いたら 8 分待つ
        for (second in 300L..780L step 60) at(second, steps = 60)
        assertEquals(ActivityLevel.RECOVERING, at(1_020))
        assertEquals(ActivityLevel.RECOVERING, at(1_245))
        assertEquals(ActivityLevel.LIGHT, at(1_260))
    }

    @Test
    fun `a short missing sample keeps the level and a long gap starts over`() {
        at(0, steps = 40)
        assertEquals(ActivityLevel.ACTIVE, at(15, variance = null))
        assertNull(at(400, variance = null))
        assertEquals(ActivityLevel.LIGHT, at(415))
    }

    private fun learner() = LightActivityBaselineLearner { ZoneOffset.UTC }

    @Test
    fun `the light baseline starts provisional and gets closer with every reading`() {
        val learner = learner()
        val now = 100 * 86_400_000L
        assertEquals(75, learner.resolve(65, now))
        var previous = 75
        repeat(120) { minute ->
            learner.record(90, now + minute * 60_000L)
            val next = learner.resolve(65, now)
            assertTrue(next in previous..90)
            previous = next
            if (minute == 14) assertEquals(83, next) // 15 件で半々
        }
        assertTrue(previous >= 88)
    }

    @Test
    fun `one tense day barely moves the light baseline and it never leaves the resting range`() {
        val learner = learner()
        val day = 86_400_000L
        for (d in 95L..99L) repeat(60) { learner.record(76, d * day + it * 60_000L) }
        repeat(60) { learner.record(100, 100 * day + it * 60_000L) }
        assertEquals(76, learner.resolve(65, 100 * day))
        val high = learner().apply { repeat(500) { record(130, 100 * day) } }
        assertEquals(95, high.resolve(65, 100 * day))
    }

    @Test
    fun `light readings survive a save and an older save has none`() {
        val now = 100 * 86_400_000L
        val learner = learner().apply { repeat(20) { record(88, now) } }
        val saved = OmamoriJson.encode(LearnedBaseline(lightDays = learner.snapshot()))
        val restored = learner().apply { load(OmamoriJson.decodeOrNull<LearnedBaseline>(saved)!!.lightDays) }
        assertEquals(learner.resolve(65, now), restored.resolve(65, now))
        assertEquals(emptyList<LearnedDay>(), OmamoriJson.decodeOrNull<LearnedBaseline>("""{"days":[]}""")!!.lightDays)
    }
}
