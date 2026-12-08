package com.omamoripet.wear.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.RoborazziRule
import com.github.takahirom.roborazzi.captureRoboImage
import com.omamoripet.wear.data.WatchUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Wear side of the pre-delivery JVM verification (best effort):
 * the watch home screen rendered under Robolectric at a round-watch size.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w227dp-h227dp-xhdpi")
class WearScreenshotTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val roborazziRule = RoborazziRule(
        options = RoborazziRule.Options(captureType = RoborazziRule.CaptureType.None)
    )

    @Test
    fun home_default() {
        composeRule.setContent {
            OmamoriWearTheme {
                HomeWatchScreen(
                    uiState = WatchUiState(),
                    hasSensorPermission = true,
                    permissionDeniedBefore = false,
                    onRequestPermissions = {},
                    onOpenAppSettings = {},
                    onStartBreathing = {},
                    onSnooze1h = {},
                    onExitDemo = {},
                    onDismissCalibrationResult = {},
                    onOpenSettings = {}
                )
            }
        }
        composeRule.onRoot().captureRoboImage()
    }
}
