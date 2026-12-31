package com.omamoripet.mobile.ui

import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollTo
import com.omamoripet.mobile.rememberWatchBreathingAction
import com.omamoripet.mobile.ai.AiBackendStatus
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import com.omamoripet.mobile.data.FeelingRecord
import com.omamoripet.mobile.data.MobileDemoMode
import com.omamoripet.mobile.data.MobileUiState
import com.omamoripet.mobile.health.HealthConnectAvailability
import com.omamoripet.mobile.ui.screens.HomeMobileScreen
import com.omamoripet.mobile.ui.screens.OnboardingScreen
import com.omamoripet.mobile.ui.screens.SettingsHealthScreen
import com.omamoripet.mobile.ui.screens.SettingsMobileScreen
import com.omamoripet.mobile.ui.screens.SettingsSampleScreen
import com.omamoripet.mobile.ui.theme.LocalAnimationsEnabled
import com.omamoripet.mobile.ui.theme.OmamoriM3Theme
import com.omamoripet.shared.model.AlertPreferences
import com.omamoripet.shared.model.Feeling
import com.omamoripet.shared.model.OnboardingAnalyticsTracker
import com.omamoripet.shared.model.OnboardingAnswers
import com.omamoripet.shared.model.OnboardingDeviceStyle
import java.util.concurrent.atomic.AtomicBoolean
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Robolectric screen-transition / logic checks that run alongside the
 * screenshot tests as part of the pre-delivery JVM verification.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class MobileNavigationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun onboarding_nextAdvancesToFirstQuestion() {
        composeRule.setContent {
            OmamoriM3Theme {
                OnboardingScreen(
                    analyticsTracker = OnboardingAnalyticsTracker(),
                    onFinishToBreathing = {},
                    onFinishToHome = {},
                    onSkip = {},
                    onTryLater = {}
                )
            }
        }
        // Entry (hook) page is shown first.
        composeRule.onNodeWithText("For days you feel restless for no clear reason.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Next").performClick()
        // The only question (watch or not) appears after advancing.
        composeRule.onNodeWithText("Do you have a Pixel Watch?").assertIsDisplayed()
    }

    @Test
    fun watchRetryAndLateWatchStartDismissOldFailure() {
        val snackbar = SnackbarHostState()
        var canOfferPhone by mutableStateOf(true)
        var reply = false
        var phoneStarts = 0
        lateinit var send: () -> Unit
        composeRule.setContent {
            send = rememberWatchBreathingAction(
                start = { CompletableDeferred(reply) },
                canOfferPhone = canOfferPhone,
                snackbar = snackbar,
                openPhone = { phoneStarts++ }
            )
        }
        composeRule.runOnIdle { send() }
        val old = composeRule.runOnIdle { checkNotNull(snackbar.currentSnackbarData) }
        composeRule.runOnIdle {
            reply = true
            send()
        }
        composeRule.runOnIdle {
            assertEquals(null, snackbar.currentSnackbarData)
            old.performAction()
            reply = false
            send()
        }
        composeRule.runOnIdle {
            checkNotNull(snackbar.currentSnackbarData)
            canOfferPhone = false
        }
        composeRule.runOnIdle {
            assertEquals(null, snackbar.currentSnackbarData)
            canOfferPhone = true
        }
        composeRule.runOnIdle {
            assertEquals(0, phoneStarts)
            assertEquals(null, snackbar.currentSnackbarData)
            send()
        }
        composeRule.runOnIdle { checkNotNull(snackbar.currentSnackbarData).performAction() }
        composeRule.runOnIdle { assertEquals(1, phoneStarts) }
    }

    @Test
    fun successfulRetryRemovesQueuedWatchFailureOnly() {
        val snackbar = SnackbarHostState()
        lateinit var scope: CoroutineScope
        lateinit var send: () -> Unit
        var reply = false
        composeRule.setContent {
            scope = rememberCoroutineScope()
            send = rememberWatchBreathingAction(
                start = { CompletableDeferred(reply) },
                canOfferPhone = true,
                snackbar = snackbar,
                openPhone = { error("No phone launch expected") }
            )
        }
        composeRule.runOnIdle { scope.launch { snackbar.showSnackbar("Other message") } }
        composeRule.runOnIdle { send() }
        composeRule.runOnIdle {
            reply = true
            send()
        }
        composeRule.runOnIdle {
            val other = checkNotNull(snackbar.currentSnackbarData)
            assertEquals("Other message", other.visuals.message)
            other.dismiss()
        }
        composeRule.runOnIdle { assertEquals(null, snackbar.currentSnackbarData) }
    }

    @Test
    fun home_breathingButtonFiresCallback() {
        val opened = AtomicBoolean(false)
        composeRule.setContent {
            OmamoriM3Theme {
                HomeMobileScreen(
                    uiState = MobileUiState(),
                    onOpenBreathing = { opened.set(true) },
                    onTriggerWatchBreathing = {},
                    onRefreshAi = {},
                    onRequestHealthConnect = {},
                    onOpenHealthConnectSettings = {},
                    onUpdateHealthConnect = {},
                    onDismissHealthConnect = {},
                    onDismissWatchGuide = {},
                    onExitDemo = {},
                    onRecordFeeling = {},
                    onUndoFeeling = {}
                )
            }
        }
        composeRule.onNodeWithText("1-min Breath").performClick()
        assertTrue(opened.get())
    }

    @Test
    fun onboarding_fourPagesReachTheFirstBreathWithTheDeviceAnswer() {
        var answered: OnboardingAnswers? = null
        composeRule.setContent {
            OmamoriM3Theme {
                CompositionLocalProvider(LocalAnimationsEnabled provides false) {
                    OnboardingScreen(
                        analyticsTracker = OnboardingAnalyticsTracker(),
                        onFinishToBreathing = { answered = it },
                        onFinishToHome = {},
                        onSkip = {},
                        onTryLater = {}
                    )
                }
            }
        }
        composeRule.onNodeWithText("Next").performClick()
        composeRule.onNodeWithText("I'll try on my phone only for now").performClick()
        composeRule.mainClock.advanceTimeBy(1_500)
        composeRule.onNodeWithText("Just three things").assertIsDisplayed()
        composeRule.onNodeWithText("Next").performClick()
        composeRule.onNodeWithText("Try one breath").performClick()
        composeRule.mainClock.advanceTimeBy(7_000)
        composeRule.onNodeWithText("Start 1-min Breath").performClick()
        assertEquals(OnboardingDeviceStyle.PHONE_ONLY, answered?.deviceStyle)
    }

    @Test
    fun practice_stopDoesNotCountAsCompletionAndCanRestart() {
        var completions = 0
        var locked = false
        composeRule.setContent {
            OmamoriM3Theme {
                com.omamoripet.mobile.ui.screens.TryItBreathingPage(
                    completed = false,
                    hapticsEnabled = false,
                    animationsEnabled = false,
                    onLockChange = { locked = it },
                    onCompletedTry = { completions++ },
                    onStartBreathing = {}, onGoHome = {}, onTryLater = {}
                )
            }
        }
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithText("Try one breath").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.mainClock.advanceTimeBy(5_800)
        assertTrue(locked)
        composeRule.onNodeWithText("Stop").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(1_000)
        assertEquals(false, locked)
        assertEquals(0, completions)
        composeRule.onNodeWithText("Try one breath").assertIsDisplayed()
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithText("Try one breath").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.mainClock.advanceTimeBy(6_200)
        assertEquals(1, completions)
        assertEquals(false, locked)
    }

    @Test
    fun home_undoRemovesTheLatestRecordAndASecondTapDoesNotAddOne() {
        var recorded = 0
        var undone: String? = null
        composeRule.setContent {
            OmamoriM3Theme {
                HomeMobileScreen(
                    uiState = MobileUiState(
                        feelingRecords = listOf(FeelingRecord("f1", Feeling.ANXIOUS, System.currentTimeMillis()))
                    ),
                    onOpenBreathing = {},
                    onTriggerWatchBreathing = {},
                    onRefreshAi = {},
                    onRequestHealthConnect = {},
                    onOpenHealthConnectSettings = {},
                    onUpdateHealthConnect = {},
                    onDismissHealthConnect = {},
                    onDismissWatchGuide = {},
                    onExitDemo = {},
                    onRecordFeeling = { recorded++ },
                    onUndoFeeling = { undone = it }
                )
            }
        }
        composeRule.onNodeWithContentDescription("Anxious").performScrollTo().assertIsNotEnabled().performClick()
        composeRule.onNodeWithText("Undo").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(0, recorded)
        assertEquals("f1", undone)
    }

    @Test
    fun settings_alertControlsAppearOnlyWithAWatch() {
        var state by mutableStateOf(MobileUiState())
        var openedWatchSetup = 0
        setSettings(state = { state }, onOpenWatchSetup = { openedWatchSetup++ })
        composeRule.onNodeWithText("Heart rate alerts while still").assertDoesNotExist()
        composeRule.onNodeWithText("Connect Pixel Watch").assertIsDisplayed().performClick()
        assertEquals(1, openedWatchSetup)

        // つながっていても心拍が届くまでは、つなぎ方の入口を残す
        state = MobileUiState(isWatchConnected = true)
        composeRule.onNodeWithText("Heart rate alerts while still").assertIsDisplayed()
        composeRule.onNodeWithText("No heart rate from your watch yet").assertIsDisplayed().performClick()
        assertEquals(2, openedWatchSetup)

        state = MobileUiState(isWatchConnected = true, watchSetupCompleted = true)
        composeRule.onNodeWithText("No heart rate from your watch yet").assertDoesNotExist()
    }

    @Test
    fun settings_alertAmountIsChosenByName() {
        var saved: AlertPreferences? = null
        setSettings(state = { MobileUiState(isWatchConnected = true) }, onUpdate = { saved = it })
        composeRule.onNodeWithText("Fewer alerts").assertDoesNotExist()
        composeRule.onNodeWithText("Standard · Alert at 15 bpm above usual").performScrollTo().performClick()
        composeRule.onNodeWithText("Standard").assertIsSelected()
        composeRule.onNodeWithText("Fewer alerts").performScrollTo().performClick()
        assertEquals(20, saved?.elevationThresholdBpm)
    }

    @Test
    fun settings_rowsOpenTheirScreens() {
        val opened = mutableListOf<String>()
        setSettings(
            state = { MobileUiState() },
            onOpenHealthData = { opened += "health" },
            onOpenSamples = { opened += "samples" }
        )
        composeRule.onNodeWithText("Health data").performScrollTo().performClick()
        composeRule.onNodeWithText("Try sample screens").performScrollTo().performClick()
        assertEquals(listOf("health", "samples"), opened)
    }

    @Test
    fun settingsHealth_recoveryAndPeriodPermissionsStaySeparate() {
        var state by mutableStateOf(
            MobileUiState(
                healthConnectAvailability = HealthConnectAvailability.AVAILABLE,
                hcPermissionAttempted = true,
                feelingHealthPermissionAttempted = true,
                reservePermissionAttempted = true
            )
        )
        val actions = mutableListOf<String>()
        composeRule.setContent {
            OmamoriM3Theme {
                SettingsHealthScreen(
                    uiState = state,
                    onBack = {},
                    onRequestHealthData = { actions += "health" },
                    onRequestFeelingPeriod = { actions += "period" },
                    onOpenHealthConnectSettings = { actions += "settings" },
                    onUpdateHealthConnect = { actions += "update" },
                    onPrepareGeminiNano = {}
                )
            }
        }
        composeRule.onNodeWithText("Permission off. Breathing still works.").assertExists()
        composeRule.onNodeWithText("Open Settings").performScrollTo().performClick()
        composeRule.onNodeWithText("Allow").performScrollTo().performClick()
        state = state.copy(healthConnectAvailability = HealthConnectAvailability.UPDATE_REQUIRED)
        composeRule.onNodeWithText("Update").performScrollTo().performClick()
        composeRule.onNodeWithText("Allow").assertDoesNotExist()
        state = state.copy(healthConnectAvailability = HealthConnectAvailability.UNAVAILABLE)
        composeRule.onNodeWithText("Update").assertDoesNotExist()
        composeRule.onNodeWithText("Open Settings").assertDoesNotExist()
        assertEquals(listOf("settings", "period", "update"), actions)
    }

    @Test
    fun settingsHealth_aiRowOnlyWhenThereIsSomethingToDo() {
        var state by mutableStateOf(MobileUiState())
        var prepared = 0
        composeRule.setContent {
            OmamoriM3Theme {
                SettingsHealthScreen(
                    uiState = state,
                    onBack = {},
                    onRequestHealthData = {},
                    onRequestFeelingPeriod = {},
                    onOpenHealthConnectSettings = {},
                    onUpdateHealthConnect = {},
                    onPrepareGeminiNano = { prepared++ }
                )
            }
        }
        composeRule.onNodeWithText("Smarter notes").assertDoesNotExist()

        state = MobileUiState(aiBackendStatus = AiBackendStatus.GEMINI_NANO_DOWNLOADABLE)
        composeRule.onNodeWithText("Prepare").performScrollTo().performClick()
        assertEquals(1, prepared)

        state = MobileUiState(aiBackendStatus = AiBackendStatus.GEMINI_NANO_AVAILABLE)
        composeRule.onNodeWithText("Smarter notes").assertExists()
        composeRule.onNodeWithText("Prepare").assertDoesNotExist()

        state = MobileUiState(aiPrepareFailed = true)
        composeRule.onNodeWithText("Couldn't prepare. Using standard calm notes.").assertExists()
    }

    @Test
    fun settingsSamples_offersTheNowScreenOnceASampleIsChosen() {
        var state by mutableStateOf(MobileUiState())
        var shown = 0
        var chosen: MobileDemoMode? = null
        composeRule.setContent {
            OmamoriM3Theme {
                SettingsSampleScreen(
                    uiState = state,
                    onBack = {},
                    onSelectDemoMode = { chosen = it },
                    onShowOnNow = { shown++ },
                    onClearDemoHistory = {}
                )
            }
        }
        composeRule.onNodeWithText("See it on Home").assertDoesNotExist()
        composeRule.onNodeWithText("Elevated at rest").performClick()
        assertEquals(MobileDemoMode.DEMO_ELEVATED_AT_REST, chosen)

        state = MobileUiState(demoMode = MobileDemoMode.DEMO_ELEVATED_AT_REST)
        composeRule.onNodeWithText("See it on Home").performScrollTo().performClick()
        assertEquals(1, shown)
    }

    private fun setSettings(
        state: () -> MobileUiState,
        onUpdate: (AlertPreferences) -> Unit = {},
        onOpenHealthData: () -> Unit = {},
        onOpenSamples: () -> Unit = {},
        onOpenWatchSetup: () -> Unit = {}
    ) {
        composeRule.setContent {
            OmamoriM3Theme {
                SettingsMobileScreen(
                    uiState = state(),
                    onUpdatePreferences = onUpdate,
                    onOpenHealthData = onOpenHealthData,
                    onOpenSamples = onOpenSamples,
                    onOpenPrivacyRationale = {},
                    onReplayOnboarding = {},
                    onOpenWatchSetup = onOpenWatchSetup
                )
            }
        }
    }
}
