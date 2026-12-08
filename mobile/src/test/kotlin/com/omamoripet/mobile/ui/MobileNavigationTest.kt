package com.omamoripet.mobile.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.omamoripet.mobile.data.MobileUiState
import com.omamoripet.mobile.ui.screens.HomeMobileScreen
import com.omamoripet.mobile.ui.screens.OnboardingScreen
import com.omamoripet.mobile.ui.theme.OmamoriM3Theme
import com.omamoripet.shared.model.OnboardingAnalyticsTracker
import java.util.concurrent.atomic.AtomicBoolean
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
        // First choice question appears after advancing.
        composeRule.onNodeWithText("What is on your mind most?").assertIsDisplayed()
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
                    onRecordFeeling = {}
                )
            }
        }
        composeRule.onNodeWithText("1-min Breath").performClick()
        assertTrue(opened.get())
    }
}
