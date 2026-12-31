package com.omamoripet.wear.ui

import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziRule
import com.github.takahirom.roborazzi.captureRoboImage
import com.omamoripet.shared.model.BaselineSource
import com.omamoripet.shared.model.ActivityLevel
import com.omamoripet.shared.model.BiometricSnapshot
import com.omamoripet.shared.model.Feeling
import com.omamoripet.shared.model.FeelingFace
import com.omamoripet.shared.model.MotionState
import com.omamoripet.shared.model.PetBodyTone
import com.omamoripet.shared.model.PetExpressionMode
import com.omamoripet.shared.model.PetHeartRateColor
import com.omamoripet.shared.model.PetVisualState
import com.omamoripet.wear.breathing.BreathPhase
import com.omamoripet.wear.breathing.BreathingUiState
import com.omamoripet.wear.data.SimulationScenario
import com.omamoripet.wear.data.WatchFeelingContext
import com.omamoripet.wear.data.WatchUiState
import com.omamoripet.wear.data.evaluate
import com.omamoripet.wear.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.hypot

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
    private fun capture(
        advanceMs: Long? = null,
        beforeCapture: () -> Unit = {},
        content: @Composable () -> Unit
    ) {
        // 途中の時点を撮るときは、描画の時計を手で進める
        if (advanceMs != null) composeRule.mainClock.autoAdvance = false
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
        if (advanceMs != null) composeRule.mainClock.advanceTimeBy(advanceMs)
        beforeCapture()
        composeRule.onRoot().captureRoboImage(
            roborazziOptions = RoborazziOptions(
                recordOptions = RoborazziOptions.RecordOptions(applyDeviceCrop = true)
            )
        )
    }

    private fun captureHome(
        uiState: WatchUiState,
        hasBackgroundPermission: Boolean = true,
        hasSensorPermission: Boolean = true,
        denied: Boolean = false,
        beforeCapture: () -> Unit = {}
    ) = capture(beforeCapture = beforeCapture) {
        HomeContent(uiState, hasBackgroundPermission, hasSensorPermission, denied)
    }

    @Composable
    private fun HomeContent(
        uiState: WatchUiState,
        hasBackgroundPermission: Boolean = true,
        hasSensorPermission: Boolean = true,
        denied: Boolean = false
    ) {
        HomeWatchScreen(
            uiState = uiState,
            hasSensorPermission = hasSensorPermission,
            hasBackgroundPermission = hasBackgroundPermission,
            permissionDeniedBefore = denied,
            onRequestPermissions = {},
            onOpenAppSettings = {},
            onStartBreathing = {},
            onSnooze1h = {},
            onExitDemo = {},
            onDismissCalibrationResult = {},
            onOpenSettings = {}
        )
    }

    private fun captureSettings(hasSensorPermission: Boolean, isCalibrating: Boolean) = capture(
        // 一覧の 4 番目（目安の計測）を画面の中ほどに出す
        beforeCapture = { composeRule.onNode(hasScrollToNodeAction()).performScrollToIndex(3) }
    ) {
        DemoSettingsWatchScreen(
            settingsState = DemoSettingsUiState(
                alertsEnabled = true,
                snoozedUntilEpochMs = 0L,
                simulationScenario = SimulationScenario.LIVE_SENSORS,
                isCalibrating = isCalibrating,
                calibrationRemainingSeconds = if (isCalibrating) 42 else 0
            ),
            hasSensorPermission = hasSensorPermission,
            hasNotificationPermission = true,
            hasBackgroundPermission = true,
            onRequestBackgroundPermission = {},
            onRequestOrOpenNotificationSettings = {},
            onSelectScenario = {},
            onToggleAlerts = {},
            onSnooze1h = {},
            onStartCalibration = {},
            onOpenFeelingContext = {}
        )
    }

    /** 2回目の「吐く」の途中。動きを止めて、何度撮っても同じ画像にする。 */
    private fun captureBreathing() = capture {
        CompositionLocalProvider(LocalWearAnimationsEnabled provides false) {
            Breathing(BreathPhase.EXHALE, phaseDurationMs = 6_000, remainingSeconds = 4, cycle = 2)
        }
    }

    /**
     * 完了の画面。赤から始めた想定。
     * 既定は心拍が少し下がった場合（101 → 98）。[postBpm] を [preBpm] 以上にすると下がらなかった場合になる。
     */
    private fun captureCompleted(preBpm: Int? = 101, postBpm: Int? = 98) = capture {
        CompositionLocalProvider(LocalWearAnimationsEnabled provides false) {
            BreathingWatchScreen(
                breathingState = BreathingUiState(
                    isRunning = false,
                    phase = BreathPhase.COMPLETED,
                    cycleIndex = 5,
                    preBpm = preBpm,
                    postBpm = postBpm
                ),
                visualState = veryHighPet,
                onStop = {},
                onDoneBack = {}
            )
        }
    }

    /** 通常の動き。3回目の「吸う」4秒のうち、約2秒の時点。 */
    private fun captureBreathingInMotion(
        visualState: PetVisualState = calmOnWrist().petVisualState
    ) = capture(advanceMs = 2_000L) {
        Breathing(BreathPhase.INHALE, phaseDurationMs = 4_000, remainingSeconds = 2, cycle = 3, visualState)
    }

    @Composable
    private fun Breathing(
        phase: BreathPhase,
        phaseDurationMs: Int,
        remainingSeconds: Int,
        cycle: Int,
        visualState: PetVisualState = calmOnWrist().petVisualState
    ) {
        BreathingWatchScreen(
            breathingState = BreathingUiState(
                isRunning = true,
                phase = phase,
                phaseDurationMs = phaseDurationMs,
                remainingSecondsInPhase = remainingSeconds,
                cycleIndex = cycle
            ),
            visualState = visualState,
            onStop = {},
            onDoneBack = {}
        )
    }

    private fun assertAnnounced(description: String) {
        composeRule.onNodeWithContentDescription(description)
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
    }

    private fun assertSecondsShown(count: Int) {
        composeRule.onAllNodesWithText("あと", substring = true).assertCountEquals(count)
    }

    /** 進み具合はペットと点だけ。秒数は出さず、読み上げは何回目かも知らせる。 */
    @Test
    @Config(qualifiers = "+ja")
    fun breathing_ja_motion() {
        captureBreathingInMotion()
        with(composeRule.activity) {
            val cycle = getString(R.string.breathing_cycle_progress, 3, 5)
            assertAnnounced(getString(R.string.breathing_announce, getString(R.string.breathing_inhale), cycle))
            composeRule.onNodeWithContentDescription(cycle).assertExists()
        }
        assertSecondsShown(0)
    }

    @Test
    @Config(qualifiers = "+ja-w192dp-h192dp", fontScale = 1.3f)
    fun breathing_ja_motion_smallLargeText() {
        captureBreathingInMotion()
        assertSecondsShown(0)
    }

    /** 心拍がかなり高め（赤）から始めても、呼吸中のペットと点は青磁になる。 */
    @Test
    @Config(qualifiers = "+ja")
    fun breathing_ja_fromRed_motion() {
        captureBreathingInMotion(veryHighPet)
    }

    /** 完了の画面も青磁のまま（よろこびの瞬間に赤へ戻さない）。 */
    @Test
    @Config(qualifiers = "+ja")
    fun breathing_ja_fromRed_completed() {
        captureCompleted()
        assertThanksOnce()
        assertFitsRoundScreen(string(R.string.breathing_back))
    }

    /** 装着して静止中に心拍が届いた「おだやか」。判定は実際の評価器に任せる。 */
    private fun calmOnWrist(): WatchUiState = stillOnWrist(bpm = 62, sustainedSeconds = 0)

    /** 静止中の心拍が目安より +15（黄：心拍が高め）。 */
    private fun highOnWrist(): WatchUiState = stillOnWrist(bpm = 80, sustainedSeconds = 60).also {
        assertEquals(PetHeartRateColor.YELLOW, it.evaluation.petHeartRateColor)
    }

    /** 静止中の心拍が目安より +33（赤：心拍がかなり高め）。 */
    private fun veryHighOnWrist(): WatchUiState = stillOnWrist(bpm = 98, sustainedSeconds = 120).also {
        assertEquals(PetHeartRateColor.RED, it.evaluation.petHeartRateColor)
    }

    private fun stillOnWrist(bpm: Int, sustainedSeconds: Int): WatchUiState {
        val snapshot = BiometricSnapshot(
            currentHeartRateBpm = bpm,
            restingBaselineBpm = 65,
            baselineSource = BaselineSource.WATCH_LEARNED,
            motionState = MotionState.STILL_CONFIRMED,
            isWatchOnBody = true,
            sustainedElevationSeconds = sustainedSeconds,
            sampledAtEpochMs = FIXED_NOW_MS,
            sustainedPetElevationSeconds = sustainedSeconds
        )
        val base = WatchUiState(snapshot = snapshot)
        return base.copy(evaluation = base.evaluate(snapshot))
    }

    /** スマホで気持ちを記録した直後。表示は記録から3分間なので、実行時の時刻を使う。 */
    private fun WatchUiState.withFeeling(feeling: Feeling): WatchUiState =
        copy(phoneFeelingFace = FeelingFace(feeling, System.currentTimeMillis()))

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private fun assertNotShown(id: Int) {
        composeRule.onAllNodesWithText(string(id)).assertCountEquals(0)
    }

    /** 読ませる文が、押せない部品（薄い文字・「無効なボタン」の読み上げ）や操作の中に入っていない。 */
    private fun assertReadableStatus(text: String) {
        composeRule.onNodeWithText(text).assertIsEnabled().assertHasNoClickAction()
    }

    private fun assertShown(id: Int) {
        composeRule.onAllNodesWithText(string(id)).assertCountEquals(1)
    }

    /** 心拍を待つ間は、心拍の枠（数値も未装着の行も）を出さない。 */
    private fun assertNoHeartPanel() {
        composeRule.onAllNodesWithText("bpm", substring = true).assertCountEquals(0)
        assertNotShown(R.string.off_body)
    }

    /** 丸い画面の中にボタン全体が収まる（両端の丸みの円が、画面の円の内側にある）。 */
    private fun assertFitsRoundScreen(label: String) {
        val screen = composeRule.onRoot().fetchSemanticsNode().size
        val node = composeRule.onNodeWithText(label).fetchSemanticsNode()
        val (left, top) = node.positionInRoot.x to node.positionInRoot.y
        val radius = node.size.height / 2f
        val center = screen.width / 2f
        val centerY = top + radius
        listOf(left + radius, left + node.size.width - radius).forEach { centerX ->
            val farthest = hypot(centerX - center, centerY - center) + radius
            assertTrue("「$label」が丸画面からはみ出している（${farthest - center}px）", farthest <= center + 0.5f)
        }
    }

    /** 起動直後で、最初の心拍がまだ届いていない状態。 */
    @Test
    fun home_default() = captureHome(WatchUiState())

    @Test
    @Config(qualifiers = "+en-w192dp-h192dp", fontScale = 1.3f)
    fun home_en_compactFeeling() {
        captureHome(veryHighOnWrist().withFeeling(Feeling.LOW))
        assertFitsRoundScreen(string(R.string.action_breathe_1m))
        composeRule.onNodeWithText(string(R.string.feeling_low)).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "+en-w192dp-h192dp", fontScale = 1.3f)
    fun home_en_compactMeasurements() {
        captureHome(veryHighOnWrist().withFeeling(Feeling.LOW)) {
            composeRule.onNode(hasScrollToNodeAction()).performScrollToIndex(2)
        }
        composeRule.onNodeWithText("98\u00A0bpm").assertIsDisplayed()
        val baseline = composeRule.activity.getString(R.string.baseline_label, 65)
        composeRule.onNodeWithText(baseline, substring = true).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "+en-w240dp-h240dp", fontScale = 1.12f)
    fun home_en_live() {
        val live = mutableStateOf(veryHighOnWrist())
        capture { HomeContent(live.value) }
        assertFitsRoundScreen(string(R.string.action_breathe_1m))
        val button = composeRule.onNodeWithText(string(R.string.action_breathe_1m))
        val position = button.fetchSemanticsNode().positionInRoot
        composeRule.runOnIdle { live.value = WatchUiState() }
        assertNoHeartPanel()
        assertEquals(position, button.fetchSemanticsNode().positionInRoot)
    }

    @Test
    @Config(qualifiers = "+ja")
    fun home_ja() {
        captureHome(calmOnWrist())
        assertFitsRoundScreen(string(R.string.action_breathe_1m))
    }

    @Test
    @Config(qualifiers = "+ja-w240dp-h240dp", fontScale = 1.12f)
    fun home_ja_liveOnLargeWatch() {
        val live = mutableStateOf(stillOnWrist(bpm = 108, sustainedSeconds = 0))
        capture { HomeContent(live.value) }
        assertShown(R.string.action_breathe_1m)
        assertFitsRoundScreen(string(R.string.action_breathe_1m))
        composeRule.onNodeWithText("108\u00A0bpm").assertIsDisplayed()
        val button = composeRule.onNodeWithText(string(R.string.action_breathe_1m))
        val position = button.fetchSemanticsNode().positionInRoot
        composeRule.runOnIdle { live.value = calmOnWrist() }
        composeRule.onNodeWithText("62\u00A0bpm").assertIsDisplayed()
        assertEquals(position, button.fetchSemanticsNode().positionInRoot)
        composeRule.runOnIdle { live.value = WatchUiState() }
        assertNoHeartPanel()
        assertEquals(position, button.fetchSemanticsNode().positionInRoot)

        // 文字盤から戻る際に、直前の値が残っていても待機中の表示に混ぜない。
        composeRule.runOnIdle { live.value = WatchUiState(snapshot = calmOnWrist().snapshot) }
        assertShown(R.string.pet_state_resting)
        assertNoHeartPanel()
    }

    @Test
    @Config(qualifiers = "+en-w224dp-h224dp", fontScale = 1.15f)
    fun home_en_moving() {
        val snapshot = calmOnWrist().snapshot.copy(
            motionState = MotionState.RECENT_MOVEMENT,
            activityLevel = ActivityLevel.LIGHT
        )
        captureHome(WatchUiState(snapshot = snapshot, evaluation = WatchUiState().evaluate(snapshot)))
        assertFitsRoundScreen(string(R.string.action_breathe_1m))
    }

    @Test
    @Config(qualifiers = "+ja-w192dp-h192dp", fontScale = 1.3f)
    fun home_ja_smallLargeText() {
        captureHome(calmOnWrist())
        assertFitsRoundScreen(string(R.string.action_breathe_1m))
    }

    @Test
    @Config(qualifiers = "+ja")
    fun breathing_ja() {
        captureBreathing()
        // 動きを減らす設定では、ペットの伸縮の代わりに残り秒数が出る
        assertAnnounced(composeRule.activity.getString(R.string.breathing_exhale))
        assertSecondsShown(1)
    }

    @Test
    @Config(qualifiers = "+ja-w192dp-h192dp", fontScale = 1.3f)
    fun breathing_ja_smallLargeText() = captureBreathing()

    @Test
    @Config(qualifiers = "+ja")
    fun home_ja_noSensors() {
        captureHome(WatchUiState(), hasSensorPermission = false)
        assertNotShown(R.string.pet_state_resting)
        assertShown(R.string.sensors_off)
        assertShown(R.string.action_breathe_1m)
        assertNoHeartPanel()
    }

    @Test
    @Config(qualifiers = "+ja-w192dp-h192dp", fontScale = 1.3f)
    fun home_ja_denied_largeText() {
        captureHome(WatchUiState(), hasSensorPermission = false, denied = true)
        assertNotShown(R.string.pet_state_resting)
        assertShown(R.string.action_breathe_1m)
        composeRule.onNode(hasScrollToNodeAction()).performScrollToIndex(2)
        assertShown(R.string.action_open_settings)
    }

    /** 待機中は見出しだけが待っていることを伝え、下に同じ意味を重ねない。 */
    @Test
    @Config(qualifiers = "+ja")
    fun home_ja_waiting() {
        captureHome(WatchUiState())
        assertShown(R.string.pet_state_resting)
        assertNoHeartPanel()
    }

    @Test
    @Config(qualifiers = "+ja-w192dp-h192dp", fontScale = 1.3f)
    fun home_ja_waiting_smallLargeText() {
        captureHome(WatchUiState())
        assertNoHeartPanel()
    }

    /** アプリを開いている間は測れるので、閉じると灰色になることはホームのカードで伝える。 */
    @Test
    @Config(qualifiers = "+ja")
    fun home_ja_backgroundPermission() {
        captureHome(calmOnWrist(), hasBackgroundPermission = false)
        assertShown(R.string.background_permission_title)
        assertShown(R.string.action_allow_heart_rate)
    }

    @Test
    @Config(qualifiers = "+ja-w192dp-h192dp", fontScale = 1.3f)
    fun home_ja_backgroundPermission_smallLargeText() {
        captureHome(calmOnWrist(), hasBackgroundPermission = false)
        assertShown(R.string.background_permission_title)
    }

    @Test
    @Config(qualifiers = "+ja")
    fun home_ja_high() = captureHome(highOnWrist())

    @Test
    @Config(qualifiers = "+ja-w192dp-h192dp", fontScale = 1.3f)
    fun home_ja_high_smallLargeText() = captureHome(highOnWrist())

    @Test
    @Config(qualifiers = "+ja")
    fun home_ja_veryHigh() = captureHome(veryHighOnWrist())

    @Test
    @Config(qualifiers = "+ja-w192dp-h192dp", fontScale = 1.3f)
    fun home_ja_veryHigh_smallLargeText() {
        captureHome(veryHighOnWrist())
        assertFitsRoundScreen(string(R.string.action_breathe_1m))
    }

    /** 気持ちを記録していても、状態の見出しは残り、気持ちの名前はペットの下に添える（スマホと同じ）。 */
    @Test
    @Config(qualifiers = "+ja")
    fun home_ja_feeling() {
        captureHome(calmOnWrist().withFeeling(Feeling.ANXIOUS))
        assertShown(R.string.pet_state_calm)
        assertShown(R.string.feeling_anxious)
    }

    @Test
    @Config(qualifiers = "+ja-w192dp-h192dp", fontScale = 1.3f)
    fun home_ja_feeling_smallLargeText() {
        captureHome(veryHighOnWrist().withFeeling(Feeling.LOW))
        assertShown(R.string.pet_state_very_high)
        assertShown(R.string.feeling_low)
        assertFitsRoundScreen(string(R.string.action_breathe_1m))
    }

    @Test
    @Config(qualifiers = "+ja-w192dp-h192dp", fontScale = 1.3f)
    fun breathing_ja_fromRed_completed_smallLargeText() {
        captureCompleted()
        assertFitsRoundScreen(string(R.string.breathing_back))
        // 「心拍」の語はハートに置き換え、読み上げ名として残す
        composeRule.onNodeWithText(string(R.string.heart_rate_label), substring = true).assertExists()
    }

    /** 心拍が下がらなかった場合は、比べる数字を出さず、いまの心拍だけを添える（責めない）。 */
    @Test
    @Config(qualifiers = "+ja")
    fun breathing_ja_completed_notReduced() {
        captureCompleted(preBpm = 98, postBpm = 101)
        assertNotReduced()
    }

    @Test
    @Config(qualifiers = "+ja-w192dp-h192dp", fontScale = 1.3f)
    fun breathing_ja_completed_notReduced_smallLargeText() {
        captureCompleted(preBpm = 98, postBpm = 101)
        assertNotReduced()
    }

    /** 下がらなかった完了画面：ねぎらいは 1 回だけ、心拍はいまの値だけ（読み上げは「心拍」）。 */
    private fun assertNotReduced() {
        assertThanksOnce()
        composeRule.onNodeWithText(string(R.string.heart_rate_label), substring = true).assertExists()
        composeRule.onAllNodesWithText("→", substring = true).assertCountEquals(0)
        assertFitsRoundScreen(string(R.string.breathing_back))
    }

    /** 完了のねぎらいは見出しの 1 回だけ。 */
    private fun assertThanksOnce() {
        composeRule.onAllNodesWithText(string(R.string.breathing_done_title), substring = true).assertCountEquals(1)
    }

    /** 1時間休止した後は、押せないボタンではなく状態の文で伝える。 */
    @Test
    @Config(qualifiers = "+ja-w192dp-h192dp", fontScale = 1.3f)
    fun home_ja_snoozed_smallLargeText() {
        val snoozed = highOnWrist().let {
            it.copy(preferences = it.preferences.copy(snoozedUntilEpochMs = Long.MAX_VALUE))
        }
        captureHome(snoozed) {
            composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(string(R.string.action_demo_settings)))
        }
        assertReadableStatus(string(R.string.settings_snoozed_confirm))
        assertNotShown(R.string.action_snooze_1h)
    }

    /** 目安を測れないとき、ボタンは「いまは押せない操作」だけを示し、理由は読める文で添える。 */
    @Test
    @Config(qualifiers = "+ja")
    fun settings_ja_calibrationUnavailable() {
        captureSettings(hasSensorPermission = false, isCalibrating = false)
        composeRule.onNodeWithText(string(R.string.action_calibrate)).assertIsNotEnabled()
        assertReadableStatus(string(R.string.calibration_requires_sensors))
    }

    /** 計測中は、残り秒数を押せないボタンではなく状況の面に出す。 */
    @Test
    @Config(qualifiers = "+ja")
    fun settings_ja_calibrating() {
        captureSettings(hasSensorPermission = true, isCalibrating = true)
        assertReadableStatus(composeRule.activity.getString(R.string.calibration_running, 42))
        assertNotShown(R.string.action_calibrate)
    }

    /** 記録の前後の計測。入り切りと、スマホへ届くことを読める文だけにする。 */
    @Test
    @Config(qualifiers = "+ja")
    fun feelingContext_ja() {
        capture {
            FeelingContextWatchScreen(
                settings = WatchFeelingContext.Settings(enabledSince = FIXED_NOW_MS - 24 * 3_600_000L),
                onSetEnabled = {}
            )
        }
        composeRule.onNodeWithText(string(R.string.feeling_context_instructions))
            .assertHasNoClickAction()
    }

    private companion object {
        const val FIXED_NOW_MS = 1_700_000_000_000L
        val veryHighPet = PetVisualState(PetBodyTone.RED, PetExpressionMode.ELEVATED)
    }
}
