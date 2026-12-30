package com.omamoripet.mobile.ui

import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import com.omamoripet.mobile.R
import com.omamoripet.mobile.ai.AiBackendStatus
import com.omamoripet.mobile.data.MobileDemoMode
import com.omamoripet.mobile.data.MobileUiState
import com.omamoripet.mobile.data.WatchSetupStep
import com.omamoripet.mobile.health.HealthConnectAvailability
import com.omamoripet.mobile.ui.screens.HomeMobileScreen
import com.omamoripet.mobile.ui.screens.SettingsHealthScreen
import com.omamoripet.mobile.ui.screens.SettingsMobileScreen
import com.omamoripet.mobile.ui.screens.SettingsSampleScreen
import com.omamoripet.mobile.ui.screens.TryItBreathingPage
import com.omamoripet.mobile.ui.screens.WatchSetupScreen
import com.omamoripet.mobile.ui.screens.withoutLineBreakControls
import com.omamoripet.mobile.ui.theme.OmamoriM3Theme
import com.omamoripet.shared.domain.DayReserve
import com.omamoripet.shared.domain.SleepScoreSummary
import com.omamoripet.shared.domain.SleepStages
import com.omamoripet.shared.model.OnboardingAnswers
import com.omamoripet.shared.model.OnboardingDeviceStyle
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 文字を大きくした狭い画面で、項目名・見出し・状態の語・ボタンが語の途中で折り返さないことを確かめる
 * （docs/ART_DIRECTION.md §5「日本語の改行」）。これらの文言は切れる所を `\u200B` などで決めてあるので、
 * それ以外の所で折り返したら失敗にする。Android 12 以前の字単位の改行（SDK 30）と、
 * 13 以降の文節改行（SDK 35）の両方で見る。
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "ja-w320dp-h2400dp-xhdpi", fontScale = 2.0f)
class MobileLineBreakTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    @Config(sdk = [30])
    fun settings_charBreakDevices() = checkSettings()

    @Test
    @Config(sdk = [35])
    fun settings_phraseBreakDevices() = checkSettings()

    @Test
    @Config(sdk = [30], fontScale = 1.5f)
    fun settings_charBreakDevices_largeText() = checkSettings()

    @Test
    @Config(sdk = [30])
    fun settingsWithoutWatch_charBreakDevices() = checkSettings(OnboardingDeviceStyle.PHONE_ONLY)

    @Test
    @Config(sdk = [35])
    fun settingsWithoutWatch_phraseBreakDevices() = checkSettings(OnboardingDeviceStyle.PHONE_ONLY)

    @Test
    @Config(sdk = [30])
    fun settingsHealth_charBreakDevices() = checkSettingsHealth()

    @Test
    @Config(sdk = [35])
    fun settingsHealth_phraseBreakDevices() = checkSettingsHealth()

    @Test
    @Config(sdk = [30])
    fun settingsSamples_charBreakDevices() = checkSettingsSamples()

    @Test
    @Config(sdk = [35])
    fun settingsSamples_phraseBreakDevices() = checkSettingsSamples()

    @Test
    @Config(sdk = [30])
    fun onboardingLastPage_charBreakDevices() = checkOnboardingLastPage()

    @Test
    @Config(sdk = [35])
    fun onboardingLastPage_phraseBreakDevices() = checkOnboardingLastPage()

    @Test
    @Config(sdk = [30])
    fun homeReserve_charBreakDevices() = checkHome(dayReserve(), R.string.reserve_title)

    @Test
    @Config(sdk = [35])
    fun homeReserve_phraseBreakDevices() = checkHome(dayReserve(), R.string.reserve_title)

    @Test
    @Config(sdk = [30])
    fun homeHealthConnect_charBreakDevices() = checkHome(healthConnectGuide(), R.string.settings_health_data_title)

    @Test
    @Config(sdk = [35])
    fun homeHealthConnect_phraseBreakDevices() = checkHome(healthConnectGuide(), R.string.settings_health_data_title)

    @Test
    @Config(sdk = [30])
    fun homeSleepScore_charBreakDevices() = checkHomeSleepScore()

    @Test
    @Config(sdk = [35])
    fun homeSleepScore_phraseBreakDevices() = checkHomeSleepScore()

    private fun dayReserve() = MobileUiState(dayReserve = DayReserve(sleepShortMinutes = 110))

    private fun sleepScoreState() = MobileUiState(
        todaySleepScore = SleepScoreSummary(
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
    )

    private fun healthConnectGuide() =
        MobileUiState(healthConnectAvailability = HealthConnectAvailability.AVAILABLE, completedOnboardingVersion = 1)

    private fun checkHome(uiState: MobileUiState, @StringRes heading: Int) {
        setScreen {
            HomeMobileScreen(
                uiState = uiState,
                onOpenBreathing = {},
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
        assertBreaksAtWordEnds(heading)
    }

    private fun checkHomeSleepScore() {
        setScreen {
            HomeMobileScreen(
                uiState = sleepScoreState(),
                onOpenBreathing = {},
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
        assertBreaksAtWordEnds(R.string.sleep_score_card_title)
        assertVisibleTextBreaksAtWordEnds("82 · 7時間15分")

        composeRule.onNode(hasExactVisibleText(visible(R.string.sleep_score_card_title)) and hasClickAction())
            .performScrollTo()
            .performClick()
        assertVisibleTextBreaksAtWordEnds(
            "深い睡眠 · 1時間30分",
            "浅い睡眠 · 3時間35分",
            "レム睡眠 · 1時間40分",
            "途中覚醒 · 30分"
        )
    }

    private fun checkSettings(deviceStyle: OnboardingDeviceStyle = OnboardingDeviceStyle.HAS_WATCH) {
        setScreen {
            SettingsMobileScreen(
                uiState = MobileUiState(
                    onboardingAnswers = OnboardingAnswers(deviceStyle = deviceStyle)
                ),
                onUpdatePreferences = {},
                onOpenHealthData = {},
                onOpenSamples = {},
                onOpenPrivacyRationale = {},
                onReplayOnboarding = {}
            )
        }
        if (deviceStyle != OnboardingDeviceStyle.HAS_WATCH) {
            assertBreaksAtWordEnds(R.string.watch_guide_title)
            return
        }
        composeRule.onNode(hasExactVisibleText(visible(R.string.settings_threshold_title)) and hasClickAction())
            .performScrollTo().performClick()
        assertBreaksAtWordEnds(
            R.string.settings_alerts_section,
            R.string.settings_alerts_toggle,
            R.string.settings_threshold_title,
            R.string.settings_threshold_more,
            R.string.settings_threshold_normal,
            R.string.settings_threshold_less,
            R.string.settings_threshold_least,
            R.string.settings_threshold_detail_show,
            R.string.settings_breathing_section,
            R.string.settings_haptics_toggle,
            R.string.settings_data_section,
            R.string.settings_sleep_goal,
            R.string.settings_integrations_section,
            R.string.settings_privacy_item,
            R.string.settings_usage_section,
            R.string.settings_replay_onboarding,
            R.string.settings_samples_row
        )
    }

    private fun checkSettingsHealth() {
        setScreen {
            SettingsHealthScreen(
                uiState = MobileUiState(
                    healthConnectAvailability = HealthConnectAvailability.AVAILABLE,
                    aiBackendStatus = AiBackendStatus.GEMINI_NANO_DOWNLOADABLE
                ),
                onBack = {},
                onRequestHealthData = {},
                onRequestFeelingPeriod = {},
                onOpenHealthConnectSettings = {},
                onUpdateHealthConnect = {},
                onPrepareGeminiNano = {}
            )
        }
        assertBreaksAtWordEnds(
            R.string.settings_integrations_section,
            R.string.settings_health_data_title,
            R.string.settings_health_data_none,
            R.string.feeling_period_settings_title,
            R.string.ai_nano_title
        )
    }

    private fun checkSettingsSamples() {
        setScreen {
            SettingsSampleScreen(
                uiState = MobileUiState(demoMode = MobileDemoMode.DEMO_ELEVATED_AT_REST),
                onBack = {},
                onSelectDemoMode = {},
                onShowOnNow = {},
                onClearDemoHistory = {}
            )
        }
        assertBreaksAtWordEnds(
            R.string.settings_samples_title,
            R.string.settings_demo_state_label,
            R.string.settings_samples_show_now,
            R.string.pet_expression_preview
        )
    }

    @Test
    @Config(sdk = [30])
    fun watchSetup_charBreakDevices() = checkWatchSetup()

    @Test
    @Config(sdk = [35])
    fun watchSetup_phraseBreakDevices() = checkWatchSetup()

    private fun checkWatchSetup() {
        setScreen {
            WatchSetupScreen(
                step = WatchSetupStep.PAIR_WATCH,
                onBack = {},
                onOpenPixelWatchApp = {},
                onCheckAgain = {}
            )
        }
        assertBreaksAtWordEnds(
            R.string.watch_setup_title,
            R.string.watch_setup_pair_title,
            R.string.watch_setup_pair_open,
            R.string.watch_setup_check_again,
            R.string.watch_setup_install_title,
            R.string.watch_setup_allow_title
        )
    }

    private fun checkOnboardingLastPage() {
        setScreen {
            TryItBreathingPage(
                completed = true,
                hapticsEnabled = false,
                animationsEnabled = false,
                onLockChange = {},
                onCompletedTry = {},
                onStartBreathing = {},
                onGoHome = {},
                onTryLater = {}
            )
        }
        assertBreaksAtWordEnds(R.string.ob_p13_title, R.string.ob_p15_cta)
    }

    private fun setScreen(content: @Composable () -> Unit) {
        composeRule.setContent {
            OmamoriM3Theme {
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    modifier = Modifier.fillMaxSize(),
                    content = content
                )
            }
        }
    }

    private fun visible(@StringRes id: Int) = composeRule.activity.getString(id).withoutLineBreakControls()

    private fun hasExactVisibleText(text: String) = SemanticsMatcher("見える文が「$text」") { node ->
        node.config.getOrNull(SemanticsProperties.Text).orEmpty()
            .any { it.text.withoutLineBreakControls() == text }
    }

    private fun assertBreaksAtWordEnds(@StringRes vararg ids: Int) {
        assertVisibleTextBreaksAtWordEnds(*ids.map(::visible).toTypedArray())
    }

    private fun assertVisibleTextBreaksAtWordEnds(vararg visibleTexts: String) {
        visibleTexts.forEach { text ->
            val nodes = composeRule.onAllNodes(hasExactVisibleText(text), useUnmergedTree = true)
                .fetchSemanticsNodes()
            assertTrue("「$text」が画面にない", nodes.isNotEmpty())
            nodes.forEach { node ->
                val results = mutableListOf<TextLayoutResult>()
                composeRule.runOnUiThread {
                    node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
                }
                assertBreaksAtWordEnds(results.first())
            }
        }
    }

    private fun assertBreaksAtWordEnds(layout: TextLayoutResult) {
        val raw = layout.layoutInput.text.text
        val lines = (0 until layout.lineCount).map { raw.substring(layout.getLineStart(it), layout.getLineEnd(it)) }
        val shown = lines.joinToString("｜") { it.withoutLineBreakControls() }
        assertTrue(
            "欠けている：$shown",
            !layout.multiParagraph.didExceedMaxLines && !layout.didOverflowHeight
        )
        lines.dropLast(1).indices.forEach { line ->
            val end = layout.getLineEnd(line)
            assertTrue(
                "文言で決めた切れ目でない所で折り返している：$shown",
                raw[end - 1] in BREAK_AFTER || raw[end] in BREAK_BEFORE
            )
        }
    }

    private companion object {
        const val BREAK_AFTER = " \u200B\n、。・）」？！"
        const val BREAK_BEFORE = "（「 "
    }
}
