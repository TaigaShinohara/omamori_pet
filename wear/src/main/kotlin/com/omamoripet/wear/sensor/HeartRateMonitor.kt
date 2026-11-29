package com.omamoripet.wear.sensor

import android.content.Context
import androidx.health.services.client.HealthServices
import androidx.health.services.client.MeasureCallback
import androidx.health.services.client.PassiveListenerCallback
import androidx.health.services.client.data.Availability
import androidx.health.services.client.data.DataPointContainer
import androidx.health.services.client.data.DataType
import androidx.health.services.client.data.DataTypeAvailability
import androidx.health.services.client.data.DeltaDataType
import androidx.health.services.client.data.PassiveListenerConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal enum class HeartRateMode { STOPPED, SPOT, PASSIVE }

internal sealed interface HeartUpdate {
    data class Samples(val data: DataPointContainer) : HeartUpdate
    data class Status(val availability: DataTypeAvailability) : HeartUpdate
}

/** Each attempt owns its callbacks. Closing an old attempt cannot clear its successor. */
internal class HeartRateMonitor(context: Context) {
    private val services = HealthServices.getClient(context)

    fun updates(mode: HeartRateMode): Flow<HeartUpdate> = channelFlow {
        require(mode != HeartRateMode.STOPPED)
        val registered = CompletableDeferred<Unit>()
        val ended = CompletableDeferred<Unit>()
        fun failed(cause: Throwable) {
            registered.completeExceptionally(cause)
            ended.completeExceptionally(cause)
        }
        val spot = object : MeasureCallback {
            override fun onRegistered() { registered.complete(Unit) }
            override fun onRegistrationFailed(throwable: Throwable) = failed(throwable)
            override fun onAvailabilityChanged(dataType: DeltaDataType<*, *>, availability: Availability) {
                if (availability is DataTypeAvailability) trySend(HeartUpdate.Status(availability))
            }
            override fun onDataReceived(data: DataPointContainer) { trySend(HeartUpdate.Samples(data)) }
        }
        val passive = object : PassiveListenerCallback {
            override fun onRegistered() { registered.complete(Unit) }
            override fun onRegistrationFailed(throwable: Throwable) = failed(throwable)
            override fun onPermissionLost() = failed(SecurityException("Passive heart rate permission lost"))
            override fun onNewDataPointsReceived(dataPoints: DataPointContainer) {
                trySend(HeartUpdate.Samples(dataPoints))
            }
        }
        try {
            if (mode == HeartRateMode.SPOT) {
                services.measureClient.registerMeasureCallback(DataType.HEART_RATE_BPM, spot)
            } else {
                val config = PassiveListenerConfig.Builder().setDataTypes(setOf(DataType.HEART_RATE_BPM)).build()
                services.passiveMonitoringClient.setPassiveListenerCallback(config, passive)
            }
            check(withTimeoutOrNull(15_000L) { registered.await() } != null) { "Registration timed out" }
            ended.await()
        } finally {
            withContext(NonCancellable) {
                withTimeoutOrNull(5_000L) {
                    runCatching {
                        if (mode == HeartRateMode.SPOT) {
                            services.measureClient.unregisterMeasureCallbackAsync(DataType.HEART_RATE_BPM, spot).await()
                        } else {
                            services.passiveMonitoringClient.clearPassiveListenerCallbackAsync().await()
                        }
                    }
                }
            }
        }
    }.buffer(Channel.UNLIMITED).retryRegistration()
}

internal fun <T> Flow<T>.retryRegistration(): Flow<T> = retryWhen { cause, attempt ->
    if (cause is CancellationException || cause !is Exception) return@retryWhen false
    delay((1_000L shl attempt.coerceAtMost(5L).toInt()))
    true
}
