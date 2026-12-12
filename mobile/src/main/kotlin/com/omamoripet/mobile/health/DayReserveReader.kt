package com.omamoripet.mobile.health

import com.omamoripet.shared.domain.DayReserveRules
import java.time.Instant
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
    return RestingHeartRateBaseline(
        bpm = DayReserveRules.median(daily.values.toList())!!,
        measuredAtEpochMs = latestAt.toEpochMilli(),
        aboveTypicalBpm = if (isRecent) {
            DayReserveRules.restingAboveBpm(daily[latestDay], daily.filterKeys { it != latestDay }.values.toList())
        } else {
            null
        }
    )
}

/** 今朝起きた睡眠が、過去14日の同じ区切りの睡眠よりどれだけ短いか。サインでなければ null。 */
internal fun shortSleepMinutes(sessions: List<SleepInterval>, now: ZonedDateTime): Int? {
    val todayStart = now.toLocalDate().atStartOfDay(now.zone).toInstant()
    // 同期前に前日の夕寝を「前夜」と取り違えないよう、今日になってから起きた睡眠だけを使う
    val lastNight = previousNight(sessions, now)?.takeIf { it.end >= todayStart } ?: return null
    val previousNights = (1L..RESERVE_HISTORY_DAYS).mapNotNull {
        previousNight(sessions, now.minusDays(it).with(LocalTime.MAX))?.minutes
    }
    return DayReserveRules.sleepShortMinutes(lastNight.minutes, previousNights)
}
