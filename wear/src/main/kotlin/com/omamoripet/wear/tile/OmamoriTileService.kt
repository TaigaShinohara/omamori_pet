package com.omamoripet.wear.tile

import android.content.Context
import androidx.compose.ui.graphics.toArgb
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders
import androidx.wear.protolayout.DimensionBuilders
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.protolayout.material.ChipColors
import androidx.wear.protolayout.material.Colors
import androidx.wear.protolayout.material.CompactChip
import androidx.wear.protolayout.material.Text
import androidx.wear.protolayout.material.Typography
import androidx.wear.protolayout.material.layouts.PrimaryLayout
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.google.common.util.concurrent.ListenableFuture
import com.omamoripet.shared.model.MonitoringPause
import com.omamoripet.shared.model.MotionState
import com.omamoripet.wear.MainActivity
import com.omamoripet.wear.OmamoriWearApplication
import com.omamoripet.wear.R
import com.omamoripet.wear.data.WatchUiState
import com.omamoripet.wear.data.glanceExpiresAt
import com.omamoripet.wear.data.withoutReading
import com.omamoripet.wear.ui.OmamoriWearColorScheme
import com.omamoripet.wear.ui.resolvePetDrawableRes
import com.omamoripet.wear.ui.resolvePetStateLabelRes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.guava.future

private const val RESOURCES_VERSION = "8"
private val tileDrawables = intArrayOf(
    R.drawable.paper_backdrop,
    R.drawable.pet_calm,
    R.drawable.pet_elevated,
    R.drawable.pet_strain_yellow,
    R.drawable.pet_strain_red,
    R.drawable.pet_strain_purple,
    R.drawable.pet_breathing,
    R.drawable.pet_resting
)

class OmamoriTileService : TileService() {

    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(serviceJob + Dispatchers.Default)

    override fun onDestroy() {
        serviceJob.cancel()
        super.onDestroy()
    }

    override fun onTileRequest(requestParams: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> =
        serviceScope.future {
            val repository = (application as OmamoriWearApplication).repository
            repository.awaitInitialized()
            val state = repository.glanceState()
            val timeline = TimelineBuilders.Timeline.Builder()
            val expiresAt = state.glanceExpiresAt
            if (expiresAt != null) {
                timeline.addTimelineEntry(buildTileEntry(this@OmamoriTileService, state, requestParams).setValidity(
                    TimelineBuilders.TimeInterval.Builder().setStartMillis(0L).setEndMillis(expiresAt).build()
                ).build())
                timeline.addTimelineEntry(buildTileEntry(this@OmamoriTileService, state.withoutReading(), requestParams).setValidity(
                    TimelineBuilders.TimeInterval.Builder().setStartMillis(expiresAt).setEndMillis(Long.MAX_VALUE).build()
                ).build())
            } else {
                timeline.addTimelineEntry(buildTileEntry(this@OmamoriTileService, state, requestParams).build())
            }
            TileBuilders.Tile.Builder().setResourcesVersion(RESOURCES_VERSION)
                .setFreshnessIntervalMillis(1_800_000L).setTileTimeline(timeline.build()).build()
        }

    private val cachedTileResources: ResourceBuilders.Resources by lazy {
        val tileResources = ResourceBuilders.Resources.Builder().setVersion(RESOURCES_VERSION)
        for (drawable in tileDrawables) {
            tileResources.addIdToImageMapping(
                resources.getResourceEntryName(drawable),
                ResourceBuilders.ImageResource.Builder()
                    .setAndroidResourceByResId(
                        ResourceBuilders.AndroidImageResourceByResId.Builder()
                            .setResourceId(drawable)
                            .build()
                    ).build()
            )
        }
        tileResources.build()
    }

    override fun onTileResourcesRequest(
        requestParams: RequestBuilders.ResourcesRequest
    ): ListenableFuture<ResourceBuilders.Resources> = serviceScope.future {
        cachedTileResources
    }
}

/** タイルのレイアウト。テストで色を確かめられるように、Service から分けてある。 */
internal fun buildTileEntry(
    context: Context,
    uiState: WatchUiState,
    requestParams: RequestBuilders.TileRequest
): TimelineBuilders.TimelineEntry.Builder {
    val state = uiState.evaluation.state
    val petHeartRateColor = uiState.evaluation.petHeartRateColor
    val bpm = uiState.snapshot.currentHeartRateBpm
    val delta = uiState.evaluation.deltaFromRestingBpm

    val stateTitle = context.getString(resolvePetStateLabelRes(state, petHeartRateColor))
    val bpmText = if (bpm != null && delta != null) {
        val sign = if (delta >= 0) "+" else ""
        "$bpm bpm ($sign$delta)"
    } else {
        null
    }
    // 心拍を待つ間は見出しの「待機中」がそれを伝えるので、同じ意味を重ねない（ホームと同じ）。
    // 未装着と、計測を休んでいる理由は残す
    val motionLabel = when {
        uiState.snapshot.motionState == MotionState.OFF_BODY -> context.getString(R.string.off_body)
        bpm == null -> when (uiState.monitoringPause) {
            MonitoringPause.NO_BACKGROUND_PERMISSION -> context.getString(R.string.tile_needs_permission)
            MonitoringPause.QUIET_HOURS -> context.getString(R.string.tile_quiet_hours)
            MonitoringPause.NONE -> null
        }
        uiState.snapshot.motionState == MotionState.STILL_CONFIRMED -> context.getString(R.string.still_confirmed)
        else -> context.getString(R.string.recent_movement)
    }
    val petResourceId = context.resources.getResourceEntryName(
        resolvePetDrawableRes(state, petHeartRateColor = petHeartRateColor)
    )

    val openBreathingAction = ActionBuilders.LaunchAction.Builder()
        .setAndroidActivity(
            ActionBuilders.AndroidActivity.Builder()
                .setClassName(MainActivity::class.java.name)
                .setPackageName(context.packageName)
                .addKeyToExtraMapping(
                    MainActivity.EXTRA_OPEN_BREATHING,
                    ActionBuilders.booleanExtra(true)
                )
                .build()
        )
        .build()

    val theme = OmamoriWearColorScheme
    val materialColors = Colors(
        theme.primary.toArgb(),
        theme.onPrimary.toArgb(),
        theme.surfaceContainer.toArgb(),
        theme.onSurface.toArgb()
    )

    val contentBuilder = LayoutElementBuilders.Column.Builder()
        .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
        .addContent(
            LayoutElementBuilders.Box.Builder()
                .addContent(
                    LayoutElementBuilders.Image.Builder()
                        .setResourceId(context.resources.getResourceEntryName(R.drawable.paper_backdrop))
                        .setWidth(DimensionBuilders.dp(144f))
                        .setHeight(DimensionBuilders.dp(56f))
                        .build()
                )
                .addContent(
                    LayoutElementBuilders.Image.Builder()
                        .setResourceId(petResourceId)
                        .setWidth(DimensionBuilders.dp(56f))
                        .setHeight(DimensionBuilders.dp(56f))
                        .build()
                )
                .build()
        )
        .addContent(
            Text.Builder(context, stateTitle)
                .setTypography(Typography.TYPOGRAPHY_TITLE3)
                .setColor(ColorBuilders.argb(theme.onSurface.toArgb()))
                .build()
        )
    // 数値は状態の色にしない（ホームと同じ）。状態はペットの色と見出しが伝える
    if (bpmText != null) {
        contentBuilder.addContent(
            Text.Builder(context, bpmText)
                .setTypography(Typography.TYPOGRAPHY_BODY1)
                .setColor(ColorBuilders.argb(theme.onSurface.toArgb()))
                .build()
        )
    }
    if (motionLabel != null) {
        contentBuilder.addContent(
            Text.Builder(context, motionLabel)
                .setTypography(Typography.TYPOGRAPHY_CAPTION1)
                .setColor(ColorBuilders.argb(theme.onSurfaceVariant.toArgb()))
                .build()
        )
    }
    val content = contentBuilder.build()

    val chip = CompactChip.Builder(
        context,
        context.getString(R.string.action_breathe_1m),
        ModifiersBuilders.Clickable.Builder()
            .setOnClick(openBreathingAction)
            .build(),
        requestParams.deviceConfiguration
    )
        .setChipColors(ChipColors.primaryChipColors(materialColors))
        .build()

    val layout = PrimaryLayout.Builder(requestParams.deviceConfiguration)
        .setResponsiveContentInsetEnabled(true)
        .setContent(content)
        .setPrimaryChipContent(chip)
        .build()

    return TimelineBuilders.TimelineEntry.Builder().setLayout(
        LayoutElementBuilders.Layout.Builder().setRoot(layout).build()
    )
}
