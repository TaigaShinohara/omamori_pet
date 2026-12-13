package com.omamoripet.mobile.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.MenstruationPeriodRecord
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SkinTemperatureRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.CancellationException
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import com.omamoripet.mobile.data.BodySigns
import com.omamoripet.mobile.data.FeelingHealth
import com.omamoripet.mobile.data.PendingFeelingActivity
import com.omamoripet.shared.domain.DayReserveRules
import com.omamoripet.shared.domain.ReserveSignal

enum class HealthConnectAvailability {
    AVAILABLE,
    UPDATE_REQUIRED,
    UNAVAILABLE
}

data class RestingHeartRateBaseline(
    val bpm: Int,
    val measuredAtEpochMs: Long,
    /** 直近の安静時心拍がいつもより高い bpm。サインでなければ null。 */
    val aboveTypicalBpm: Int? = null,
    /** いつもと比べられるだけの値があったか。 */
    val comparable: Boolean = false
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
    private val hrvPermission = HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class)
    private val respiratoryPermission = HealthPermission.getReadPermission(RespiratoryRateRecord::class)
    private val skinTemperaturePermission = HealthPermission.getReadPermission(SkinTemperatureRecord::class)
    private val reserveCandidatePermissions =
        setOf(sleepPermission, hrvPermission, respiratoryPermission, skinTemperaturePermission)

    /** この端末が皮膚温の読み取りに対応しているか。未対応の端末では許可の一覧に含めない。 */
    fun isSkinTemperatureSupported(): Boolean =
        checkAvailability() == HealthConnectAvailability.AVAILABLE && runCatching {
            HealthConnectClient.getOrCreate(context).features
                .getFeatureStatus(HealthConnectFeatures.FEATURE_SKIN_TEMPERATURE) ==
                HealthConnectFeatures.FEATURE_STATUS_AVAILABLE
        }.getOrDefault(false)

    /** 「今日の余裕」に使うデータの許可。 */
    fun reservePermissions(): Set<String> =
        if (isSkinTemperatureSupported()) reserveCandidatePermissions
        else reserveCandidatePermissions - skinTemperaturePermission

    /** 設定画面でまとめて求める読み取り。月経記録はとくに個人的なため含めず、個別に許可してもらう。 */
    fun healthDataPermissions(): Set<String> = requiredPermissions + feelingPermissions + reservePermissions()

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

    /**
     * 睡眠と夜の計測値から今日の体のサインを読み直す。許可がないものは null、
     * 読み取りに失敗したものは [previous] の値を残す。読めた計測値は過去の日の埋め直しにも使う。
     */
    internal suspend fun readNightSigns(granted: Set<String>, previous: BodySigns): NightSigns {
        val client = runCatching { HealthConnectClient.getOrCreate(context) }.getOrNull()
            ?: return NightSigns(previous, SignSamples())
        val now = ZonedDateTime.now()
        val from = now.minusDays(SIGN_READ_DAYS).toInstant()
        val to = now.toInstant()
        val measured = previous.measured.toMutableSet()
        var samples = SignSamples()

        fun mark(signal: ReserveSignal, comparable: Boolean) {
            if (comparable) measured += signal else measured -= signal
        }

        suspend fun <T> read(permission: String, current: T?, block: suspend () -> T?): T? =
            if (permission !in granted) {
                null
            } else {
                runCatching { block() }
                    .onFailure { if (it is CancellationException) throw it }
                    .getOrElse { current }
            }

        if (sleepPermission !in granted) mark(ReserveSignal.SLEEP, false)
        if (hrvPermission !in granted) mark(ReserveSignal.HRV, false)
        val sleepShort = read(sleepPermission, previous.sleepShortMinutes) {
            val sessions = client.readAll(SleepSessionRecord::class, from, to)
                .map { SleepInterval(it.startTime, it.endTime) }
            samples = samples.copy(sleep = sessions)
            val nights = sleepNights(sessions, now)
            mark(ReserveSignal.SLEEP, isComparable(nights.lastNight, nights.previousNights))
            DayReserveRules.sleepShortMinutes(nights.lastNight, nights.previousNights)
        }
        val hrvLow = read(hrvPermission, previous.hrvLowPercent) {
            val hrv = client.readAll(HeartRateVariabilityRmssdRecord::class, from, to)
                .map { it.time to it.heartRateVariabilityMillis }
            samples = samples.copy(hrv = hrv)
            val values = nightlyValues(hrv, now)
            mark(ReserveSignal.HRV, isComparable(values.lastNight, values.previousNights))
            DayReserveRules.hrvLowPercent(values.lastNight, values.previousNights)
        }
        val skinAbove = read(skinTemperaturePermission, previous.skinTempAboveC) {
            val deltas = client.readAll(SkinTemperatureRecord::class, from, to)
                .flatMap { record -> record.deltas.map { it.time to it.delta.inCelsius } }
            samples = samples.copy(skinTemp = deltas)
            val values = nightlyValues(deltas, now)
            DayReserveRules.skinTempAboveC(values.lastNight, values.previousNights)
        }
        val respiratoryAbove = read(respiratoryPermission, previous.respiratoryAbove) {
            val rates = client.readAll(RespiratoryRateRecord::class, from, to).map { it.time to it.rate }
            samples = samples.copy(respiratory = rates)
            val values = nightlyValues(rates, now)
            DayReserveRules.respiratoryAbove(values.lastNight, values.previousNights)
        }
        // 今日の安静時心拍は readRestingHeartRate が出すので、ここでは過去の日の分だけ集める
        if (requiredPermissions.all { it in granted }) {
            runCatching { client.readAll(RestingHeartRateRecord::class, from, to) }
                .onFailure { if (it is CancellationException) throw it }
                .onSuccess { records ->
                    samples = samples.copy(resting = records.map { it.time to it.beatsPerMinute.toInt() })
                }
        }
        return NightSigns(
            previous.copy(
                sleepShortMinutes = sleepShort,
                hrvLowPercent = hrvLow,
                skinTempAboveC = skinAbove,
                respiratoryAbove = respiratoryAbove,
                measured = measured
            ),
            samples
        )
    }
}

internal data class NightSigns(val today: BodySigns, val samples: SignSamples)
