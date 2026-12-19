package com.omamoripet.mobile.data

import com.omamoripet.shared.domain.DayReserve
import com.omamoripet.shared.domain.DayReserveRules
import com.omamoripet.shared.domain.ReserveReviewRules
import com.omamoripet.shared.domain.ReserveSignal
import com.omamoripet.shared.domain.SignalDay
import com.omamoripet.shared.domain.SignalReview
import com.omamoripet.shared.domain.SignalVerdict
import com.omamoripet.shared.domain.SleepScoreSummary
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.Serializable

/** 気持ちの記録と照らし合わせるために、日ごとの体のサインを残す日数。 */
internal const val SIGN_HISTORY_DAYS = 90L

/** Health Connect から読んだ、その日の体のサイン。今日の判定には当日分だけを使う。 */
@Serializable
internal data class BodySigns(
    val epochDay: Long,
    val sleepShortMinutes: Int? = null,
    val restingAboveBpm: Int? = null,
    val hrvLowPercent: Int? = null,
    val skinTempAboveC: Double? = null,
    val respiratoryAbove: Double? = null,
    /** いつもと比べられたサイン。 */
    val measured: Set<ReserveSignal> = emptySet()
) {
    val present: Set<ReserveSignal>
        get() = setOfNotNull(
            ReserveSignal.SLEEP.takeIf { sleepShortMinutes != null },
            ReserveSignal.RESTING.takeIf { restingAboveBpm != null },
            ReserveSignal.HRV.takeIf { hrvLowPercent != null }
        )

    /** 体調の変化らしい日。体の数値の理由が体調にあるので、答え合わせに使わない。 */
    val bodyChange: Boolean
        get() = skinTempAboveC != null && respiratoryAbove != null
}

private fun FeelingRecord.localDate(zone: ZoneId): LocalDate =
    Instant.ofEpochMilli(recordedAtEpochMs).atZone(zone).toLocalDate()

/** 同じ日は新しい内容に置き換え、保存期間より古い日は捨てる。 */
internal fun updateSignHistory(history: List<BodySigns>, signs: BodySigns): List<BodySigns> =
    history.filter { it.epochDay < signs.epochDay && it.epochDay > signs.epochDay - SIGN_HISTORY_DAYS } + signs

/**
 * 日ごとのサインを、その日の気持ちの記録と照らし合わせる。
 * 途中の今日は、記録のたびに結果が揺れないように含めない。
 */
internal fun reviewReserveSignals(
    history: List<BodySigns>,
    records: List<FeelingRecord>,
    today: LocalDate,
    zone: ZoneId
): List<SignalReview> {
    val hardByDay = records.groupBy { it.localDate(zone).toEpochDay() }
        .mapValues { (_, day) -> day.any { DayReserveRules.isHardFeeling(it.feeling) } }
    val oldest = today.toEpochDay() - SIGN_HISTORY_DAYS
    return ReserveReviewRules.review(
        history.filter { it.epochDay > oldest && it.epochDay < today.toEpochDay() && !it.bodyChange }
            .mapNotNull { signs ->
                hardByDay[signs.epochDay]?.let { SignalDay(signs.measured, signs.present, it) }
            }
    )
}

internal fun resolveDayReserve(
    signs: BodySigns?,
    records: List<FeelingRecord>,
    today: LocalDate,
    zone: ZoneId,
    reviews: List<SignalReview> = emptyList()
): DayReserve {
    val todaySigns = signs?.takeIf { it.epochDay == today.toEpochDay() }
    return DayReserve(
        sleepShortMinutes = todaySigns?.sleepShortMinutes,
        restingAboveBpm = todaySigns?.restingAboveBpm,
        hrvLowPercent = todaySigns?.hrvLowPercent,
        skinTempAboveC = todaySigns?.skinTempAboveC,
        respiratoryAbove = todaySigns?.respiratoryAbove,
        hardFeeling = records.any {
            DayReserveRules.isHardFeeling(it.feeling) && it.localDate(zone) == today
        },
        ignored = reviews.filter { it.verdict == SignalVerdict.NOT_MATCHING }.map { it.signal }.toSet()
    )
}

/** 段階の有効期限。次の現地 0 時。 */
internal fun reserveValidUntil(today: LocalDate, zone: ZoneId): Long =
    today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

/** 日ごとの睡眠スコア。 */
@Serializable
internal data class DailySleepScore(
    val epochDay: Long,
    val summary: SleepScoreSummary
)

internal fun resolveTodaySleepScore(history: List<DailySleepScore>, today: LocalDate): SleepScoreSummary? =
    history.firstOrNull { it.epochDay == today.toEpochDay() }?.summary

/** 直近 7 日間（今日を含む）の日ごとの睡眠スコア。 */
internal fun resolveRecentSleepScores(history: List<DailySleepScore>, today: LocalDate): Map<LocalDate, Int> {
    val firstDay = today.minusDays(6).toEpochDay()
    val lastDay = today.toEpochDay()
    return history.asSequence()
        .filter { it.epochDay in firstDay..lastDay }
        .associate { LocalDate.ofEpochDay(it.epochDay) to it.summary.score }
}
