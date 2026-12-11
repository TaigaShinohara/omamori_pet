package com.omamoripet.mobile.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.RoborazziRule
import com.github.takahirom.roborazzi.captureRoboImage
import com.omamoripet.mobile.data.MobileUiState
import com.omamoripet.mobile.health.HealthConnectAvailability
import com.omamoripet.mobile.ui.screens.HistoryMobileScreen
import com.omamoripet.mobile.ui.screens.HomeMobileScreen
import com.omamoripet.mobile.ui.screens.OnboardingScreen
import com.omamoripet.mobile.ui.screens.SettingsMobileScreen
import com.omamoripet.mobile.ui.theme.OmamoriM3Theme
import com.omamoripet.shared.model.OmamoriState
import com.omamoripet.shared.model.OnboardingAnalyticsTracker
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Pre-delivery UI verification on the JVM (no emulator in the build VM).
 * Golden images live in src/test/screenshots and are recorded with
 * `recordRoborazziDebug` and checked with `verifyRoborazziDebug`.
 * Coverage: first screen after launch (home), onboarding entry,
 * history (empty) and settings.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class MobileScreenshotTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val roborazziRule = RoborazziRule(
        options = RoborazziRule.Options(captureType = RoborazziRule.CaptureType.None)
    )

    @Test
    fun home_firstScreen_phoneOnly() {
        composeRule.setContent {
            OmamoriM3Theme {
                HomeMobileScreen(
                    uiState = MobileUiState(),
                    onOpenBreathing = {},
                    onTriggerWatchBreathing = {},
                    onRefreshAi = {},
                    onRequestHealthConnect = {},
                    onOpenHealthConnectSettings = {},
                    onUpdateHealthConnect = {},
                    onDismissHealthConnect = {},
                    onDismissWatchGuide = {},
                    onExitDemo = {},
                    onRecordFeeling = {}
                )
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun home_calmWatchConnected() {
        composeRule.setContent {
            OmamoriM3Theme {
                HomeMobileScreen(
                    uiState = MobileUiState(
                        omamoriState = OmamoriState.CALM,
                        currentHeartRateBpm = 62,
                        restingBaselineBpm = 65,
                        isWatchConnected = true,
                        lastWatchSyncMs = 1_700_000_000_000L,
                        aiAdviceText = "Steady and calm."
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
                    onRecordFeeling = {}
                )
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun home_phoneOnly_longNoteAndHealthConnect() {
        composeRule.setContent {
            OmamoriM3Theme {
                HomeMobileScreen(
                    uiState = MobileUiState(
                        healthConnectAvailability = HealthConnectAvailability.AVAILABLE,
                        hasCompletedFirstBreathing = true,
                        aiAdviceText = "Today is a quiet moment to stay at your own pace and let the evening settle around you. " +
                            "Take a slow breath whenever you like."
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
                    onRecordFeeling = {}
                )
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun onboarding_entry() {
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
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun history_empty() {
        composeRule.setContent {
            OmamoriM3Theme {
                HistoryMobileScreen(
                    uiState = MobileUiState(),
                    onTryBreathing = {},
                    onOpenFeeling = {}
                )
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun settings_default() {
        composeRule.setContent {
            OmamoriM3Theme {
                SettingsMobileScreen(
                    uiState = MobileUiState(),
                    onUpdatePreferences = {},
                    onRequestHealthConnect = {},
                    onRequestFeelingHealth = {},
                    onRequestFeelingPeriod = {},
                    onOpenHealthConnectSettings = {},
                    onUpdateHealthConnect = {},
                    onPrepareGeminiNano = {},
                    onVerifyAiGeneration = {},
                    onOpenPrivacyRationale = {},
                    onReplayOnboarding = {},
                    onResetOnboardingAnswers = {},
                    onSelectDemoMode = {},
                    onClearDemoHistory = {}
                )
            }
        }
        composeRule.onRoot().captureRoboImage()
    }
}
