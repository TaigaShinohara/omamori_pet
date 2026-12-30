package com.omamoripet.mobile.sync

import android.content.Context
import android.net.Uri
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.DataItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Node
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import com.omamoripet.mobile.OmamoriMobileApplication
import com.omamoripet.shared.model.BreathingSessionRecord
import com.omamoripet.shared.model.CalmEventRecord
import com.omamoripet.shared.model.FeelingContext
import com.omamoripet.shared.model.FeelingFace
import com.omamoripet.shared.sync.DataLayerPaths
import com.omamoripet.shared.sync.OmamoriJson
import com.omamoripet.shared.sync.PhoneBaselinePayload
import com.omamoripet.shared.sync.PreferencesSyncPayload
import com.omamoripet.shared.sync.WatchLivePayload
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

class PhoneWearSyncClient(private val context: Context) {
    private val dataClient by lazy { Wearable.getDataClient(context) }
    private val messageClient by lazy { Wearable.getMessageClient(context) }
    private val nodeClient by lazy { Wearable.getNodeClient(context) }

    suspend fun setPhoneFeelingFace(face: FeelingFace?) {
        try {
            if (face == null) {
                val localNode = nodeClient.localNode.await()
                val uri = Uri.Builder().scheme("wear").authority(localNode.id)
                    .path(DataLayerPaths.PHONE_FEELING_FACE).build()
                dataClient.deleteDataItems(uri).await()
            } else {
                val request = PutDataMapRequest.create(DataLayerPaths.PHONE_FEELING_FACE).apply {
                    dataMap.putString(DataLayerPaths.KEY_PAYLOAD, OmamoriJson.encode(face))
                }.asPutDataRequest().setUrgent()
                dataClient.putDataItem(request).await()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Recording and viewing the local entry works even without the Wear OS service.
        }
    }

    suspend fun pushBaselineAndAdvice(payload: PhoneBaselinePayload): Boolean =
        runCatching {
            val request = PutDataMapRequest.create(DataLayerPaths.PHONE_BASELINE_AND_ADVICE).apply {
                dataMap.putString(DataLayerPaths.KEY_PAYLOAD, OmamoriJson.encode(payload))
            }.asPutDataRequest().setUrgent()
            dataClient.putDataItem(request).await()
            true
        }.onFailure { if (it is CancellationException) throw it }.getOrDefault(false)

    suspend fun receiveHistory(
        item: DataItem,
        onSession: suspend (BreathingSessionRecord) -> Unit,
        onEvent: suspend (CalmEventRecord) -> Unit,
        onFeelingContext: suspend (FeelingContext) -> Unit
    ) {
        val path = item.uri.path ?: return
        if (!path.startsWith("${DataLayerPaths.BREATHING_SESSION}/") &&
            !path.startsWith("${DataLayerPaths.CALM_EVENT}/") &&
            !path.startsWith("${DataLayerPaths.FEELING_CONTEXT}/")) return
        val raw = DataMapItem.fromDataItem(item).dataMap.getString(DataLayerPaths.KEY_PAYLOAD)
        when {
            path.startsWith("${DataLayerPaths.BREATHING_SESSION}/") -> {
                val record = OmamoriJson.decodeOrNull<BreathingSessionRecord>(raw) ?: return
                onSession(record)
            }
            path.startsWith("${DataLayerPaths.FEELING_CONTEXT}/") -> {
                val context = OmamoriJson.decodeOrNull<FeelingContext>(raw)?.takeIf { it.isValid() } ?: return
                onFeelingContext(context)
            }
            else -> {
                val record = OmamoriJson.decodeOrNull<CalmEventRecord>(raw) ?: return
                onEvent(record)
            }
        }
        // Acknowledge only after the phone has committed the record to disk.
        runCatching { dataClient.deleteDataItems(item.uri).await() }
            .onFailure { if (it is CancellationException) throw it }
    }

    suspend fun syncExistingData(
        onPreferences: suspend (PreferencesSyncPayload) -> Unit,
        onSession: suspend (BreathingSessionRecord) -> Unit,
        onEvent: suspend (CalmEventRecord) -> Unit,
        onFeelingContext: suspend (FeelingContext) -> Unit
    ): WatchLivePayload? {
        return try {
            val items = dataClient.dataItems.await()
            var latestWatchPayload: WatchLivePayload? = null
            val preferencePayloads = mutableListOf<PreferencesSyncPayload>()
            try {
                items.forEach { item ->
                    try {
                        val path = item.uri.path ?: return@forEach
                        when (path) {
                            DataLayerPaths.WATCH_LIVE_STATE -> {
                                val raw = DataMapItem.fromDataItem(item).dataMap.getString(DataLayerPaths.KEY_PAYLOAD)
                                val payload = OmamoriJson.decodeOrNull<WatchLivePayload>(raw)
                                if (payload != null &&
                                    (latestWatchPayload == null || payload.liveAtEpochMs > latestWatchPayload!!.liveAtEpochMs)
                                ) {
                                    latestWatchPayload = payload
                                }
                            }
                            DataLayerPaths.ALERT_PREFERENCES -> {
                                val raw = DataMapItem.fromDataItem(item).dataMap.getString(DataLayerPaths.KEY_PAYLOAD)
                                OmamoriJson.decodeOrNull<PreferencesSyncPayload>(raw)?.let {
                                    preferencePayloads += it
                                }
                            }
                            else -> receiveHistory(item, onSession, onEvent, onFeelingContext)
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        // Skip malformed or unreadable DataItems without aborting the rest.
                    }
                }
            } finally {
                items.release()
            }
            preferencePayloads.forEach { onPreferences(it) }
            latestWatchPayload
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Durable DataItems remain available for the next refresh.
            null
        }
    }

    suspend fun pushPreferences(payload: PreferencesSyncPayload) {
        runCatching {
            val request = PutDataMapRequest.create(DataLayerPaths.ALERT_PREFERENCES).apply {
                dataMap.putString(DataLayerPaths.KEY_PAYLOAD, OmamoriJson.encode(payload))
            }.asPutDataRequest().setUrgent()
            dataClient.putDataItem(request).await()
        }
    }

    private suspend fun breathingNode() = Wearable.getCapabilityClient(context)
        .getCapability(DataLayerPaths.BREATHING_CAPABILITY, CapabilityClient.FILTER_REACHABLE).await()
        .nodes.sortedWith(compareByDescending<Node> { it.isNearby }.thenBy { it.id }).firstOrNull()

    /**
     * 呼吸ガイドを受けられる時計の接続・切断（Capability の変化）を通知する。
     * 購読は collect している間だけ。値は変化があったという合図のみで、内容は見ない。
     */
    fun watchCapabilityChanges(): Flow<Unit> = callbackFlow {
        val capabilityClient = Wearable.getCapabilityClient(context)
        val listener = CapabilityClient.OnCapabilityChangedListener { trySend(Unit) }
        try {
            runCatching {
                capabilityClient.addListener(listener, DataLayerPaths.BREATHING_CAPABILITY).await()
            }.onFailure { if (it is CancellationException) throw it }
            // 登録に失敗しても保険の定期確認が残る。
            awaitCancellation()
        } finally {
            // 登録中にキャンセルされても必ず解除する（未登録なら何も起きない）。
            runCatching { capabilityClient.removeListener(listener) }
        }
    }.conflate()

    suspend fun hasConnectedWatch(hasRecentWatchData: Boolean): Boolean = try {
        breathingNode() != null || (hasRecentWatchData && nodeClient.connectedNodes.await().isNotEmpty())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        false
    }

    /** スマホにつながっているウォッチがあるか。ウォッチ版が入っていなくても分かる。 */
    suspend fun hasPairedWatch(): Boolean = try {
        nodeClient.connectedNodes.await().isNotEmpty()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        // Wear OS のアプリがないスマホでは API そのものが使えない。つながるウォッチはない。
        false
    }

    suspend fun sendStartBreathingToWatch(): Boolean = try {
        withTimeoutOrNull(10_000L) {
            val node = breathingNode() ?: return@withTimeoutOrNull false
            val reply = messageClient.sendRequest(node.id, DataLayerPaths.COMMAND_START_BREATHING, byteArrayOf()).await()
            reply.contentEquals(byteArrayOf(1))
        } ?: false
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        false
    }

    suspend fun sendExitDemoToWatch() {
        runCatching {
            val nodes = nodeClient.connectedNodes.await()
            nodes.forEach { node ->
                messageClient.sendMessage(node.id, DataLayerPaths.COMMAND_EXIT_DEMO, ByteArray(0)).await()
            }
        }
    }
}

class PhoneWearSyncListenerService : WearableListenerService() {
    private val syncClient by lazy { PhoneWearSyncClient(applicationContext) }

    override fun onDataChanged(dataEvents: DataEventBuffer) = runBlocking {
        val repo = (application as OmamoriMobileApplication).repository
        if (!repo.readyForWearDelivery()) return@runBlocking
        dataEvents.forEach { event ->
            if (event.type != DataEvent.TYPE_CHANGED) return@forEach
            try {
                val path = event.dataItem.uri.path ?: return@forEach
                when (path) {
                    DataLayerPaths.WATCH_LIVE_STATE -> {
                        val raw = DataMapItem.fromDataItem(event.dataItem).dataMap.getString(DataLayerPaths.KEY_PAYLOAD)
                        OmamoriJson.decodeOrNull<WatchLivePayload>(raw)?.let {
                            repo.applyWatchLivePayload(it)
                        }
                    }
                    DataLayerPaths.ALERT_PREFERENCES -> {
                        val raw = DataMapItem.fromDataItem(event.dataItem).dataMap.getString(DataLayerPaths.KEY_PAYLOAD)
                        OmamoriJson.decodeOrNull<PreferencesSyncPayload>(raw)?.let {
                            repo.receivePreferences(it)
                        }
                    }
                    else -> syncClient.receiveHistory(
                        event.dataItem,
                        repo::recordBreathingSession,
                        repo::recordCalmEvent,
                        repo::receiveFeelingContext
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Ignore malformed DataItems or transient storage errors so remaining events are still processed.
            }
        }
    }

    override fun onMessageReceived(messageEvent: MessageEvent) = runBlocking {
        try {
            val repo = (application as OmamoriMobileApplication).repository
            if (!repo.readyForWearDelivery()) return@runBlocking
            val raw = messageEvent.data.toString(Charsets.UTF_8)
            when (messageEvent.path) {
                DataLayerPaths.BREATHING_SESSION -> {
                    OmamoriJson.decodeOrNull<BreathingSessionRecord>(raw)?.let {
                        repo.recordBreathingSession(it)
                    }
                }
                DataLayerPaths.CALM_EVENT -> {
                    OmamoriJson.decodeOrNull<CalmEventRecord>(raw)?.let {
                        repo.recordCalmEvent(it)
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Ignore malformed messages or transient storage errors so the listener service stays alive.
        }
    }
}
