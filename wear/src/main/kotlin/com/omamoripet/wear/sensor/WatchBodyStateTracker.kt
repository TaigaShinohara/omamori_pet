package com.omamoripet.wear.sensor

import androidx.health.services.client.data.DataTypeAvailability
import com.omamoripet.shared.domain.MeasurementFreshness

internal data class WatchBodyState(
    val isOnBody: Boolean,
    val isExplicitlyOffBody: Boolean
)

/**
 * Combines hardware low-latency off-body sensor events (works in both SPOT and PASSIVE modes)
 * with Health Services MeasureCallback availability (SPOT mode) and fresh heart-rate samples.
 */
internal class WatchBodyStateTracker {
    private var hardwareOnBody: Boolean? = null
    private var hardwareUpdatedElapsedMs: Long = Long.MIN_VALUE
    private var measureAvailability: DataTypeAvailability? = null
    private var freshSampleOverrideElapsedMs: Long = Long.MIN_VALUE

    @Synchronized
    fun onOffBodySensorChanged(isOnBody: Boolean, elapsedMs: Long): WatchBodyState {
        hardwareOnBody = isOnBody
        hardwareUpdatedElapsedMs = elapsedMs
        if (!isOnBody) {
            freshSampleOverrideElapsedMs = Long.MIN_VALUE
        }
        return currentState()
    }

    @Synchronized
    fun onMeasureAvailabilityChanged(availability: DataTypeAvailability): WatchBodyState {
        measureAvailability = availability
        return currentState()
    }

    @Synchronized
    fun onHeartRateSample(sampleElapsedMs: Long, nowElapsedMs: Long): WatchBodyState {
        // Ignore stale or pre-off-body batched samples (e.g. delayed PASSIVE batches).
        val isFresh = MeasurementFreshness.isFresh(
            sampleElapsedMs,
            nowElapsedMs,
            MeasurementFreshness.HEART_RATE_MAX_AGE_MS
        )
        if (isFresh && sampleElapsedMs > hardwareUpdatedElapsedMs) {
            freshSampleOverrideElapsedMs = sampleElapsedMs
            if (measureAvailability == DataTypeAvailability.UNAVAILABLE ||
                measureAvailability == DataTypeAvailability.UNAVAILABLE_DEVICE_OFF_BODY
            ) {
                measureAvailability = DataTypeAvailability.AVAILABLE
            }
        }
        return currentState()
    }

    @Synchronized
    fun clearMeasureAvailability(): WatchBodyState {
        measureAvailability = null
        return currentState()
    }

    @Synchronized
    fun reset(): WatchBodyState {
        hardwareOnBody = null
        hardwareUpdatedElapsedMs = Long.MIN_VALUE
        measureAvailability = null
        freshSampleOverrideElapsedMs = Long.MIN_VALUE
        return currentState()
    }

    @Synchronized
    fun currentState(): WatchBodyState {
        val hwOnBody = hardwareOnBody
        if (hwOnBody == false && freshSampleOverrideElapsedMs <= hardwareUpdatedElapsedMs) {
            return WatchBodyState(isOnBody = false, isExplicitlyOffBody = true)
        }
        return when (measureAvailability) {
            DataTypeAvailability.UNAVAILABLE_DEVICE_OFF_BODY ->
                WatchBodyState(isOnBody = false, isExplicitlyOffBody = true)
            DataTypeAvailability.UNAVAILABLE ->
                WatchBodyState(isOnBody = false, isExplicitlyOffBody = false)
            else ->
                WatchBodyState(isOnBody = true, isExplicitlyOffBody = false)
        }
    }
}
