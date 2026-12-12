package com.omamoripet.mobile.data

import com.omamoripet.shared.domain.DayReserve
import com.omamoripet.shared.domain.DayReserveRules
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.Serializable

/** Health Connect から読んだ、その日の体のサイン。日が変われば使わない。 */
@Serializable
internal data class BodySigns(
    val epochDay: Long,
    val sleepShortMinutes: Int? = null,
    val restingAboveBpm: Int? = null,
    val hrvLowPercent: Int? = null,
    val skinTempAboveC: Double? = null,
    val respiratoryAbove: Double? = null
)

internal fun resolveDayReserve(
    signs: BodySigns?,
    records: List<FeelingRecord>,
    today: LocalDate,
    zone: ZoneId
): DayReserve {
    val todaySigns = signs?.takeIf { it.epochDay == today.toEpochDay() }
    return DayReserve(
        sleepShortMinutes = todaySigns?.sleepShortMinutes,
        restingAboveBpm = todaySigns?.restingAboveBpm,
        hrvLowPercent = todaySigns?.hrvLowPercent,
        skinTempAboveC = todaySigns?.skinTempAboveC,
        respiratoryAbove = todaySigns?.respiratoryAbove,
        hardFeeling = records.any {
            DayReserveRules.isHardFeeling(it.feeling) &&
                Instant.ofEpochMilli(it.recordedAtEpochMs).atZone(zone).toLocalDate() == today
        }
    )
}

/** 段階の有効期限。次の現地 0 時。 */
internal fun reserveValidUntil(today: LocalDate, zone: ZoneId): Long =
    today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
