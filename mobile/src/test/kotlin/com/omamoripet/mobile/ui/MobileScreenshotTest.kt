package com.omamoripet.mobile.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.performScrollToIndex
import com.omamoripet.mobile.ui.screens.ExpandedHomeWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import com.omamoripet.mobile.ui.components.OmamoriPetMobileAvatar
import com.omamoripet.mobile.ui.components.PaperWindow
import com.omamoripet.mobile.ui.components.PaperScene
import com.omamoripet.mobile.ui.components.Season
import com.omamoripet.mobile.ui.components.Sky
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.RoborazziRule
import com.github.takahirom.roborazzi.captureRoboImage
import com.omamoripet.mobile.ai.AdvisorInput
import com.omamoripet.mobile.ai.AiBackendStatus
import com.omamoripet.mobile.ai.TemplateCalmAdvisorEngine
import com.omamoripet.mobile.data.FeelingRecord
import com.omamoripet.mobile.data.MobileDemoMode
import com.omamoripet.mobile.data.MobileUiState
import com.omamoripet.mobile.data.PendingFeelingActivity
import com.omamoripet.mobile.data.WatchSetupStep
import com.omamoripet.mobile.health.HealthConnectAvailability
import com.omamoripet.shared.model.AlertPreferences
import com.omamoripet.shared.model.BreathingSessionRecord
import com.omamoripet.shared.model.BaselineSource
import com.omamoripet.shared.model.CalmEventAction
import com.omamoripet.shared.model.CalmEventRecord
import com.omamoripet.shared.model.FEELING_MINUTE_COUNT
import com.omamoripet.shared.model.Feeling
import com.omamoripet.shared.model.FeelingContext
import com.omamoripet.shared.model.FeelingMinute
import com.omamoripet.mobile.ui.screens.HistoryMobileScreen
import com.omamoripet.mobile.ui.screens.HomeMobileScreen
import com.omamoripet.mobile.R
import com.omamoripet.mobile.ui.screens.BreathingMobileScreen
import com.omamoripet.mobile.ui.screens.ChoiceQuestionPage
import com.omamoripet.mobile.ui.screens.FeelingDetailScreen
import com.omamoripet.mobile.ui.screens.OnboardingScreen
import com.omamoripet.mobile.ui.screens.StepsPage
import com.omamoripet.mobile.ui.screens.TryItBreathingPage
import com.omamoripet.mobile.ui.screens.withoutLineBreakControls
import com.omamoripet.mobile.ui.screens.SettingsHealthScreen
import com.omamoripet.mobile.ui.screens.SettingsMobileScreen
import com.omamoripet.mobile.ui.screens.SettingsSampleScreen
import com.omamoripet.mobile.ui.screens.WatchSetupScreen
import com.omamoripet.mobile.ui.theme.LocalAnimationsEnabled
import com.omamoripet.mobile.ui.theme.OmamoriM3Theme
import com.omamoripet.mobile.ui.components.LocalPaperScene
import com.omamoripet.mobile.ui.components.sceneAt
import com.omamoripet.shared.domain.DayReserve
import com.omamoripet.shared.domain.ReserveSignal
import com.omamoripet.shared.domain.ReserveReviewRules
import com.omamoripet.shared.domain.SignalReview
import com.omamoripet.shared.domain.SignalVerdict
import com.omamoripet.shared.domain.SleepScoreSummary
import com.omamoripet.shared.domain.SleepStages
import com.omamoripet.shared.model.MonitoringPause
import java.time.LocalDate
import com.omamoripet.shared.model.MotionState
import com.omamoripet.shared.model.OmamoriState
import com.omamoripet.shared.model.OnboardingAnalyticsTracker
import com.omamoripet.shared.model.OnboardingAnswers
import com.omamoripet.shared.model.OnboardingDeviceStyle
import com.omamoripet.shared.model.PetBodyTone
import com.omamoripet.shared.model.PetExpressionMode
import com.omamoripet.shared.model.PetHeartRateColor
import com.omamoripet.shared.model.PetVisualState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import androidx.compose.ui.unit.dp

/**
 * Pre-delivery UI verification on the JVM (no emulator in the build VM).
 * Golden images live in src/test/screenshots and are recorded with
 * `recordRoborazziDebug` and checked with `verifyRoborazziDebug`.
 * Coverage: first screen after launch (home), onboarding entry and
 * key onboarding pages (question, week value, steps), history (empty) and settings,
 * plus the audit conditions (Japanese, dark, narrow with 1.3x font) for
 * home, breathing, history and settings.
 *
 * 撮り方の決まり（docs/UI_VERIFICATION.md）：
 * - どの画面も [AppSurface]（実アプリと同じテーマとページ背景）の上に置く。
 * - テストの状態は、実際のアプリで同時に起こり得る値の組み合わせにする。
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

    /** 実アプリ（MainActivity の Scaffold）と同じテーマとページ背景。背景が無いと白地で撮れてしまう。 */
    @Composable
    private fun AppSurface(content: @Composable () -> Unit) {
        OmamoriM3Theme {
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxSize(),
                content = content
            )
        }
    }

    /** 端末内AIが使えない端末で実際に出る定型文。画面の文言が変われば golden も追従する。 */
    private fun templateAdvice(
        state: OmamoriState,
        motion: MotionState,
        japanese: Boolean,
        todayBreathingCount: Int = 0,
        lastBreathingDeltaBpm: Int? = null
    ): String = runBlocking {
        TemplateCalmAdvisorEngine().generateReflection(
            AdvisorInput(
                omamoriState = state,
                motionState = motion,
                todayBreathingCount = todayBreathingCount,
                lastBreathingDeltaBpm = lastBreathingDeltaBpm,
                isJapanese = japanese
            )
        ).text
    }

    /** 端末AIが使える端末で、端末AIの言葉が出ている状態。 */
    private fun withAiNote(state: MobileUiState, text: String = "今日もここで、そっと見守っていますね。") = state.copy(
        aiBackendStatus = AiBackendStatus.GEMINI_NANO_AVAILABLE,
        usedGeminiNano = true,
        aiAdviceText = text
    )

    /** 時計なしで起動した直後。装着も心拍も無く、記録もまだ無い。 */
    private fun phoneOnly(japanese: Boolean = false) = MobileUiState(
        aiAdviceText = templateAdvice(OmamoriState.RESTING, MotionState.OFF_BODY, japanese)
    )

    /** 時計を着けて静止し、同期できている「おだやか」。装着・静止確認・心拍・同期時刻がそろって起こる。 */
    private fun calmOnWatch(
        bpm: Int = 62,
        baseline: Int = 65,
        japanese: Boolean = false,
        dayReserve: DayReserve = DayReserve()
    ) = MobileUiState(
        omamoriState = OmamoriState.CALM,
        motionState = MotionState.STILL_CONFIRMED,
        currentHeartRateBpm = bpm,
        restingBaselineBpm = baseline,
        baselineSource = BaselineSource.WATCH_LEARNED,
        calmScore = 94,
        isWatchConnected = true,
        isWatchPaired = true,
        hasLiveWatchHeartRate = true,
        watchSetupCompleted = true,
        lastWatchSyncMs = SYNC_TIME_MS,
        watchHeartRateMeasuredAtMs = SYNC_TIME_MS,
        aiAdviceText = templateAdvice(OmamoriState.CALM, MotionState.STILL_CONFIRMED, japanese),
        dayReserve = dayReserve
    )

    /** 「おだやか」と同じ接続状態で、静止中の心拍が平常時目安（62 bpm）より高い。 */
    private fun elevatedOnWatch(bpm: Int, color: PetHeartRateColor) =
        calmOnWatch(bpm = bpm, baseline = 62, japanese = true).copy(
            omamoriState = OmamoriState.ELEVATED_AT_REST,
            petHeartRateColor = color,
            aiAdviceText = templateAdvice(OmamoriState.ELEVATED_AT_REST, MotionState.STILL_CONFIRMED, japanese = true)
        )

    /** Watch とつながっていて、心拍がまだ届いていない。 */
    private fun waitingForWatch() = phoneOnly(japanese = true).copy(
        isWatchConnected = true,
        isWatchPaired = true,
        onboardingAnswers = OnboardingAnswers(deviceStyle = OnboardingDeviceStyle.HAS_WATCH)
    )

    @Composable
    private fun Home(
        uiState: MobileUiState,
        isExpanded: Boolean = false,
        nowHour: Int = 12,
        sendingToWatch: Boolean = false,
        onRefreshAi: () -> Unit = {}
    ) {
        HomeMobileScreen(
            uiState = uiState,
            isExpanded = isExpanded,
            // 撮る時刻で画面が変わらないよう、おやすみ時間の外（昼）に固定する
            nowHour = nowHour,
            onOpenBreathing = {},
            onTriggerWatchBreathing = {},
            sendingToWatch = sendingToWatch,
            onRefreshAi = onRefreshAi,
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

    private fun captureHome(uiState: MobileUiState) {
        composeRule.setContent { AppSurface { Home(uiState) } }
        composeRule.onRoot().captureRoboImage()
    }

    @Composable
    private fun Settings(
        uiState: MobileUiState,
        onUpdatePreferences: (AlertPreferences) -> Unit = {},
        onUpdateSleepGoal: (Int) -> Unit = {}
    ) {
        SettingsMobileScreen(
            uiState = uiState,
            onUpdatePreferences = onUpdatePreferences,
            onOpenHealthData = {},
            onOpenSamples = {},
            onOpenPrivacyRationale = {},
            onReplayOnboarding = {},
            onUpdateSleepGoal = onUpdateSleepGoal
        )
    }

    @Composable
    private fun SettingsHealth(uiState: MobileUiState) {
        SettingsHealthScreen(
            uiState = uiState,
            onBack = {},
            onRequestHealthData = {},
            onRequestFeelingPeriod = {},
            onOpenHealthConnectSettings = {},
            onUpdateHealthConnect = {},
            onPrepareGeminiNano = {}
        )
    }

    @Composable
    private fun SettingsSample(uiState: MobileUiState) {
        SettingsSampleScreen(
            uiState = uiState,
            onBack = {},
            onSelectDemoMode = {},
            onShowOnNow = {},
            onClearDemoHistory = {}
        )
    }

    private fun captureSettings(uiState: MobileUiState) {
        composeRule.setContent { AppSurface { Settings(uiState) } }
        composeRule.onRoot().captureRoboImage()
    }

    private fun sampleSleepScore() = SleepScoreSummary(
        score = 82,
        totalMinutes = 435,
        stages = SleepStages(
            deepMinutes = 90,
            lightMinutes = 215,
            remMinutes = 100,
            awakeMinutes = 30
        ),
        durationPoints = 38,
        qualityPoints = 25,
        recoveryPoints = 12,
        regularityPoints = 7
    )

    private fun sampleRecentSleepScores(today: LocalDate): Map<LocalDate, Int> = mapOf(
        today to 82,
        today.minusDays(1) to 74,
        today.minusDays(2) to 88,
        today.minusDays(4) to 69,
        today.minusDays(5) to 79
    )

    private fun captureWeekGlance(withSleepScores: Boolean = false) {
        setWeekGlance(withSleepScores = withSleepScores)
        composeRule.onRoot().captureRoboImage()
    }

    private fun setWeekGlance(withSleepScores: Boolean = false) {
        val zone = java.time.ZoneId.of("Asia/Tokyo")
        val today = LocalDate.of(2026, 12, 11)
        fun at(daysAgo: Long, hour: Int): Long =
            today.minusDays(daysAgo).atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
        composeRule.setContent {
            AppSurface {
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
                        ),
                        recentSleepScores = if (withSleepScores) sampleRecentSleepScores(today) else emptyMap()
                    ),
                    onTryBreathing = {},
                    onOpenFeeling = {},
                    initialToday = today,
                    zoneId = zone,
                    todayProvider = { today }
                )
            }
        }
    }

    /**
     * 呼吸画面は、開始から [elapsedMs] 後で時計を止めて撮る。
     * 既定は8秒後（1回目の「吐く」の途中）の、動きを減らす設定。
     * 通常の動きでは描画の時計も手で進め、何度撮っても同じ画像にする。
     */
    private fun captureBreathing(
        elapsedMs: Long = 8_000L,
        animationsEnabled: Boolean = false,
        visualState: PetVisualState = PetVisualState(PetBodyTone.GREEN, PetExpressionMode.CALM)
    ) {
        var started = false
        if (animationsEnabled) composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            AppSurface {
                CompositionLocalProvider(LocalAnimationsEnabled provides animationsEnabled) {
                    BreathingMobileScreen(
                        hapticsEnabled = false,
                        onBack = {},
                        onCompleted = {},
                        visualState = visualState,
                        elapsedRealtimeMs = {
                            if (started) elapsedMs else { started = true; 0L }
                        }
                    )
                }
            }
        }
        if (animationsEnabled) composeRule.mainClock.advanceTimeBy(1_000L)
        composeRule.onRoot().captureRoboImage()
    }

    /** 読み上げは、作り直されない 1 つの要素がフェーズ（吸うときは何回目かも）を知らせる。 */
    private fun assertAnnounced(description: String) {
        composeRule.onNodeWithContentDescription(description)
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
    }

    private fun assertSecondsShown(count: Int) {
        composeRule.onAllNodesWithText("あと", substring = true).assertCountEquals(count)
    }

    @Test
    @Config(qualifiers = "+ja")
    fun breathing_ja_openWindow() {
        captureBreathing(elapsedMs = 5_000L, animationsEnabled = true)
        assertSecondsShown(0)
    }

    @Test
    @Config(qualifiers = "+ja")
    fun breathing_ja_closingWindow() {
        captureBreathing(elapsedMs = 11_500L, animationsEnabled = true)
        assertSecondsShown(0)
    }

    /** 進み具合はペットと切り絵と点だけ（3回目の「吸う」の途中）。秒数は出さない。 */
    @Test
    @Config(qualifiers = "+ja")
    fun breathing_ja_motion() {
        captureBreathing(elapsedMs = 26_000L, animationsEnabled = true)
        assertAnnounced("ゆっくり吸う。5セット中 3セット目")
        composeRule.onNodeWithContentDescription(
            composeRule.activity.getString(R.string.breathing_cycle_progress, 3, 5)
        ).assertExists()
        assertSecondsShown(0)
    }

    @Test
    @Config(qualifiers = "+ja-night")
    fun breathing_ja_dark_motion() {
        captureBreathing(elapsedMs = 26_000L, animationsEnabled = true)
        assertSecondsShown(0)
    }

    /** 心拍がかなり高め（赤）から始めても、呼吸中のペットと点は青磁になる。 */
    @Test
    @Config(qualifiers = "+ja")
    fun breathing_ja_fromRed_motion() {
        captureBreathing(elapsedMs = 26_000L, animationsEnabled = true, visualState = veryHighPet)
    }

    @Test
    @Config(qualifiers = "+ja-night")
    fun breathing_ja_dark_fromRed_motion() {
        captureBreathing(elapsedMs = 26_000L, animationsEnabled = true, visualState = veryHighPet)
    }

    /** 完了の画面も青磁のまま（よろこびの瞬間に赤へ戻さない）。 */
    @Test
    @Config(qualifiers = "+ja")
    fun breathing_ja_fromRed_completed() {
        captureBreathing(elapsedMs = 61_000L, visualState = veryHighPet)
    }

    @Test
    @Config(qualifiers = "+ja-night")
    fun breathing_ja_dark_fromRed_completed() {
        captureBreathing(elapsedMs = 61_000L, visualState = veryHighPet)
    }

    @Test
    fun home_firstScreen_phoneOnly() = captureHome(phoneOnly())

    @Test
    fun home_calmWatchConnected() = captureHome(calmOnWatch())

    @Test
    @Config(qualifiers = "+ja-w411dp-h918dp-night", fontScale = 1.3f)
    fun home_ja_sendingToWatch() {
        composeRule.setContent { AppSurface { Home(calmOnWatch(japanese = true), sendingToWatch = true) } }
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.cta_breathe_watch)).assertDoesNotExist()
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.watch_breathing_opening)).assertExists()
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    @Config(qualifiers = "+ja-w411dp-h918dp-night", fontScale = 1.3f)
    fun home_ja_breathingOnWatch() {
        captureHome(calmOnWatch(japanese = true).copy(omamoriState = OmamoriState.BREATHING))
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.cta_breathe_watch)).assertDoesNotExist()
    }

    @Test
    fun home_phoneOnly_longNoteAndHealthConnect() = captureHome(
        withAiNote(
            MobileUiState(
                healthConnectAvailability = HealthConnectAvailability.AVAILABLE,
                completedOnboardingVersion = 1,
                hasCompletedFirstBreathing = true
            ),
            text = "Today is a quiet moment to stay at your own pace and let the evening settle around you. " +
                "Take a slow breath whenever you like."
        )
    )

    @Test
    fun home_lowReserve() {
        val state = calmOnWatch(
            bpm = 68,
            baseline = 62,
            dayReserve = DayReserve(sleepShortMinutes = 110, restingAboveBpm = 6, hardFeeling = true)
        ).copy(
            // 「今日よくない気持ちを記録した」が理由に入るので、その記録も持たせる（3分を過ぎて顔は出ない）
            feelingRecords = listOf(FeelingRecord("f1", Feeling.ANXIOUS, SYNC_TIME_MS - 3_600_000L))
        )
        composeRule.setContent { AppSurface { Home(state) } }
        composeRule.onNodeWithText("Maybe take it easier today").performScrollTo().performClick()
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun home_bodyChange() {
        // 心拍は「少し高め」の判定（+7 bpm）に届かない値にする。届くと表示は「おだやか」にならない。
        val state = calmOnWatch(
            bpm = 66,
            baseline = 62,
            dayReserve = DayReserve(
                restingAboveBpm = 8, hrvLowPercent = 28,
                skinTempAboveC = 0.8, respiratoryAbove = 2.4
            )
        )
        composeRule.setContent { AppSurface { Home(state) } }
        composeRule.onNodeWithText("Your body may be changing today").performScrollTo().performClick()
        composeRule.onRoot().captureRoboImage()
    }

    /** 前夜の睡眠スコアカード（折りたたみ）：数値と睡眠時間だけ静かに見せ、評価ラベルは出さない。 */
    @Test @Config(qualifiers = "+ja-w960dp-h840dp-mdpi")
    fun expandedHomeWithSleep() {
        val state = calmOnWatch(japanese = true).copy(todaySleepScore = sampleSleepScore())
        composeRule.setContent {
            AppSurface {
                BoxWithConstraints {
                    Home(state, isExpanded = maxWidth >= ExpandedHomeWidth)
                }
            }
        }
        val pet = composeRule.onNodeWithContentDescription(composeRule.activity.getString(R.string.app_name))
            .assertHasClickAction().fetchSemanticsNode().boundsInRoot
        val sleep = composeRule.onNodeWithText(composeRule.activity.getString(R.string.sleep_score_card_title))
            .fetchSemanticsNode().boundsInRoot
        assertTrue(sleep.left >= pet.right && sleep.width > 0f && pet.width > 0f)
        composeRule.onRoot().captureRoboImage()
    }

    @Test @Config(qualifiers = "+w360dp-h120dp-xhdpi")
    fun paperLauncherMasks() {
        val icon = composeRule.activity.getDrawable(R.mipmap.ic_launcher)
            as android.graphics.drawable.AdaptiveIconDrawable
        val original = icon.toBitmap(240, 240).asImageBitmap()
        // Adaptive icons expose the central 72 of 108 units at rest.
        val layer = checkNotNull(icon.monochrome).toBitmap(360, 360)
        val mono = android.graphics.Bitmap.createBitmap(layer, 60, 60, 240, 240).asImageBitmap()
        composeRule.setContent {
            AppSurface {
                Row {
                    Image(original, null, Modifier.size(120.dp).clip(CircleShape))
                    Image(original, null, Modifier.size(120.dp).clip(RoundedCornerShape(26.dp)))
                    Image(mono, null, Modifier.size(120.dp),
                        colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(MaterialTheme.colorScheme.primary))
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @Test fun paperTextContrast() {
        fun checkPair(label: String, a: Color, b: Color) {
            val light = maxOf(a.luminance(), b.luminance())
            val dark = minOf(a.luminance(), b.luminance())
            val ratio = (light + 0.05f) / (dark + 0.05f)
            assertTrue("$label contrast $ratio", ratio >= 4.5f)
        }
        composeRule.setContent {
            listOf(true, false).forEach { dark ->
                OmamoriM3Theme(darkTheme = dark) {
                    val colors = MaterialTheme.colorScheme
                    checkPair("status", colors.onSurface, colors.surface)
                    checkPair("support", colors.onSurfaceVariant, colors.surfaceContainer)
                    checkPair("primary action", colors.onTertiary, colors.tertiary)
                    checkPair("watch link", colors.tertiary, colors.surface)
                    checkPair("breath", colors.onSecondary, colors.secondary)
                }
            }
        }
        composeRule.waitForIdle()
    }

    // Rows are seasons, columns run from dawn to midnight. No dependence on wall time.
    private fun capturePaperGrid() {
        composeRule.setContent {
            AppSurface {
                CompositionLocalProvider(LocalAnimationsEnabled provides false) {
                    Column {
                        Season.entries.forEach { season ->
                            Row {
                                Sky.entries.forEach { sky ->
                                    val tone = PetBodyTone.entries[(season.ordinal + sky.ordinal) % PetBodyTone.entries.size]
                                    CompositionLocalProvider(LocalPaperScene provides PaperScene(sky, season)) {
                                        Column(Modifier.width(300.dp)) {
                                            PaperWindow {
                                                OmamoriPetMobileAvatar(
                                                    visualState = PetVisualState(tone, PetExpressionMode.CALM),
                                                    interactive = false,
                                                    size = 152.dp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @Test @Config(qualifiers = "+w1800dp-h784dp-mdpi")
    fun paperGrid_light() = capturePaperGrid()

    @Test @Config(qualifiers = "+w1800dp-h784dp-night-mdpi")
    fun paperGrid_dark() = capturePaperGrid()

    private fun captureScene(month: Int, hour: Int) {
        val scene = sceneAt(java.time.LocalDateTime.of(2026, month, 1, hour, 0))
        val state = calmOnWatch(japanese = true).copy(todaySleepScore = sampleSleepScore())
        composeRule.setContent {
            androidx.compose.runtime.CompositionLocalProvider(LocalPaperScene provides scene) {
                AppSurface { Home(state) }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @Test @Config(qualifiers = "+ja")
    fun scene_springDawn() = captureScene(4, 5)

    @Test @Config(qualifiers = "+ja")
    fun scene_springMorning() = captureScene(4, 8)

    @Test @Config(qualifiers = "+ja")
    fun scene_summerDay() = captureScene(7, 13)

    @Test @Config(qualifiers = "+ja")
    fun scene_autumnDusk() = captureScene(10, 17)

    @Test @Config(qualifiers = "+ja-night")
    fun scene_autumnNight() = captureScene(10, 20)

    @Test @Config(qualifiers = "+ja-night")
    fun scene_winterMidnight() = captureScene(1, 1)

    @Test
    @Config(qualifiers = "+ja")
    fun home_ja_sleepScore() {
        captureHome(calmOnWatch(japanese = true).copy(todaySleepScore = sampleSleepScore()))
        assertShownOnce("前夜の睡眠", "82 · 7時間15分")
        composeRule.onAllNodes(hasVisibleText("深い睡眠")).assertCountEquals(0)
    }

    /** 前夜の睡眠スコアカード（展開）：タップでステージ内訳と注記を開く。 */
    @Test
    @Config(qualifiers = "+ja")
    fun home_ja_sleepScore_expanded() {
        val state = calmOnWatch(japanese = true).copy(todaySleepScore = sampleSleepScore())
        composeRule.setContent { AppSurface { Home(state) } }
        composeRule.onNode(hasExactVisibleText("前夜の睡眠") and hasClickAction())
            .performScrollTo()
            .performClick()
        composeRule.onRoot().captureRoboImage()
        assertShownOnce("深い睡眠 · 1時間30分", "浅い睡眠 · 3時間35分", "レム睡眠 · 1時間40分", "途中覚醒 · 30分")
    }

    /** 下端から開いたときも、追加スワイプなしで見出しと内訳が見える。 */
    @Test
    @Config(qualifiers = "+ja-w411dp-h740dp-night", fontScale = 1.3f)
    fun home_ja_sleepScore_revealAtBottom() {
        val state = calmOnWatch(japanese = true).copy(todaySleepScore = sampleSleepScore())
        composeRule.setContent { AppSurface { Home(state) } }
        val heading = composeRule.onNode(hasExactVisibleText("前夜の睡眠") and hasClickAction())
        heading.performScrollTo().performClick()
        composeRule.onRoot().captureRoboImage()
        heading.assertIsDisplayed()
        composeRule.onNode(hasExactVisibleText("途中覚醒 · 30分")).assertIsDisplayed()
        heading.performClick()
        composeRule.onAllNodes(hasVisibleText("深い睡眠")).assertCountEquals(0)
    }

    /** 画面よりカードが長くても先頭から読め、閉じる操作を見失わない。 */
    @Test
    @Config(qualifiers = "+ja-w320dp-h360dp", fontScale = 2.0f)
    fun sleepScore_shortWindow_keepsHeading() {
        val state = calmOnWatch(japanese = true).copy(todaySleepScore = sampleSleepScore())
        composeRule.setContent {
            AppSurface {
                CompositionLocalProvider(LocalAnimationsEnabled provides false) { Home(state) }
            }
        }
        val heading = composeRule.onNode(hasExactVisibleText("前夜の睡眠") and hasClickAction())
        heading.performScrollTo().performClick()
        heading.assertIsDisplayed()
        composeRule.onNode(hasExactVisibleText("深い睡眠 · 1時間30分")).assertIsDisplayed()
        heading.performClick()
        composeRule.onAllNodes(hasVisibleText("深い睡眠")).assertCountEquals(0)
    }

    @Test
    @Config(qualifiers = "+ja-night")
    fun home_ja_dark_sleepScore_expanded() {
        val state = calmOnWatch(japanese = true).copy(todaySleepScore = sampleSleepScore())
        composeRule.setContent { AppSurface { Home(state) } }
        composeRule.onNode(hasExactVisibleText("前夜の睡眠") and hasClickAction())
            .performScrollTo()
            .performClick()
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    @Config(qualifiers = "+ja-w320dp-h1200dp", fontScale = 2.0f)
    fun home_ja_sleepScore_smallDoubleText() {
        val state = calmOnWatch(japanese = true).copy(todaySleepScore = sampleSleepScore())
        composeRule.setContent { AppSurface { Home(state) } }
        composeRule.onNode(hasExactVisibleText("前夜の睡眠") and hasClickAction())
            .performScrollTo()
            .performClick()
        composeRule.onRoot().captureRoboImage()
        assertNoTextCut()
    }

    /** 一部だけ許可した端末。答え合わせ（31日分）が出るのは、許可して読み取れている端末だけ。 */
    private fun partlyAllowedHealthData() = MobileUiState(
        healthConnectAvailability = HealthConnectAvailability.AVAILABLE,
        hasHealthConnectPermission = true,
        hcPermissionAttempted = true,
        healthConnectRestingBpm = 62,
        feelingHealthPermissionsGranted = 1,
        reservePermissionsGranted = 4,
        reservePermissionsTotal = 4,
        reservePermissionAttempted = true,
        reserveSkinTemperatureSupported = true,
        signalReviews = listOf(
            SignalReview(ReserveSignal.SLEEP, SignalVerdict.MATCHES, 31),
            SignalReview(ReserveSignal.RESTING, SignalVerdict.NOT_MATCHING, 31),
            SignalReview(ReserveSignal.HRV, SignalVerdict.NOT_ENOUGH, 6)
        )
    )

    private fun captureSettingsHealth(uiState: MobileUiState, scrollTo: String? = null) {
        composeRule.setContent { AppSurface { SettingsHealth(uiState) } }
        if (scrollTo != null) composeRule.onNode(hasExactVisibleText(scrollTo)).performScrollTo()
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun settings_healthData() = captureSettingsHealth(
        partlyAllowedHealthData(), scrollTo = "Do the signs match your feelings?"
    )

    /** 端末AIを準備できる端末では、ひとことの行に「準備する」が出る。 */
    @Test
    @Config(qualifiers = "+ja-h1200dp-night")
    fun settings_ja_dark_healthData() = captureSettingsHealth(
        partlyAllowedHealthData().copy(aiBackendStatus = AiBackendStatus.GEMINI_NANO_DOWNLOADABLE)
    )

    /** Pixel 10 Pro で読み取りの説明が細い列になり、0 日が繰り返された条件。 */
    @Test
    @Config(qualifiers = "+ja-w411dp-h918dp-night", fontScale = 1.3f)
    fun settings_ja_healthData_largeText_noPairs() {
        val state = partlyAllowedHealthData()
        captureSettingsHealth(
            state.copy(
                feelingHealthPermissionsGranted = 3,
                signalReviews = state.signalReviews.map { it.copy(verdict = SignalVerdict.NOT_ENOUGH, comparedDays = 0) }
            )
        )
        val minimum = ReserveReviewRules.MIN_DAYS
        composeRule.onNodeWithText(
            composeRule.activity.resources.getQuantityString(R.plurals.review_no_pairs, minimum, minimum)
        ).assertExists()
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.review_summary)).assertDoesNotExist()
    }

    /** 見本を選ぶと、「いま」で見るボタンが出る。 */
    @Test
    @Config(qualifiers = "+ja-h1200dp")
    fun settings_ja_samples() {
        composeRule.setContent {
            AppSurface { SettingsSample(MobileUiState(demoMode = MobileDemoMode.DEMO_ELEVATED_AT_REST)) }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun onboarding_entry() {
        composeRule.setContent {
            AppSurface {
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
            AppSurface {
                ChoiceQuestionPage(
                    title = stringResource(R.string.ob_p3_title),
                    options = listOf(
                        stringResource(R.string.ob_p3_opt1),
                        stringResource(R.string.ob_p3_opt2),
                        stringResource(R.string.ob_p3_opt3)
                    ),
                    selectedIndex = null,
                    animationsEnabled = false,
                    onLockChange = {},
                    onAnswered = {},
                    onAdvance = {}
                )
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    private fun captureSteps() {
        composeRule.setContent { AppSurface { StepsPage(animationsEnabled = false, onNext = {}) } }
        composeRule.onRoot().captureRoboImage()
        assertNoTextCut()
    }

    /** 使い方の3つは1ページ。行の絵は本体で目にするもの（ペット・深呼吸の葉・気持ちの顔）。 */
    @Test
    @Config(qualifiers = "+ja")
    fun onboarding_ja_steps() = captureSteps()

    @Test
    @Config(qualifiers = "+ja-w320dp-h1200dp", fontScale = 2.0f)
    fun onboarding_ja_steps_smallDoubleText() = captureSteps()

    private fun captureTry(completed: Boolean) {
        composeRule.setContent {
            AppSurface {
                TryItBreathingPage(
                    completed = completed,
                    hapticsEnabled = false,
                    animationsEnabled = false,
                    onLockChange = {},
                    onCompletedTry = {},
                    onStartBreathing = {},
                    onGoHome = {},
                    onTryLater = {}
                )
            }
        }
        composeRule.onRoot().captureRoboImage()
        assertNoTextCut()
    }

    /** 最後のページ：試す前は「ひと息ためす」の大きなボタンと「あとで試す」。 */
    @Test
    @Config(qualifiers = "+ja")
    fun onboarding_ja_try() = captureTry(completed = false)

    /** 試し終えたら、同じ場所が「1分間の深呼吸をはじめる」に変わる。 */
    @Test
    @Config(qualifiers = "+ja")
    fun onboarding_ja_tryDone() = captureTry(completed = true)

    @Test
    fun history_empty() {
        composeRule.setContent {
            AppSurface {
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
    fun history_weekGlance() = captureWeekGlance()

    @Test
    @Config(qualifiers = "+ja")
    fun history_ja_weekGlance_sleepScore() {
        captureWeekGlance(withSleepScores = true)
        listOf("82", "74", "88", "69", "79").forEach { score ->
            composeRule.onAllNodes(hasExactVisibleText(score), useUnmergedTree = true).assertCountEquals(1)
        }
        composeRule.onNodeWithContentDescription("睡眠スコア82", substring = true).assertExists()
    }

    @Test
    @Config(qualifiers = "+ja-night")
    fun history_ja_dark_weekGlance_sleepScore() = captureWeekGlance(withSleepScores = true)

    @Test
    @Config(qualifiers = "+ja-w320dp-h1200dp", fontScale = 2.0f)
    fun history_ja_weekGlance_sleepScore_smallDoubleText() {
        captureWeekGlance(withSleepScores = true)
        assertNoTextCut()
    }

    /** 心拍が高めの通知と、通知の休止の行。行頭のアイコンが心拍と休止を指すことを確かめる。 */
    @Test
    @Config(qualifiers = "+ja")
    fun history_ja_events() {
        val zone = java.time.ZoneId.of("Asia/Tokyo")
        val today = java.time.LocalDate.of(2026, 12, 11)
        fun at(daysAgo: Long, hour: Int): Long =
            today.minusDays(daysAgo).atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
        composeRule.setContent {
            AppSurface {
                HistoryMobileScreen(
                    uiState = MobileUiState(
                        calmEvents = listOf(
                            CalmEventRecord("e1", at(0, 9), 92, 62, 45, CalmEventAction.ALERT_SENT),
                            CalmEventRecord("e0", at(1, 14), 90, 62, 60, CalmEventAction.SNOOZED)
                        ),
                        breathingSessions = listOf(
                            BreathingSessionRecord("b1", at(0, 10), 60, 92, 70, false, false)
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

    /**
     * 気持ちの詳細を撮る。[withWatchData] で、ウォッチの 45 分の記録があるときの時間軸を出す。
     * [showWatchHint] はウォッチがある人、[minutesAfter] は記録からの経過。
     */
    private fun captureFeelingDetail(
        withWatchData: Boolean,
        showWatchHint: Boolean = true,
        minutesAfter: Long = 5,
        capture: Boolean = true
    ) {
        val zone = java.time.ZoneId.of("Asia/Tokyo")
        val recordedAt = java.time.LocalDate.of(2026, 12, 11).atTime(14, 30)
            .atZone(zone).toInstant().toEpochMilli()
        composeRule.setContent {
            AppSurface {
                FeelingDetailScreen(
                    record = FeelingRecord(
                        "f1", Feeling.ANXIOUS, recordedAt,
                        context = if (withWatchData) watchContext(recordedAt) else null,
                        recordedZoneId = zone.id
                    ),
                    pendingActivity = PendingFeelingActivity(),
                    breathingSessions = listOf(
                        BreathingSessionRecord("b1", recordedAt + 120_000L, 60, null, null, false, false)
                    ),
                    onBack = {},
                    onRemoveContext = {},
                    onDeleteRecord = {},
                    showWatchHint = showWatchHint,
                    nowMs = recordedAt + minutesAfter * 60_000L
                )
            }
        }
        if (capture) composeRule.onRoot().captureRoboImage()
    }

    /**
     * ウォッチの 45 分の記録。歩いて戻り（動き）、座っている間（静止）に心拍が上がり、
     * 終わりの方で一度外す（未装着）。時間軸の帯の 3 種類がそろう。
     */
    private fun watchContext(recordedAt: Long) = FeelingContext(
        recordedAtEpochMs = recordedAt,
        baselineBpm = 65,
        baselineSource = BaselineSource.WATCH_LEARNED,
        minutes = List(FEELING_MINUTE_COUNT) { index ->
            when (index) {
                in 0..8 -> FeelingMinute(96 - index * 2, 12, MotionState.RECENT_MOVEMENT)
                in 37..40 -> FeelingMinute(motion = MotionState.OFF_BODY)
                in 9..24 -> FeelingMinute(68 + index % 3, 12, MotionState.STILL_CONFIRMED)
                in 25..33 -> FeelingMinute(72 + (index - 25) * 2, 12, MotionState.STILL_CONFIRMED)
                else -> FeelingMinute(72 - index % 2, 12, MotionState.STILL_CONFIRMED)
            }
        }
    )

    /** 気持ちの詳細：ウォッチの記録が届く前。時間軸は出さず、深呼吸の行と出し方の案内だけにする。 */
    @Test
    @Config(qualifiers = "+ja-h1200dp")
    fun feelingDetail_ja() {
        captureFeelingDetail(withWatchData = false)
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.feeling_detail_watch_hint)).assertExists()
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.feeling_detail_recorded)).assertDoesNotExist()
    }

    /** ウォッチがない人には、ウォッチの案内を出さない。 */
    @Test
    @Config(qualifiers = "+ja-h1200dp")
    fun feelingDetail_withoutWatchHasNoHint() {
        captureFeelingDetail(withWatchData = false, showWatchHint = false, capture = false)
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.feeling_detail_watch_hint)).assertDoesNotExist()
    }

    /** ウォッチが計測を持ち続ける 1 日を過ぎた記録にも、案内を出さない。 */
    @Test
    @Config(qualifiers = "+ja-h1200dp")
    fun feelingDetail_oldRecordHasNoHint() {
        captureFeelingDetail(withWatchData = false, minutesAfter = 24 * 60, capture = false)
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.feeling_detail_watch_hint)).assertDoesNotExist()
    }

    /** ウォッチの記録がある時間軸。静止・動き・未装着の帯が背景から見分けられることを見る。 */
    @Test
    @Config(qualifiers = "+ja-h1200dp")
    fun feelingDetail_ja_watchData() = captureFeelingDetail(withWatchData = true)

    @Test
    @Config(qualifiers = "+ja-h1200dp-night")
    fun feelingDetail_ja_dark_watchData() = captureFeelingDetail(withWatchData = true)

    /** 大きな文字の英語の狭い幅。時刻は「2:45 PM」のまま割れず、記録の時刻の線の下の段と両端の段に分かれる。 */
    @Test
    @Config(qualifiers = "+w320dp-h1200dp", fontScale = 1.5f)
    fun feelingDetail_en_smallLargerText() {
        captureFeelingDetail(withWatchData = true)
        listOf("2:00 PM", "2:45 PM").forEach { time ->
            assertEquals(1, textLayoutOf(composeRule.onNode(hasExactVisibleText(time)).fetchSemanticsNode()).lineCount)
        }
        assertNoTextCut()
    }

    /** 文字 2.0 倍の英語の狭い幅。曜日の欄に入らないときは 1 文字の曜日にして、欠けさせない。 */
    @Test
    @Config(qualifiers = "+w320dp-h1200dp", fontScale = 2.0f)
    fun history_en_smallDoubleText() {
        setWeekGlance()
        assertNoTextCut()
    }

    /** 文字 2.0 倍の初回案内の 2 ページ目。「スキップ」はドットを次の段に回して全部見せる。 */
    @Test
    @Config(qualifiers = "+ja-w320dp-h800dp", fontScale = 2.0f)
    fun onboarding_ja_smallDoubleText_header() {
        composeRule.setContent {
            AppSurface {
                OnboardingScreen(
                    analyticsTracker = OnboardingAnalyticsTracker(),
                    onFinishToBreathing = {},
                    onFinishToHome = {},
                    onSkip = {},
                    onTryLater = {}
                )
            }
        }
        composeRule.onNode(hasVisibleText(composeRule.activity.getString(R.string.ob_next)) and hasClickAction())
            .performClick()
        composeRule.mainClock.advanceTimeBy(1_500)
        listOf(R.string.back, R.string.ob_skip).forEach { id ->
            val label = composeRule.activity.getString(id)
            val node = composeRule.onNode(hasExactVisibleText(label), useUnmergedTree = true).fetchSemanticsNode()
            val layout = textLayoutOf(node)
            assertEquals(label.length, layout.getLineEnd(0, visibleEnd = true))
            assertTrue(!layout.multiParagraph.didExceedMaxLines)
        }
    }

    @Test
    fun settings_default() = captureSettings(MobileUiState())

    /** ウォッチがある人には通知のスイッチと感度を出す。 */
    @Test
    @Config(qualifiers = "+ja")
    fun settings_ja_watch() = captureSettings(
        MobileUiState(onboardingAnswers = OnboardingAnswers(deviceStyle = OnboardingDeviceStyle.HAS_WATCH))
    )

    /** 通知を切っても、計測を休むおやすみ時間は残す。ウォッチで許可が足りないときは、通知の欄の先頭で伝える。 */
    @Test
    @Config(qualifiers = "+ja")
    fun settings_ja_watchPermission_alertsOff() {
        captureSettings(
            calmOnWatch(japanese = true).copy(
                preferences = AlertPreferences(alertsEnabled = false, quietHoursStartHour = 22, quietHoursEndHour = 6),
                watchMonitoringPause = MonitoringPause.NO_BACKGROUND_PERMISSION
            )
        )
        assertShownOnce("ウォッチで心拍の許可が必要です", "おやすみ時間", "ペットは灰色になります", "22:00", "6:00")
        composeRule.onAllNodes(hasVisibleText("通知の回数")).assertCountEquals(0)
    }

    /** おやすみ時間の始まりを選ぶ。終わりと同じ時刻は選べない。選ぶとすぐ閉じて設定が変わる。 */
    @Test
    @Config(qualifiers = "+ja")
    fun settings_ja_quietHoursPicker() {
        var prefs by mutableStateOf(AlertPreferences())
        val state = MobileUiState(onboardingAnswers = OnboardingAnswers(deviceStyle = OnboardingDeviceStyle.HAS_WATCH))
        composeRule.setContent {
            AppSurface { Settings(state.copy(preferences = prefs), onUpdatePreferences = { prefs = it }) }
        }
        composeRule.onNode(hasExactVisibleText("はじまり")).performScrollTo().performClick()
        // ダイアログは別の面に出るので、その面だけを撮る
        composeRule.onNode(isDialog()).captureRoboImage()
        composeRule.onNode(hasExactVisibleText("23:00") and isSelectable()).assertIsSelected()
        composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(7)
        composeRule.onNode(hasExactVisibleText("7:00") and isSelectable()).assertIsNotEnabled()
        composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(21)
        composeRule.onNode(hasExactVisibleText("21:00") and isSelectable()).performClick()
        assertEquals(21, prefs.quietHoursStartHour)
        assertEquals(7, prefs.quietHoursEndHour)
        composeRule.onAllNodes(isDialog()).assertCountEquals(0)
    }

    /** 睡眠時間の目標を選ぶ。初めは7時間で、選ぶとすぐ閉じて変わる。ウォッチがなければ出さない。 */
    @Test
    @Config(qualifiers = "+ja")
    fun settings_ja_sleepGoalPicker() {
        var goal by mutableStateOf(MobileUiState().sleepGoalMinutes)
        var device by mutableStateOf(OnboardingDeviceStyle.HAS_WATCH)
        composeRule.setContent {
            AppSurface {
                Settings(
                    MobileUiState(onboardingAnswers = OnboardingAnswers(deviceStyle = device), sleepGoalMinutes = goal),
                    onUpdateSleepGoal = { goal = it }
                )
            }
        }
        composeRule.onNode(hasVisibleText("睡眠の目標")).performScrollTo().performClick()
        composeRule.onNode(isDialog()).captureRoboImage()
        composeRule.onNode(hasExactVisibleText("7時間") and isSelectable()).assertIsSelected()
        composeRule.onNode(hasExactVisibleText("6時間30分") and isSelectable()).performClick()
        assertEquals(390, goal)
        composeRule.onAllNodes(isDialog()).assertCountEquals(0)

        device = OnboardingDeviceStyle.PHONE_ONLY
        composeRule.onAllNodes(hasVisibleText("睡眠の目標")).assertCountEquals(0)
    }

    /** ウォッチで心拍の許可が足りないときは、ほかの案内より先にホームで伝える。 */
    @Test
    @Config(qualifiers = "+ja")
    fun home_ja_watchPermission() {
        captureHome(
            waitingForWatch().copy(
                watchMonitoringPause = MonitoringPause.NO_BACKGROUND_PERMISSION,
                dayReserve = DayReserve(sleepShortMinutes = 110, restingAboveBpm = 6)
            )
        )
        assertShownOnce("心拍の許可が必要です", "「心拍を許可する」を押すと")
        composeRule.onAllNodes(hasVisibleText("心拍が届くと")).assertCountEquals(0)
        composeRule.onAllNodes(hasVisibleText("待機中")).assertCountEquals(0)
    }

    /** おやすみ時間の中で心拍がないときは、灰色の理由と、いつ戻るかを伝える。 */
    @Test
    @Config(qualifiers = "+ja")
    fun home_ja_quietHours_explainsGrayPet() {
        val state = calmOnWatch(japanese = true).copy(
            omamoriState = OmamoriState.RESTING,
            currentHeartRateBpm = null,
            motionState = MotionState.RECENT_MOVEMENT,
            calmScore = 0
        )
        composeRule.setContent { AppSurface { Home(state, nowHour = 2) } }
        assertShownOnce("おやすみ時間です。7:00から見守ります。")
    }

    @Test
    @Config(qualifiers = "+ja")
    fun home_ja_quietHours_notShownOutsideOrWhenOff() {
        val state = calmOnWatch(japanese = true).copy(
            omamoriState = OmamoriState.RESTING,
            currentHeartRateBpm = null,
            motionState = MotionState.RECENT_MOVEMENT,
            calmScore = 0,
            preferences = AlertPreferences(quietHoursEnabled = false)
        )
        composeRule.setContent { AppSurface { Home(state, nowHour = 2) } }
        composeRule.onAllNodes(hasVisibleText("おやすみ時間")).assertCountEquals(0)
    }

    // ---- ウォッチをつなぐ：状況ごとに次の一手を 1 つだけ出す ----

    private fun captureWatchSetup(step: WatchSetupStep) {
        composeRule.setContent {
            AppSurface { WatchSetupScreen(step = step, onBack = {}, onOpenPixelWatchApp = {}, onCheckAgain = {}) }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun watchSetup_pair() = captureWatchSetup(WatchSetupStep.PAIR_WATCH)

    @Test
    @Config(qualifiers = "+ja")
    fun watchSetup_ja_pair() = captureWatchSetup(WatchSetupStep.PAIR_WATCH)

    @Test
    @Config(qualifiers = "+ja")
    fun watchSetup_ja_install() = captureWatchSetup(WatchSetupStep.INSTALL_APP)

    @Test
    @Config(qualifiers = "+ja-night")
    fun watchSetup_ja_dark_allow() = captureWatchSetup(WatchSetupStep.ALLOW_ON_WATCH)

    @Test
    @Config(qualifiers = "+ja")
    fun watchSetup_ja_connected() = captureWatchSetup(WatchSetupStep.CONNECTED)

    @Test
    @Config(qualifiers = "+ja-w320dp-h900dp", fontScale = 2.0f)
    fun watchSetup_ja_smallDoubleText_pair() = captureWatchSetup(WatchSetupStep.PAIR_WATCH)

    /** 押しても次に進めないときは、「まだ」と返して何も起きていないように見せない。 */
    @Test
    @Config(qualifiers = "+ja")
    fun watchSetup_ja_checkAgainSaysNotYet() {
        var checks = 0
        composeRule.setContent {
            AppSurface {
                WatchSetupScreen(
                    step = WatchSetupStep.ALLOW_ON_WATCH,
                    onBack = {},
                    onOpenPixelWatchApp = {},
                    onCheckAgain = { checks++ }
                )
            }
        }
        composeRule.onAllNodes(hasVisibleText("まだ心拍が届きません")).assertCountEquals(0)
        composeRule.onNode(hasExactVisibleText("もう一度確かめる") and hasClickAction()).performClick()
        composeRule.mainClock.advanceTimeBy(1_000L)
        composeRule.onAllNodes(hasVisibleText("まだ心拍が届きません")).assertCountEquals(1)
        assertEquals(1, checks)
    }

    // ---- ホームの状態ごとの文言：同じ語・数値・提案は画面に 1 回だけ ----

    private fun assertShownOnce(vararg words: String) {
        words.forEach { composeRule.onAllNodes(hasVisibleText(it)).assertCountEquals(1) }
    }

    /** いつもの心拍との差（+18 など）は、状態の語が言うので数字では出さない。 */
    private fun assertNoDifferenceNumber(difference: String) {
        composeRule.onAllNodes(hasVisibleText(difference)).assertCountEquals(0)
    }

    /** 改行を抑える文字は見えないので、外してから「その語を含むか」を比べる。 */
    private fun hasVisibleText(word: String) = SemanticsMatcher("見える文に「$word」を含む") { node ->
        node.config.getOrNull(SemanticsProperties.Text).orEmpty()
            .any { word in it.text.withoutLineBreakControls() }
    }

    @Test
    @Config(qualifiers = "+ja")
    fun home_ja_phoneOnly() {
        captureHome(phoneOnly(japanese = true))
        assertShownOnce("深呼吸", "1分", "ペットと、ひと息")
    }

    /** ウォッチがない人の呼びかけの下に Health Connect の目安を置く。 */
    @Test
    @Config(qualifiers = "+ja")
    fun home_ja_phoneOnly_healthConnectBaseline() {
        composeRule.setContent {
            AppSurface { Home(phoneOnly(japanese = true).copy(healthConnectRestingBpm = 62)) }
        }
        val context = composeRule.activity
        val desc = composeRule.onNodeWithText(context.getString(R.string.state_phone_ready_title))
            .fetchSemanticsNode()
        val baseline = composeRule.onNodeWithText(context.getString(R.string.baseline_hc_only, 62))
            .fetchSemanticsNode()
        assertTrue(baseline.boundsInRoot.top >= desc.boundsInRoot.bottom)
    }

    /**
     * 「持っている」と答えたのに心拍がまだ届かない人。ウォッチなし向けの文言（「なくても大丈夫」）は出さず、
     * 「Pixel Watch とつなぐ」の案内と並んでも食い違わない。
     */
    @Test
    @Config(qualifiers = "+ja")
    fun home_ja_hasWatchNotConnected() {
        captureHome(
            phoneOnly(japanese = true).copy(
                onboardingAnswers = OnboardingAnswers(deviceStyle = OnboardingDeviceStyle.HAS_WATCH)
            )
        )
        composeRule.onAllNodes(hasExactVisibleText("Pixel Watch とつなぐ")).assertCountEquals(1)
        composeRule.onAllNodes(hasVisibleText("ペットと、ひと息")).assertCountEquals(1)
        composeRule.onAllNodes(hasVisibleText("なくても")).assertCountEquals(0)
        composeRule.onAllNodes(hasVisibleText("ウォッチなし")).assertCountEquals(0)
    }

    /** ウォッチがない人の見出しと説明は、文字 2.0 倍の最も狭い幅でも欠けない。 */
    @Test
    @Config(qualifiers = "+ja-w320dp-h1200dp", fontScale = 2.0f)
    fun home_ja_phoneOnly_smallDoubleText() {
        captureHome(phoneOnly(japanese = true))
        assertNoTextCut()
    }

    @Test
    @Config(qualifiers = "+ja")
    fun home_ja_watchWaiting() {
        captureHome(waitingForWatch())
        assertShownOnce("深呼吸", "心拍", "見守")
    }

    @Test
    @Config(qualifiers = "+ja")
    fun home_ja_elevated() {
        captureHome(elevatedOnWatch(80, PetHeartRateColor.YELLOW))
        assertShownOnce("80", "高め", "じっと", "いつもは", "深呼吸", "ゆっくり")
        assertNoDifferenceNumber("+18")
    }

    @Test
    @Config(qualifiers = "+ja-night")
    fun home_ja_dark_veryHigh() {
        captureHome(elevatedOnWatch(94, PetHeartRateColor.RED))
        assertShownOnce("94", "高め", "じっと", "いつもは", "深呼吸", "ゆっくり")
        assertNoDifferenceNumber("+32")
    }

    @Test
    @Config(qualifiers = "+ja")
    fun home_ja_recording() {
        // 記録して 3 分以内。名前は記録カードの 1 行にだけ出し（取り消せる）、顔の下はチェックにする
        captureHome(
            calmOnWatch(japanese = true).copy(
                feelingRecords = listOf(FeelingRecord("f1", Feeling.ANXIOUS, System.currentTimeMillis()))
            )
        )
        assertShownOnce("不安", "を記録しました", "取り消す")
        composeRule.onNodeWithContentDescription("不安")
            .assertHasClickAction()
            .assertWidthIsAtLeast(64.dp)
            .assertHeightIsAtLeast(64.dp)
    }

    @Test
    @Config(qualifiers = "+ja")
    fun home_ja_breathing() {
        // 手首で呼吸している間は、もう一度始める操作を出さない
        captureHome(
            calmOnWatch(bpm = 72, japanese = true).copy(
                omamoriState = OmamoriState.BREATHING,
                aiAdviceText = templateAdvice(OmamoriState.BREATHING, MotionState.STILL_CONFIRMED, japanese = true)
            )
        )
        assertShownOnce("深呼吸", "スマホでも始める")
        composeRule.onAllNodes(hasExactVisibleText("ウォッチで開く")).assertCountEquals(0)
    }

    @Test
    @Config(qualifiers = "+ja")
    fun home_ja_offWrist() {
        // 手首から外れている間は数値がないので、心拍と「じっと · いつもは」の行も出さない
        composeRule.setContent {
            AppSurface {
                Home(
                    calmOnWatch(japanese = true).copy(
                        omamoriState = OmamoriState.RESTING,
                        motionState = MotionState.OFF_BODY,
                        currentHeartRateBpm = null,
                        watchHeartRateMeasuredAtMs = null,
                        aiAdviceText = templateAdvice(OmamoriState.RESTING, MotionState.OFF_BODY, japanese = true)
                    )
                )
            }
        }
        composeRule.onAllNodes(hasVisibleText("いつもは")).assertCountEquals(0)
        composeRule.onAllNodes(hasVisibleText("じっと")).assertCountEquals(0)
        assertShownOnce("手首")
    }

    @Test
    @Config(qualifiers = "+ja")
    fun home_ja_permissionGuidanceFollowsContext() {
        var state by mutableStateOf(MobileUiState(healthConnectAvailability = HealthConnectAvailability.AVAILABLE))
        composeRule.setContent { AppSurface { Home(state) } }
        fun assertHealthGuide(count: Int) {
            composeRule.onAllNodes(hasExactVisibleText("睡眠や心拍の読み取り")).assertCountEquals(count)
        }
        assertHealthGuide(0)
        state = state.copy(hcPermissionAttempted = true, feelingHealthPermissionAttempted = true)
        assertHealthGuide(0)
        state = state.copy(completedOnboardingVersion = 1)
        assertHealthGuide(1)
        state = state.copy(hcDismissedOnHome = true)
        assertHealthGuide(0)
        state = state.copy(hcDismissedOnHome = false, completedOnboardingVersion = 0, isWatchConnected = true)
        assertHealthGuide(1)
        state = state.copy(onboardingAnswers = OnboardingAnswers(deviceStyle = OnboardingDeviceStyle.PHONE_ONLY))
        assertHealthGuide(0)
    }

    @Test
    @Config(qualifiers = "+ja-w320dp-h1200dp-night", fontScale = 2f)
    fun home_ja_watchPermission_largeDark() {
        captureHome(waitingForWatch().copy(watchMonitoringPause = MonitoringPause.NO_BACKGROUND_PERMISSION))
        assertNoTextCut()
        assertShownOnce("心拍の許可が必要です", "ウォッチでアプリを開き")
    }

    @Test
    @Config(qualifiers = "+ja")
    fun home_ja_noticesShowOneAtATime() {
        // Watch の接続と Health Connect の両方が必要でも、案内は Watch の接続だけ。非表示にすると次が出る
        var state by mutableStateOf(
            phoneOnly(japanese = true).copy(
                healthConnectAvailability = HealthConnectAvailability.AVAILABLE,
                onboardingAnswers = OnboardingAnswers(deviceStyle = OnboardingDeviceStyle.HAS_WATCH)
            )
        )
        composeRule.setContent { AppSurface { Home(state) } }
        composeRule.onAllNodes(hasExactVisibleText("Pixel Watch とつなぐ")).assertCountEquals(1)
        composeRule.onAllNodes(hasExactVisibleText("睡眠や心拍の読み取り")).assertCountEquals(0)

        state = state.copy(watchGuideDismissedOnHome = true)
        composeRule.onAllNodes(hasExactVisibleText("Pixel Watch とつなぐ")).assertCountEquals(0)
        composeRule.onAllNodes(hasExactVisibleText("睡眠や心拍の読み取り")).assertCountEquals(1)
    }

    // ---- ひとこと：中身があるときだけ出し、更新は言葉が変わり得るときだけ ----

    /** 端末AIがない端末でも、今日の深呼吸の記録があれば定型の気づきを出す（更新ボタンは出さない）。 */
    @Test
    @Config(qualifiers = "+ja")
    fun home_ja_noteFromRecord() {
        captureHome(
            calmOnWatch(japanese = true).copy(
                aiAdviceText = templateAdvice(
                    OmamoriState.CALM, MotionState.STILL_CONFIRMED, japanese = true,
                    todayBreathingCount = 1, lastBreathingDeltaBpm = -6
                )
            )
        )
        composeRule.onNodeWithText("ひとこと").assertExists()
        composeRule.onAllNodesWithContentDescription("言葉を新しくする").assertCountEquals(0)
    }

    @Test
    @Config(qualifiers = "+ja-night")
    fun home_ja_dark_aiNote() {
        captureHome(withAiNote(calmOnWatch(japanese = true)))
        composeRule.onNodeWithContentDescription("言葉を新しくする").assertHasClickAction().assertTouchHeightIsEqualTo(48.dp)
    }

    /** 更新中は前の言葉を残し、ボタンの中の印だけを差し替える。 */
    @Test
    @Config(qualifiers = "+ja")
    fun home_ja_noteRefreshing() {
        // 回る印が見える時点まで、描画の時計を手で進めて撮る
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent { AppSurface { Home(withAiNote(calmOnWatch(japanese = true)).copy(isAiRefreshing = true)) } }
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.onRoot().captureRoboImage()
        composeRule.onNodeWithContentDescription("言葉を新しくする")
            .assertIsNotEnabled()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "新しくしています"))
        composeRule.onNodeWithText("今日もここで、そっと見守っていますね。").assertExists()
    }

    @Test
    @Config(qualifiers = "+ja")
    fun home_ja_noteRefreshCalls() {
        var refreshed = 0
        composeRule.setContent {
            AppSurface { Home(withAiNote(calmOnWatch(japanese = true)), onRefreshAi = { refreshed++ }) }
        }
        composeRule.onNodeWithContentDescription("言葉を新しくする").performScrollTo().performClick()
        assertEquals(1, refreshed)
    }

    /** 伝える中身がないときは、準備中・準備の失敗・端末AIの有無にかかわらず、何も出さない。 */
    @Test
    @Config(qualifiers = "+ja")
    fun home_ja_noNoteShowsNothing() {
        val empty = phoneOnly(japanese = true)
        var state by mutableStateOf(empty)
        composeRule.setContent { AppSurface { Home(state) } }
        val cases = listOf(
            empty,
            empty.copy(aiPrepareFailed = true),
            empty.copy(
                isAiPreparing = true,
                isAiRefreshing = true,
                aiBackendStatus = AiBackendStatus.GEMINI_NANO_DOWNLOADABLE
            ),
            // 端末AIの初回の生成を待つ間も、空の面や「...」は出さない
            empty.copy(isAiRefreshing = true, aiBackendStatus = AiBackendStatus.GEMINI_NANO_AVAILABLE)
        )
        for (case in cases) {
            state = case
            composeRule.onAllNodesWithText("ひとこと").assertCountEquals(0)
            composeRule.onAllNodesWithContentDescription("言葉を新しくする").assertCountEquals(0)
            composeRule.onAllNodes(hasVisibleText("準備")).assertCountEquals(0)
        }
    }

    /** 広い画面で補助に出すものがないときは、空の右列を作らず主役を中央に置く。 */
    @Test
    @Config(qualifiers = "+ja-w1000dp-h800dp")
    fun home_ja_expandedCentersHeroWithoutSupport() {
        var state by mutableStateOf(phoneOnly(japanese = true))
        composeRule.setContent { AppSurface { Home(state, isExpanded = true) } }
        fun buttonCenterX() = composeRule.onNode(hasVisibleText("1分間の深呼吸") and hasClickAction())
            .fetchSemanticsNode().boundsInRoot.center.x
        val rootCenterX = composeRule.onRoot().fetchSemanticsNode().boundsInRoot.center.x
        assertEquals(rootCenterX, buttonCenterX(), 2f)

        state = withAiNote(state)
        composeRule.waitForIdle()
        assertTrue(buttonCenterX() < rootCenterX)
    }

    // ---- 監査で使った条件の代表：日本語・ダーク／日本語・狭い幅＋文字1.3倍（ライト） ----

    @Test
    @Config(qualifiers = "+ja-night")
    fun home_ja_dark() = captureHome(calmOnWatch(japanese = true))

    @Test
    @Config(qualifiers = "+ja-w360dp-h800dp", fontScale = 1.3f)
    fun home_ja_narrowLargeText() = captureHome(calmOnWatch(japanese = true))

    /** 狭い画面の大きな文字では、主役カードの「じっと · いつもは」の行が 2 行になる。アイコンは 1 行目の文と離さない。 */
    @Test
    @Config(qualifiers = "+ja-w320dp-h800dp", fontScale = 1.5f)
    fun home_ja_smallLargerText() {
        captureHome(calmOnWatch(japanese = true))
        // 2 行に分けても、静止の状況といつもの心拍は 1 つのまとまりとして読み上げる
        composeRule.onNode(hasVisibleText("じっと") and hasVisibleText("いつもは")).assertExists()
    }

    /** 文字 2.0 倍の最も狭い幅。主ボタンは余白を詰めて 1 行に収め、どの文字も欠けない。 */
    @Test
    @Config(qualifiers = "+ja-w320dp-h1200dp", fontScale = 2.0f)
    fun home_ja_smallDoubleText() {
        captureHome(calmOnWatch(japanese = true))
        val label = composeRule.onNode(hasExactVisibleText("1分間の深呼吸"), useUnmergedTree = true)
        assertEquals(1, textLayoutOf(label.fetchSemanticsNode()).lineCount)
        assertNoTextCut()
    }

    @Test
    @Config(qualifiers = "+ja-night")
    fun breathing_ja_dark() {
        captureBreathing()
        // 動きを減らす設定では、ペットの伸縮の代わりに残り秒数が出る
        assertAnnounced("長く吐く")
        assertSecondsShown(1)
    }

    @Test
    @Config(qualifiers = "+ja-w360dp-h800dp", fontScale = 1.3f)
    fun breathing_ja_narrowLargeText() = captureBreathing()

    @Test
    @Config(qualifiers = "+ja-w320dp-h576dp-night", fontScale = 2f)
    fun breathing_ja_shortDoubleText() {
        captureBreathing()
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.breathing_stop)).assertIsDisplayed()
        assertSecondsShown(1)
    }

    @Test
    @Config(qualifiers = "+ja-night")
    fun history_ja_dark() = captureWeekGlance()

    @Test
    @Config(qualifiers = "+ja-w360dp-h800dp", fontScale = 1.3f)
    fun history_ja_narrowLargeText() = captureWeekGlance()

    @Test
    @Config(qualifiers = "+ja-night")
    fun settings_ja_dark() = captureSettings(MobileUiState())

    @Test
    @Config(qualifiers = "+ja-w360dp-h800dp", fontScale = 1.3f)
    fun settings_ja_narrowLargeText() = captureSettings(MobileUiState())

    // ---- 文字を大きくした狭い画面：項目名や題は語の切れ目で折り返す（折り返しの位置は MobileLineBreakTest） ----

    @Test
    @Config(qualifiers = "+ja-w320dp-h1900dp", fontScale = 1.5f)
    fun settings_ja_smallLargerText() = captureSettingsLargeText()

    @Test
    @Config(qualifiers = "+ja-w320dp-h2400dp-night", fontScale = 2.0f)
    fun settings_ja_dark_smallDoubleText() = captureSettingsLargeText()

    @Test
    @Config(qualifiers = "+ja-w320dp-h1200dp", fontScale = 2.0f)
    fun onboarding_ja_lastPage_smallDoubleText() = captureTry(completed = true)

    private fun captureSettingsLargeText() {
        composeRule.setContent {
            AppSurface {
                Settings(
                    MobileUiState(onboardingAnswers = OnboardingAnswers(deviceStyle = OnboardingDeviceStyle.HAS_WATCH))
                )
            }
        }
        composeRule.onRoot().captureRoboImage()
        assertNoTextCut()
    }

    private fun hasExactVisibleText(text: String) = SemanticsMatcher("見える文が「$text」") { node ->
        node.config.getOrNull(SemanticsProperties.Text).orEmpty()
            .any { it.text.withoutLineBreakControls() == text.withoutLineBreakControls() }
    }

    private fun textLayoutOf(node: SemanticsNode): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        composeRule.runOnUiThread {
            node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        }
        return results.first()
    }

    /** 行数や高さの指定で欠けた文字がないことを確かめる。 */
    private fun assertNoTextCut() {
        val layouts = composeRule.onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true
        ).fetchSemanticsNodes().map(::textLayoutOf)
        assertTrue(layouts.isNotEmpty())
        val cut = layouts.filter { it.multiParagraph.didExceedMaxLines || it.didOverflowHeight }
            .map { it.layoutInput.text.text }
        assertEquals(emptyList<String>(), cut)
    }

    private companion object {
        const val SYNC_TIME_MS = 1_700_000_000_000L
        val veryHighPet = PetVisualState(PetBodyTone.RED, PetExpressionMode.ELEVATED)
    }
}
