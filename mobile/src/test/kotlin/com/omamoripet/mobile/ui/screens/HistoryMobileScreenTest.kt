package com.omamoripet.mobile.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.omamoripet.mobile.R
import com.omamoripet.mobile.data.FeelingRecord
import com.omamoripet.mobile.data.MobileUiState
import com.omamoripet.mobile.ui.theme.OmamoriM3Theme
import com.omamoripet.shared.model.BreathingSessionRecord
import com.omamoripet.shared.model.CalmEventAction
import com.omamoripet.shared.model.CalmEventRecord
import com.omamoripet.shared.model.Feeling
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "ja-w411dp-h1400dp-xhdpi")
class HistoryMobileScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val zone = ZoneId.of("Asia/Tokyo")
    private val today = LocalDate.of(2026, 12, 11)

    private fun at(daysAgo: Long, hour: Int): Long =
        today.minusDays(daysAgo).atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun firstFailedSaveOffersRetryEvenWhenHistoryIsEmpty() {
        var retries = 0
        composeRule.setContent {
            OmamoriM3Theme {
                HistoryMobileScreen(
                    uiState = MobileUiState(), onTryBreathing = {}, onOpenFeeling = {},
                    unsavedAt = at(0, 12), onRetry = { retries++ }
                )
            }
        }
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.history_empty_title)).assertDoesNotExist()
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.action_retry)).performClick()
        assertEquals(1, retries)
    }

    @Test
    fun twoHundredFeelingsKeepTheOldestReachableWithoutZeroBreaths() {
        var opened: String? = null
        val records = List(200) { FeelingRecord("id$it", Feeling.GOOD, at(0, 12) - it * 60_000L) }
        composeRule.setContent {
            OmamoriM3Theme {
                HistoryMobileScreen(
                    uiState = MobileUiState(feelingRecords = records),
                    onTryBreathing = {},
                    onOpenFeeling = { opened = it.id },
                    initialToday = today,
                    zoneId = zone,
                    todayProvider = { today }
                )
            }
        }
        onVisibleText("深呼吸0回").assertDoesNotExist()
        composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(201)
        composeRule.onNodeWithText("8:41", substring = true).performClick()
        assertEquals("id199", opened)
    }

    private fun showHistory() {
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
                            BreathingSessionRecord("b0", at(5, 12), 90, null, null, false, false)
                        ),
                        calmEvents = listOf(
                            CalmEventRecord("e1", at(2, 15), 92, 65, 45, CalmEventAction.ALERT_SENT),
                            CalmEventRecord("e2", at(2, 16), 90, 65, 45, CalmEventAction.SNOOZED)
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
    }

    /** 改行を抑える文字は見えないので、外してから比べる。 */
    private fun onVisibleText(text: String) = composeRule.onNode(
        SemanticsMatcher("見える文が「$text」") { node ->
            node.config.getOrNull(SemanticsProperties.Text).orEmpty()
                .any { it.text.withoutLineBreakControls() == text }
        },
        useUnmergedTree = true
    )

    /** 顔（36dp）でもアイコン（24dp）でも、行の見出しは同じ位置から始まる。深呼吸の見出しは 1 つの型。 */
    @Test
    fun timelineHeadlinesStartAtTheSameX() {
        showHistory()

        val feelingLeft = composeRule.onNodeWithText("いい感じ", useUnmergedTree = true)
            .getUnclippedBoundsInRoot().left
        val breaths = composeRule.onAllNodesWithText("深呼吸", useUnmergedTree = true)
        assertEquals(3, breaths.fetchSemanticsNodes().size)
        val others = listOf(
            breaths[0],
            onVisibleText("心拍が高めの通知"),
            onVisibleText("通知を1時間休止")
        )
        others.forEach { assertEquals(feelingLeft, it.getUnclippedBoundsInRoot().left) }
    }

    /** 週まとめの読み上げは、曜日ごとの内容を省略せずに伝える。 */
    @Test
    fun weekStripIsSpokenDayByDay() {
        showHistory()

        val node = composeRule.onNodeWithContentDescription("金曜日（今日）", substring = true)
            .fetchSemanticsNode()
        assertEquals(
            "土曜日：記録なし。日曜日：深呼吸1回。月曜日：イライラ。火曜日：記録なし。" +
                "水曜日：心拍が高めの通知1回。木曜日：落ち込み、不安、深呼吸1回。金曜日（今日）：いい感じ、深呼吸1回",
            node.config[SemanticsProperties.ContentDescription].joinToString()
        )
    }
}
