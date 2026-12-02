package com.omamoripet.mobile.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class HealthConnectPermissionAttemptStoreTest {
    @get:Rule val temporaryFolder = TemporaryFolder()
    private val job = SupervisorJob()
    private val dataStore by lazy {
        PreferenceDataStoreFactory.create(scope = CoroutineScope(job + Dispatchers.IO)) {
            File(temporaryFolder.root, "omamori_mobile_prefs.preferences_pb")
        }
    }

    @After fun closeStore() = runBlocking { job.cancelAndJoin() }

    @Test
    fun `permission attempts default to false and persist independently per group`() = runBlocking {
        val store = HealthConnectPermissionAttemptStore(dataStore)
        assertEquals(
            HealthConnectPermissionAttempts(
                restingHeartRate = false,
                feelingHealth = false,
                period = false
            ),
            HealthConnectPermissionAttemptStore.read(dataStore.data.first())
        )

        store.markFeelingHealthAttempted()
        assertEquals(
            HealthConnectPermissionAttempts(
                restingHeartRate = false,
                feelingHealth = true,
                period = false
            ),
            HealthConnectPermissionAttemptStore.read(dataStore.data.first())
        )

        store.markPeriodAttempted()
        assertEquals(
            HealthConnectPermissionAttempts(
                restingHeartRate = false,
                feelingHealth = true,
                period = true
            ),
            HealthConnectPermissionAttemptStore.read(dataStore.data.first())
        )

        store.markRestingHeartRateAttempted()
        assertEquals(
            HealthConnectPermissionAttempts(
                restingHeartRate = true,
                feelingHealth = true,
                period = true
            ),
            HealthConnectPermissionAttemptStore.read(dataStore.data.first())
        )
    }

    @Test
    fun `feeling health recovery opens Health Connect settings when attempted or fully granted`() {
        assertFalse(
            MobileUiState(
                feelingHealthPermissionsGranted = 0,
                feelingHealthPermissionAttempted = false
            ).shouldOpenFeelingHealthSettings
        )
        assertFalse(
            MobileUiState(
                feelingHealthPermissionsGranted = 2,
                feelingHealthPermissionAttempted = false
            ).shouldOpenFeelingHealthSettings
        )
        assertTrue(
            MobileUiState(
                feelingHealthPermissionsGranted = 0,
                feelingHealthPermissionAttempted = true
            ).shouldOpenFeelingHealthSettings
        )
        assertTrue(
            MobileUiState(
                feelingHealthPermissionsGranted = 2,
                feelingHealthPermissionAttempted = true
            ).shouldOpenFeelingHealthSettings
        )
        assertTrue(
            MobileUiState(
                feelingHealthPermissionsGranted = 3,
                feelingHealthPermissionAttempted = false
            ).shouldOpenFeelingHealthSettings
        )
    }

    @Test
    fun `period recovery opens Health Connect settings when attempted or already granted`() {
        assertFalse(
            MobileUiState(
                hasPeriodPermission = false,
                periodPermissionAttempted = false
            ).shouldOpenPeriodSettings
        )
        assertTrue(
            MobileUiState(
                hasPeriodPermission = false,
                periodPermissionAttempted = true
            ).shouldOpenPeriodSettings
        )
        assertTrue(
            MobileUiState(
                hasPeriodPermission = true,
                periodPermissionAttempted = false
            ).shouldOpenPeriodSettings
        )
        assertTrue(
            MobileUiState(
                hasPeriodPermission = true,
                periodPermissionAttempted = true
            ).shouldOpenPeriodSettings
        )
    }
}
