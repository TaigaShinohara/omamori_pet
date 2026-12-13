package com.omamoripet.mobile.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.RoborazziRule
import com.github.takahirom.roborazzi.captureRoboImage
import com.omamoripet.mobile.data.FeelingRecord
import com.omamoripet.mobile.data.MobileUiState
import com.omamoripet.mobile.health.HealthConnectAvailability
import com.omamoripet.shared.model.BreathingSessionRecord
import com.omamoripet.shared.model.Feeling
import com.omamoripet.mobile.ui.screens.HistoryMobileScreen
import com.omamoripet.mobile.ui.screens.HomeMobileScreen
import com.omamoripet.mobile.R
import com.omamoripet.mobile.ui.screens.ChoiceQuestionPage
import com.omamoripet.mobile.ui.screens.OnboardingMockFocus
import com.omamoripet.mobile.ui.screens.OnboardingScreen
import com.omamoripet.mobile.ui.screens.StepPage
import com.omamoripet.mobile.ui.screens.ValuePage
import com.omamoripet.mobile.ui.screens.SettingsMobileScreen
import com.omamoripet.mobile.ui.theme.OmamoriM3Theme
import com.omamoripet.shared.domain.DayReserve
import com.omamoripet.shared.domain.ReserveSignal
import com.omamoripet.shared.domain.SignalReview
import com.omamoripet.shared.domain.SignalVerdict
import com.omamoripet.shared.model.OmamoriState
import com.omamoripet.shared.model.OnboardingAnalyticsTracker
import com.omamoripet.shared.model.OnboardingValuePriority
import com.omamoripet.shared.model.PraiseSelector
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
 * Coverage: first screen after launch (home), onboarding entry and
 * key onboarding pages (question, week value, steps), history (empty) and settings.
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
    fun home_lowReserve() {
        composeRule.setContent {
            OmamoriM3Theme {
                HomeMobileScreen(
                    uiState = MobileUiState(
                        omamoriState = OmamoriState.CALM,
                        currentHeartRateBpm = 68,
                        restingBaselineBpm = 62,
                        isWatchConnected = true,
                        lastWatchSyncMs = 1_700_000_000_000L,
                        aiAdviceText = "Steady and calm.",
                        dayReserve = DayReserve(sleepShortMinutes = 110, restingAboveBpm = 6, hardFeeling = true)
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
        composeRule.onNodeWithText("Today may be a lighter-reserve day").performScrollTo().performClick()
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun home_bodyChange() {
        composeRule.setContent {
            OmamoriM3Theme {
                HomeMobileScreen(
                    uiState = MobileUiState(
                        omamoriState = OmamoriState.CALM,
                        currentHeartRateBpm = 70,
                        restingBaselineBpm = 62,
                        isWatchConnected = true,
                        lastWatchSyncMs = 1_700_000_000_000L,
                        aiAdviceText = "Steady and calm.",
                        dayReserve = DayReserve(
                            restingAboveBpm = 8, hrvLowPercent = 28,
                            skinTempAboveC = 0.8, respiratoryAbove = 2.4
                        )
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
        composeRule.onNodeWithText("Your body may be changing today").performScrollTo().performClick()
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun settings_healthData() {
        composeRule.setContent {
            OmamoriM3Theme {
                SettingsMobileScreen(
                    uiState = MobileUiState(
                        healthConnectAvailability = HealthConnectAvailability.AVAILABLE,
                        reservePermissionsTotal = 4,
                        reserveSkinTemperatureSupported = true,
                        signalReviews = listOf(
                            SignalReview(ReserveSignal.SLEEP, SignalVerdict.MATCHES, 31),
                            SignalReview(ReserveSignal.RESTING, SignalVerdict.NOT_MATCHING, 31),
                            SignalReview(ReserveSignal.HRV, SignalVerdict.NOT_ENOUGH, 6)
                        )
                    ),
                    onUpdatePreferences = {},
                    onRequestHealthConnect = {},
                    onRequestFeelingHealth = {},
                    onRequestFeelingPeriod = {},
                    onRequestReserveHealth = {},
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
        composeRule.onNodeWithText("Health Data & AI").performClick()
        composeRule.onNodeWithText("Checked against your notes").performScrollTo()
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

    /** 質問のページは、質問の見出しと3つの選択肢だけ（補足文を置かない）。 */
    @Test
    fun onboarding_question() {
        composeRule.setContent {
            OmamoriM3Theme {
                ChoiceQuestionPage(
                    title = stringResource(R.string.ob_p2_title),
                    options = listOf(
                        stringResource(R.string.ob_p2_opt1),
                        stringResource(R.string.ob_p2_opt2),
                        stringResource(R.string.ob_p2_opt3)
                    ),
                    selectedIndex = null,
                    praisePool = listOf("a", "b", "c"),
                    praiseSelector = PraiseSelector(),
                    animationsEnabled = false,
                    onLockChange = {},
                    onAnswered = {},
                    onAdvance = {}
                )
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    /** 「いつもの落ち着きを知りたい」を選んだ人の価値ページ：1週間の気持ちと深呼吸の並び。 */
    @Test
    fun onboarding_valueWeek() {
        composeRule.setContent {
            OmamoriM3Theme {
                ValuePage(
                    priority = OnboardingValuePriority.FEELING_WEEK_FIRST,
                    isCurrentPage = true,
                    animationsEnabled = false,
                    onNext = {}
                )
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    /** ステップ1：ホームの見本で、ペットの周りに輪が付く。 */
    @Test
    fun onboarding_stepPet() {
        composeRule.setContent {
            OmamoriM3Theme {
                StepPage(
                    stepNumber = 1,
                    title = stringResource(R.string.ob_p9_title),
                    body = stringResource(R.string.ob_p9_body),
                    focus = OnboardingMockFocus.PET,
                    isCurrentPage = true,
                    animationsEnabled = false,
                    onNext = {}
                )
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    /** ステップ3：同じ見本で、気持ちの顔の行が主役になり「いい感じ」が残った状態。 */
    @Test
    fun onboarding_stepFeelings() {
        composeRule.setContent {
            OmamoriM3Theme {
                StepPage(
                    stepNumber = 3,
                    title = stringResource(R.string.ob_p11_title),
                    body = stringResource(R.string.ob_p11_body),
                    focus = OnboardingMockFocus.FEELINGS,
                    isCurrentPage = true,
                    animationsEnabled = false,
                    onNext = {}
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
    fun history_weekGlance() {
        val zone = java.time.ZoneId.of("Asia/Tokyo")
        val today = java.time.LocalDate.of(2026, 12, 11)
        fun at(daysAgo: Long, hour: Int): Long =
            today.minusDays(daysAgo).atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
        composeRule.setContent {
            OmamoriM3Theme {
                HistoryMobileScreen(
                    uiState = MobileUiState(
                        feelingRecords = listOf(
                            FeelingRecord("f3", Feeling.GOOD, at(0, 8)),
                            FeelingRecord("f2", Feeling.ANXIOUS, at(1, 22)),
                            FeelingRecord("f1", Feeling.LOW, at(1, 9)),
                            FeelingRecord("f0", Feeling.IRRITATED, at(4, 18))
                        ),
                        breathingSessions = listOf(
                            BreathingSessionRecord("b2", at(0, 7), 60, 78, 72, false, false),
                            BreathingSessionRecord("b1", at(1, 23), 60, null, null, false, false),
                            BreathingSessionRecord("b0", at(5, 12), 60, null, null, false, false)
                        )
                    ),
                    onTryBreathing = {},
                    onOpenFeeling = {},
                    initialToday = today,
                    zoneId = zone,
                    todayProvider = { today }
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
                    onRequestReserveHealth = {},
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
