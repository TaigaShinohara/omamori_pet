package com.omamoripet.mobile.ui.screens

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.omamoripet.mobile.R
import com.omamoripet.mobile.ui.theme.LocalAnimationsEnabled
import com.omamoripet.shared.model.OnboardingAnalyticsTracker
import com.omamoripet.shared.model.OnboardingAnswers
import com.omamoripet.shared.model.OnboardingDeviceStyle
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class OnboardingRestoreTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun restoringOnNextQuestionKeepsThePreviousAnswer() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val restoration = StateRestorationTester(compose)
        val tracker = OnboardingAnalyticsTracker()
        var saved: OnboardingAnswers? = null
        restoration.setContent {
            CompositionLocalProvider(LocalAnimationsEnabled provides false) {
                MaterialTheme {
                    OnboardingScreen(tracker, onFinishToBreathing = {}, onFinishToHome = {},
                        onSkip = { saved = it }, onTryLater = {})
                }
            }
        }
        compose.onNodeWithText(context.getString(R.string.ob_next)).performClick()
        compose.onNodeWithText(context.getString(R.string.ob_p3_opt2)).performClick()
        compose.mainClock.advanceTimeBy(1_500)
        compose.onNodeWithText(context.getString(R.string.ob_steps_title)).assertExists()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText(context.getString(R.string.ob_steps_title)).assertExists()
        compose.onNodeWithText(context.getString(R.string.ob_skip)).performClick()
        compose.runOnIdle { assertEquals(OnboardingDeviceStyle.PHONE_ONLY, saved?.deviceStyle) }
    }
}
