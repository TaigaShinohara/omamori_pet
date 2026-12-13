package com.omamoripet.wear.tile

import androidx.wear.protolayout.DeviceParametersBuilders
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.material.CompactChip
import androidx.wear.protolayout.material.Text
import androidx.wear.protolayout.material.layouts.PrimaryLayout
import androidx.wear.tiles.RequestBuilders
import com.omamoripet.shared.model.BaselineSource
import com.omamoripet.shared.model.BiometricSnapshot
import com.omamoripet.shared.model.MotionState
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

    @Test
    fun tileColorsStayTheSame() {
        val snapshot = BiometricSnapshot(
            currentHeartRateBpm = 98,
            restingBaselineBpm = 65,
            baselineSource = BaselineSource.WATCH_LEARNED,
            motionState = MotionState.STILL_CONFIRMED,
            isWatchOnBody = true,
            sustainedElevationSeconds = 120,
            sampledAtEpochMs = System.currentTimeMillis(),
            sustainedPetElevationSeconds = 120
        )
        val base = WatchUiState(snapshot = snapshot)
        val request = RequestBuilders.TileRequest.Builder()
            .setDeviceConfiguration(
                DeviceParametersBuilders.DeviceParameters.Builder()
                    .setScreenWidthDp(227)
                    .setScreenHeightDp(227)
                    .setScreenDensity(2f)
                    .setScreenShape(DeviceParametersBuilders.SCREEN_SHAPE_ROUND)
                    .build()
            )
            .build()

        val state = base.copy(evaluation = base.evaluate(snapshot))
        val root = buildTileEntry(RuntimeEnvironment.getApplication(), state, request)
            .build().layout!!.root!!
        val layout = PrimaryLayout.fromLayoutElement(root)!!
        val content = layout.content as LayoutElementBuilders.Column
        val textColors = content.contents.mapNotNull { Text.fromLayoutElement(it)?.color?.argb }
        val chip = CompactChip.fromLayoutElement(layout.primaryChipContent!!)!!

        // 状態名、心拍、静止の状況の順
        assertEquals(listOf(0xFFECE8DF.toInt(), 0xFF8FD3B6.toInt(), 0xFFB4BCC4.toInt()), textColors)
        assertEquals(0xFF8FD3B6.toInt(), chip.chipColors.backgroundColor.argb)
        assertEquals(0xFF0A261B.toInt(), chip.chipColors.contentColor.argb)
    }
}
