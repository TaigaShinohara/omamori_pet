package com.omamoripet.shared.domain

import com.omamoripet.shared.model.ReserveLevel
import org.junit.Assert.assertEquals
import org.junit.Test

/** ダミーの日々で、記録と合うサイン・合わないサインの扱いを確かめる。 */
class ReserveReviewTest {

    /** サインのある日 [withDays] 日（うち [withHard] 日がしんどい）と、ない日を作る。 */
    private fun days(withDays: Int, withHard: Int, withoutDays: Int, withoutHard: Int): List<SignalDay> {
        fun day(present: Boolean, hard: Boolean) = SignalDay(
            measured = setOf(ReserveSignal.SLEEP),
            present = if (present) setOf(ReserveSignal.SLEEP) else emptySet(),
            hardFeeling = hard
        )
        return List(withDays) { day(true, it < withHard) } + List(withoutDays) { day(false, it < withoutHard) }
    }

    private fun sleepVerdict(days: List<SignalDay>) =
        ReserveReviewRules.review(days).first { it.signal == ReserveSignal.SLEEP }.verdict

    @Test
    fun needsEnoughDaysInBothGroups() {
        assertEquals(SignalVerdict.NOT_ENOUGH, sleepVerdict(days(6, 6, 7, 0)))
        assertEquals(SignalVerdict.NOT_ENOUGH, sleepVerdict(days(4, 4, 30, 0)))
        assertEquals(SignalVerdict.NOT_ENOUGH, sleepVerdict(days(30, 30, 4, 0)))
        assertEquals(SignalVerdict.MATCHES, sleepVerdict(days(5, 4, 9, 2)))
    }

    @Test
    fun signalIsDroppedOnlyAfterFourWeeksOfDays() {
        assertEquals(SignalVerdict.UNCLEAR, sleepVerdict(days(8, 2, 19, 8)))
        assertEquals(SignalVerdict.NOT_MATCHING, sleepVerdict(days(8, 2, 20, 8)))
        assertEquals(SignalVerdict.UNCLEAR, sleepVerdict(days(10, 4, 20, 6)))
    }

    @Test
    fun daysWithoutMeasurementAreNotCounted() {
        val unmeasured = List(40) { SignalDay(emptySet(), emptySet(), hardFeeling = true) }
        val sleep = ReserveReviewRules.review(days(5, 4, 9, 2) + unmeasured)
            .first { it.signal == ReserveSignal.SLEEP }
        assertEquals(14, sleep.comparedDays)
        assertEquals(SignalVerdict.MATCHES, sleep.verdict)
    }

    @Test
    fun droppedSignalDoesNotLowerTheThreshold() {
        val reserve = DayReserve(sleepShortMinutes = 120, restingAboveBpm = 7)
        assertEquals(ReserveLevel.LOW, reserve.level)
        assertEquals(ReserveLevel.LOWER, reserve.copy(ignored = setOf(ReserveSignal.SLEEP)).level)
        assertEquals(
            ReserveLevel.NORMAL,
            reserve.copy(ignored = setOf(ReserveSignal.SLEEP, ReserveSignal.RESTING)).level
        )
    }
}
