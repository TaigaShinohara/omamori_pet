package com.omamoripet.mobile.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.omamoripet.shared.domain.ReserveReviewRules
import com.omamoripet.shared.domain.ReserveSignal
import com.omamoripet.shared.domain.SignalReview
import com.omamoripet.shared.domain.SignalVerdict
import com.omamoripet.mobile.R
import com.omamoripet.mobile.ai.AiBackendStatus
import com.omamoripet.mobile.data.MobileDemoMode
import com.omamoripet.mobile.data.MobileUiState
import com.omamoripet.mobile.health.HealthConnectAvailability
import com.omamoripet.mobile.ui.components.OmamoriPetMobileAvatar
import com.omamoripet.mobile.ui.theme.LocalAnimationsEnabled
import com.omamoripet.shared.model.AlertPreferences
import com.omamoripet.shared.model.PetBodyTone
import com.omamoripet.shared.model.PetExpressionMode
import com.omamoripet.shared.model.PetVisualState
import kotlin.math.roundToInt

@Composable
fun SettingsMobileScreen(
    uiState: MobileUiState,
    onUpdatePreferences: (AlertPreferences) -> Unit,
    onRequestHealthConnect: () -> Unit,
    onRequestFeelingHealth: () -> Unit,
    onRequestFeelingPeriod: () -> Unit,
    onRequestReserveHealth: () -> Unit,
    onOpenHealthConnectSettings: () -> Unit,
    onUpdateHealthConnect: () -> Unit,
    onPrepareGeminiNano: () -> Unit,
    onVerifyAiGeneration: () -> Unit,
    onOpenPrivacyRationale: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onResetOnboardingAnswers: () -> Unit,
    onSelectDemoMode: (MobileDemoMode) -> Unit,
    onClearDemoHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs = uiState.preferences
    val hasDemoRecords = uiState.breathingSessions.any { it.isSimulated } || uiState.calmEvents.any { it.isSimulated }
    val haptic = LocalHapticFeedback.current
    val animationsEnabled = LocalAnimationsEnabled.current

    var showResetConfirmation by remember { mutableStateOf(false) }
    var showResetDialog by rememberSaveable { mutableStateOf(false) }
    var dataExpanded by rememberSaveable { mutableStateOf(false) }
    var guideDemoExpanded by rememberSaveable(uiState.isSimulated, hasDemoRecords) {
        mutableStateOf(uiState.isSimulated || hasDemoRecords)
    }

    var sliderBpm by remember(prefs.elevationThresholdBpm) {
        mutableFloatStateOf(prefs.elevationThresholdBpm.toFloat())
    }
    val roundedSliderBpm = sliderBpm.roundToInt()

    val demoModeLabel = when (uiState.demoMode) {
        MobileDemoMode.LIVE_WATCH -> stringResource(R.string.demo_live)
        MobileDemoMode.DEMO_CALM -> stringResource(R.string.demo_calm)
        MobileDemoMode.DEMO_ELEVATED_AT_REST -> stringResource(R.string.demo_elevated)
        MobileDemoMode.DEMO_MOVING -> stringResource(R.string.demo_moving)
    }

    val hasAnyIntegration = uiState.hasHealthConnectPermission ||
        uiState.feelingHealthPermissionsGranted > 0 ||
        uiState.reservePermissionsGranted > 0 ||
        uiState.hasPeriodPermission
    val expandedLabel = stringResource(R.string.section_expanded)
    val collapsedLabel = stringResource(R.string.section_collapsed)
    val dataArrowRotation by animateFloatAsState(
        targetValue = if (dataExpanded) 90f else 0f,
        animationSpec = if (animationsEnabled) tween(180) else snap(),
        label = "dataArrowRotation"
    )
    val guideDemoArrowRotation by animateFloatAsState(
        targetValue = if (guideDemoExpanded) 90f else 0f,
        animationSpec = if (animationsEnabled) tween(180) else snap(),
        label = "guideDemoArrowRotation"
    )

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(stringResource(R.string.settings_reset_confirm_title)) },
            text = { Text(stringResource(R.string.settings_reset_onboarding_sub)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        onResetOnboardingAnswers()
                        showResetConfirmation = true
                    }
                ) {
                    Text(stringResource(R.string.settings_reset_confirm_btn))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        )
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp)
        ) {
            SectionHeader(text = stringResource(R.string.settings_alerts_section))

            ListItem(
                leadingContent = { Icon(painterResource(R.drawable.ic_notifications_active_rounded), contentDescription = null) },
                headlineContent = { Text(stringResource(R.string.settings_alerts_toggle)) },
                trailingContent = {
                    Switch(
                        checked = prefs.alertsEnabled,
                        onCheckedChange = null
                    )
                },
                modifier = Modifier.toggleable(
                    value = prefs.alertsEnabled,
                    role = Role.Switch,
                    onValueChange = { onUpdatePreferences(prefs.copy(alertsEnabled = it)) }
                )
            )

            // 通知 OFF 時は関連する感度・おやすみ時間を折りたたみ、無効状態のノイズをなくす
            AnimatedVisibility(
                visible = prefs.alertsEnabled,
                enter = if (animationsEnabled) fadeIn() + expandVertically() else EnterTransition.None,
                exit = if (animationsEnabled) fadeOut() + shrinkVertically() else ExitTransition.None
            ) {
                Column {
                    val thresholdStateDesc = stringResource(R.string.settings_threshold_label, roundedSliderBpm)
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = thresholdStateDesc,
                            style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum")
                        )
                        Slider(
                            value = sliderBpm,
                            onValueChange = { next ->
                                val nextInt = next.roundToInt()
                                if (nextInt != roundedSliderBpm) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                sliderBpm = next
                            },
                            onValueChangeFinished = {
                                onUpdatePreferences(prefs.copy(elevationThresholdBpm = sliderBpm.roundToInt()))
                            },
                            valueRange = 10f..25f,
                            steps = 2,
                            modifier = Modifier.semantics {
                                stateDescription = thresholdStateDesc
                            }
                        )
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.settings_threshold_sensitive),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = stringResource(R.string.settings_threshold_relaxed),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = stringResource(R.string.settings_threshold_reserve_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    ListItem(
                        leadingContent = { Icon(painterResource(R.drawable.ic_hotel_rounded), contentDescription = null) },
                        headlineContent = { Text(stringResource(R.string.settings_quiet_hours)) },
                        trailingContent = {
                            Switch(
                                checked = prefs.quietHoursEnabled,
                                onCheckedChange = null
                            )
                        },
                        modifier = Modifier.toggleable(
                            value = prefs.quietHoursEnabled,
                            role = Role.Switch,
                            onValueChange = { onUpdatePreferences(prefs.copy(quietHoursEnabled = it)) }
                        )
                    )
                }
            }

            ListItem(
                leadingContent = { Icon(painterResource(R.drawable.ic_spa_rounded), contentDescription = null) },
                headlineContent = { Text(stringResource(R.string.settings_haptics_toggle)) },
                trailingContent = {
                    Switch(
                        checked = prefs.breathingHapticsEnabled,
                        onCheckedChange = null
                    )
                },
                modifier = Modifier.toggleable(
                    value = prefs.breathingHapticsEnabled,
                    role = Role.Switch,
                    onValueChange = { onUpdatePreferences(prefs.copy(breathingHapticsEnabled = it)) }
                )
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Box {
                Column {
                    // Bランク折りたたみ①：健康データ・AI連携
                    ListItem(
                        leadingContent = { Icon(painterResource(R.drawable.ic_favorite_rounded), contentDescription = null) },
                        headlineContent = { Text(stringResource(R.string.settings_integrations_section)) },
                        supportingContent = {
                            Text(
                                stringResource(
                                    if (hasAnyIntegration) {
                                        R.string.settings_integrations_connected
                                    } else {
                                        R.string.settings_integrations_not_set
                                    }
                                )
                            )
                        },
                        trailingContent = {
                            Icon(
                                painter = painterResource(R.drawable.ic_keyboard_arrow_right_rounded),
                                contentDescription = null,
                                modifier = Modifier.rotate(dataArrowRotation)
                            )
                        },
                        modifier = Modifier
                            .semantics {
                                stateDescription = if (dataExpanded) expandedLabel else collapsedLabel
                            }
                            .clickable(role = Role.Button) { dataExpanded = !dataExpanded }
                    )

                    AnimatedVisibility(
                        visible = dataExpanded,
                        enter = if (animationsEnabled) fadeIn() + expandVertically() else EnterTransition.None,
                        exit = if (animationsEnabled) fadeOut() + shrinkVertically() else ExitTransition.None
                    ) {
                        Column {
                            ListItem(
                                leadingContent = { Icon(painterResource(R.drawable.ic_favorite_rounded), contentDescription = null) },
                                headlineContent = { Text(stringResource(R.string.hc_title)) },
                                supportingContent = {
                                    Text(
                                        when {
                                            uiState.healthConnectAvailability == HealthConnectAvailability.UPDATE_REQUIRED ->
                                                stringResource(R.string.hc_update_required)
                                            uiState.healthConnectAvailability == HealthConnectAvailability.UNAVAILABLE ->
                                                stringResource(R.string.hc_unavailable)
                                            uiState.hasHealthConnectPermission && uiState.healthConnectRestingBpm != null ->
                                                stringResource(R.string.hc_ready, uiState.healthConnectRestingBpm)
                                            uiState.hasHealthConnectPermission ->
                                                stringResource(R.string.hc_connected_badge)
                                            uiState.hcPermissionAttempted ->
                                                stringResource(R.string.hc_denied_recovery)
                                            else ->
                                                stringResource(R.string.hc_missing_perm)
                                        }
                                    )
                                },
                                trailingContent = when {
                                    uiState.healthConnectAvailability == HealthConnectAvailability.AVAILABLE &&
                                        uiState.hasHealthConnectPermission -> {
                                        {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_check_circle_outline_rounded),
                                                contentDescription = stringResource(R.string.hc_connected_badge),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    uiState.healthConnectAvailability != HealthConnectAvailability.UNAVAILABLE &&
                                        !uiState.hasHealthConnectPermission -> {
                                        {
                                            TextButton(
                                                onClick = {
                                                    when {
                                                        uiState.healthConnectAvailability == HealthConnectAvailability.UPDATE_REQUIRED ->
                                                            onUpdateHealthConnect()
                                                        uiState.hcPermissionAttempted ->
                                                            onOpenHealthConnectSettings()
                                                        else ->
                                                            onRequestHealthConnect()
                                                    }
                                                }
                                            ) {
                                                Text(
                                                    when {
                                                        uiState.healthConnectAvailability == HealthConnectAvailability.UPDATE_REQUIRED ->
                                                            stringResource(R.string.hc_update_btn)
                                                        uiState.hcPermissionAttempted ->
                                                            stringResource(R.string.hc_open_settings_btn)
                                                        else ->
                                                            stringResource(R.string.hc_grant_btn)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    else -> null
                                }
                            )

                            if (uiState.healthConnectAvailability == HealthConnectAvailability.AVAILABLE) {
                                val openFeelingHealthSettings = uiState.shouldOpenFeelingHealthSettings
                                ListItem(
                                    leadingContent = { Icon(painterResource(R.drawable.ic_history_rounded), contentDescription = null) },
                                    headlineContent = { Text(stringResource(R.string.feeling_health_settings_title)) },
                                    supportingContent = {
                                        Text(
                                            "${stringResource(R.string.feeling_health_settings_summary)} · ${uiState.feelingHealthPermissionsGranted}/3"
                                        )
                                    },
                                    trailingContent = {
                                        TextButton(
                                            onClick = if (openFeelingHealthSettings) {
                                                onOpenHealthConnectSettings
                                            } else {
                                                onRequestFeelingHealth
                                            }
                                        ) {
                                            Text(
                                                stringResource(
                                                    if (openFeelingHealthSettings) {
                                                        R.string.hc_open_settings_btn
                                                    } else {
                                                        R.string.feeling_health_grant
                                                    }
                                                )
                                            )
                                        }
                                    }
                                )
                                val openReserveSettings = uiState.shouldOpenReserveSettings
                                ListItem(
                                    leadingContent = { Icon(painterResource(R.drawable.ic_spa_rounded), contentDescription = null) },
                                    headlineContent = { Text(stringResource(R.string.reserve_health_settings_title)) },
                                    supportingContent = {
                                        val summary = stringResource(
                                            if (uiState.reserveSkinTemperatureSupported) {
                                                R.string.reserve_health_settings_summary
                                            } else {
                                                R.string.reserve_health_settings_summary_no_skin
                                            }
                                        )
                                        Text(
                                            if (uiState.reservePermissionsTotal > 0) {
                                                "$summary · ${uiState.reservePermissionsGranted}/${uiState.reservePermissionsTotal}"
                                            } else {
                                                summary
                                            }
                                        )
                                    },
                                    trailingContent = {
                                        TextButton(
                                            onClick = if (openReserveSettings) {
                                                onOpenHealthConnectSettings
                                            } else {
                                                onRequestReserveHealth
                                            }
                                        ) {
                                            Text(
                                                stringResource(
                                                    if (openReserveSettings) {
                                                        R.string.hc_open_settings_btn
                                                    } else {
                                                        R.string.feeling_health_grant
                                                    }
                                                )
                                            )
                                        }
                                    }
                                )
                                if (uiState.signalReviews.isNotEmpty()) {
                                    SignalReviewItem(uiState.signalReviews)
                                }
                                val openPeriodSettings = uiState.shouldOpenPeriodSettings
                                ListItem(
                                    leadingContent = { Icon(painterResource(R.drawable.ic_favorite_border_rounded), contentDescription = null) },
                                    headlineContent = { Text(stringResource(R.string.feeling_period_settings_title)) },
                                    supportingContent = { Text(stringResource(R.string.feeling_period_settings_summary)) },
                                    trailingContent = {
                                        TextButton(
                                            onClick = if (openPeriodSettings) {
                                                onOpenHealthConnectSettings
                                            } else {
                                                onRequestFeelingPeriod
                                            }
                                        ) {
                                            Text(
                                                stringResource(
                                                    if (openPeriodSettings) {
                                                        R.string.hc_open_settings_btn
                                                    } else {
                                                        R.string.feeling_health_grant
                                                    }
                                                )
                                            )
                                        }
                                    }
                                )
                            }

                            // 端末AIの診断3点セット（状態表示／モデル準備／生成を試す）。
                            // 使えない状態でも隠さず、理由と次の手が見えるように常時表示する。
                            ListItem(
                                leadingContent = { Icon(painterResource(R.drawable.ic_auto_awesome_rounded), contentDescription = null) },
                                headlineContent = { Text(stringResource(R.string.ai_nano_title)) },
                                supportingContent = {
                                    Text(
                                        when {
                                            uiState.isAiPreparing -> stringResource(R.string.ai_preparing)
                                            uiState.isAiVerifying -> stringResource(R.string.ai_verifying)
                                            uiState.aiVerifyMessage != null -> uiState.aiVerifyMessage!!
                                            uiState.aiPrepareFailed -> stringResource(R.string.ai_prepare_failed)
                                            uiState.aiBackendStatus == AiBackendStatus.GEMINI_NANO_AVAILABLE ->
                                                stringResource(R.string.ai_nano_ready)
                                            uiState.aiBackendStatus == AiBackendStatus.GEMINI_NANO_DOWNLOADABLE ->
                                                stringResource(R.string.ai_nano_downloadable)
                                            else -> stringResource(R.string.ai_nano_fallback)
                                        }
                                    )
                                },
                                trailingContent = {
                                    when {
                                        uiState.isAiPreparing || uiState.isAiVerifying ->
                                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                        uiState.aiBackendStatus == AiBackendStatus.GEMINI_NANO_DOWNLOADABLE ->
                                            TextButton(onClick = onPrepareGeminiNano) {
                                                Text(stringResource(R.string.ai_download_btn))
                                            }
                                        else ->
                                            TextButton(onClick = onVerifyAiGeneration) {
                                                Text(stringResource(R.string.ai_verify_btn))
                                            }
                                    }
                                }
                            )
                        }
                    }

                    // Bランク折りたたみ②：使い方・体験デモ
                    ListItem(
                        leadingContent = { Icon(painterResource(R.drawable.ic_auto_awesome_rounded), contentDescription = null) },
                        headlineContent = { Text(stringResource(R.string.settings_guide_demo_section)) },
                        supportingContent = if (uiState.isSimulated) {
                            { Text(demoModeLabel) }
                        } else {
                            null
                        },
                        trailingContent = {
                            Icon(
                                painter = painterResource(R.drawable.ic_keyboard_arrow_right_rounded),
                                contentDescription = null,
                                modifier = Modifier.rotate(guideDemoArrowRotation)
                            )
                        },
                        modifier = Modifier
                            .semantics {
                                stateDescription = if (guideDemoExpanded) expandedLabel else collapsedLabel
                            }
                            .clickable(role = Role.Button) { guideDemoExpanded = !guideDemoExpanded }
                    )

                    AnimatedVisibility(
                        visible = guideDemoExpanded,
                        enter = if (animationsEnabled) fadeIn() + expandVertically() else EnterTransition.None,
                        exit = if (animationsEnabled) fadeOut() + shrinkVertically() else ExitTransition.None
                    ) {
                        Column {
                            ListItem(
                                leadingContent = { Icon(painterResource(R.drawable.ic_auto_awesome_rounded), contentDescription = null) },
                                headlineContent = { Text(stringResource(R.string.settings_replay_onboarding)) },
                                trailingContent = {
                                    Icon(painterResource(R.drawable.ic_keyboard_arrow_right_rounded), contentDescription = null)
                                },
                                modifier = Modifier.clickable(onClick = onReplayOnboarding)
                            )

                            ListItem(
                                leadingContent = { Icon(painterResource(R.drawable.ic_delete_outline_rounded), contentDescription = null) },
                                headlineContent = { Text(stringResource(R.string.settings_reset_onboarding)) },
                                supportingContent = if (showResetConfirmation) {
                                    { Text(stringResource(R.string.settings_reset_onboarding_done)) }
                                } else {
                                    null
                                },
                                modifier = Modifier.clickable { showResetDialog = true }
                            )

                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                DemoModeSelector(
                                    current = uiState.demoMode,
                                    onSelect = onSelectDemoMode
                                )
                                PetExpressionPreview()
                                if (hasDemoRecords) {
                                    OutlinedButton(
                                        onClick = onClearDemoHistory,
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    ) {
                                        Icon(painterResource(R.drawable.ic_delete_outline_rounded), contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.settings_clear_demo))
                                    }
                                }
                            }
                        }
                    }

                    ListItem(
                        leadingContent = { Icon(painterResource(R.drawable.ic_privacy_tip_rounded), contentDescription = null) },
                        headlineContent = { Text(stringResource(R.string.settings_privacy_item)) },
                        trailingContent = {
                            Icon(painterResource(R.drawable.ic_keyboard_arrow_right_rounded), contentDescription = null)
                        },
                        modifier = Modifier.clickable(onClick = onOpenPrivacyRationale)
                    )

                    Text(
                        text = stringResource(R.string.settings_disclaimer_short),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DemoModeSelector(
    current: MobileDemoMode,
    onSelect: (MobileDemoMode) -> Unit
) {
    val options = listOf(
        MobileDemoMode.LIVE_WATCH to stringResource(R.string.demo_live),
        MobileDemoMode.DEMO_CALM to stringResource(R.string.demo_calm),
        MobileDemoMode.DEMO_ELEVATED_AT_REST to stringResource(R.string.demo_elevated),
        MobileDemoMode.DEMO_MOVING to stringResource(R.string.demo_moving)
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { (mode, label) ->
            val selected = current == mode
            FilterChip(
                selected = selected,
                onClick = { onSelect(mode) },
                label = { Text(label) },
                leadingIcon = if (selected) {
                    {
                        Icon(
                            painter = painterResource(R.drawable.ic_check_rounded),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else {
                    null
                }
            )
        }
    }
}

/**
 * 表情プレビュー。静止画ではなく実際のアバターを 4 状態で並べ、ホームと同じ動き・タップ反応で見比べられるようにする。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PetExpressionPreview() {
    val expressions = listOf(
        PetVisualState(PetBodyTone.GREEN, PetExpressionMode.CALM) to R.string.pet_state_calm,
        PetVisualState(PetBodyTone.YELLOW, PetExpressionMode.ELEVATED) to R.string.pet_state_high,
        PetVisualState(PetBodyTone.RED, PetExpressionMode.ELEVATED) to R.string.pet_state_very_high,
        PetVisualState(PetBodyTone.PURPLE, PetExpressionMode.ELEVATED) to R.string.pet_state_extremely_high
    )

    Text(
        text = stringResource(R.string.pet_expression_preview),
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.semantics { heading() }
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        maxItemsInEachRow = 2,
        modifier = Modifier
            .widthIn(max = 440.dp)
            .fillMaxWidth()
    ) {
        expressions.forEach { (visualState, label) ->
            val labelText = stringResource(label)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                // 読み上げはアバター側（状態名＋「ペットとふれあう」）に一本化し、ラベルは視覚専用にする
                OmamoriPetMobileAvatar(
                    visualState = visualState,
                    description = labelText,
                    size = 72.dp
                )
                Text(
                    text = labelText,
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.clearAndSetSemantics {}
                )
            }
        }
    }
}

/** 体のサインが本人の気持ちの記録と合っているか。外したサインがあることも隠さない。 */
@Composable
private fun SignalReviewItem(reviews: List<SignalReview>) {
    ListItem(
        leadingContent = { Icon(painterResource(R.drawable.ic_self_improvement_rounded), contentDescription = null) },
        headlineContent = { Text(stringResource(R.string.review_title)) },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.review_summary))
                reviews.forEach { review ->
                    val name = stringResource(
                        when (review.signal) {
                            ReserveSignal.SLEEP -> R.string.review_signal_sleep
                            ReserveSignal.RESTING -> R.string.review_signal_resting
                            ReserveSignal.HRV -> R.string.review_signal_hrv
                        }
                    )
                    val status = when (review.verdict) {
                        SignalVerdict.NOT_ENOUGH -> if (review.comparedDays < ReserveReviewRules.MIN_DAYS) {
                            stringResource(R.string.review_waiting, review.comparedDays, ReserveReviewRules.MIN_DAYS)
                        } else {
                            stringResource(R.string.review_few_contrast)
                        }
                        SignalVerdict.MATCHES -> stringResource(R.string.review_matches)
                        SignalVerdict.UNCLEAR -> stringResource(R.string.review_unclear)
                        SignalVerdict.NOT_MATCHING -> stringResource(R.string.review_not_matching)
                    }
                    Text(stringResource(R.string.review_line, name, status))
                }
            }
        }
    )
}
