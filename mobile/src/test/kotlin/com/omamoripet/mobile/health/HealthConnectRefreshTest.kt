package com.omamoripet.mobile.health

import com.omamoripet.shared.domain.MeasurementFreshness
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthConnectRefreshTest {
    private val required = setOf("read_resting_hr")
    private val now = 10_000_000_000L

    @Test
    fun `a failed background read keeps the cached baseline and does not persist or push`() {
        val outcome = resolveHealthConnectRefresh(
            grantedPermissions = required,
            requiredPermissions = required,
            readResult = Result.failure(SecurityException("background read not allowed")),
            cachedBpm = 58,
            cachedMeasuredAtMs = now - 60_000L,
            nowMs = now
        )
        assertTrue(outcome.hasPermission)
        assertEquals(RestingHeartRateBaseline(58, now - 60_000L), outcome.baseline)
        assertFalse(outcome.shouldPersist)
    }

    @Test
    fun `a failed read does not resurrect an expired cache`() {
        val outcome = resolveHealthConnectRefresh(
            grantedPermissions = required,
            requiredPermissions = required,
            readResult = Result.failure(IllegalStateException()),
            cachedBpm = 58,
            cachedMeasuredAtMs = now - MeasurementFreshness.HEALTH_CONNECT_MAX_AGE_MS - 1L,
            nowMs = now
        )
        assertNull(outcome.baseline)
        assertFalse(outcome.shouldPersist)
    }

    @Test
    fun `revoked permission clears the baseline`() {
        val outcome = resolveHealthConnectRefresh(
            grantedPermissions = emptySet(),
            requiredPermissions = required,
            readResult = Result.success(null),
            cachedBpm = 58,
            cachedMeasuredAtMs = now - 60_000L,
            nowMs = now
        )
        assertFalse(outcome.hasPermission)
        assertNull(outcome.baseline)
        assertTrue(outcome.shouldPersist)
    }

    @Test
    fun `a successful read replaces the cache`() {
        val fresh = RestingHeartRateBaseline(61, now - 1_000L)
        val outcome = resolveHealthConnectRefresh(required, required, Result.success(fresh), 58, now - 60_000L, now)
        assertEquals(fresh, outcome.baseline)
        assertTrue(outcome.shouldPersist)
    }
}
