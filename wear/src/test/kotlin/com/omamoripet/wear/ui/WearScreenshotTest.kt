package com.omamoripet.wear.ui

import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziRule
import com.github.takahirom.roborazzi.captureRoboImage
import com.omamoripet.shared.model.BaselineSource
import com.omamoripet.shared.model.BiometricSnapshot
import com.omamoripet.shared.model.MotionState
import com.omamoripet.wear.breathing.BreathPhase
import com.omamoripet.wear.breathing.BreathingUiState
import com.omamoripet.wear.data.WatchUiState
import com.omamoripet.wear.data.evaluate
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Wear side of the pre-delivery JVM verification (best effort):
 * the watch screens rendered under Robolectric on a round screen,
 * composed like wear's MainActivity so the always-dark page background is drawn.
 *
 * 撮り方の決まり（docs/UI_VERIFICATION.md）：
 * - 時刻表示（TimeText）が実行のたびに変わらないよう、時計を [FIXED_NOW_MS] に固定する。
 *   時計を読む materialcore を Robolectric の時計に向けるために [Config.instrumentedPackages] を使う。
 * - 監査の条件の代表：日本語の丸画面（227dp）と、小さい丸画面（192dp）＋文字1.3倍。
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(
    sdk = [35],
    qualifiers = "w227dp-h227dp-round-xhdpi",
    instrumentedPackages = ["androidx.wear.compose.materialcore"]
)
class WearScreenshotTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val roborazziRule = RoborazziRule(
        options = RoborazziRule.Options(captureType = RoborazziRule.CaptureType.None)
    )

    @Before
    fun fixClock() {
        SystemClock.setCurrentTimeMillis(FIXED_NOW_MS)
    }

    /** 実アプリと同じ構成。ページ背景は SwipeDismissableNavHost が塗る。 */
    private fun capture(content: @Composable () -> Unit) {
        composeRule.setContent {
            OmamoriWearTheme {
                AppScaffold(timeText = {}) {
                    SwipeDismissableNavHost(
                        navController = rememberSwipeDismissableNavController(),
                        startDestination = "screen"
                    ) {
                        composable("screen") { content() }
                    }
                }
            }
        }
        composeRule.onRoot().captureRoboImage(
            roborazziOptions = RoborazziOptions(
                recordOptions = RoborazziOptions.RecordOptions(applyDeviceCrop = true)
            )
        )
    }

    private fun captureHome(uiState: WatchUiState) = capture {
        HomeWatchScreen(
            uiState = uiState,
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

    /** 2回目の「吐く」の途中。動きを止めて、何度撮っても同じ画像にする。 */
    private fun captureBreathing() = capture {
        CompositionLocalProvider(LocalWearAnimationsEnabled provides false) {
            BreathingWatchScreen(
                breathingState = BreathingUiState(
                    isRunning = true,
                    phase = BreathPhase.EXHALE,
                    phaseDurationMs = 6_000,
                    remainingSecondsInPhase = 4,
                    cycleIndex = 2
                ),
                visualState = calmOnWrist().petVisualState,
                onStop = {},
                onDoneBack = {}
            )
        }
    }

    /** 装着して静止中に心拍が届いた「おだやか」。判定は実際の評価器に任せる。 */
    private fun calmOnWrist(): WatchUiState {
        val snapshot = BiometricSnapshot(
            currentHeartRateBpm = 62,
            restingBaselineBpm = 65,
            baselineSource = BaselineSource.WATCH_LEARNED,
            motionState = MotionState.STILL_CONFIRMED,
            isWatchOnBody = true,
            sustainedElevationSeconds = 0,
            sampledAtEpochMs = FIXED_NOW_MS
        )
        val base = WatchUiState(snapshot = snapshot)
        return base.copy(evaluation = base.evaluate(snapshot))
    }

    /** 起動直後で、最初の心拍がまだ届いていない状態。 */
    @Test
    fun home_default() = captureHome(WatchUiState())

    @Test
    @Config(qualifiers = "+ja")
    fun home_ja() = captureHome(calmOnWrist())

    @Test
    @Config(qualifiers = "+ja-w192dp-h192dp", fontScale = 1.3f)
    fun home_ja_smallLargeText() = captureHome(calmOnWrist())

    @Test
    @Config(qualifiers = "+ja")
    fun breathing_ja() = captureBreathing()

    @Test
    @Config(qualifiers = "+ja-w192dp-h192dp", fontScale = 1.3f)
    fun breathing_ja_smallLargeText() = captureBreathing()

    private companion object {
        const val FIXED_NOW_MS = 1_700_000_000_000L
    }
}
