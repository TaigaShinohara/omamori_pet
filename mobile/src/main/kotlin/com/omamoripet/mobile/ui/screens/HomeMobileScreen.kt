package com.omamoripet.mobile.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.omamoripet.mobile.R
import com.omamoripet.mobile.data.MobileUiState
import com.omamoripet.mobile.health.HealthConnectAvailability
import com.omamoripet.mobile.ui.components.OmamoriPetMobileAvatar
import com.omamoripet.mobile.ui.theme.LocalAnimationsEnabled
import com.omamoripet.mobile.ui.theme.OmamoriMotion
import com.omamoripet.shared.model.Feeling
import com.omamoripet.shared.model.MotionState
import com.omamoripet.shared.model.OmamoriState
import com.omamoripet.shared.model.PetBodyTone
import com.omamoripet.shared.model.OnboardingDeviceStyle
import java.text.DateFormat
import java.util.Date

@Composable
fun HomeMobileScreen(
    uiState: MobileUiState,
    isExpanded: Boolean = false,
    onOpenBreathing: () -> Unit,
    onTriggerWatchBreathing: () -> Unit,
    onRefreshAi: () -> Unit,
    onRequestHealthConnect: () -> Unit,
    onOpenHealthConnectSettings: () -> Unit,
    onUpdateHealthConnect: () -> Unit,
    onDismissHealthConnect: () -> Unit,
    onDismissWatchGuide: () -> Unit,
    onExitDemo: () -> Unit,
    onRecordFeeling: suspend (Feeling) -> Unit,
    modifier: Modifier = Modifier
) {
    val animationsEnabled = LocalAnimationsEnabled.current
    val feeling = activeFeelingFace(uiState.feelingRecords.firstOrNull())
    var showSecondary by remember { mutableStateOf(!animationsEnabled) }
    LaunchedEffect(animationsEnabled) {
        if (animationsEnabled && !showSecondary) {
            kotlinx.coroutines.delay(70L)
        }
        showSecondary = true
    }

    val hasWatchData = uiState.lastWatchSyncMs != null
    val needsHealthConnectAction =
        uiState.healthConnectAvailability != HealthConnectAvailability.UNAVAILABLE &&
            !uiState.hasHealthConnectPermission &&
            !uiState.hcDismissedOnHome &&
            uiState.onboardingAnswers.deviceStyle != OnboardingDeviceStyle.PHONE_ONLY
    val showWatchGuide =
        uiState.onboardingAnswers.deviceStyle == OnboardingDeviceStyle.HAS_WATCH &&
            !hasWatchData &&
            !uiState.isSimulated &&
            !uiState.watchGuideDismissedOnHome

    val secondaryEnter = if (animationsEnabled) fadeIn(tween(220)) else EnterTransition.None

    if (isExpanded) {
        // Expanded 画面 (>= 840dp): 主役の Hero と補助の Reflection を Supporting Pane として並置
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = modifier.fillMaxSize()
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier
                    .widthIn(max = 1120.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 16.dp)
            ) {
                Column(modifier = Modifier.weight(1.1f)) {
                    HeroStatusCard(
                        uiState = uiState,
                        feeling = feeling,
                        onRecordFeeling = onRecordFeeling,
                        onOpenBreathing = onOpenBreathing,
                        onTriggerWatchBreathing = onTriggerWatchBreathing,
                        onExitDemo = onExitDemo
                    )
                }
                AnimatedVisibility(
                    visible = showSecondary,
                    enter = secondaryEnter,
                    modifier = Modifier.weight(0.9f)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        if (showWatchGuide) {
                            WatchSetupGuideCard(onDismiss = onDismissWatchGuide)
                        }
                        AiReflectionCard(
                            uiState = uiState,
                            onRefreshAi = onRefreshAi
                        )
                        if (needsHealthConnectAction) {
                            HealthConnectRecoveryCard(
                                availability = uiState.healthConnectAvailability,
                                permissionAttempted = uiState.hcPermissionAttempted,
                                onRequestHealthConnect = onRequestHealthConnect,
                                onOpenSettings = onOpenHealthConnectSettings,
                                onUpdateHealthConnect = onUpdateHealthConnect,
                                onDismiss = onDismissHealthConnect
                            )
                        }
                    }
                }
            }
        }
    } else {
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = modifier.fillMaxSize()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                HeroStatusCard(
                    uiState = uiState,
                    feeling = feeling,
                    onRecordFeeling = onRecordFeeling,
                    onOpenBreathing = onOpenBreathing,
                    onTriggerWatchBreathing = onTriggerWatchBreathing,
                    onExitDemo = onExitDemo
                )

                AnimatedVisibility(
                    visible = showSecondary,
                    enter = secondaryEnter
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        if (showWatchGuide) {
                            WatchSetupGuideCard(onDismiss = onDismissWatchGuide)
                        }

                        AiReflectionCard(
                            uiState = uiState,
                            onRefreshAi = onRefreshAi
                        )

                        // 連携済みの日常利用時やスマホ単体希望時は設定側へ任せ、必要時だけ穏やかに案内を出す
                        if (needsHealthConnectAction) {
                            HealthConnectRecoveryCard(
                                availability = uiState.healthConnectAvailability,
                                permissionAttempted = uiState.hcPermissionAttempted,
                                onRequestHealthConnect = onRequestHealthConnect,
                                onOpenSettings = onOpenHealthConnectSettings,
                                onUpdateHealthConnect = onUpdateHealthConnect,
                                onDismiss = onDismissHealthConnect
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun HeroStatusCard(
    uiState: MobileUiState,
    feeling: Feeling?,
    onRecordFeeling: suspend (Feeling) -> Unit,
    onOpenBreathing: () -> Unit,
    onTriggerWatchBreathing: () -> Unit,
    onExitDemo: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val animationsEnabled = LocalAnimationsEnabled.current
    val colorSpec = if (animationsEnabled) {
        OmamoriMotion.effectsSlow<androidx.compose.ui.graphics.Color>()
    } else {
        snap()
    }

    val hasWatchData = uiState.lastWatchSyncMs != null
    val isPhoneOnlyIdle = !hasWatchData && !uiState.isSimulated
    val visualState = uiState.petVisualState
    val targetContainerColor = if (visualState.tone == PetBodyTone.DATA_MISSING) {
        cs.surfaceContainerHigh
    } else {
        cs.primaryContainer
    }
    val targetContentColor = if (visualState.tone == PetBodyTone.DATA_MISSING) {
        cs.onSurface
    } else {
        cs.onPrimaryContainer
    }
    val containerColor by animateColorAsState(targetContainerColor, animationSpec = colorSpec, label = "heroBg")
    val contentColor by animateColorAsState(targetContentColor, animationSpec = colorSpec, label = "heroFg")

    val delta = uiState.currentHeartRateBpm?.minus(uiState.restingBaselineBpm)
    val stateTitle = if (isPhoneOnlyIdle) {
        stringResource(R.string.state_phone_ready_title)
    } else {
        stringResource(resolvePetStateLabelRes(uiState.omamoriState, uiState.petHeartRateColor))
    }
    val stateDesc = when {
        isPhoneOnlyIdle && uiState.isWatchConnected -> stringResource(R.string.state_watch_paired_waiting_desc)
        isPhoneOnlyIdle -> stringResource(R.string.state_phone_ready_desc)
        uiState.omamoriState == OmamoriState.ELEVATED_AT_REST -> stringResource(R.string.state_elevated_desc, delta ?: 0)
        uiState.omamoriState == OmamoriState.BREATHING -> stringResource(R.string.state_breathing_desc)
        else -> ""
    }
    val motionIconRes = when (uiState.motionState) {
        MotionState.STILL_CONFIRMED -> R.drawable.ic_self_improvement_rounded
        MotionState.RECENT_MOVEMENT -> R.drawable.ic_directions_walk_rounded
        MotionState.OFF_BODY -> R.drawable.ic_watch_off_rounded
    }
    val motionText = when (uiState.motionState) {
        MotionState.STILL_CONFIRMED -> stringResource(R.string.motion_still)
        MotionState.RECENT_MOVEMENT -> stringResource(R.string.motion_moving)
        MotionState.OFF_BODY -> stringResource(R.string.motion_off)
    }
    val timeFormatter = remember { DateFormat.getTimeInstance(DateFormat.SHORT) }
    val formattedWatchSyncTime = remember(uiState.lastWatchSyncMs, timeFormatter) {
        uiState.lastWatchSyncMs?.let { timeFormatter.format(Date(it)) }
    }
    val syncStatusText = when {
        uiState.isSimulated -> stringResource(R.string.watch_badge_demo)
        formattedWatchSyncTime != null ->
            stringResource(R.string.watch_badge_connected, formattedWatchSyncTime)
        else -> ""
    }

    ElevatedCard(
        colors = CardDefaults.elevatedCardColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = if (animationsEnabled) OmamoriMotion.spatialDefault() else snap()
            )
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (syncStatusText.isNotEmpty() || uiState.isSimulated) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_watch_rounded),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = syncStatusText,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    if (uiState.isSimulated) {
                        TextButton(
                            onClick = onExitDemo,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.watch_badge_demo_exit),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (feeling != null) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.width(HERO_PET_SIZE)
                    ) {
                        OmamoriPetMobileAvatar(
                            visualState = visualState,
                            feeling = feeling,
                            description = stringResource(R.string.app_name),
                            size = HERO_PET_SIZE
                        )
                        Text(
                            text = stringResource(feeling.labelRes),
                            style = MaterialTheme.typography.titleSmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                        )
                    }
                } else {
                    OmamoriPetMobileAvatar(
                        visualState = visualState,
                        description = stringResource(R.string.app_name),
                        size = HERO_PET_SIZE
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    // 状態変更時だけ穏やかに切り替え（心拍数値の頻繁な更新で揺れないようにキーを state に限定）
                    AnimatedContent(
                        targetState = stateTitle,
                        transitionSpec = {
                            if (animationsEnabled) {
                                fadeIn(tween(220)) togetherWith fadeOut(tween(150))
                            } else {
                                EnterTransition.None togetherWith ExitTransition.None
                            }
                        },
                        label = "heroStateTitle"
                    ) { resolvedTitle ->
                        Text(
                            text = resolvedTitle,
                            style = MaterialTheme.typography.headlineMedium
                        )
                    }
                    if (!isPhoneOnlyIdle && uiState.currentHeartRateBpm != null) {
                        Spacer(Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            modifier = Modifier.semantics(mergeDescendants = true) {}
                        ) {
                            Text(
                                text = uiState.currentHeartRateBpm.toString(),
                                style = MaterialTheme.typography.displaySmall
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = buildString {
                                    append(stringResource(R.string.heart_rate_unit))
                                    if (delta != null) {
                                        val sign = if (delta >= 0) "+" else ""
                                        append(" ($sign$delta)")
                                    }
                                },
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                    }
                }
            }

            if (stateDesc.isNotEmpty()) {
                Text(
                    text = stateDesc,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
            if (!uiState.hasCompletedFirstBreathing && isPhoneOnlyIdle) {
                Text(
                    text = stringResource(R.string.first_breath_hint),
                    style = MaterialTheme.typography.labelLarge,
                    color = contentColor.copy(alpha = 0.85f)
                )
            }

            // Watch 接続・デモ時はモーションと目安を1行に集約し、未接続時は HC 値があるときのみ添える
            if (!isPhoneOnlyIdle) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        painter = painterResource(motionIconRes),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "$motionText · ${stringResource(R.string.baseline_format, uiState.restingBaselineBpm)}",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum")
                    )
                }
            } else if (uiState.healthConnectRestingBpm != null) {
                Text(
                    text = stringResource(R.string.baseline_hc_only, uiState.healthConnectRestingBpm),
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")
                )
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onOpenBreathing,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = cs.primary,
                        contentColor = cs.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(painter = painterResource(R.drawable.ic_spa_rounded), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.cta_breathe_phone), maxLines = 1)
                }
                FeelingQuickRecordRow(
                    activeFeeling = feeling,
                    contentColor = contentColor,
                    onRecord = onRecordFeeling,
                    modifier = Modifier.padding(top = 8.dp)
                )
                if (uiState.isWatchConnected && !uiState.isSimulated && (!hasWatchData || uiState.motionState != MotionState.OFF_BODY)) {
                    TextButton(
                        onClick = onTriggerWatchBreathing,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = contentColor
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(painter = painterResource(R.drawable.ic_watch_rounded), contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.cta_breathe_watch), maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun WatchSetupGuideCard(
    onDismiss: () -> Unit
) {
    val animationsEnabled = LocalAnimationsEnabled.current
    var expanded by rememberSaveable { mutableStateOf(false) }

    val expandedLabel = stringResource(R.string.section_expanded)
    val collapsedLabel = stringResource(R.string.section_collapsed)

    OutlinedCard(
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = if (animationsEnabled) OmamoriMotion.spatialDefault() else snap()
            )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
                    .semantics {
                        stateDescription = if (expanded) expandedLabel else collapsedLabel
                    }
                    .clickable(role = Role.Button) { expanded = !expanded }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_watch_rounded),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.watch_guide_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    painter = painterResource(R.drawable.ic_keyboard_arrow_right_rounded),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.rotate(if (expanded) 90f else 0f)
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = if (animationsEnabled) fadeIn() + expandVertically() else EnterTransition.None,
                exit = if (animationsEnabled) fadeOut() + shrinkVertically() else ExitTransition.None
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                ) {
                    Text(stringResource(R.string.watch_guide_step1), style = MaterialTheme.typography.bodyMedium)
                    Text(stringResource(R.string.watch_guide_step2), style = MaterialTheme.typography.bodyMedium)
                    Text(stringResource(R.string.watch_guide_step3), style = MaterialTheme.typography.bodyMedium)
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(stringResource(R.string.watch_guide_dismiss))
                    }
                }
            }
        }
    }
}

@Composable
private fun AiReflectionCard(
    uiState: MobileUiState,
    onRefreshAi: () -> Unit
) {
    val animationsEnabled = LocalAnimationsEnabled.current
    // Hero (ElevatedCard) との優先順位の差を出すため、補助カードはシャドウなしの Filled Card を使う
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = if (animationsEnabled) OmamoriMotion.spatialDefault() else snap()
            )
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_auto_awesome_rounded),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.ai_card_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onRefreshAi,
                    enabled = !uiState.isAiRefreshing && !uiState.isAiPreparing
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_refresh_rounded),
                        contentDescription = stringResource(R.string.ai_refresh),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AnimatedContent(
                targetState = uiState.isAiRefreshing || uiState.isAiPreparing,
                transitionSpec = {
                    if (animationsEnabled) {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                    } else {
                        EnterTransition.None togetherWith ExitTransition.None
                    }
                },
                label = "aiReflectionBody",
                modifier = Modifier.padding(end = 8.dp)
            ) { refreshing ->
                if (refreshing) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            text = if (uiState.isAiPreparing) {
                                stringResource(R.string.ai_preparing)
                            } else {
                                uiState.aiAdviceText.ifBlank { "..." }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    AdviceBody(text = uiState.aiAdviceText)
                }
            }

            if (uiState.aiPrepareFailed) {
                Text(
                    text = stringResource(R.string.ai_prepare_failed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
        }
    }
}

/**
 * 「ひとこと」の本文。夜に開いても読む量が増えないよう、既定は先頭の 1 文だけを見せ、
 * 続きがあるときだけ「もっと読む」で開く。
 */
@Composable
private fun AdviceBody(text: String) {
    val (lead, rest) = remember(text) { splitAdviceForDisplay(text) }
    var expanded by rememberSaveable(text) { mutableStateOf(false) }
    Column {
        Text(
            text = if (expanded || rest == null) text else lead,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (rest != null) {
            TextButton(
                onClick = { expanded = !expanded },
                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
                modifier = Modifier.defaultMinSize(minHeight = 40.dp)
            ) {
                Text(
                    text = stringResource(if (expanded) R.string.ai_read_less else R.string.ai_read_more),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

/**
 * 本文を「先頭の 1 文」と「続き」に分ける。短い本文（和文 40 字・欧文 80 字以内）や
 * 1 文だけの本文は分けない。続きがなければ第 2 要素は null。
 */
internal fun splitAdviceForDisplay(text: String): Pair<String, String?> {
    val trimmed = text.trim()
    val hasCjk = trimmed.any { it.code > 0x2E7F }
    val limit = if (hasCjk) 40 else 80
    if (trimmed.length <= limit) return trimmed to null
    var cut = -1
    for (i in trimmed.indices) {
        val c = trimmed[i]
        val isTerminator = when (c) {
            '。', '！', '？' -> true
            '.', '!', '?' -> i + 1 >= trimmed.length || trimmed[i + 1].isWhitespace()
            else -> false
        }
        if (isTerminator) {
            cut = i
            break
        }
    }
    if (cut < 0 || cut >= trimmed.lastIndex) return trimmed to null
    val lead = trimmed.substring(0, cut + 1).trim()
    val rest = trimmed.substring(cut + 1).trim()
    return if (rest.isEmpty()) trimmed to null else lead to rest
}

private val HERO_PET_SIZE = 128.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HealthConnectRecoveryCard(
    availability: HealthConnectAvailability,
    permissionAttempted: Boolean,
    onRequestHealthConnect: () -> Unit,
    onOpenSettings: () -> Unit,
    onUpdateHealthConnect: () -> Unit,
    onDismiss: () -> Unit
) {
    val isUpdateRequired = availability == HealthConnectAvailability.UPDATE_REQUIRED
    val bodyText = when {
        isUpdateRequired -> stringResource(R.string.hc_update_required)
        permissionAttempted -> stringResource(R.string.hc_denied_recovery)
        else -> stringResource(R.string.hc_missing_perm)
    }
    val primaryLabel = when {
        isUpdateRequired -> stringResource(R.string.hc_update_btn)
        permissionAttempted -> stringResource(R.string.hc_open_settings_btn)
        else -> stringResource(R.string.hc_grant_btn)
    }
    val onPrimaryClick = when {
        isUpdateRequired -> onUpdateHealthConnect
        permissionAttempted -> onOpenSettings
        else -> onRequestHealthConnect
    }

    OutlinedCard(
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_health_and_safety_rounded),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = stringResource(R.string.hc_title),
                    style = MaterialTheme.typography.titleMedium
                )
            }
            Text(
                text = bodyText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                // 主役カードの主ボタンと競合させないため塗りボタンは使わず、「あとで」をいつでも選べるようにする
                TextButton(
                    onClick = onPrimaryClick,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(primaryLabel, maxLines = 1)
                }
                TextButton(
                    onClick = onDismiss,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(stringResource(R.string.hc_later_btn), maxLines = 1)
                }
            }
        }
    }
}
