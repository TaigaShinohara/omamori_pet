package com.omamoripet.wear.sync

import android.content.Context
import androidx.core.net.toUri
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import com.omamoripet.shared.model.BreathingSessionRecord
import com.omamoripet.shared.model.CalmEventRecord
import com.omamoripet.shared.model.FeelingContext
import com.omamoripet.shared.model.FeelingFace
import com.omamoripet.shared.sync.DataLayerPaths
import com.omamoripet.shared.sync.HistoryOutbox
import com.omamoripet.shared.sync.OmamoriJson
import com.omamoripet.shared.sync.PendingHistoryItem
import com.omamoripet.shared.sync.PhoneBaselinePayload
import com.omamoripet.shared.sync.PreferencesSyncPayload
import com.omamoripet.shared.sync.WatchLivePayload
import com.omamoripet.wear.OmamoriWearApplication
import com.omamoripet.wear.data.PHONE_FEELING_CLOCK_TOLERANCE_MS
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex

class WatchSyncClient(private val context: Context) {
    private companion object {
        val historyDeliveryMutex = Mutex()
    }

    private val dataClient by lazy { Wearable.getDataClient(context) }
    private val outboxStore by lazy { WatchHistoryOutboxStore(context.applicationContext.historyOutboxDataStore) }
    private val _outboxWakeup = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val outboxWakeup: SharedFlow<Unit> = _outboxWakeup.asSharedFlow()

    private val historyOutbox by lazy {
        HistoryOutbox(
            outboxStore,
            historyDeliveryMutex
        ) { item ->
            val request = PutDataMapRequest.create(item.path).apply {
                dataMap.putString(DataLayerPaths.KEY_PAYLOAD, item.payload)
            }.asPutDataRequest().setUrgent()
            // DataClient persists locally and synchronizes after reconnection.
            dataClient.putDataItem(request).await()
        }
    }

    suspend fun pushLiveState(payload: WatchLivePayload, urgent: Boolean = true): Boolean =
        runCatching {
            val request = PutDataMapRequest.create(DataLayerPaths.WATCH_LIVE_STATE).apply {
                dataMap.putString(DataLayerPaths.KEY_PAYLOAD, OmamoriJson.encode(payload))
            }.asPutDataRequest().apply {
                if (urgent) setUrgent()
            }
            dataClient.putDataItem(request).await()
        }.isSuccess

    suspend fun pushPreferences(payload: PreferencesSyncPayload) {
        runCatching {
            val request = PutDataMapRequest.create(DataLayerPaths.ALERT_PREFERENCES).apply {
                dataMap.putString(DataLayerPaths.KEY_PAYLOAD, OmamoriJson.encode(payload))
            }.asPutDataRequest().setUrgent()
            dataClient.putDataItem(request).await()
        }
    }

    suspend fun sendBreathingSession(record: BreathingSessionRecord) {
        historyOutbox.send(PendingHistoryItem("${DataLayerPaths.BREATHING_SESSION}/${record.id}", OmamoriJson.encode(record)))
        if (hasPendingHistory()) _outboxWakeup.tryEmit(Unit)
    }

    suspend fun sendCalmEvent(record: CalmEventRecord) {
        historyOutbox.send(PendingHistoryItem("${DataLayerPaths.CALM_EVENT}/${record.id}", OmamoriJson.encode(record)))
        if (hasPendingHistory()) _outboxWakeup.tryEmit(Unit)
    }

    /** 気持ちの記録の前後をスマホへ。記録と同じ送り待ちに入れ、離れていればつながった後に届く。 */
    suspend fun sendFeelingContext(context: FeelingContext) {
        historyOutbox.send(
            PendingHistoryItem(
                "${DataLayerPaths.FEELING_CONTEXT}/${context.recordedAtEpochMs}",
                OmamoriJson.encode(context)
            )
        )
        if (hasPendingHistory()) _outboxWakeup.tryEmit(Unit)
    }

    /** 計測をオフにしたら、まだスマホが受け取っていない分も消す。 */
    suspend fun discardFeelingContexts() {
        runCatching {
            historyOutbox.discard("${DataLayerPaths.FEELING_CONTEXT}/")
            dataClient.deleteDataItems(
                "wear://*${DataLayerPaths.FEELING_CONTEXT}".toUri(),
                DataClient.FILTER_PREFIX
            ).await()
        }.onFailure { if (it is CancellationException) throw it }
    }

    suspend fun flushPendingHistory() = historyOutbox.flush()

    suspend fun hasPendingHistory(): Boolean = outboxStore.pending().isNotEmpty()

    /** 変更通知を取りこぼしても追いつけるよう、保存済みの設定と基準値を読み直す。 */
    suspend fun readPreferenceSnapshots(): List<PreferencesSyncPayload> =
        readPayloads(DataLayerPaths.ALERT_PREFERENCES).mapNotNull { OmamoriJson.decodeOrNull<PreferencesSyncPayload>(it) }

    suspend fun readPhoneBaseline(): PhoneBaselinePayload? =
        readPayloads(DataLayerPaths.PHONE_BASELINE_AND_ADVICE)
            .mapNotNull { OmamoriJson.decodeOrNull<PhoneBaselinePayload>(it) }
            .maxByOrNull { it.updatedAtEpochMs }

    private suspend fun readPayloads(path: String): List<String> {
        val items = dataClient.getDataItems("wear://*$path".toUri(), DataClient.FILTER_LITERAL).await()
        return try {
            items.mapNotNull { DataMapItem.fromDataItem(it).dataMap.getString(DataLayerPaths.KEY_PAYLOAD) }
        } finally {
            items.release()
        }
    }

    suspend fun readPhoneFeelingFace(): FeelingFace? {
        val uri = "wear://*${DataLayerPaths.PHONE_FEELING_FACE}".toUri()
        val items = dataClient.getDataItems(uri, DataClient.FILTER_LITERAL).await()
        return try {
            val now = System.currentTimeMillis()
            items.mapNotNull { item ->
                val json = DataMapItem.fromDataItem(item).dataMap.getString(DataLayerPaths.KEY_PAYLOAD)
                OmamoriJson.decodeOrNull<FeelingFace>(json)?.takeIf {
                    it.remainingMs(now, PHONE_FEELING_CLOCK_TOLERANCE_MS) > 0L
                }
            }.maxByOrNull { it.recordedAtEpochMs }
        } finally {
            items.release()
        }
    }
}

class WatchDataSyncListenerService : WearableListenerService() {

    override fun onDataChanged(dataEvents: DataEventBuffer) = runBlocking {
        val repo = (application as OmamoriWearApplication).repository
        repo.awaitInitialized()
        dataEvents.forEach { event ->
            try {
                if (event.type == DataEvent.TYPE_DELETED && event.dataItem.uri.path == DataLayerPaths.PHONE_FEELING_FACE) {
                    repo.refreshPhoneFeelingFace()
                } else if (event.type == DataEvent.TYPE_CHANGED) {
                    val path = event.dataItem.uri.path ?: return@forEach
                    val json = DataMapItem.fromDataItem(event.dataItem).dataMap.getString(DataLayerPaths.KEY_PAYLOAD)
                    when (path) {
                        DataLayerPaths.PHONE_FEELING_FACE -> OmamoriJson.decodeOrNull<FeelingFace>(json)?.let {
                            repo.applyPhoneFeelingFace(it)
                        }
                        DataLayerPaths.PHONE_BASELINE_AND_ADVICE -> {
                            OmamoriJson.decodeOrNull<PhoneBaselinePayload>(json)?.let {
                                repo.applyPhoneBaselineAndAdvice(it)
                            }
                        }
                        DataLayerPaths.ALERT_PREFERENCES -> {
                            OmamoriJson.decodeOrNull<PreferencesSyncPayload>(json)?.let {
                                repo.receivePreferences(it)
                            }
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Ignore malformed DataItems or transient IO failures so the listener service stays alive.
            }
        }
    }

    override fun onRequest(nodeId: String, path: String, data: ByteArray): com.google.android.gms.tasks.Task<ByteArray>? =
        if (path == DataLayerPaths.COMMAND_START_BREATHING) WatchBreathingLaunch.open(this)
        else super.onRequest(nodeId, path, data)

    override fun onMessageReceived(messageEvent: MessageEvent) {
        when (messageEvent.path) {
            DataLayerPaths.COMMAND_START_BREATHING -> {
                WatchBreathingLaunch.openActivity(this)
            }
            DataLayerPaths.COMMAND_EXIT_DEMO -> runBlocking {
                val repo = (application as OmamoriWearApplication).repository
                repo.awaitInitialized()
                repo.setSimulationScenario(com.omamoripet.wear.data.SimulationScenario.LIVE_SENSORS)
            }
        }
    }
}
