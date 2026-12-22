package com.omamoripet.mobile.data

import com.omamoripet.mobile.health.HealthConnectAvailability
import com.omamoripet.mobile.health.RestingHeartRateBaseline
import com.omamoripet.shared.model.ActivityLevel
import com.omamoripet.shared.model.BaselineSource
import com.omamoripet.shared.model.MotionState
import com.omamoripet.shared.model.OmamoriState
import com.omamoripet.shared.model.PetBodyTone
import com.omamoripet.shared.model.PetExpressionMode
import com.omamoripet.shared.model.PetHeartRateColor
import com.omamoripet.shared.model.PetVisualState
import com.omamoripet.shared.sync.OmamoriJson
import com.omamoripet.shared.sync.WatchLivePayload
import org.junit.Assert.*
import org.junit.Test

class MobileWatchStateTest {
    @Test
    fun `watch color follows the same baseline and state shown on the phone`() {
        val payload = WatchLivePayload(
            currentHeartRateBpm = 100,
            restingBaselineBpm = 65,
            baselineSource = BaselineSource.WATCH_LEARNED,
            motionState = MotionState.STILL_CONFIRMED,
            omamoriState = OmamoriState.ELEVATED_AT_REST,
            calmScore = 30,
            isWatchOnBody = true,
            isSimulated = false,
            updatedAtEpochMs = 1_000L,
            petHeartRateColor = PetHeartRateColor.RED
        )
        assertEquals(PetHeartRateColor.RED, MobileUiState().withWatchMeasurements(payload).petHeartRateColor)
        // ウォッチが学習した基準があれば、スマホに Health Connect の値があってもウォッチと同じ基準と色を出す
        val learnedWithHc = MobileUiState(healthConnectRestingBpm = 58).withWatchMeasurements(payload)
        assertEquals(PetHeartRateColor.RED, learnedWithHc.petHeartRateColor)
        assertEquals(65, learnedWithHc.restingBaselineBpm)
        assertEquals(BaselineSource.WATCH_LEARNED, learnedWithHc.baselineSource)
        // ウォッチがまだ学習しておらず、スマホの Health Connect の値と違う基準で判定していれば色を出さない
        val hcPayload = payload.copy(baselineSource = BaselineSource.HEALTH_CONNECT)
        assertNull(MobileUiState(healthConnectRestingBpm = 75).withWatchMeasurements(hcPayload).petHeartRateColor)
        assertEquals(
            PetHeartRateColor.RED,
            MobileUiState().withWatchMeasurements(payload.copy(omamoriState = OmamoriState.BREATHING)).petHeartRateColor
        )
        assertNull(
            MobileUiState(healthConnectRestingBpm = 75)
                .withWatchMeasurements(hcPayload.copy(omamoriState = OmamoriState.BREATHING)).petHeartRateColor
        )
        assertNull(MobileUiState().withWatchMeasurements(payload.copy(omamoriState = OmamoriState.CALM)).petHeartRateColor)
        assertNull(MobileUiState().withWatchMeasurements(payload.copy(omamoriState = OmamoriState.RESTING)).petHeartRateColor)
    }

    @Test
    fun `publication time keeps the watch live without renewing an old heart rate`() {
        val payload = WatchLivePayload(
            currentHeartRateBpm = 100, restingBaselineBpm = 65, baselineSource = BaselineSource.WATCH_LEARNED,
            motionState = MotionState.STILL_CONFIRMED, omamoriState = OmamoriState.ELEVATED_AT_REST,
            calmScore = 30, isWatchOnBody = true, isSimulated = false,
            updatedAtEpochMs = 1_000L, publishedAtEpochMs = 11_000L
        )
        val current = MobileUiState().withWatchMeasurements(payload)
        assertEquals(11_000L, current.lastWatchSyncMs)
        assertEquals(1_000L, current.watchHeartRateMeasuredAtMs)
        assertEquals(100, current.currentHeartRateBpm)

        val old = MobileUiState().withWatchMeasurements(payload.copy(publishedAtEpochMs = 900_000L))
        assertEquals(900_000L, old.lastWatchSyncMs)
        assertNull(old.currentHeartRateBpm)
        assertNull(old.watchHeartRateMeasuredAtMs)
        assertEquals(OmamoriState.RESTING, old.omamoriState)
    }

    @Test
    fun `disconnect and expiry remove all live measurements`() {
        for (state in listOf(OmamoriState.ELEVATED_AT_REST, OmamoriState.BREATHING)) {
            val expired = MobileUiState(
                omamoriState = state, currentHeartRateBpm = 100,
                motionState = MotionState.STILL_CONFIRMED, calmScore = 30, lastWatchSyncMs = 1_000L,
                petHeartRateColor = PetHeartRateColor.RED
            ).withoutWatchMeasurements()
            assertEquals(OmamoriState.RESTING, expired.omamoriState)
            assertNull(expired.currentHeartRateBpm)
            assertNull(expired.lastWatchSyncMs)
            assertNull(expired.petHeartRateColor)
            assertEquals(MotionState.OFF_BODY, expired.motionState)
            assertEquals(0, expired.calmScore)
        }
    }

    @Test
    fun `losing the watch connection preserves an explicit phone demo`() {
        val demo = MobileUiState(demoMode = MobileDemoMode.DEMO_CALM, isSimulated = true, currentHeartRateBpm = 66)
        assertEquals(demo, demo.withoutWatchMeasurements())
    }

    @Test
    fun `petVisualState resolves two-axis tone and mode consistently`() {
        // ウォッチがない人は灰色の寝顔にしない
        assertEquals(
            PetVisualState(PetBodyTone.GREEN, PetExpressionMode.CALM),
            MobileUiState().petVisualState
        )
        // 接続後の受信待ちと、受信後に手首から外したときは灰色の寝顔のまま
        assertEquals(
            PetVisualState(PetBodyTone.DATA_MISSING, PetExpressionMode.SLEEPING),
            MobileUiState(isWatchConnected = true).petVisualState
        )
        assertEquals(
            PetVisualState(PetBodyTone.DATA_MISSING, PetExpressionMode.SLEEPING),
            MobileUiState(lastWatchSyncMs = 1_000L).petVisualState
        )
        assertEquals(
            PetVisualState(PetBodyTone.RED, PetExpressionMode.BREATHING),
            MobileUiState(
                omamoriState = OmamoriState.BREATHING,
                petHeartRateColor = PetHeartRateColor.RED,
                lastWatchSyncMs = 1_000L
            ).petVisualState
        )
        assertEquals(
            PetVisualState(PetBodyTone.PURPLE, PetExpressionMode.ELEVATED),
            MobileUiState(
                omamoriState = OmamoriState.ELEVATED_AT_REST,
                petHeartRateColor = PetHeartRateColor.PURPLE,
                lastWatchSyncMs = 1_000L
            ).petVisualState
        )
        assertEquals(
            PetVisualState(PetBodyTone.RED, PetExpressionMode.ELEVATED),
            MobileUiState(
                omamoriState = OmamoriState.ELEVATED_AT_REST,
                petHeartRateColor = PetHeartRateColor.RED,
                isSimulated = true
            ).petVisualState
        )
    }

    @Test
    fun `health connect refresh preserves phone demo baseline and color while updating HC metadata`() {
        val demo = MobileUiState(
            demoMode = MobileDemoMode.DEMO_ELEVATED_AT_REST,
            omamoriState = OmamoriState.ELEVATED_AT_REST,
            currentHeartRateBpm = 94,
            restingBaselineBpm = 64,
            baselineSource = BaselineSource.DEFAULT_FALLBACK,
            petHeartRateColor = PetHeartRateColor.PURPLE,
            isSimulated = true
        )

        val updated = demo.withHealthConnectSnapshot(
            availability = HealthConnectAvailability.AVAILABLE,
            hasHealthConnectPermission = true,
            feelingHealthPermissionsGranted = 3,
            hasFeelingStepsPermission = true,
            hasFeelingHeartPermission = true,
            hasSleepPermission = true,
            hasPeriodPermission = true,
            baseline = RestingHeartRateBaseline(bpm = 78, measuredAtEpochMs = 123_456L),
            watchPayload = null
        )

        assertEquals(HealthConnectAvailability.AVAILABLE, updated.healthConnectAvailability)
        assertTrue(updated.hasHealthConnectPermission)
        assertEquals(3, updated.feelingHealthPermissionsGranted)
        assertTrue(updated.hasFeelingStepsPermission)
        assertTrue(updated.hasFeelingHeartPermission)
        assertTrue(updated.hasPeriodPermission)
        assertEquals(78, updated.healthConnectRestingBpm)
        assertEquals(123_456L, updated.healthConnectMeasuredAtMs)
        // Active demo state must not be overwritten
        assertEquals(64, updated.restingBaselineBpm)
        assertEquals(BaselineSource.DEFAULT_FALLBACK, updated.baselineSource)
        assertEquals(PetHeartRateColor.PURPLE, updated.petHeartRateColor)
    }

    @Test
    fun `health connect refresh preserves simulated watch state while updating HC cache`() {
        val simulatedWatch = MobileUiState(
            demoMode = MobileDemoMode.LIVE_WATCH,
            omamoriState = OmamoriState.ELEVATED_AT_REST,
            currentHeartRateBpm = 98,
            restingBaselineBpm = 62,
            baselineSource = BaselineSource.WATCH_LEARNED,
            petHeartRateColor = PetHeartRateColor.RED,
            isSimulated = true
        )

        val updated = simulatedWatch.withHealthConnectSnapshot(
            availability = HealthConnectAvailability.AVAILABLE,
            hasHealthConnectPermission = true,
            feelingHealthPermissionsGranted = 1,
            hasFeelingStepsPermission = true,
            hasFeelingHeartPermission = false,
            hasSleepPermission = false,
            hasPeriodPermission = false,
            baseline = RestingHeartRateBaseline(bpm = 75, measuredAtEpochMs = 999_000L),
            watchPayload = null
        )

        assertEquals(75, updated.healthConnectRestingBpm)
        assertEquals(999_000L, updated.healthConnectMeasuredAtMs)
        assertEquals(62, updated.restingBaselineBpm)
        assertEquals(BaselineSource.WATCH_LEARNED, updated.baselineSource)
        assertEquals(PetHeartRateColor.RED, updated.petHeartRateColor)
    }

    @Test
    fun `health connect refresh updates live non-simulated baseline and recalculates color`() {
        val live = MobileUiState(
            demoMode = MobileDemoMode.LIVE_WATCH,
            omamoriState = OmamoriState.ELEVATED_AT_REST,
            currentHeartRateBpm = 90,
            restingBaselineBpm = 65,
            baselineSource = BaselineSource.WATCH_LEARNED,
            petHeartRateColor = PetHeartRateColor.RED,
            isSimulated = false
        )

        val updated = live.withHealthConnectSnapshot(
            availability = HealthConnectAvailability.AVAILABLE,
            hasHealthConnectPermission = true,
            feelingHealthPermissionsGranted = 0,
            hasFeelingStepsPermission = false,
            hasFeelingHeartPermission = false,
            hasSleepPermission = false,
            hasPeriodPermission = false,
            baseline = RestingHeartRateBaseline(bpm = 85, measuredAtEpochMs = 500_000L),
            watchPayload = null
        )

        assertEquals(85, updated.healthConnectRestingBpm)
        assertEquals(500_000L, updated.healthConnectMeasuredAtMs)
        assertEquals(85, updated.restingBaselineBpm)
        assertEquals(BaselineSource.HEALTH_CONNECT, updated.baselineSource)
        assertNull(updated.petHeartRateColor)
    }

    @Test
    fun `health connect refresh keeps the baseline the watch learned`() {
        val live = MobileUiState(
            demoMode = MobileDemoMode.LIVE_WATCH,
            omamoriState = OmamoriState.ELEVATED_AT_REST,
            currentHeartRateBpm = 90,
            restingBaselineBpm = 65,
            baselineSource = BaselineSource.WATCH_LEARNED,
            petHeartRateColor = PetHeartRateColor.RED,
            isSimulated = false
        )
        val watch = WatchLivePayload(
            currentHeartRateBpm = 90, restingBaselineBpm = 65, baselineSource = BaselineSource.WATCH_LEARNED,
            motionState = MotionState.STILL_CONFIRMED, omamoriState = OmamoriState.ELEVATED_AT_REST,
            calmScore = 50, isWatchOnBody = true, isSimulated = false, updatedAtEpochMs = 1_000L,
            petHeartRateColor = PetHeartRateColor.RED
        )

        val updated = live.withHealthConnectSnapshot(
            availability = HealthConnectAvailability.AVAILABLE,
            hasHealthConnectPermission = true,
            feelingHealthPermissionsGranted = 0,
            hasFeelingStepsPermission = false,
            hasFeelingHeartPermission = false,
            hasSleepPermission = false,
            hasPeriodPermission = false,
            baseline = RestingHeartRateBaseline(bpm = 56, measuredAtEpochMs = 500_000L),
            watchPayload = watch
        )

        assertEquals(56, updated.healthConnectRestingBpm)
        assertEquals(65, updated.restingBaselineBpm)
        assertEquals(BaselineSource.WATCH_LEARNED, updated.baselineSource)
        assertEquals(PetHeartRateColor.RED, updated.petHeartRateColor)
    }

    @Test
    fun `the phone shows the activity sent by the watch and tolerates older watches`() {
        fun state(json: String) = MobileUiState(activityLevel = ActivityLevel.STILL)
            .withWatchMeasurements(OmamoriJson.decodeOrNull<WatchLivePayload>(json)!!)
        val base = """"currentHeartRateBpm":90,"restingBaselineBpm":65,"baselineSource":"WATCH_LEARNED",""" +
            """"motionState":"RECENT_MOVEMENT","omamoriState":"ELEVATED_AT_REST","calmScore":70,"isWatchOnBody":true,""" +
            """"isSimulated":false,"updatedAtEpochMs":1000,"petHeartRateColor":"YELLOW""""
        val light = state("""{$base,"activityLevel":"LIGHT"}""")
        assertEquals(ActivityLevel.LIGHT, light.activityLevel)
        assertEquals(PetHeartRateColor.YELLOW, light.petHeartRateColor)
        assertNull(state("{$base}").activityLevel)
    }
}
