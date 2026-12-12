package com.omamoripet.mobile.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.MenstruationPeriodRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.CancellationException
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import com.omamoripet.mobile.data.FeelingHealth
import com.omamoripet.mobile.data.PendingFeelingActivity

enum class HealthConnectAvailability {
    AVAILABLE,
    UPDATE_REQUIRED,
    UNAVAILABLE
}

data class RestingHeartRateBaseline(
    val bpm: Int,
    val measuredAtEpochMs: Long,
    /** 直近の安静時心拍がいつもより高い bpm。サインでなければ null。 */
    val aboveTypicalBpm: Int? = null
)

class HealthConnectManager(private val context: Context) {

    val requiredPermissions: Set<String> = setOf(
        HealthPermission.getReadPermission(RestingHeartRateRecord::class)
    )
    internal val feelingStepsPermission = HealthPermission.getReadPermission(StepsRecord::class)
    internal val feelingHeartPermission = HealthPermission.getReadPermission(HeartRateRecord::class)
    private val sleepPermission = HealthPermission.getReadPermission(SleepSessionRecord::class)
    val feelingPermissions: Set<String> = setOf(
        sleepPermission,
        feelingStepsPermission,
        feelingHeartPermission
    )
    val periodPermissions: Set<String> = setOf(
        HealthPermission.getReadPermission(MenstruationPeriodRecord::class)
    )

    fun checkAvailability(): HealthConnectAvailability {
        return when (HealthConnectClient.getSdkStatus(context)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthConnectAvailability.UPDATE_REQUIRED
            else -> HealthConnectAvailability.UNAVAILABLE
        }
    }

    suspend fun hasAllPermissions(): Boolean {
        return grantedPermissions().containsAll(requiredPermissions)
    }

    suspend fun grantedPermissions(): Set<String> = grantedPermissionsOrNull() ?: emptySet()

    /** 権限の問い合わせ自体に失敗したときは null（「権限なし」と区別する）。 */
    suspend fun grantedPermissionsOrNull(): Set<String>? {
        if (checkAvailability() != HealthConnectAvailability.AVAILABLE) return emptySet()
        return runCatching {
            val client = HealthConnectClient.getOrCreate(context)
            client.permissionController.getGrantedPermissions()
        }.onFailure { if (it is CancellationException) throw it }.getOrNull()
    }

    internal suspend fun readFeelingHealth(
        recordedAt: Instant,
        zone: ZoneId,
        pendingActivity: PendingFeelingActivity?
    ): FeelingHealth? {
        val granted = grantedPermissions()
        if (granted.none { it in feelingPermissions || it in periodPermissions }) return null
        val client = runCatching { HealthConnectClient.getOrCreate(context) }.getOrNull() ?: return null
        return client.collectFeelingHealth(recordedAt.atZone(zone), granted, pendingActivity)
    }

    /**
     * 過去14日分の RestingHeartRateRecord から、本人の安静時心拍の目安と直近の高まりを出す（実測のみ）。
     */
    suspend fun readRestingHeartRate(): Result<RestingHeartRateBaseline?> {
        if (!hasAllPermissions()) return Result.success(null)
        return runCatching {
            val client = HealthConnectClient.getOrCreate(context)
            val now = Instant.now()
            val records = client.readAll(
                RestingHeartRateRecord::class, now.minus(RESERVE_HISTORY_DAYS, ChronoUnit.DAYS), now
            )
            summarizeRestingHeartRate(records.map { it.time to it.beatsPerMinute.toInt() }, now, ZoneId.systemDefault())
        }.onFailure { if (it is CancellationException) throw it }
    }

    /** 前夜の睡眠がいつもより短い分数。睡眠の許可がなければ null。 */
    suspend fun readShortSleepMinutes(): Result<Int?> {
        if (sleepPermission !in grantedPermissions()) return Result.success(null)
        return runCatching {
            val client = HealthConnectClient.getOrCreate(context)
            val now = ZonedDateTime.now()
            val sessions = client.readAll(
                SleepSessionRecord::class, now.minusDays(RESERVE_HISTORY_DAYS + 2).toInstant(), now.toInstant()
            )
            shortSleepMinutes(sessions.map { SleepInterval(it.startTime, it.endTime) }, now)
        }.onFailure { if (it is CancellationException) throw it }
    }
}
