package com.omamoripet.mobile.ui.screens

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.omamoripet.mobile.R
import com.omamoripet.mobile.data.MobileUiState
import com.omamoripet.mobile.ui.components.LivePaperScene
import com.omamoripet.mobile.ui.theme.LocalAnimationsEnabled
import com.omamoripet.mobile.ui.theme.OmamoriM3Theme
import com.omamoripet.shared.domain.SleepScoreSummary
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Isolated state: no health permissions, writes to the diary or changes to system settings. */
class PaperExperienceTest {
    @get:Rule val compose = createComposeRule()

    @Test fun daylightPetAndBreathing() = exercise(false, 1f, true)
    @Test fun nightWithLargeTextAndReducedMotion() = exercise(true, 2f, false)

    private fun exercise(dark: Boolean, fontScale: Float, animate: Boolean) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val breathing = mutableStateOf(false)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            OmamoriM3Theme(darkTheme = dark) {
                CompositionLocalProvider(
                    LocalAnimationsEnabled provides animate,
                    LocalDensity provides Density(LocalDensity.current.density, fontScale)
                ) {
                    LivePaperScene {
                        Surface(Modifier.fillMaxSize()) {
                            if (breathing.value) {
                                BreathingMobileScreen(
                                    hapticsEnabled = false,
                                    onBack = {},
                                    onCompleted = {},
                                    elapsedRealtimeMs = { 0L }
                                )
                            } else {
                                BoxWithConstraints {
                                    HomeMobileScreen(
                                        uiState = MobileUiState(
                                            todaySleepScore = SleepScoreSummary(
                                                score = 82, totalMinutes = 435, durationPoints = 35
                                            )
                                        ),
                                        isExpanded = maxWidth >= ExpandedHomeWidth,
                                        onOpenBreathing = { breathing.value = true },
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
                        }
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(500L)
        val pet = compose.onNodeWithContentDescription(context.getString(R.string.app_name))
        if (context.resources.configuration.screenWidthDp.dp >= ExpandedHomeWidth) {
            val sleep = compose.onNodeWithText(context.getString(R.string.sleep_score_card_title))
            val left = pet.fetchSemanticsNode().boundsInRoot
            val right = sleep.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertTrue("The sleep card must occupy the supporting pane", right.left >= left.right)
        }
        pet.assertHasClickAction().performClick()
        compose.mainClock.advanceTimeBy(1_000L)
        // Scrolling needs a layout frame between attempts on short landscape screens.
        compose.mainClock.autoAdvance = true
        val start = compose.onNodeWithText(context.getString(R.string.cta_breathe_phone))
        start.performScrollTo().assertIsDisplayed()
        compose.mainClock.autoAdvance = false
        start.performClick()
        compose.mainClock.advanceTimeBy(500L)
        // The cue and cycle are exposed as one live region to avoid competing announcements.
        val announcement = context.getString(
            R.string.breathing_announce,
            context.getString(R.string.breathing_inhale),
            context.getString(R.string.breathing_cycle_progress, 1, 5)
        )
        // The breathing loop keeps drawing. Advance a bounded gesture instead of waiting for idle.
        val cue = compose.onNodeWithContentDescription(announcement.withoutLineBreakControls())
        if (!cue.isDisplayed()) {
            compose.onRoot().performTouchInput { swipeUp() }
            compose.mainClock.advanceTimeBy(500L)
        }
        cue.assertIsDisplayed()
    }
}
