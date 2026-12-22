package com.omamoripet.shared.domain

import com.omamoripet.shared.model.AlertPreferences
import com.omamoripet.shared.model.BaselineSource
import com.omamoripet.shared.sync.OmamoriJson
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** ウォッチで学習する「いつもの心拍」が、低すぎる初期値や緊張の続きで動かなくならないことを確かめる。 */
class RestingBaselineLearnerTest {

    private fun learner() = RestingBaselineLearner(zone = { ZoneOffset.UTC })

    private fun at(day: Long, minute: Long = 12 * 60L): Long = day * DAY_MS + minute * 60_000L

    /** [day] の日に、静止時の心拍 [bpm] を [count] 件（1 分おき）学習させる。 */
    private fun RestingBaselineLearner.learnDay(day: Long, bpm: Int, count: Int = 60) {
        repeat(count) { recordStillSample(bpm, at(day, 9 * 60L + it)) }
    }

    @Test
    fun `a resting heart rate above the default is learned`() {
        // 以前は「基準+7 未満」しか学習せず、初期値 65 のまま静止時 72 以上の人は抜け出せなかった
        val learner = learner()
        repeat(4) { learner.recordStillSample(75, at(100, 600L + it)) }
        assertEquals(BaselineSource.DEFAULT_FALLBACK, learner.resolveBaseline(at(100)).source)
        learner.recordStillSample(75, at(100, 604L))
        assertEquals(ResolvedBaseline(75, BaselineSource.WATCH_LEARNED), learner.resolveBaseline(at(100)))
    }

    @Test
    fun `a slow rise within the day does not drag the baseline along`() {
        val learner = learner()
        (93L..99L).forEach { learner.learnDay(it, 65) }
        assertEquals(65, learner.resolveBaseline(at(100)).bpm)
        // 今日、4 時間かけて 65 から 88 まで上がる（以前は基準が 84 まで追いかけ、差が最大 +5 だった）
        for (minute in 0 until 240) learner.recordStillSample(65 + minute / 10, at(100, 9 * 60L + minute))
        assertEquals(65, learner.resolveBaseline(at(100, 13 * 60L)).bpm)
    }

    @Test
    fun `a lasting change is followed within about a week`() {
        val learner = learner()
        (86L..99L).forEach { learner.learnDay(it, 65) }
        (100L..107L).forEach { learner.learnDay(it, 72) }
        assertEquals(65, learner.resolveBaseline(at(103)).bpm)
        assertEquals(72, learner.resolveBaseline(at(107)).bpm)
    }

    @Test
    fun `learned days take priority over Health Connect`() {
        // Health Connect の安静時心拍は睡眠中に近く低めなので、ウォッチの学習がない間の仮の基準にだけ使う
        val learner = learner()
        learner.updateHealthConnectBaseline(56, at(100))
        assertEquals(ResolvedBaseline(56, BaselineSource.HEALTH_CONNECT), learner.resolveBaseline(at(100)))
        learner.learnDay(100, 68, count = 5)
        assertEquals(ResolvedBaseline(68, BaselineSource.WATCH_LEARNED), learner.resolveBaseline(at(100)))
        assertEquals(56 to at(100), learner.healthConnectBaseline())
    }

    @Test
    fun `old days and thin days are not counted`() {
        val learner = learner()
        learner.learnDay(80, 90)
        assertEquals(BaselineSource.DEFAULT_FALLBACK, learner.resolveBaseline(at(100)).source)
        learner.learnDay(99, 95, count = RestingBaselineLearner.MIN_LEARNED_SAMPLES - 1)
        learner.learnDay(100, 66, count = RestingBaselineLearner.MIN_LEARNED_SAMPLES)
        assertEquals(66, learner.resolveBaseline(at(100)).bpm)
        assertEquals(listOf(99L, 100L), learner.snapshot().days.map { it.epochDay })
    }

    @Test
    fun `learned days survive a save and the old format is carried over`() {
        val learner = learner()
        (95L..100L).forEach { learner.learnDay(it, 60 + it.toInt() % 3) }
        val saved = OmamoriJson.encode(learner.snapshot())
        val restored = learner().apply {
            loadInitial(OmamoriJson.decodeOrNull<LearnedBaseline>(saved)!!, null)
        }
        assertEquals(learner.resolveBaseline(at(100)), restored.resolveBaseline(at(100)))

        val legacy = learner().apply { loadLegacySamples(listOf(60, 61, 62, 63, 64), at(100)) }
        assertEquals(ResolvedBaseline(61, BaselineSource.WATCH_LEARNED), legacy.resolveBaseline(at(100)))
    }

    @Test
    fun `night and quiet hours are not learned`() {
        val prefs = AlertPreferences(quietHoursEnabled = true, quietHoursStartHour = 13, quietHoursEndHour = 15)
        assertFalse(BaselineLearningHours.isLearningHour(3, prefs))
        assertFalse(BaselineLearningHours.isLearningHour(23, prefs))
        assertFalse(BaselineLearningHours.isLearningHour(14, prefs))
        assertTrue(BaselineLearningHours.isLearningHour(7, prefs))
        assertTrue(BaselineLearningHours.isLearningHour(12, prefs))
        assertTrue(BaselineLearningHours.isLearningHour(14, prefs.copy(quietHoursEnabled = false)))
        assertFalse(BaselineLearningHours.isLearningHour(2, prefs.copy(quietHoursEnabled = false)))
    }

    private companion object {
        const val DAY_MS = 86_400_000L
    }

    @Test
    fun `the provisional baseline moves toward the wearer with every reading`() {
        val learner = learner()
        val seen = (0 until 5).map { minute ->
            learner.recordStillSample(75, at(100, 600L + minute))
            learner.resolveBaseline(at(100)).bpm
        }
        assertEquals(listOf(67, 69, 71, 73, 75), seen)
    }
}
