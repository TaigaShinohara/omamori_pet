package com.omamoripet.mobile.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 設定画面でまとめて求める健康データの読み取り（安静時心拍・気持ちの記録・今日の余裕）の状態。 */
class HealthDataAccessTest {

    private val allAllowed = MobileUiState(
        hasHealthConnectPermission = true,
        feelingHealthPermissionsGranted = 3,
        reservePermissionsGranted = 4,
        reservePermissionsTotal = 4
    )

    @Test
    fun mixedAttemptHistoryDoesNotAskForSleepTwice() {
        fun remaining(state: MobileUiState) = state.unaskedHealthPermissions(
            setOf("resting"), setOf("steps", "pulse", "sleep"), setOf("sleep", "hrv")
        )
        val older = MobileUiState(feelingHealthPermissionAttempted = true)
        assertEquals(setOf("resting", "hrv"), remaining(older))
        assertEquals(setOf("steps", "pulse"), remaining(MobileUiState(
            hasHealthConnectPermission = true, reservePermissionAttempted = true
        )))
        assertTrue(remaining(allAllowed).isEmpty())
        assertTrue(remaining(older.copy(hcPermissionAttempted = true, reservePermissionAttempted = true)).isEmpty())
    }

    @Test
    fun nothingAllowedYet() {
        val state = MobileUiState(reservePermissionsTotal = 4)
        assertEquals(HealthDataAccess.NONE, state.healthDataAccess)
        assertFalse(state.shouldOpenHealthDataSettings)
    }

    @Test
    fun askedOnlyFromHome_stillRequestsTheRest() {
        val state = MobileUiState(hasHealthConnectPermission = true, hcPermissionAttempted = true, reservePermissionsTotal = 4)
        assertEquals(HealthDataAccess.PARTIAL, state.healthDataAccess)
        assertFalse(state.shouldOpenHealthDataSettings)
    }

    @Test
    fun askedEverythingAndDeclined_opensSettings() {
        val state = MobileUiState(
            reservePermissionsTotal = 4,
            hcPermissionAttempted = true,
            feelingHealthPermissionAttempted = true,
            reservePermissionAttempted = true
        )
        assertEquals(HealthDataAccess.NONE, state.healthDataAccess)
        assertTrue(state.shouldOpenHealthDataSettings)
    }

    @Test
    fun everythingAllowed_opensSettingsToManage() {
        assertEquals(HealthDataAccess.ALL, allAllowed.healthDataAccess)
        assertTrue(allAllowed.shouldOpenHealthDataSettings)
    }

    @Test
    fun oneDataTypeMissing_isPartial() {
        assertEquals(HealthDataAccess.PARTIAL, allAllowed.copy(feelingHealthPermissionsGranted = 2).healthDataAccess)
        assertEquals(HealthDataAccess.PARTIAL, allAllowed.copy(reservePermissionsGranted = 3).healthDataAccess)
    }

    @Test
    fun periodPermissionIsNotPartOfHealthData() {
        val state = MobileUiState(hasPeriodPermission = true, reservePermissionsTotal = 4)
        assertEquals(HealthDataAccess.NONE, state.healthDataAccess)
    }

    @Test
    fun homeGuideAsksForSleepUntilItHasBeenAskedOnce() {
        assertTrue(MobileUiState().needsHealthDataGuide)
        // 以前のホームの案内で安静時心拍だけ許可した人にも、睡眠を案内する
        val restingOnly = MobileUiState(hasHealthConnectPermission = true, hcPermissionAttempted = true, reservePermissionsTotal = 4)
        assertTrue(restingOnly.needsHealthDataGuide)
        assertFalse(restingOnly.shouldOpenHealthDataSettings)
        // 睡眠を選ばなかった人には繰り返し出さない
        assertFalse(restingOnly.copy(feelingHealthPermissionAttempted = true).needsHealthDataGuide)
        // 睡眠が許可済みなら、歩数などが足りなくても出さない
        assertFalse(restingOnly.copy(hasSleepPermission = true).needsHealthDataGuide)
    }
}
