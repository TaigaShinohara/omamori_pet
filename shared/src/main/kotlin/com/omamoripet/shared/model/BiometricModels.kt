package com.omamoripet.shared.model

import kotlinx.serialization.Serializable

/**
 * お守りペットの現在状態。不安を煽らない非断定的な4状態に絞る。
 */
@Serializable
enum class OmamoriState {
    /** 落ち着いている・日常の安定した状態 */
    CALM,
    /** 静止中（平常時）に心拍ベースラインより高止まりしている気づき状態 */
    ELEVATED_AT_REST,
    /** 4-2-6 触覚呼吸ガイドを実施中 */
    BREATHING,
    /** 未装着・センサー準備中・待機中 */
    RESTING
}

@Serializable
enum class PetHeartRateColor {
    YELLOW,
    RED,
    PURPLE
}

/** 今日の余裕の段階（ふつう・少なめ・少ない）。 */
@Serializable
enum class ReserveLevel {
    NORMAL,
    LOWER,
    LOW
}

@Serializable
enum class BaselineSource {
    /** 初期目安値（まだ学習・同期データが不足） */
    DEFAULT_FALLBACK,
    /** ウォッチの静止時心拍から自動学習した個人基準値 */
    WATCH_LEARNED,
    /** Health Connect の安静時心拍レコードと連携した基準値 */
    HEALTH_CONNECT
}

@Serializable
enum class MotionState {
    /** 規定時間（例: 3分）連続で歩行・体動がない真の平常時 */
    STILL_CONFIRMED,
    /** 直近で移動・体動があった（階段・歩行の余韻による心拍上昇を除外） */
    RECENT_MOVEMENT,
    /** 時計が外されている */
    OFF_BODY
}

/**
 * いまの動きの強さ。[MotionState] は通知の判定に使う静止の確認、こちらは文字盤とペットの表示で
 * 「動いている間も判断できるか」を決めるのに使う。
 */
@Serializable
enum class ActivityLevel {
    /** 3 分以上じっとしている */
    STILL,
    /** 机仕事・家事・会話などの軽い動き。同じくらい動いているときのいつもの心拍と比べる */
    LIGHT,
    /** 歩行・運動中。心拍だけでは緊張と見分けられないので、気持ちは言わない */
    ACTIVE,
    /** 歩行・運動のあと、心拍が落ち着くのを待っている */
    RECOVERING
}

@Serializable
enum class AlertSuppressionReason {
    NONE,
    NOT_ON_BODY,
    RECENT_MOVEMENT,
    BELOW_THRESHOLD,
    DURATION_TOO_SHORT,
    IN_COOLDOWN,
    DAILY_LIMIT,
    QUIET_HOURS,
    SNOOZED,
    ALERTS_DISABLED,
    ALREADY_BREATHING
}

@Serializable
data class BiometricSnapshot(
    val currentHeartRateBpm: Int?,
    val restingBaselineBpm: Int,
    val baselineSource: BaselineSource,
    val motionState: MotionState,
    val isWatchOnBody: Boolean,
    val sustainedElevationSeconds: Int,
    val sampledAtEpochMs: Long,
    val isSimulated: Boolean = false,
    val sustainedPetElevationSeconds: Int = 0,
    /** 動きの強さ。分からないとき（古い保存や計測前）は null。 */
    val activityLevel: ActivityLevel? = null,
    /** 軽く動いているときのいつもの心拍。null なら安静時の基準から見積もる。 */
    val lightBaselineBpm: Int? = null,
    /** 軽い動きの基準より高い状態が、じっとしている間も含めて続いた秒数。 */
    val sustainedLightElevationSeconds: Int = 0
)

@Serializable
data class CalmEvaluation(
    val state: OmamoriState,
    val calmScore: Int,
    val deltaFromRestingBpm: Int?,
    val shouldTriggerAlert: Boolean,
    val suppressionReason: AlertSuppressionReason,
    val petHeartRateColor: PetHeartRateColor? = null
)

/**
 * アプリを閉じている間の計測を休んでいる理由。ペットが灰色のとき、文字盤とスマホがその理由として出す。
 * 許可がないことは本人が直せるので、おやすみ時間より先に伝える。
 */
@Serializable
enum class MonitoringPause {
    NONE,
    QUIET_HOURS,
    NO_BACKGROUND_PERMISSION
}

@Serializable
data class AlertPreferences(
    val alertsEnabled: Boolean = true,
    val elevationThresholdBpm: Int = 15,
    val requiredStillSeconds: Int = 180,
    val requiredSustainedSeconds: Int = 90,
    val cooldownMinutes: Int = 30,
    val quietHoursEnabled: Boolean = true,
    val quietHoursStartHour: Int = 23,
    val quietHoursEndHour: Int = 7,
    val snoozedUntilEpochMs: Long = 0L,
    val breathingHapticsEnabled: Boolean = true
)

@Serializable
enum class CalmEventAction {
    ALERT_SENT,
    BREATHING_COMPLETED,
    SNOOZED,
    RESOLVED_NATURALLY
}

@Serializable
data class CalmEventRecord(
    val id: String,
    val timestampEpochMs: Long,
    val peakBpm: Int,
    val restingBaselineBpm: Int,
    val sustainedSeconds: Int,
    val actionTaken: CalmEventAction,
    val isSimulated: Boolean = false
)

@Serializable
data class BreathingSessionRecord(
    val id: String,
    val startedAtEpochMs: Long,
    val durationSeconds: Int,
    val preBpm: Int?,
    val postBpm: Int?,
    val triggeredByAlert: Boolean,
    val isSimulated: Boolean = false
)
