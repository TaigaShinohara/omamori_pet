package com.omamoripet.mobile.health

import com.omamoripet.mobile.data.BodySigns
import com.omamoripet.mobile.data.DailySleepScore
import com.omamoripet.mobile.data.SIGN_HISTORY_DAYS
import com.omamoripet.shared.domain.DayReserveRules
import com.omamoripet.shared.domain.ReserveSignal
import com.omamoripet.shared.domain.SleepScoreCalculator
import com.omamoripet.shared.domain.SleepScoreInput
import com.omamoripet.shared.domain.SleepScoreSummary
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** 安静時心拍と睡眠を「いつも」と比べる日数。 */
internal const val RESERVE_HISTORY_DAYS = 14L

/**
 * 基準は直近1件ではなく日ごとの値の中央値にする。
 * 直近の値を基準にすると、調子が悪くて安静時心拍が上がった日ほど基準も上がり、気づきにくくなるため。
 * 直近の日（今日か昨日）がそれより前の日の中央値より高ければ、「余裕」のサインとして分けて返す。
 */
internal fun summarizeRestingHeartRate(
    samples: List<Pair<Instant, Int>>,
    now: Instant,
    zone: ZoneId
): RestingHeartRateBaseline? {
    val latestAt = samples.maxOfOrNull { it.first } ?: return null
    val daily = samples.groupBy({ it.first.atZone(zone).toLocalDate() }, { it.second })
        .mapValues { DayReserveRules.median(it.value)!! }
    val latestDay = daily.keys.max()
    val isRecent = !latestDay.isBefore(now.atZone(zone).toLocalDate().minusDays(1))
    val previousDays = daily.filterKeys { it != latestDay }.values.toList()
    return RestingHeartRateBaseline(
        bpm = DayReserveRules.median(daily.values.toList())!!,
        measuredAtEpochMs = latestAt.toEpochMilli(),
        aboveTypicalBpm = if (isRecent) DayReserveRules.restingAboveBpm(daily[latestDay], previousDays) else null,
        comparable = isRecent && isComparable(daily[latestDay], previousDays)
    )
}

/** 今朝起きた睡眠が、過去14日の同じ区切りの睡眠よりどれだけ短いか。サインでなければ null。 */
internal fun shortSleepMinutes(sessions: List<SleepInterval>, now: ZonedDateTime): Int? =
    sleepNights(sessions, now).let { DayReserveRules.sleepShortMinutes(it.lastNight, it.previousNights) }

/** 睡眠時間を、前夜の分と過去14日の各夜に分けたもの。 */
internal data class SleepNights(val lastNight: Int?, val previousNights: List<Int>)

internal fun sleepNights(sessions: List<SleepInterval>, now: ZonedDateTime): SleepNights {
    val todayStart = now.toLocalDate().atStartOfDay(now.zone).toInstant()
    // 同期前に前日の夕寝を「前夜」と取り違えないよう、今日になってから起きた睡眠だけを使う
    val lastNight = previousNight(sessions, now)?.takeIf { it.end >= todayStart }
    val previousNights = (1L..RESERVE_HISTORY_DAYS).mapNotNull {
        previousNight(sessions, now.minusDays(it).with(LocalTime.MAX))?.minutes
    }
    return SleepNights(lastNight?.minutes, previousNights)
}

/** 「いつも」と比べられるだけの値がそろっているか。 */
internal fun isComparable(latest: Any?, previous: List<*>): Boolean =
    latest != null && previous.size >= DayReserveRules.MIN_COMPARISON_DAYS

/** 夜の計測値を、前夜（今朝まで）の値と、過去14日の各夜の値に分けたもの。 */
internal data class NightlyValues(val lastNight: Double?, val previousNights: List<Double>)

/**
 * 18時以降の値は翌朝の分として数え、夜ごとの中央値にまとめる。
 * 今朝の値がまだ届いていなければ、前の夜の値で代用しない。
 */
internal fun nightlyValues(samples: List<Pair<Instant, Double>>, now: ZonedDateTime): NightlyValues =
    nightlyMedians(samples, now).valuesOn(now.toLocalDate())

/** 起きた日ごとの、夜の計測値の中央値。 */
private fun nightlyMedians(samples: List<Pair<Instant, Double>>, now: ZonedDateTime): Map<LocalDate, Double> =
    samples.filter { it.first <= now.toInstant() }
        .groupBy({ it.first.atZone(now.zone).plusHours(HOURS_TO_WAKE_DAY).toLocalDate() }, { it.second })
        .mapValues { DayReserveRules.medianValue(it.value)!! }

private fun Map<LocalDate, Double>.valuesOn(day: LocalDate): NightlyValues = NightlyValues(
    lastNight = this[day],
    previousNights = (1L..RESERVE_HISTORY_DAYS).mapNotNull { this[day.minusDays(it)] }
)

private const val HOURS_TO_WAKE_DAY = 6L

/** アプリを開かなかった日や同期が遅れた日を、後から埋め直す日数。 */
internal const val BACKFILL_DAYS = 30L

/** 過去の日も「いつも」と比べられるように、まとめて読む日数。 */
internal const val SIGN_READ_DAYS = BACKFILL_DAYS + RESERVE_HISTORY_DAYS + 2

/** 1回の読み取りで集めた計測値。null は許可がないか読めなかったもので、保存済みの内容を変えない。 */
internal data class SignSamples(
    val resting: List<Pair<Instant, Int>>? = null,
    val sleep: List<SleepInterval>? = null,
    val hrv: List<Pair<Instant, Double>>? = null,
    val skinTemp: List<Pair<Instant, Double>>? = null,
    val respiratory: List<Pair<Instant, Double>>? = null
)

/**
 * 過去の日のサインを、その日の終わりの時点の値で埋め直す。
 * 比べられた項目だけを置き換え、読めなかった項目は保存済みのまま残す。
 */
internal fun backfillSignHistory(
    history: List<BodySigns>,
    samples: SignSamples,
    now: ZonedDateTime
): List<BodySigns> {
    val byDay = history.associateBy { it.epochDay }.toMutableMap()
    val hrvNights = samples.hrv?.let { nightlyMedians(it, now) }
    val skinNights = samples.skinTemp?.let { nightlyMedians(it, now) }
    val respiratoryNights = samples.respiratory?.let { nightlyMedians(it, now) }

    for (daysAgo in 1L..BACKFILL_DAYS) {
        val at = now.minusDays(daysAgo).with(LocalTime.MAX)
        val day = at.toLocalDate()
        val empty = BodySigns(day.toEpochDay())
        var signs = byDay[empty.epochDay] ?: empty

        samples.resting?.let { resting ->
            val from = at.minusDays(RESERVE_HISTORY_DAYS).toInstant()
            val summary = summarizeRestingHeartRate(
                resting.filter { it.first > from && it.first <= at.toInstant() }, at.toInstant(), at.zone
            )
            if (summary?.comparable == true) {
                signs = signs.copy(
                    restingAboveBpm = summary.aboveTypicalBpm,
                    measured = signs.measured + ReserveSignal.RESTING
                )
            }
        }
        samples.sleep?.let { sleepNights(it, at) }
            ?.takeIf { isComparable(it.lastNight, it.previousNights) }
            ?.let {
                signs = signs.copy(
                    sleepShortMinutes = DayReserveRules.sleepShortMinutes(it.lastNight, it.previousNights),
                    measured = signs.measured + ReserveSignal.SLEEP
                )
            }
        hrvNights?.valuesOn(day)
            ?.takeIf { isComparable(it.lastNight, it.previousNights) }
            ?.let {
                signs = signs.copy(
                    hrvLowPercent = DayReserveRules.hrvLowPercent(it.lastNight, it.previousNights),
                    measured = signs.measured + ReserveSignal.HRV
                )
            }
        skinNights?.valuesOn(day)
            ?.takeIf { isComparable(it.lastNight, it.previousNights) }
            ?.let {
                signs = signs.copy(skinTempAboveC = DayReserveRules.skinTempAboveC(it.lastNight, it.previousNights))
            }
        respiratoryNights?.valuesOn(day)
            ?.takeIf { isComparable(it.lastNight, it.previousNights) }
            ?.let {
                signs = signs.copy(respiratoryAbove = DayReserveRules.respiratoryAbove(it.lastNight, it.previousNights))
            }

        if (signs != empty) byDay[empty.epochDay] = signs
    }
    return byDay.values.sortedBy { it.epochDay }
}

/** 就寝・起床時刻を「前日 18:00 を 0 分とした経過分」に変換する。 */
internal fun sleepTimeOffsetMinutes(instant: Instant, wakeDay: LocalDate, zone: ZoneId): Int {
    val anchor = wakeDay.minusDays(1).atTime(18, 0).atZone(zone).toInstant()
    return Duration.between(anchor, instant).toMinutes().toInt()
}

/** 指定日の睡眠スコアを、同じ日の前夜睡眠・ステージ・夜間バイタルと過去 14 日の比較から算出する。 */
internal fun computeSleepScoreForDay(
    day: LocalDate,
    samples: SignSamples,
    now: ZonedDateTime,
    hrvNights: Map<LocalDate, Double>? = samples.hrv?.let { nightlyMedians(it, now) },
    restingByDay: Map<LocalDate, Int>? = samples.resting?.let { dailyRestingMedians(it, now) }
): SleepScoreSummary? {
    val sessions = samples.sleep ?: return null
    val at = if (day == now.toLocalDate()) now else day.atTime(LocalTime.MAX).atZone(now.zone)
    val dayStart = day.atStartOfDay(now.zone).toInstant()
    val lastNight = previousNight(sessions, at)?.takeIf { it.end >= dayStart } ?: return null

    val previousNights = (1L..RESERVE_HISTORY_DAYS).mapNotNull { offset ->
        val prevDay = day.minusDays(offset)
        previousNight(sessions, prevDay.atTime(LocalTime.MAX).atZone(now.zone))?.let { prevDay to it }
    }
    val restingToday = restingByDay?.get(day)
    val previousResting = if (restingByDay != null) {
        (1L..RESERVE_HISTORY_DAYS).mapNotNull { restingByDay[day.minusDays(it)] }
    } else emptyList()
    val hrvValues = hrvNights?.valuesOn(day)

    return SleepScoreCalculator.calculate(
        SleepScoreInput(
            totalMinutes = lastNight.minutes,
            previousTotalMinutes = previousNights.map { it.second.minutes },
            stages = lastNight.stages,
            restingHeartRateBpm = restingToday,
            previousRestingHeartRateBpm = previousResting,
            hrvMillis = hrvValues?.lastNight,
            previousHrvMillis = hrvValues?.previousNights.orEmpty(),
            bedtimeOffsetMinutes = sleepTimeOffsetMinutes(lastNight.start, day, now.zone),
            previousBedtimeOffsetMinutes = previousNights.map {
                sleepTimeOffsetMinutes(it.second.start, it.first, now.zone)
            },
            wakeTimeOffsetMinutes = sleepTimeOffsetMinutes(lastNight.end, day, now.zone),
            previousWakeTimeOffsetMinutes = previousNights.map {
                sleepTimeOffsetMinutes(it.second.end, it.first, now.zone)
            }
        )
    )
}

private fun dailyRestingMedians(samples: List<Pair<Instant, Int>>, now: ZonedDateTime): Map<LocalDate, Int> =
    samples.filter { it.first <= now.toInstant() }
        .groupBy({ it.first.atZone(now.zone).toLocalDate() }, { it.second })
        .mapValues { DayReserveRules.median(it.value)!! }

/**
 * 当日と過去 [BACKFILL_DAYS] 日分の睡眠スコアを算出・更新する。
 * 読めなかった日や保存済みの古い日はそのまま残し、直近 [SIGN_HISTORY_DAYS] 日分を保持する。
 */
internal fun backfillSleepScores(
    history: List<DailySleepScore>,
    samples: SignSamples,
    now: ZonedDateTime
): List<DailySleepScore> {
    val today = now.toLocalDate()
    val oldestEpochDay = today.toEpochDay() - SIGN_HISTORY_DAYS
    val byDay = history.filter { it.epochDay > oldestEpochDay }.associateBy { it.epochDay }.toMutableMap()
    if (samples.sleep == null) return byDay.values.sortedBy { it.epochDay }

    val hrvNights = samples.hrv?.let { nightlyMedians(it, now) }
    val restingByDay = samples.resting?.let { dailyRestingMedians(it, now) }

    for (daysAgo in 0L..BACKFILL_DAYS) {
        val day = today.minusDays(daysAgo)
        val summary = computeSleepScoreForDay(day, samples, now, hrvNights, restingByDay)
        if (summary != null) {
            byDay[day.toEpochDay()] = DailySleepScore(day.toEpochDay(), summary)
        }
    }
    return byDay.values.sortedBy { it.epochDay }
}
