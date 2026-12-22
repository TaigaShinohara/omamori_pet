package com.omamoripet.shared.sync

import com.omamoripet.shared.domain.MeasurementFreshness
import com.omamoripet.shared.model.BaselineSource
import com.omamoripet.shared.model.BiometricSnapshot
import com.omamoripet.shared.model.MonitoringPause
import com.omamoripet.shared.model.MotionState
import com.omamoripet.shared.model.OmamoriState
import com.omamoripet.shared.model.PetHeartRateColor
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.*
import org.junit.Test

class WatchLivePayloadTest {
    private val snapshot = BiometricSnapshot(80, 65, BaselineSource.WATCH_LEARNED,
        MotionState.STILL_CONFIRMED, true, 100, 1_000L)

    @Test
    fun `watch sync preserves color and accepts older payloads without a color`() {
        val payload = snapshot.toWatchLivePayload(
            OmamoriState.ELEVATED_AT_REST, 40, 2_000L, PetHeartRateColor.RED
        )
        val serialized = OmamoriJson.encode(payload)
        assertEquals(payload, OmamoriJson.decodeOrNull<WatchLivePayload>(serialized))

        val fields = OmamoriJson.codec.parseToJsonElement(serialized).jsonObject
        val legacy = OmamoriJson.decodeOrNull<WatchLivePayload>(JsonObject(fields - "petHeartRateColor").toString())
        assertEquals(payload.copy(petHeartRateColor = null), legacy)
    }

    @Test
    fun `watch sync carries why monitoring is paused and older watches mean not paused`() {
        val payload = snapshot.copy(currentHeartRateBpm = null).toWatchLivePayload(
            OmamoriState.RESTING, 0, 2_000L, monitoringPause = MonitoringPause.NO_BACKGROUND_PERMISSION
        )
        val serialized = OmamoriJson.encode(payload)
        assertEquals(payload, OmamoriJson.decodeOrNull<WatchLivePayload>(serialized))

        val fields = OmamoriJson.codec.parseToJsonElement(serialized).jsonObject
        val legacy = OmamoriJson.decodeOrNull<WatchLivePayload>(JsonObject(fields - "monitoringPause").toString())
        assertEquals(MonitoringPause.NONE, legacy?.monitoringPause)
    }

    @Test
    fun `long running demo breathing transitions are fresh when published`() {
        for (state in listOf(OmamoriState.BREATHING, OmamoriState.CALM)) {
            val payload = snapshot.copy(isSimulated = true).toWatchLivePayload(state, 80, 200_000L)
            assertEquals(200_000L, payload.updatedAtEpochMs)
            assertEquals(state, payload.omamoriState)
            assertTrue(MeasurementFreshness.isFresh(payload.updatedAtEpochMs, 200_001L,
                MeasurementFreshness.WATCH_STATE_MAX_AGE_MS))
        }
    }

    @Test
    fun `publishing real data never makes an old heart rate fresh`() {
        val payload = snapshot.toWatchLivePayload(OmamoriState.CALM, 80, 300_000L)
        assertEquals(1_000L, payload.updatedAtEpochMs)
        assertFalse(MeasurementFreshness.isFresh(payload.updatedAtEpochMs, 300_001L,
            MeasurementFreshness.WATCH_STATE_MAX_AGE_MS))
    }

    @Test
    fun `unchanged measurement time does not make a live watch stale`() {
        val payload = snapshot.toWatchLivePayload(OmamoriState.RESTING, 0, 900_000L)
        assertEquals(900_000L, payload.liveAtEpochMs)
        assertTrue(MeasurementFreshness.isFreshAcrossDevices(payload.liveAtEpochMs, 900_100L,
            MeasurementFreshness.WATCH_STATE_MAX_AGE_MS))
        assertEquals(1_000L, payload.copy(publishedAtEpochMs = null).liveAtEpochMs)
    }

    @Test
    fun `cross device freshness tolerates bounded clock skew only`() {
        val max = MeasurementFreshness.WATCH_STATE_MAX_AGE_MS
        val tolerance = MeasurementFreshness.DEVICE_CLOCK_TOLERANCE_MS
        val now = 1_000_000L
        assertTrue(MeasurementFreshness.isFreshAcrossDevices(now + tolerance, now, max))
        assertFalse(MeasurementFreshness.isFreshAcrossDevices(now + tolerance + 1, now, max))
        assertTrue(MeasurementFreshness.isFreshAcrossDevices(now - max - tolerance, now, max))
        assertFalse(MeasurementFreshness.isFreshAcrossDevices(now - max - tolerance - 1, now, max))
    }

    @Test
    fun `watch state survives one screen-off heartbeat interval`() {
        // 画面オフ180秒 + 判定周期15秒 + サンプルの経過30秒
        assertTrue(MeasurementFreshness.isFresh(1_000L, 226_000L, MeasurementFreshness.WATCH_STATE_MAX_AGE_MS))
    }
}
