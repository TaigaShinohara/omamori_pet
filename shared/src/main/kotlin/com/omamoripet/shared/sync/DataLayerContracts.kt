package com.omamoripet.shared.sync

import com.omamoripet.shared.model.ActivityLevel
import com.omamoripet.shared.model.AlertPreferences
import com.omamoripet.shared.model.BaselineSource
import com.omamoripet.shared.model.BiometricSnapshot
import com.omamoripet.shared.model.BreathingSessionRecord
import com.omamoripet.shared.model.CalmEventRecord
import com.omamoripet.shared.model.MonitoringPause
import com.omamoripet.shared.model.MotionState
import com.omamoripet.shared.model.OmamoriState
import com.omamoripet.shared.model.PetHeartRateColor
import com.omamoripet.shared.model.ReserveLevel
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

object DataLayerPaths {
    const val WATCH_LIVE_STATE = "/omamori/watch_live_state"
    const val PHONE_BASELINE_AND_ADVICE = "/omamori/phone_baseline_and_advice"
    const val PHONE_FEELING_FACE = "/omamori/phone_feeling_face"
    const val BREATHING_SESSION = "/omamori/breathing_session"
    const val CALM_EVENT = "/omamori/calm_event"
    const val FEELING_CONTEXT = "/omamori/feeling_context"
    const val ALERT_PREFERENCES = "/omamori/alert_preferences"
    const val BREATHING_CAPABILITY = "omamori_breathing_v2"
    const val COMMAND_START_BREATHING = "/omamori/command/start_breathing"
    const val COMMAND_EXIT_DEMO = "/omamori/command/exit_demo"
    const val KEY_PAYLOAD = "payload_json"
}

@Serializable
data class WatchLivePayload(
    val currentHeartRateBpm: Int?,
    val restingBaselineBpm: Int,
    val baselineSource: BaselineSource,
    val motionState: MotionState,
    val omamoriState: OmamoriState,
    val calmScore: Int,
    val isWatchOnBody: Boolean,
    val isSimulated: Boolean,
    val updatedAtEpochMs: Long,
    val petHeartRateColor: PetHeartRateColor? = null,
    /** watch が送った時刻。[updatedAtEpochMs] は計測時刻。古い watch は送らない。 */
    val publishedAtEpochMs: Long? = null,
    /** アプリを閉じている間の計測を休んでいる理由。古い watch は送らない。 */
    val monitoringPause: MonitoringPause = MonitoringPause.NONE,
    /** 動きの強さ。古い watch は送らない。 */
    val activityLevel: ActivityLevel? = null
) {
    /** watch が生きて状態を知らせた時刻。接続と状態の鮮度はこれで判定する。 */
    val liveAtEpochMs: Long get() = publishedAtEpochMs ?: updatedAtEpochMs
}

/** Demo transitions have a publication time; live measurements retain their actual sample age. */
fun BiometricSnapshot.toWatchLivePayload(
    state: OmamoriState,
    calmScore: Int,
    publishedAtEpochMs: Long,
    petHeartRateColor: PetHeartRateColor? = null,
    monitoringPause: MonitoringPause = MonitoringPause.NONE
): WatchLivePayload = WatchLivePayload(
    currentHeartRateBpm = currentHeartRateBpm,
    restingBaselineBpm = restingBaselineBpm,
    baselineSource = baselineSource,
    motionState = motionState,
    omamoriState = state,
    calmScore = calmScore,
    isWatchOnBody = isWatchOnBody,
    isSimulated = isSimulated,
    updatedAtEpochMs = if (isSimulated) publishedAtEpochMs else sampledAtEpochMs,
    petHeartRateColor = petHeartRateColor,
    publishedAtEpochMs = publishedAtEpochMs,
    monitoringPause = monitoringPause,
    activityLevel = activityLevel
)

@Serializable
data class PhoneBaselinePayload(
    val healthConnectRestingBpm: Int?,
    val restingMeasuredAtEpochMs: Long?,
    val latestAiAdviceText: String?,
    val aiSourceLabel: String?,
    val updatedAtEpochMs: Long,
    /** 今日の余裕の段階。古い phone は送らない。 */
    val reserveLevel: ReserveLevel? = null,
    /** この時刻を過ぎたら段階を使わない（phone の現地時間で次の 0 時）。 */
    val reserveValidUntilEpochMs: Long? = null,
    /** 前夜の睡眠スコア（0〜100）。記録がない日と古い phone は送らない。 */
    val sleepScore: Int? = null,
    /** この時刻を過ぎたらスコアを使わない（phone の現地時間で次の 0 時）。 */
    val sleepScoreValidUntilEpochMs: Long? = null,
    /** 前夜の睡眠が目標の時間より短い。スコアと同じ期限で使う。古い phone は送らない。 */
    val sleepShort: Boolean = false
)

@Serializable
data class PreferencesSyncPayload(
    val preferences: AlertPreferences,
    val updatedAtEpochMs: Long,
    val revisions: Map<String, PreferenceRevision>? = null
)

object OmamoriJson {
    val codec: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    inline fun <reified T> encode(value: T): String = codec.encodeToString(value)

    inline fun <reified T> decodeOrNull(raw: String?): T? {
        if (raw.isNullOrBlank()) return null
        return runCatching { codec.decodeFromString<T>(raw) }.getOrNull()
    }
}
