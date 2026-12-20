package com.omamoripet.wear.tile

import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.DeviceParametersBuilders
import com.omamoripet.wear.MainActivity
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.material.CompactChip
import androidx.wear.protolayout.material.Text
import androidx.wear.protolayout.material.layouts.PrimaryLayout
import androidx.wear.tiles.RequestBuilders
import com.omamoripet.shared.model.BaselineSource
import com.omamoripet.shared.model.BiometricSnapshot
import com.omamoripet.shared.model.MotionState
import com.omamoripet.wear.R
import com.omamoripet.wear.data.WatchUiState
import com.omamoripet.wear.data.evaluate
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * タイルは JVM で描画できないため、組み立てたレイアウトから色を読み出して固定する。
 * 値の出どころは Wear のテーマで、ここでは見た目（ARGB）が変わらないことだけを確かめる。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class OmamoriTileColorTest {

    /** 静止中で心拍が高め。数値は中立の色で、状態はペットの色と見出しが伝える（ホームと同じ）。 */
    @Test
    fun heartRateUsesNeutralTextColor() {
        val (texts, chip) = buildTile(watchState(bpm = 98, motion = MotionState.STILL_CONFIRMED))

        // 状態名、心拍、静止の状況の順
        assertEquals(listOf(0xFFF9E9D6.toInt(), 0xFFF9E9D6.toInt(), 0xFFD5D8E5.toInt()), texts.map { it.color!!.argb })
        assertEquals("98 bpm (+33)", texts[1].text.value)
        assertEquals(0xFF8FD3B6.toInt(), chip.chipColors.backgroundColor.argb)
        assertEquals(0xFF0A261B.toInt(), chip.chipColors.contentColor.argb)
    }

    /** 心拍を待つ間は見出しの「待機中」だけで伝え、下に同じ意味を重ねない。 */
    @Test
    fun waitingShowsTheHeadingOnly() {
        val (texts, _) = buildTile(WatchUiState())

        assertEquals(listOf(RuntimeEnvironment.getApplication().getString(R.string.pet_state_resting)), texts.map { it.text.value })
    }

    /** 未装着は、心拍がない理由として残す。 */
    @Test
    fun offBodyKeepsTheReason() {
        val (texts, _) = buildTile(watchState(bpm = null, motion = MotionState.OFF_BODY))

        val context = RuntimeEnvironment.getApplication()
        assertEquals(
            listOf(context.getString(R.string.pet_state_resting), context.getString(R.string.off_body)),
            texts.map { it.text.value }
        )
    }

    @Test
    fun chipLaunchesBreathingOnSmallAndLargeRoundScreens() {
        for (width in listOf(192, 227)) {
            val (_, chip) = buildTile(WatchUiState(), width)
            val action = chip.clickable.onClick as ActionBuilders.LaunchAction
            val target = checkNotNull(action.androidActivity)
            assertEquals(RuntimeEnvironment.getApplication().packageName, target.packageName)
            assertEquals(MainActivity::class.java.name, target.className)
            val flag = target.keyToExtraMapping[MainActivity.EXTRA_OPEN_BREATHING]
            assertEquals(true, (flag as ActionBuilders.AndroidBooleanExtra).value)
        }
    }

    private fun watchState(bpm: Int?, motion: MotionState): WatchUiState {
        val snapshot = BiometricSnapshot(
            currentHeartRateBpm = bpm,
            restingBaselineBpm = 65,
            baselineSource = BaselineSource.WATCH_LEARNED,
            motionState = motion,
            isWatchOnBody = motion != MotionState.OFF_BODY,
            sustainedElevationSeconds = 120,
            sampledAtEpochMs = System.currentTimeMillis(),
            sustainedPetElevationSeconds = 120
        )
        val base = WatchUiState(snapshot = snapshot)
        return base.copy(evaluation = base.evaluate(snapshot))
    }

    private fun buildTile(state: WatchUiState, width: Int = 227): Pair<List<Text>, CompactChip> {
        val request = RequestBuilders.TileRequest.Builder()
            .setDeviceConfiguration(
                DeviceParametersBuilders.DeviceParameters.Builder()
                    .setScreenWidthDp(width)
                    .setScreenHeightDp(width)
                    .setScreenDensity(2f)
                    .setScreenShape(DeviceParametersBuilders.SCREEN_SHAPE_ROUND)
                    .build()
            )
            .build()
        val root = buildTileEntry(RuntimeEnvironment.getApplication(), state, request)
            .build().layout!!.root!!
        val layout = PrimaryLayout.fromLayoutElement(root)!!
        val content = layout.content as LayoutElementBuilders.Column
        val window = content.contents.first() as LayoutElementBuilders.Box
        val layers = window.contents.map { (it as LayoutElementBuilders.Image).resourceId!!.value }
        assertEquals(2, layers.size)
        assertEquals("paper_backdrop", layers.first())
        assertEquals(true, layers.last().startsWith("pet_"))
        val texts = content.contents.mapNotNull { Text.fromLayoutElement(it) }
        return texts to CompactChip.fromLayoutElement(layout.primaryChipContent!!)!!
    }
}
