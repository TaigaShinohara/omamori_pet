package com.omamoripet.wear.ui

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.paint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListSubHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.OutlinedButton
import androidx.wear.compose.material3.RadioButton
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TimeText
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import com.omamoripet.shared.model.ActivityLevel
import com.omamoripet.shared.model.Feeling
import com.omamoripet.shared.model.BaselineSource
import com.omamoripet.shared.model.MotionState
import com.omamoripet.shared.model.OmamoriState
import com.omamoripet.shared.model.PetExpressionMode
import com.omamoripet.shared.model.PetHeartRateColor
import com.omamoripet.shared.model.PetVisualState
import com.omamoripet.shared.model.visibleForRemainingTime
import com.omamoripet.wear.R
import com.omamoripet.wear.breathing.BreathPhase
import com.omamoripet.wear.breathing.BreathingUiState
import com.omamoripet.wear.data.CalibrationResult
import com.omamoripet.wear.data.PHONE_FEELING_CLOCK_TOLERANCE_MS
import com.omamoripet.wear.data.SimulationScenario
import com.omamoripet.wear.data.WatchUiState
import kotlinx.coroutines.delay

@Composable
fun HomeWatchScreen(
    uiState: WatchUiState,
    hasSensorPermission: Boolean,
    permissionDeniedBefore: Boolean,
    onRequestPermissions: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onStartBreathing: () -> Unit,
    onSnooze1h: () -> Unit,
    onExitDemo: () -> Unit,
    onDismissCalibrationResult: () -> Unit,
    onOpenSettings: () -> Unit,
    hasBackgroundPermission: Boolean = true,
    onRequestBackgroundPermission: () -> Unit = {}
) {
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val animationsEnabled = LocalWearAnimationsEnabled.current
    val feelingFaceFlow = remember(uiState.phoneFeelingFace) {
        uiState.phoneFeelingFace.visibleForRemainingTime(PHONE_FEELING_CLOCK_TOLERANCE_MS)
    }
    val feelingFace by feelingFaceFlow.collectAsStateWithLifecycle(
        initialValue = null,
        minActiveState = Lifecycle.State.RESUMED
    )

    val state = uiState.evaluation.state
    val isElevated = state == OmamoriState.ELEVATED_AT_REST
    val needsPermission = !hasSensorPermission && uiState.simulationScenario == SimulationScenario.LIVE_SENSORS
    val bpm = uiState.snapshot.currentHeartRateBpm.takeIf {
        uiState.snapshot.isWatchOnBody && state != OmamoriState.RESTING
    }
    val motionState = uiState.snapshot.motionState
    val baselineBpm = uiState.snapshot.restingBaselineBpm
    val isSimulated = uiState.snapshot.isSimulated
    val window = LocalWindowInfo.current.containerSize
    val compact = with(LocalDensity.current) { window.height.toDp() < 224.dp || fontScale > 1.15f }

    var showCalibrationBanner by remember { mutableStateOf(CalibrationResult.NONE) }
    var snoozedFeedback by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.calibrationResult, uiState.isCalibrating) {
        if (uiState.isCalibrating) {
            showCalibrationBanner = CalibrationResult.NONE
        } else if (uiState.calibrationResult != CalibrationResult.NONE) {
            showCalibrationBanner = uiState.calibrationResult
            delay(4_500L)
            showCalibrationBanner = CalibrationResult.NONE
            onDismissCalibrationResult()
        }
    }

    LaunchedEffect(snoozedFeedback) {
        if (snoozedFeedback) {
            delay(2_500L)
            snoozedFeedback = false
        }
    }

    val snoozedUntil = uiState.preferences.snoozedUntilEpochMs
    val nowMs = maxOf(System.currentTimeMillis(), uiState.snapshot.sampledAtEpochMs)
    val isCurrentlySnoozed = snoozedFeedback || snoozedUntil > nowMs

    ScreenScaffold(
        scrollState = listState,
        // 深呼吸のボタンが上端を通る間に時刻を重ねない。先頭に戻れば再表示する。
        timeText = { if (!listState.canScrollBackward) TimeText() }
    ) { contentPadding ->
        val direction = LocalLayoutDirection.current
        val density = LocalDensity.current
        val width = with(density) {
            window.width - contentPadding.calculateLeftPadding(direction).roundToPx() -
                contentPadding.calculateRightPadding(direction).roundToPx()
        }
        val titleLayout = rememberLongestStateTitle(width.coerceAtLeast(1))
        val titleHeight = with(density) { titleLayout.size.height.toDp() }
        // 小さい丸画面で見出しが2行のとき、数値の上半分だけが円周に出ないようにする。
        val readingGap = if (compact && titleLayout.lineCount > 1) 14.dp else 0.dp
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            modifier = Modifier.fillMaxSize()
        ) {
            item(key = "pet_header") {
                WatchPetHeader(
                    state = state,
                    visualState = uiState.petVisualState,
                    feeling = feelingFace?.feeling,
                    petHeartRateColor = uiState.evaluation.petHeartRateColor,
                    isSimulated = isSimulated,
                    needsPermission = needsPermission,
                    compact = compact,
                    titleHeight = titleHeight,
                    animationsEnabled = animationsEnabled,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (uiState.isCalibrating) {
                item(key = "calibration_progress") {
                    val transformation = remember(this, transformationSpec) { SurfaceTransformation(transformationSpec) }
                    CalibrationProgressPanel(
                        remainingSeconds = uiState.calibrationRemainingSeconds,
                        transformation = transformation,
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                    )
                }
            } else if (showCalibrationBanner != CalibrationResult.NONE) {
                item(key = "calibration_done") {
                    val transformation = remember(this, transformationSpec) { SurfaceTransformation(transformationSpec) }
                    val isSuccess = showCalibrationBanner == CalibrationResult.SUCCESS
                    Card(
                        onClick = {
                            showCalibrationBanner = CalibrationResult.NONE
                            onDismissCalibrationResult()
                        },
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSuccess) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.tertiaryContainer
                            }
                        ),
                        transformation = transformation,
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                    ) {
                        Text(
                            text = if (isSuccess) {
                                val source = when (uiState.snapshot.baselineSource) {
                                    BaselineSource.HEALTH_CONNECT -> R.string.baseline_health_connect
                                    BaselineSource.WATCH_LEARNED -> R.string.baseline_watch
                                    BaselineSource.DEFAULT_FALLBACK -> R.string.baseline_default
                                }
                                stringResource(R.string.calibration_done, uiState.calibrationSampleCount, baselineBpm, stringResource(source))
                            } else if (showCalibrationBanner == CalibrationResult.SAVE_FAILED) {
                                stringResource(R.string.calibration_save_failed)
                            } else {
                                stringResource(R.string.calibration_failed, uiState.calibrationSampleCount,
                                    com.omamoripet.shared.domain.RestingBaselineLearner.MIN_LEARNED_SAMPLES)
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                            color = if (isSuccess) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            }
                        )
                    }
                }
            }

            if (!needsPermission && !hasBackgroundPermission && !isSimulated) {
                // アプリを開いている間は測れるので、閉じると灰色になる理由はここでしか伝えられない
                item(key = "background_permission_card") {
                    val transformation = remember(this, transformationSpec) { SurfaceTransformation(transformationSpec) }
                    WatchPermissionCard(
                        title = stringResource(R.string.background_permission_title),
                        body = stringResource(R.string.background_permission_body),
                        action = stringResource(R.string.action_allow_heart_rate),
                        onClick = onRequestBackgroundPermission,
                        transformation = transformation,
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                    )
                }
            }

            item(key = "breathe_cta") {
                // 丸い画面の下端で主操作が欠けたり、無効なボタンのように薄くなったりしない幅にする。
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    WatchBreathingCtaButton(
                        onClick = onStartBreathing,
                        showIcon = !compact,
                        modifier = Modifier.fillMaxWidth(if (compact) 0.74f else 0.84f)
                    )
                }
            }

            // 実測が届いても主操作を押し下げない。待機中は見出しだけ、未装着は理由を残す。
            if (!needsPermission && (bpm != null || motionState == MotionState.OFF_BODY)) {
                item(key = "biometric_panel") {
                    val transformation = remember(this, transformationSpec) { SurfaceTransformation(transformationSpec) }
                    BiometricSummaryPanel(
                        bpm = bpm,
                        motionState = motionState,
                        activity = uiState.snapshot.activityLevel,
                        baselineBpm = baselineBpm,
                        stackDetails = compact || feelingFace != null,
                        modifier = if (compact) {
                            Modifier.fillMaxWidth()
                                .transformedHeight(this, transformationSpec)
                                .graphicsLayer { with(transformation) { applyContentTransformation() } }
                                .padding(top = readingGap)
                        } else {
                            Modifier.fillMaxWidth()
                        }
                    )
                }
            }

            if (needsPermission) {
                item(key = "permission_card") {
                    val transformation = remember(this, transformationSpec) { SurfaceTransformation(transformationSpec) }
                    WatchPermissionCard(
                        title = stringResource(R.string.permission_title),
                        body = stringResource(
                            if (permissionDeniedBefore) R.string.permission_denied_recovery else R.string.permission_body
                        ),
                        action = stringResource(
                            if (permissionDeniedBefore) R.string.action_open_settings else R.string.action_grant_permissions
                        ),
                        onClick = if (permissionDeniedBefore) onOpenAppSettings else onRequestPermissions,
                        transformation = transformation,
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                    )
                }
            }

            if (isSimulated) {
                item(key = "exit_demo_cta") {
                    val transformation = remember(this, transformationSpec) { SurfaceTransformation(transformationSpec) }
                    OutlinedButton(
                        onClick = onExitDemo,
                        label = { Text(stringResource(R.string.action_exit_demo)) },
                        transformation = transformation,
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                    )
                }
            }

            // 静止中の心拍上昇時は、やらない選択（1h休止）も1タップで出せるようにする
            if (isElevated) {
                item(key = "snooze_cta") {
                    if (isCurrentlySnoozed) {
                        // 休止したことは読ませる情報なので、押せないボタンにしない（文字が薄くなって読めない）
                        WatchStatusText(
                            text = stringResource(R.string.settings_snoozed_confirm),
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                        )
                    } else {
                        val transformation = remember(this, transformationSpec) { SurfaceTransformation(transformationSpec) }
                        FilledTonalButton(
                            onClick = {
                                snoozedFeedback = true
                                onSnooze1h()
                            },
                            label = { Text(stringResource(R.string.action_snooze_1h)) },
                            transformation = transformation,
                            modifier = Modifier
                                .fillMaxWidth()
                                .transformedHeight(this, transformationSpec)
                        )
                    }
                }
            }

            item(key = "settings_btn") {
                val transformation = remember(this, transformationSpec) { SurfaceTransformation(transformationSpec) }
                OutlinedButton(
                    onClick = onOpenSettings,
                    label = { Text(stringResource(R.string.action_demo_settings)) },
                    transformation = transformation,
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec)
                )
            }
        }
    }
}

/** 待機から長い見出しに変わっても、深呼吸の位置を保つ。 */
@Composable
private fun rememberLongestStateTitle(width: Int): TextLayoutResult {
    val style = MaterialTheme.typography.titleMedium
    val measurer = rememberTextMeasurer()
    val slightlyHigh = stringResource(R.string.pet_state_slightly_high)
    val veryHigh = stringResource(R.string.pet_state_very_high)
    val extremelyHigh = stringResource(R.string.pet_state_extremely_high)
    return remember(width, style, measurer, slightlyHigh, veryHigh, extremelyHigh) {
        listOf(slightlyHigh, veryHigh, extremelyHigh)
            .map { measurer.measure(it, style, constraints = Constraints(maxWidth = width)) }
            .maxBy { it.size.height }
    }
}

@Composable
private fun WatchPetHeader(
    state: OmamoriState,
    visualState: PetVisualState,
    feeling: Feeling?,
    petHeartRateColor: PetHeartRateColor?,
    isSimulated: Boolean,
    needsPermission: Boolean,
    compact: Boolean,
    titleHeight: Dp,
    animationsEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val title = stringResource(
        if (needsPermission) R.string.sensors_off else resolvePetStateLabelRes(state, petHeartRateColor)
    )
    val visibleTitle = if (isSimulated) stringResource(R.string.state_title_demo, title, stringResource(R.string.demo_badge)) else title
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.padding(top = 2.dp, bottom = 2.dp)
    ) {
        // 狭い時計ではペットの操作領域を保ったまま、自己申告を横に並べて実測の見出しと分ける。
        val inlineFeeling = compact && feeling != null
        val avatar = @Composable {
            OmamoriPetWearAvatar(
                modifier = if (inlineFeeling) Modifier else Modifier.watchPaper(),
                visualState = visualState,
                feeling = feeling,
                contentDescriptionText = stringResource(R.string.app_name),
                size = 48.dp
            )
        }
        if (inlineFeeling) {
            Row(
                modifier = Modifier.fillMaxWidth(0.8f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
            ) {
                avatar()
                WatchFeelingName(feeling, Modifier.weight(1f, fill = false))
            }
        } else {
            avatar()
            Spacer(Modifier.height(2.dp))
            if (feeling != null) WatchFeelingName(feeling)
        }
        val waiting = stringResource(R.string.pet_state_resting)
        Box(
            modifier = Modifier.heightIn(min = titleHeight),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = visibleTitle,
                transitionSpec = {
                    // 数値の出入りと「待機中」を同じフレームで切り替える。
                    if (animationsEnabled && initialState != waiting && targetState != waiting) {
                        fadeIn(tween(200)) togetherWith fadeOut(tween(150))
                    } else {
                        EnterTransition.None togetherWith ExitTransition.None
                    }
                },
                label = "watchStateTitle"
            ) { resolvedTitle ->
                Text(
                    text = resolvedTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun WatchFeelingName(feeling: Feeling, modifier: Modifier = Modifier) {
    Text(
        text = stringResource(
            when (feeling) {
                Feeling.GOOD -> R.string.feeling_good
                Feeling.ANXIOUS -> R.string.feeling_anxious
                Feeling.LOW -> R.string.feeling_low
                Feeling.IRRITATED -> R.string.feeling_irritated
            }
        ),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite }
    )
}

@Composable
private fun BiometricSummaryPanel(
    bpm: Int?,
    motionState: MotionState,
    activity: ActivityLevel?,
    baselineBpm: Int,
    stackDetails: Boolean,
    modifier: Modifier = Modifier
) {
    val hasLiveReading = bpm != null && motionState != MotionState.OFF_BODY
    // スマホと同じく、現在値・目安を残し、同じ値から求めた差の括弧は省く。
    val bpmLine = if (hasLiveReading) "$bpm\u00A0bpm" else null
    val motionText = stringResource(resolveMotionLabelRes(motionState, activity))

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.padding(horizontal = 14.dp).semantics(mergeDescendants = true) {}
    ) {
        if (bpmLine != null) {
            HeartRateLine(bpmLine)
            BaselineLine(motionText, stringResource(R.string.baseline_label, baselineBpm), stackDetails)
        } else {
            // この枠は、心拍を待つだけのときは出ない（ここに来るのは未装着だけ）
            Text(
                text = stringResource(R.string.off_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * 操作を持たない面。状況や結果のように読ませる情報は、押せないボタンやカードにせず、ここに出す
 * （無効の見た目は文字が薄くなり、読み上げでも「無効なボタン」になる）。
 * [transformation] は一覧の端で縮むときに使い、使わない一覧では null にする。
 */
@Composable
internal fun WatchStatusSurface(
    modifier: Modifier = Modifier,
    transformation: SurfaceTransformation? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val containerShape = CardDefaults.shape
    val containerModifier = if (transformation == null) {
        Modifier.clip(containerShape).background(containerColor)
    } else {
        val containerPainter = remember(transformation, containerColor, containerShape) {
            transformation.createContainerPainter(
                painter = ColorPainter(containerColor),
                shape = containerShape
            )
        }
        Modifier
            .graphicsLayer { with(transformation) { applyContainerTransformation() } }
            .paint(containerPainter, contentScale = ContentScale.FillBounds)
    }

    Box(modifier = modifier.then(containerModifier).padding(contentPadding)) {
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (transformation == null) {
                        Modifier
                    } else {
                        Modifier.graphicsLayer { with(transformation) { applyContentTransformation() } }
                    }
                ),
            content = content
        )
    }
}

/** 許可を頼むカード。何ができないかを題に、押すと何が起きるかを下の行に書く。 */
@Composable
private fun WatchPermissionCard(
    title: String,
    body: String,
    action: String,
    onClick: () -> Unit,
    transformation: SurfaceTransformation,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer
        ),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = 18.dp,
            vertical = 12.dp
        ),
        transformation = transformation,
        modifier = modifier
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onTertiaryContainer
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onTertiaryContainer
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = action,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.tertiary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** 一覧の中の、1 行の状況の文（操作ではないので面も持たない）。 */
@Composable
private fun WatchStatusText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

/** 目安の計測中。ホームと設定で同じ面にする。残り秒数は毎秒変わるので、読み上げの通知はしない。 */
@Composable
private fun CalibrationProgressPanel(
    remainingSeconds: Int,
    transformation: SurfaceTransformation,
    modifier: Modifier = Modifier
) {
    WatchStatusSurface(
        transformation = transformation,
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        modifier = modifier
    ) {
        Text(
            text = stringResource(R.string.calibration_running, remainingSeconds),
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSecondaryContainer
        )
        Text(
            text = stringResource(R.string.calibration_running_sub),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer
        )
    }
}

/**
 * 心拍の行。文字を大きくしたときに数値がハートの横に収まらなければ、
 * 飾りのハートを外して 1 行を保つ（ハートの読み上げ名は持たない）。
 */
@Composable
private fun HeartRateLine(text: String) {
    // 数値は状態の色にしない（スマホと同じ）。状態はペットと見出しが伝える
    val baseStyle = MaterialTheme.typography.titleMedium
    val style = remember(baseStyle) { baseStyle.copy(fontFeatureSettings = "tnum") }
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val iconSpace = remember(density) { with(density) { (HEART_ICON_SIZE + HEART_ICON_GAP).roundToPx() } }
    BoxWithConstraints(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val maxWidthPx = constraints.maxWidth
        val showIcon = remember(text, style, maxWidthPx, iconSpace, textMeasurer) {
            val textWidth = textMeasurer.measure(text, style, softWrap = false, maxLines = 1).size.width
            textWidth + iconSpace <= maxWidthPx
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(HEART_ICON_GAP)
        ) {
            if (showIcon) {
                Icon(
                    painter = painterResource(R.drawable.ic_favorite_rounded),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(HEART_ICON_SIZE)
                )
            }
            Text(text = text, style = style, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** 数値と単位は直上で一度。円の下端に長い行がかかるときは動きと目安を別の行にする。 */
@Composable
private fun BaselineLine(motionText: String, baseline: String, stack: Boolean) {
    val baseStyle = MaterialTheme.typography.labelSmall
    val style = remember(baseStyle) { baseStyle.copy(fontFeatureSettings = "tnum") }
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val line = "$motionText · $baseline"
        val width = constraints.maxWidth
        val split = stack || remember(line, width, style, measurer) {
            measurer.measure(line, style, softWrap = false).size.width > width * 0.76f
        }
        Text(
            text = if (split) "$motionText\n$baseline" else line,
            textAlign = TextAlign.Center,
            style = style,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private val HEART_ICON_SIZE = 18.dp
private val HEART_ICON_GAP = 6.dp

@Composable
private fun WatchBreathingCtaButton(
    showIcon: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = if (showIcon) 8.dp else 4.dp, vertical = 4.dp),
        label = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (showIcon) {
                    Icon(
                        painter = painterResource(R.drawable.ic_spa_rounded),
                        contentDescription = null,
                        modifier = Modifier.size(ButtonDefaults.IconSize)
                    )
                }
                Text(stringResource(R.string.action_breathe_1m), textAlign = TextAlign.Center)
            }
        },
        modifier = modifier
    )
}

@Composable
fun BreathingWatchScreen(
    breathingState: BreathingUiState,
    visualState: PetVisualState,
    onStop: () -> Unit,
    onDoneBack: () -> Unit
) {
    val view = LocalView.current
    val animationsEnabled = LocalWearAnimationsEnabled.current
    val keepAwake = breathingState.isRunning && breathingState.phase != BreathPhase.COMPLETED
    DisposableEffect(view, keepAwake) {
        view.keepScreenOn = keepAwake
        onDispose { view.keepScreenOn = false }
    }

    // 1フェーズ単位で Animatable を駆動し、Canvas にはラムダ渡しで Recomposition を 1秒1回に抑制
    val phaseProgressAnim = remember { Animatable(0f) }
    val latestPhase by rememberUpdatedState(breathingState.phase)

    LaunchedEffect(
        breathingState.isRunning,
        breathingState.phase,
        breathingState.cycleIndex,
        breathingState.phaseDurationMs,
        animationsEnabled
    ) {
        if (!breathingState.isRunning || breathingState.phase == BreathPhase.COMPLETED) {
            return@LaunchedEffect
        }
        if (animationsEnabled) {
            phaseProgressAnim.snapTo(0f)
            phaseProgressAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = breathingState.phaseDurationMs.coerceAtLeast(100),
                    easing = LinearEasing
                )
            )
        }
    }

    LaunchedEffect(
        breathingState.isRunning,
        breathingState.phase,
        breathingState.remainingSecondsInPhase,
        breathingState.phaseDurationMs,
        animationsEnabled
    ) {
        if (!animationsEnabled && breathingState.isRunning && breathingState.phase != BreathPhase.COMPLETED) {
            val totalSec = (breathingState.phaseDurationMs / 1_000).coerceAtLeast(1)
            val elapsedSec = (totalSec - breathingState.remainingSecondsInPhase + 1).coerceIn(1, totalSec)
            phaseProgressAnim.snapTo(elapsedSec.toFloat() / totalSec.toFloat())
        }
    }

    val breathFractionProvider = remember {
        {
            when (latestPhase) {
                BreathPhase.INHALE -> phaseProgressAnim.value.coerceIn(0f, 1f)
                BreathPhase.HOLD -> 1f
                BreathPhase.EXHALE -> 1f - phaseProgressAnim.value.coerceIn(0f, 1f)
                BreathPhase.COMPLETED -> 0.5f
            }
        }
    }
    ScreenScaffold(timeText = {}) { contentPadding ->
        BoxWithConstraints(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            // 小さい画面では、ペットと間隔を詰めて、呼吸中の「やめる」と完了の「もどる」まで 1 画面に収める
            val smallScreen = maxHeight < 225.dp
            val screenHeight = maxHeight
            AnimatedContent(
                targetState = breathingState.phase == BreathPhase.COMPLETED,
                transitionSpec = {
                    if (animationsEnabled) {
                        fadeIn(tween(240)) togetherWith fadeOut(tween(180))
                    } else {
                        EnterTransition.None togetherWith ExitTransition.None
                    }
                },
                label = "watchBreathingComplete"
            ) { isCompleted ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .heightIn(min = screenHeight)
                        // 呼吸中と小さい画面の完了は、操作が下端の 1 つだけなので、丸画面の上下まで使う
                        .then(
                            if (isCompleted && !smallScreen) {
                                Modifier.padding(contentPadding).padding(vertical = 8.dp)
                            } else {
                                Modifier.padding(vertical = if (smallScreen) 4.dp else 8.dp)
                            }
                        )
                        // 小さい画面の完了は、心拍の変化を 1 行に収めるため左右の余白を詰める（中身は中央寄せで、丸画面の端には寄らない）
                        .padding(horizontal = if (isCompleted && smallScreen) 8.dp else 16.dp)
                ) {
                    if (isCompleted) {
                        OmamoriPetWearAvatar(
                            modifier = Modifier.watchPaper { 0.5f },
                            visualState = visualState,
                            contentDescriptionText = null,
                            interactive = false,
                            size = if (smallScreen) 48.dp else 54.dp,
                            // 完了画面に入ったときに 1 回だけ、跳ねて笑顔の目になる
                            celebrateTrigger = 1,
                            // 完了のよろこびまで青磁のまま。よろこぶ瞬間に心拍の色へ戻さない
                            inBreathingSession = true
                        )
                        Spacer(Modifier.height(if (smallScreen) 2.dp else 6.dp))
                        Text(
                            text = stringResource(R.string.breathing_done_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                        )
                        val pre = breathingState.preBpm
                        val post = breathingState.postBpm
                        if (post != null) {
                            // 下がらなかったときは比べる数字を出さず、いまの心拍だけを添える（責めない）。
                            // ねぎらいの言葉は見出しの 1 回だけにする
                            CompletedHeartRateText(
                                if (pre != null && post < pre) {
                                    stringResource(R.string.breathing_done_reduced, pre, post, pre - post)
                                } else {
                                    stringResource(R.string.breathing_done_steady, post)
                                }
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.breathing_done_summary),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                        Spacer(Modifier.height(if (smallScreen) 4.dp else 10.dp))
                        Button(
                            onClick = onDoneBack,
                            label = { Text(stringResource(R.string.breathing_back)) }
                        )
                    } else {
                        val cueText = when (breathingState.phase) {
                            BreathPhase.INHALE -> stringResource(R.string.breathing_inhale)
                            BreathPhase.HOLD -> stringResource(R.string.breathing_hold)
                            BreathPhase.EXHALE -> stringResource(R.string.breathing_exhale)
                            BreathPhase.COMPLETED -> ""
                        }
                        OmamoriPetWearAvatar(
                            visualState = visualState.copy(mode = PetExpressionMode.BREATHING),
                            contentDescriptionText = null,
                            modifier = Modifier.watchPaper {
                                if (animationsEnabled) breathFractionProvider() else 1f
                            },
                            breathProgressProvider = breathFractionProvider,
                            interactive = false,
                            size = if (smallScreen) 52.dp else 70.dp
                        )
                        Spacer(Modifier.height(if (smallScreen) 2.dp else 6.dp))
                        val cycleSummary = stringResource(
                            R.string.breathing_cycle_progress,
                            breathingState.cycleIndex,
                            breathingState.totalCycles
                        )
                        // 読み上げは「吸う」の始まりで何回目かも一緒に伝える
                        val announcement = if (breathingState.phase == BreathPhase.INHALE) {
                            stringResource(R.string.breathing_announce, cueText, cycleSummary)
                        } else {
                            cueText
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.clearAndSetSemantics {
                                liveRegion = LiveRegionMode.Polite
                                contentDescription = announcement
                            }
                        ) {
                            AnimatedContent(
                                targetState = cueText,
                                transitionSpec = {
                                    if (animationsEnabled) {
                                        fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                                    } else {
                                        EnterTransition.None togetherWith ExitTransition.None
                                    }
                                },
                                label = "watchBreathCue"
                            ) { label ->
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                        // 進み具合はペットの呼吸が主。動きを減らす設定ではペットが伸縮しないので、代わりに残り秒数を出す
                        if (!animationsEnabled) {
                            Text(
                                text = stringResource(R.string.breathing_seconds_left, breathingState.remainingSecondsInPhase),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(if (smallScreen) 4.dp else 8.dp))
                        WearBreathCycleDots(
                            cycle = breathingState.cycleIndex,
                            totalCycles = breathingState.totalCycles,
                            description = cycleSummary
                        )
                        Spacer(Modifier.height(if (smallScreen) 4.dp else 10.dp))
                        OutlinedButton(
                            onClick = onStop,
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            label = { Text(stringResource(R.string.breathing_stop)) }
                        )
                    }
                }
            }
        }
    }
}

/**
 * 完了の心拍（下がったときは変化、下がらなかったときはいまの値）。「心拍」の語の代わりにハート
 * （読み上げは「心拍」）を文の先頭に置き、小さい画面で大きな文字でも 1 行に収める。
 * 収まらないときは「(-3)」の前で折り返す。
 */
@Composable
private fun CompletedHeartRateText(values: String) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    val heartLabel = stringResource(R.string.heart_rate_label)
    val baseStyle = MaterialTheme.typography.bodySmall
    val style = remember(baseStyle) { baseStyle.copy(fontFeatureSettings = "tnum") }
    val annotated = remember(heartLabel, values) {
        buildAnnotatedString {
            appendInlineContent(HEART_INLINE_ID, heartLabel)
            append('\u00A0')
            append(values)
        }
    }
    val inlineContent = remember(color) {
        mapOf(
            HEART_INLINE_ID to InlineTextContent(Placeholder(1.em, 1.em, PlaceholderVerticalAlign.TextCenter)) {
                Icon(
                    painter = painterResource(R.drawable.ic_favorite_rounded),
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.fillMaxSize()
                )
            }
        )
    }
    Text(
        text = annotated,
        inlineContent = inlineContent,
        style = style,
        color = color,
        textAlign = TextAlign.Center
    )
}

private const val HEART_INLINE_ID = "heart"

/** 何回目かを示す点（スマホと同じ形）。済は塗り、今は横長、これからは輪郭だけ。 */
@Composable
private fun WearBreathCycleDots(cycle: Int, totalCycles: Int, description: String) {
    val accent = MaterialTheme.colorScheme.secondary
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.semantics(mergeDescendants = true) {
            contentDescription = description
        }
    ) {
        for (index in 1..totalCycles) {
            val shape = Modifier.size(width = if (index == cycle) 18.dp else 8.dp, height = 8.dp)
            Box(
                modifier = if (index <= cycle) {
                    shape.clip(CircleShape).background(accent)
                } else {
                    shape.border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
                }
            )
        }
    }
}

data class DemoSettingsUiState(
    val alertsEnabled: Boolean,
    val snoozedUntilEpochMs: Long,
    val simulationScenario: SimulationScenario,
    val isCalibrating: Boolean,
    val calibrationRemainingSeconds: Int
)

@Composable
fun DemoSettingsWatchScreen(
    settingsState: DemoSettingsUiState,
    hasSensorPermission: Boolean,
    hasNotificationPermission: Boolean,
    hasBackgroundPermission: Boolean,
    onRequestBackgroundPermission: () -> Unit,
    onRequestOrOpenNotificationSettings: () -> Unit,
    onSelectScenario: (SimulationScenario) -> Unit,
    onToggleAlerts: () -> Unit,
    onSnooze1h: () -> Unit,
    onStartCalibration: () -> Unit,
    onOpenFeelingContext: () -> Unit
) {
    val listState = rememberTransformingLazyColumnState()
    val spec = rememberTransformationSpec()
    var snoozedFeedback by remember { mutableStateOf(false) }
    var demoExpanded by rememberSaveable(settingsState.simulationScenario) {
        mutableStateOf(settingsState.simulationScenario != SimulationScenario.LIVE_SENSORS)
    }

    val scenarios = remember {
        listOf(
            SimulationScenario.LIVE_SENSORS to R.string.demo_live,
            SimulationScenario.CALM_AT_REST to R.string.demo_calm,
            SimulationScenario.ELEVATED_AT_REST to R.string.demo_elevated,
            SimulationScenario.POST_WALK_MOVEMENT to R.string.demo_moving
        )
    }

    LaunchedEffect(snoozedFeedback) {
        if (snoozedFeedback) {
            delay(2_500L)
            snoozedFeedback = false
        }
    }

    val snoozedUntil = settingsState.snoozedUntilEpochMs
    val nowMs = System.currentTimeMillis()
    val isCurrentlySnoozed = snoozedFeedback || snoozedUntil > nowMs
    val isDemoActive = settingsState.simulationScenario != SimulationScenario.LIVE_SENSORS
    val expandedLabel = stringResource(R.string.section_expanded)
    val collapsedLabel = stringResource(R.string.section_collapsed)

    ScreenScaffold(
        scrollState = listState,
        timeText = { TimeText() }
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            modifier = Modifier.fillMaxSize()
        ) {
            item(key = "section_alerts") {
                val transformation = remember(this, spec) { SurfaceTransformation(spec) }
                ListSubHeader(
                    transformation = transformation,
                    modifier = Modifier.transformedHeight(this, spec)
                ) {
                    Text(stringResource(R.string.settings_section_alerts))
                }
            }
            item(key = "toggle_alerts") {
                val transformation = remember(this, spec) { SurfaceTransformation(spec) }
                SwitchButton(
                    checked = settingsState.alertsEnabled,
                    onCheckedChange = { onToggleAlerts() },
                    label = { Text(stringResource(R.string.settings_alerts_label)) },
                    transformation = transformation,
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, spec)
                )
            }
            if (hasSensorPermission && !hasBackgroundPermission) {
                item(key = "background_permission") {
                    OutlinedButton(
                        onClick = onRequestBackgroundPermission,
                        label = { Text(stringResource(R.string.background_monitoring)) },
                        // 大きな文字でも説明が切れないよう、行数を抑えない
                        secondaryLabel = { Text(stringResource(R.string.background_monitoring_permission), maxLines = Int.MAX_VALUE) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            if (settingsState.alertsEnabled && !hasNotificationPermission) {
                item(key = "notif_perm_recovery") {
                    val transformation = remember(this, spec) { SurfaceTransformation(spec) }
                    OutlinedButton(
                        onClick = onRequestOrOpenNotificationSettings,
                        label = { Text(stringResource(R.string.notif_permission_off)) },
                        secondaryLabel = { Text(stringResource(R.string.notif_permission_off_sub), maxLines = Int.MAX_VALUE) },
                        transformation = transformation,
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, spec)
                    )
                }
            }
            item(key = "snooze_1h") {
                val transformation = remember(this, spec) { SurfaceTransformation(spec) }
                OutlinedButton(
                    onClick = {
                        snoozedFeedback = true
                        onSnooze1h()
                    },
                    label = {
                        Text(
                            if (isCurrentlySnoozed) {
                                stringResource(R.string.settings_snoozed_confirm)
                            } else {
                                stringResource(R.string.action_snooze_1h)
                            }
                        )
                    },
                    transformation = transformation,
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, spec)
                )
            }
            val canCalibrate = hasSensorPermission &&
                settingsState.simulationScenario == SimulationScenario.LIVE_SENSORS
            item(key = "calibrate") {
                val transformation = remember(this, spec) { SurfaceTransformation(spec) }
                val itemModifier = Modifier
                    .fillMaxWidth()
                    .transformedHeight(this, spec)
                if (settingsState.isCalibrating) {
                    CalibrationProgressPanel(
                        remainingSeconds = settingsState.calibrationRemainingSeconds,
                        transformation = transformation,
                        modifier = itemModifier
                    )
                } else {
                    WatchCalibrationButton(
                        enabled = canCalibrate,
                        onClick = onStartCalibration,
                        transformation = transformation,
                        modifier = itemModifier
                    )
                }
            }
            // ボタンは「いまは押せない操作」を示すだけにして、理由は読める文で添える
            if (!settingsState.isCalibrating && !canCalibrate) {
                item(key = "calibrate_reason") {
                    WatchStatusText(stringResource(R.string.calibration_requires_sensors))
                }
            }
            item(key = "feeling_context") {
                val transformation = remember(this, spec) { SurfaceTransformation(spec) }
                OutlinedButton(
                    onClick = onOpenFeelingContext,
                    label = { Text(stringResource(R.string.feeling_context_title)) },
                    transformation = transformation,
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, spec)
                )
            }
            item(key = "demo_toggle") {
                val transformation = remember(this, spec) { SurfaceTransformation(spec) }
                OutlinedButton(
                    onClick = { demoExpanded = !demoExpanded },
                    label = { Text(stringResource(R.string.settings_section_demo)) },
                    secondaryLabel = if (isDemoActive && !demoExpanded) {
                        { Text(stringResource(R.string.demo_badge)) }
                    } else {
                        null
                    },
                    transformation = transformation,
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, spec)
                        .semantics {
                            stateDescription = if (demoExpanded) expandedLabel else collapsedLabel
                        }
                )
            }
            if (demoExpanded) {
                scenarios.forEach { (scenario, labelRes) ->
                    item(key = "scenario_${scenario.name}") {
                        val transformation = remember(this, spec) { SurfaceTransformation(spec) }
                        val selected = settingsState.simulationScenario == scenario
                        RadioButton(
                            selected = selected,
                            onSelect = { onSelectScenario(scenario) },
                            label = { Text(stringResource(labelRes), maxLines = Int.MAX_VALUE) },
                            transformation = transformation,
                            modifier = Modifier
                                .fillMaxWidth()
                                .transformedHeight(this, spec)
                        )
                    }
                }
                item(key = "pet_expression_preview") {
                    val transformation = remember(this, spec) { SurfaceTransformation(spec) }
                    WatchPetExpressionPreviewGrid(
                        transformation = transformation,
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, spec)
                    )
                }
            }
            item(key = "disclaimer") {
                Text(
                    text = stringResource(R.string.non_medical_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    // 小さい画面の文字 2 倍でも「ありません。」が 1 行に入る余白にする
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun WatchPetExpressionPreviewGrid(
    transformation: SurfaceTransformation,
    modifier: Modifier = Modifier
) {
    val expressions = remember {
        listOf(
            R.drawable.pet_calm to R.string.pet_state_calm,
            R.drawable.pet_strain_yellow to R.string.pet_state_high,
            R.drawable.pet_strain_red to R.string.pet_state_very_high,
            R.drawable.pet_strain_purple to R.string.pet_state_extremely_high
        )
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .graphicsLayer { with(transformation) { applyContentTransformation() } }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = stringResource(R.string.pet_expression_preview),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        // 文字が大きく状態名が語の途中で割れる幅では 1 列にする
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val columns = if ((maxWidth - 6.dp) / 2 >= PREVIEW_LABEL_WIDTH * LocalDensity.current.fontScale) 2 else 1
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                expressions.chunked(columns).forEach { rowItems ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        rowItems.forEach { (drawable, label) ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .semantics(mergeDescendants = true) {}
                            ) {
                                Image(
                                    painter = painterResource(drawable),
                                    contentDescription = null,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = stringResource(label),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// 表情プレビューの 1 列に要る幅（文字 1 倍で「かなり高め」の 5 文字）
private val PREVIEW_LABEL_WIDTH = 66.dp

@Composable
private fun WatchCalibrationButton(
    enabled: Boolean,
    onClick: () -> Unit,
    transformation: SurfaceTransformation,
    modifier: Modifier = Modifier
) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        label = { Text(stringResource(R.string.action_calibrate)) },
        secondaryLabel = if (enabled) {
            { Text(stringResource(R.string.action_calibrate_desc)) }
        } else {
            null
        },
        transformation = transformation,
        modifier = modifier
    )
}
