package com.omamoripet.mobile.health

import com.omamoripet.shared.domain.DayReserveRules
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
internal fun nightlyValues(samples: List<Pair<Instant, Double>>, now: ZonedDateTime): NightlyValues {
    val today: LocalDate = now.toLocalDate()
    val nights = samples.filter { it.first <= now.toInstant() }
        .groupBy({ it.first.atZone(now.zone).plusHours(HOURS_TO_WAKE_DAY).toLocalDate() }, { it.second })
        .mapValues { DayReserveRules.medianValue(it.value)!! }
    return NightlyValues(
        lastNight = nights[today],
        previousNights = (1L..RESERVE_HISTORY_DAYS).mapNotNull { nights[today.minusDays(it)] }
    )
}

private const val HOURS_TO_WAKE_DAY = 6L
