package com.omamoripet.mobile.data

import com.omamoripet.mobile.health.HealthConnectAvailability
import com.omamoripet.mobile.health.RestingHeartRateBaseline
import com.omamoripet.shared.domain.CalmStateEvaluator
import com.omamoripet.shared.model.BaselineSource
import com.omamoripet.shared.model.MotionState
import com.omamoripet.shared.model.OmamoriState
import com.omamoripet.shared.model.PetHeartRateColor
import com.omamoripet.shared.sync.WatchLivePayload

internal fun MobileUiState.withWatchMeasurements(payload: WatchLivePayload): MobileUiState {
    val baselineBpm = healthConnectRestingBpm ?: payload.restingBaselineBpm
    return copy(
        omamoriState = payload.omamoriState,
        petHeartRateColor = payload.petHeartRateColor.takeIf {
            (payload.omamoriState == OmamoriState.ELEVATED_AT_REST ||
                payload.omamoriState == OmamoriState.BREATHING) &&
                baselineBpm == payload.restingBaselineBpm
        },
        currentHeartRateBpm = payload.currentHeartRateBpm,
        restingBaselineBpm = baselineBpm,
        baselineSource = if (healthConnectRestingBpm != null) BaselineSource.HEALTH_CONNECT else payload.baselineSource,
        motionState = payload.motionState,
        calmScore = payload.calmScore,
        isSimulated = payload.isSimulated,
        lastWatchSyncMs = payload.updatedAtEpochMs,
        isWatchConnected = true
    )
}

internal fun MobileUiState.withHealthConnectSnapshot(
    availability: HealthConnectAvailability,
    hasHealthConnectPermission: Boolean,
    feelingHealthPermissionsGranted: Int,
    hasFeelingStepsPermission: Boolean,
    hasFeelingHeartPermission: Boolean,
    hasPeriodPermission: Boolean,
    baseline: RestingHeartRateBaseline?,
    fallbackWatchPayload: WatchLivePayload?
): MobileUiState {
    val preserveDemoBaseline = demoMode != MobileDemoMode.LIVE_WATCH || isSimulated
    val nextRestingBaselineBpm = if (preserveDemoBaseline) {
        restingBaselineBpm
    } else {
        baseline?.bpm ?: fallbackWatchPayload?.restingBaselineBpm ?: 65
    }
    val nextBaselineSource = if (preserveDemoBaseline) {
        baselineSource
    } else if (baseline != null) {
        BaselineSource.HEALTH_CONNECT
    } else {
        fallbackWatchPayload?.baselineSource ?: BaselineSource.DEFAULT_FALLBACK
    }
    val nextPetHeartRateColor = when {
        preserveDemoBaseline || restingBaselineBpm == nextRestingBaselineBpm -> petHeartRateColor
        currentHeartRateBpm != null &&
            (omamoriState == OmamoriState.ELEVATED_AT_REST || omamoriState == OmamoriState.BREATHING) ->
            CalmStateEvaluator.resolvePetHeartRateColor(
                delta = currentHeartRateBpm - nextRestingBaselineBpm,
                alertElevationReached = petHeartRateColor == PetHeartRateColor.RED ||
                    petHeartRateColor == PetHeartRateColor.PURPLE,
                petElevationReached = true,
                elevationThresholdBpm = preferences.elevationThresholdBpm
            )
        else -> null
    }
    return copy(
        healthConnectAvailability = availability,
        hasHealthConnectPermission = hasHealthConnectPermission,
        feelingHealthPermissionsGranted = feelingHealthPermissionsGranted,
        hasFeelingStepsPermission = hasFeelingStepsPermission,
        hasFeelingHeartPermission = hasFeelingHeartPermission,
        hasPeriodPermission = hasPeriodPermission,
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
        lastWatchSyncMs = null
    )
