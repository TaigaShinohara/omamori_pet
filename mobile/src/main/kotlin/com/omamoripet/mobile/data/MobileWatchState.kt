package com.omamoripet.mobile.data

import com.omamoripet.mobile.ai.AdvisorOutput
import com.omamoripet.mobile.health.HealthConnectAvailability
import com.omamoripet.mobile.health.RestingHeartRateBaseline
import com.omamoripet.shared.domain.forReserve
import com.omamoripet.shared.domain.CalmStateEvaluator
import com.omamoripet.shared.domain.MeasurementFreshness
import com.omamoripet.shared.model.BaselineSource
import com.omamoripet.shared.model.MotionState
import com.omamoripet.shared.model.OmamoriState
import com.omamoripet.shared.model.PetHeartRateColor
import com.omamoripet.shared.sync.WatchLivePayload

/**
 * 画面に出す基準。ウォッチが学習した基準があれば、ウォッチの判定と同じそれを使う。
 * Health Connect の安静時心拍は睡眠中に近く起きているときより低く出やすいので、学習した基準がないときだけ使う。
 */
internal fun shownBaseline(watch: WatchLivePayload?, healthConnectRestingBpm: Int?): Pair<Int, BaselineSource>? = when {
    watch?.baselineSource == BaselineSource.WATCH_LEARNED -> watch.restingBaselineBpm to BaselineSource.WATCH_LEARNED
    healthConnectRestingBpm != null -> healthConnectRestingBpm to BaselineSource.HEALTH_CONNECT
    // スマホで Health Connect を読めないのに、ウォッチが古い Health Connect の値を使っていれば出さない
    watch != null && watch.baselineSource != BaselineSource.HEALTH_CONNECT -> watch.restingBaselineBpm to watch.baselineSource
    else -> null
}

/** 送信時点で古くなっていた心拍を持つか。古い心拍と、それに基づく状態は現在値として扱わない。 */
private val WatchLivePayload.hasStaleReading: Boolean
    get() = !isSimulated && currentHeartRateBpm != null &&
        liveAtEpochMs - updatedAtEpochMs > 2 * MeasurementFreshness.HEART_RATE_MAX_AGE_MS

/** 現在値として扱える心拍を持つか。 */
internal val WatchLivePayload.hasCurrentHeartRate: Boolean
    get() = currentHeartRateBpm != null && !hasStaleReading

internal fun MobileUiState.withWatchMeasurements(payload: WatchLivePayload): MobileUiState {
    val (baselineBpm, baselineSource) = shownBaseline(payload, healthConnectRestingBpm)
        ?: (payload.restingBaselineBpm to payload.baselineSource)
    val staleReading = payload.hasStaleReading
    val bpm = payload.currentHeartRateBpm.takeUnless { staleReading }
    return copy(
        omamoriState = if (staleReading) OmamoriState.RESTING else payload.omamoriState,
        petHeartRateColor = payload.petHeartRateColor.takeIf {
            !staleReading && (payload.omamoriState == OmamoriState.ELEVATED_AT_REST ||
                payload.omamoriState == OmamoriState.BREATHING) &&
                baselineBpm == payload.restingBaselineBpm
        },
        currentHeartRateBpm = bpm,
        restingBaselineBpm = baselineBpm,
        baselineSource = baselineSource,
        motionState = payload.motionState,
        activityLevel = payload.activityLevel,
        calmScore = if (staleReading) 0 else payload.calmScore,
        isSimulated = payload.isSimulated,
        lastWatchSyncMs = payload.liveAtEpochMs,
        watchHeartRateMeasuredAtMs = payload.updatedAtEpochMs.takeIf { bpm != null },
        isWatchConnected = true
    )
}

internal fun MobileUiState.withHealthConnectSnapshot(
    availability: HealthConnectAvailability,
    hasHealthConnectPermission: Boolean,
    feelingHealthPermissionsGranted: Int,
    hasFeelingStepsPermission: Boolean,
    hasFeelingHeartPermission: Boolean,
    hasSleepPermission: Boolean,
    hasPeriodPermission: Boolean,
    reservePermissionsGranted: Int = this.reservePermissionsGranted,
    reservePermissionsTotal: Int = this.reservePermissionsTotal,
    reserveSkinTemperatureSupported: Boolean = this.reserveSkinTemperatureSupported,
    baseline: RestingHeartRateBaseline?,
    watchPayload: WatchLivePayload?
): MobileUiState {
    val preserveDemoBaseline = demoMode != MobileDemoMode.LIVE_WATCH || isSimulated
    val shown = shownBaseline(watchPayload, baseline?.bpm) ?: (65 to BaselineSource.DEFAULT_FALLBACK)
    val nextRestingBaselineBpm = if (preserveDemoBaseline) restingBaselineBpm else shown.first
    val nextBaselineSource = if (preserveDemoBaseline) baselineSource else shown.second
    val nextPetHeartRateColor = when {
        preserveDemoBaseline || restingBaselineBpm == nextRestingBaselineBpm -> petHeartRateColor
        currentHeartRateBpm != null &&
            (omamoriState == OmamoriState.ELEVATED_AT_REST || omamoriState == OmamoriState.BREATHING) ->
            CalmStateEvaluator.resolvePetHeartRateColor(
                delta = currentHeartRateBpm - nextRestingBaselineBpm,
                alertElevationReached = petHeartRateColor == PetHeartRateColor.RED ||
                    petHeartRateColor == PetHeartRateColor.PURPLE,
                petElevationReached = true,
                elevationThresholdBpm = preferences.forReserve(dayReserve.level).elevationThresholdBpm
            )
        else -> null
    }
    return copy(
        healthConnectAvailability = availability,
        hasHealthConnectPermission = hasHealthConnectPermission,
        feelingHealthPermissionsGranted = feelingHealthPermissionsGranted,
        hasFeelingStepsPermission = hasFeelingStepsPermission,
        hasFeelingHeartPermission = hasFeelingHeartPermission,
        hasSleepPermission = hasSleepPermission,
        hasPeriodPermission = hasPeriodPermission,
        reservePermissionsGranted = reservePermissionsGranted,
        reservePermissionsTotal = reservePermissionsTotal,
        reserveSkinTemperatureSupported = reserveSkinTemperatureSupported,
        healthConnectRestingBpm = baseline?.bpm,
        healthConnectMeasuredAtMs = baseline?.measuredAtEpochMs,
        restingBaselineBpm = nextRestingBaselineBpm,
        petHeartRateColor = nextPetHeartRateColor,
        baselineSource = nextBaselineSource
    )
}

internal fun MobileUiState.withoutWatchMeasurements(): MobileUiState =
    if (demoMode != MobileDemoMode.LIVE_WATCH) this else copy(
        omamoriState = OmamoriState.RESTING,
        petHeartRateColor = null,
        currentHeartRateBpm = null,
        motionState = MotionState.OFF_BODY,
        calmScore = 0,
        isSimulated = false,
        lastWatchSyncMs = null,
        watchHeartRateMeasuredAtMs = null
    )

/** 作った言葉を画面の状態に入れる。[keepPreviousIfEmpty] で作れなかったときは、出ている言葉を残す。 */
internal fun MobileUiState.withAdvice(output: AdvisorOutput, keepPreviousIfEmpty: Boolean): MobileUiState {
    val keep = keepPreviousIfEmpty && output.text.isEmpty()
    return copy(
        aiAdviceText = if (keep) aiAdviceText else output.text,
        usedGeminiNano = if (keep) usedGeminiNano else output.usedGeminiNano,
        aiBackendStatus = output.backendStatus,
        isAiRefreshing = false
    )
}
