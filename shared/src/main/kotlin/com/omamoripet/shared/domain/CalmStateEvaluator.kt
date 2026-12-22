package com.omamoripet.shared.domain

import com.omamoripet.shared.model.ActivityLevel
import com.omamoripet.shared.model.AlertPreferences
import com.omamoripet.shared.model.AlertSuppressionReason
import com.omamoripet.shared.model.BiometricSnapshot
import com.omamoripet.shared.model.CalmEvaluation
import com.omamoripet.shared.model.MotionState
import com.omamoripet.shared.model.OmamoriState
import com.omamoripet.shared.model.PetHeartRateColor
import kotlin.math.roundToInt

/**
 * 実測値のみ（現在心拍・安静時ベースライン・静止判定・装着状態）から
 * お守りペットの状態と「平常時なのに心拍が高い」通知可否を決定論的に評価する。
 */
object CalmStateEvaluator {
    const val PET_ELEVATION_THRESHOLD_BPM = 7
    private const val PET_YELLOW_THRESHOLD_BPM = 10
    private const val PET_ELEVATION_REQUIRED_SECONDS = 30
    /** 軽く動いている間は心拍が揺れやすいので、じっとしているときより差も長さも大きく取る。 */
    const val LIGHT_ELEVATION_THRESHOLD_BPM = 10
    private const val LIGHT_YELLOW_THRESHOLD_BPM = 15
    const val LIGHT_ELEVATION_REQUIRED_SECONDS = 60
    const val MAX_ALERTS_PER_DAY = 3

    fun evaluate(
        snapshot: BiometricSnapshot,
        isBreathingActive: Boolean,
        lastAlertEpochMs: Long,
        currentHourOfDay: Int,
        preferences: AlertPreferences,
        alertsSentToday: Int = 0
    ): CalmEvaluation {
        if (!snapshot.isWatchOnBody || snapshot.motionState == MotionState.OFF_BODY || snapshot.currentHeartRateBpm == null) {
            return CalmEvaluation(
                state = OmamoriState.RESTING,
                calmScore = 0,
                deltaFromRestingBpm = null,
                shouldTriggerAlert = false,
                suppressionReason = AlertSuppressionReason.NOT_ON_BODY
            )
        }

        val currentBpm = snapshot.currentHeartRateBpm
        val delta = currentBpm - snapshot.restingBaselineBpm
        val isStill = snapshot.motionState == MotionState.STILL_CONFIRMED
        // 軽く動いている間は、同じくらい動いているときのいつもの心拍と比べる
        val isLight = !isStill && snapshot.activityLevel == ActivityLevel.LIGHT
        val lightDelta = currentBpm -
            (snapshot.lightBaselineBpm ?: LightActivityBaselineLearner.provisionalBpm(snapshot.restingBaselineBpm))
        val calmScore = computeCalmScore(
            delta = if (isLight) lightDelta else delta,
            isMoving = !isStill && !isLight,
            isBreathingActive = isBreathingActive
        )
        val lightElevationReached = lightDelta >= LIGHT_ELEVATION_THRESHOLD_BPM &&
            snapshot.sustainedLightElevationSeconds >= LIGHT_ELEVATION_REQUIRED_SECONDS
        val alertElevationReached = isStill &&
            delta >= preferences.elevationThresholdBpm &&
            snapshot.sustainedElevationSeconds >= preferences.requiredSustainedSeconds
        val petElevationReached = isStill &&
            delta >= PET_ELEVATION_THRESHOLD_BPM &&
            // 軽く動いている間から高いままなら、じっとした直後に数え直さない
            (snapshot.sustainedPetElevationSeconds >= PET_ELEVATION_REQUIRED_SECONDS || lightElevationReached)
        val petHeartRateColor = when {
            isStill -> resolvePetHeartRateColor(
                delta = delta,
                alertElevationReached = alertElevationReached,
                petElevationReached = petElevationReached,
                elevationThresholdBpm = preferences.elevationThresholdBpm
            )
            isLight && lightElevationReached -> resolvePetHeartRateColor(
                delta = lightDelta,
                alertElevationReached = lightDelta >= preferences.elevationThresholdBpm &&
                    snapshot.sustainedLightElevationSeconds >= preferences.requiredSustainedSeconds,
                petElevationReached = lightDelta >= LIGHT_YELLOW_THRESHOLD_BPM,
                elevationThresholdBpm = preferences.elevationThresholdBpm
            )
            else -> null
        }

        if (isBreathingActive) {
            return CalmEvaluation(
                state = OmamoriState.BREATHING,
                calmScore = calmScore,
                deltaFromRestingBpm = delta,
                shouldTriggerAlert = false,
                suppressionReason = AlertSuppressionReason.ALREADY_BREATHING,
                petHeartRateColor = petHeartRateColor
            )
        }

        // 動いている間は通知しない。軽い動きなら、ペットと文字盤の言葉だけを変える
        if (!isStill) {
            return CalmEvaluation(
                state = if (isLight && lightElevationReached) OmamoriState.ELEVATED_AT_REST else OmamoriState.CALM,
                calmScore = calmScore,
                deltaFromRestingBpm = delta,
                shouldTriggerAlert = false,
                suppressionReason = AlertSuppressionReason.RECENT_MOVEMENT,
                petHeartRateColor = petHeartRateColor
            )
        }

        val suppression = when {
            delta < preferences.elevationThresholdBpm -> AlertSuppressionReason.BELOW_THRESHOLD
            !alertElevationReached -> AlertSuppressionReason.DURATION_TOO_SHORT
            else -> resolveAlertSuppression(
                nowEpochMs = snapshot.sampledAtEpochMs,
                lastAlertEpochMs = lastAlertEpochMs,
                currentHourOfDay = currentHourOfDay,
                preferences = preferences,
                alertsSentToday = alertsSentToday
            )
        }

        return CalmEvaluation(
            state = if (petElevationReached || alertElevationReached) OmamoriState.ELEVATED_AT_REST else OmamoriState.CALM,
            calmScore = calmScore,
            deltaFromRestingBpm = delta,
            shouldTriggerAlert = suppression == AlertSuppressionReason.NONE,
            suppressionReason = suppression,
            petHeartRateColor = petHeartRateColor
        )
    }

    fun resolvePetHeartRateColor(
        delta: Int,
        alertElevationReached: Boolean,
        petElevationReached: Boolean,
        elevationThresholdBpm: Int
    ): PetHeartRateColor? {
        // 小さな心拍差はペットに早めに表示し、赤・紫と通知には従来の判定を使う。
        val bpmAboveThreshold = delta - elevationThresholdBpm
        return when {
            alertElevationReached && bpmAboveThreshold >= 25 -> PetHeartRateColor.PURPLE
            alertElevationReached && bpmAboveThreshold >= 15 -> PetHeartRateColor.RED
            petElevationReached && delta >= PET_YELLOW_THRESHOLD_BPM -> PetHeartRateColor.YELLOW
            alertElevationReached && bpmAboveThreshold >= 5 -> PetHeartRateColor.YELLOW
            else -> null
        }
    }

    private fun resolveAlertSuppression(
        nowEpochMs: Long,
        lastAlertEpochMs: Long,
        currentHourOfDay: Int,
        preferences: AlertPreferences,
        alertsSentToday: Int
    ): AlertSuppressionReason {
        if (!preferences.alertsEnabled) {
            return AlertSuppressionReason.ALERTS_DISABLED
        }
        if (nowEpochMs < preferences.snoozedUntilEpochMs) {
            return AlertSuppressionReason.SNOOZED
        }
        if (preferences.quietHoursEnabled && isWithinQuietHours(currentHourOfDay, preferences.quietHoursStartHour, preferences.quietHoursEndHour)) {
            return AlertSuppressionReason.QUIET_HOURS
        }
        val cooldownMs = preferences.cooldownMinutes * 60_000L
        if (lastAlertEpochMs > 0L && (nowEpochMs - lastAlertEpochMs) < cooldownMs) {
            return AlertSuppressionReason.IN_COOLDOWN
        }
        if (alertsSentToday >= MAX_ALERTS_PER_DAY) {
            return AlertSuppressionReason.DAILY_LIMIT
        }
        return AlertSuppressionReason.NONE
    }

    fun isWithinQuietHours(hour: Int, startHour: Int, endHour: Int): Boolean {
        val normalized = ((hour % 24) + 24) % 24
        return if (startHour == endHour) {
            false
        } else if (startHour < endHour) {
            normalized in startHour until endHour
        } else {
            normalized >= startHour || normalized < endHour
        }
    }

    private fun computeCalmScore(
        delta: Int,
        isMoving: Boolean,
        isBreathingActive: Boolean
    ): Int {
        // 歩行・活動中の心拍上昇は自然な反応なのでスコアを大きく落とさない
        val effectiveDelta = when {
            isBreathingActive -> (delta * 0.5f).roundToInt().coerceAtLeast(0)
            isMoving -> (delta * 0.35f).roundToInt().coerceAtLeast(0)
            else -> delta.coerceAtLeast(0)
        }
        return (100 - effectiveDelta * 2).coerceIn(25, 100)
    }
}
