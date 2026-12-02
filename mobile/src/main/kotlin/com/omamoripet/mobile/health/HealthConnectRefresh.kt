package com.omamoripet.mobile.health

import com.omamoripet.shared.domain.MeasurementFreshness

/**
 * Health Connect の安静時心拍を読み直した結果、何を表示・保存・Watch へ送るかを決める。
 *
 * 読み取りの失敗（バックグラウンドでの読み取り制限など）は権限の喪失と区別し、
 * 保存済みの基準値を消さない・Watch にも送らない。
 */
internal data class HealthConnectRefreshOutcome(
    val hasPermission: Boolean,
    val baseline: RestingHeartRateBaseline?,
    /** false のときは保存済みの値を書き換えず、Watch にも送らない。 */
    val shouldPersist: Boolean
)

internal fun resolveHealthConnectRefresh(
    grantedPermissions: Set<String>,
    requiredPermissions: Set<String>,
    readResult: Result<RestingHeartRateBaseline?>,
    cachedBpm: Int?,
    cachedMeasuredAtMs: Long?,
    nowMs: Long
): HealthConnectRefreshOutcome {
    val hasPermission = grantedPermissions.containsAll(requiredPermissions)
    if (!hasPermission) {
        return HealthConnectRefreshOutcome(hasPermission = false, baseline = null, shouldPersist = true)
    }
    if (readResult.isSuccess) {
        return HealthConnectRefreshOutcome(hasPermission = true, baseline = readResult.getOrNull(), shouldPersist = true)
    }
    val cached = cachedBpm?.takeIf {
        MeasurementFreshness.isFresh(cachedMeasuredAtMs, nowMs, MeasurementFreshness.HEALTH_CONNECT_MAX_AGE_MS)
    }?.let { RestingHeartRateBaseline(it, cachedMeasuredAtMs!!) }
    return HealthConnectRefreshOutcome(hasPermission = true, baseline = cached, shouldPersist = false)
}
