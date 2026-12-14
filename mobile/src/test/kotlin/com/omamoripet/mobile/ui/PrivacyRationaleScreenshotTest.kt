package com.omamoripet.mobile.ui

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.RoborazziRule
import com.github.takahirom.roborazzi.captureRoboImage
import com.omamoripet.mobile.PrivacyRationaleActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** データとプライバシーの画面（Activity ごと撮る）。読み取る項目と端末内処理のアイコンを確かめる。 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "ja-w411dp-h891dp-xhdpi")
class PrivacyRationaleScreenshotTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<PrivacyRationaleActivity>()

    @get:Rule
    val roborazziRule = RoborazziRule(
        options = RoborazziRule.Options(captureType = RoborazziRule.CaptureType.None)
    )

    @Test
    fun privacyRationale_ja() {
        composeRule.onRoot().captureRoboImage()
    }
}
