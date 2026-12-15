package com.omamoripet.mobile.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.omamoripet.shared.domain.ReserveReviewRules
import com.omamoripet.shared.domain.ReserveSignal
import com.omamoripet.shared.domain.SignalReview
import com.omamoripet.shared.domain.SignalVerdict
import com.omamoripet.mobile.R
import com.omamoripet.mobile.ai.AiBackendStatus
import com.omamoripet.mobile.data.HealthDataAccess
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
    onRequestHealthData: () -> Unit,
    onRequestFeelingPeriod: () -> Unit,
    onOpenHealthConnectSettings: () -> Unit,
    onUpdateHealthConnect: () -> Unit,
    onPrepareGeminiNano: () -> Unit,
    onVerifyAiGeneration: () -> Unit,
    onOpenPrivacyRationale: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onResetOnboardingAnswers: () -> Unit,
    onSelectDemoMode: (MobileDemoMode) -> Unit,
    onClearDemoHistory: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenWatchSetup: () -> Unit = {}
) {
    val prefs = uiState.preferences
    val hasDemoRecords = uiState.breathingSessions.any { it.isSimulated } || uiState.calmEvents.any { it.isSimulated }
    val haptic = LocalHapticFeedback.current
    val animationsEnabled = LocalAnimationsEnabled.current

    var showResetConfirmation by remember { mutableStateOf(false) }
    var showResetDialog by rememberSaveable { mutableStateOf(false) }
    var dataExpanded by rememberSaveable { mutableStateOf(false) }
    var thresholdDetailExpanded by rememberSaveable { mutableStateOf(false) }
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

    val hasAnyIntegration = uiState.healthDataAccess != HealthDataAccess.NONE || uiState.hasPeriodPermission
    val expandedLabel = stringResource(R.string.section_expanded)
    val collapsedLabel = stringResource(R.string.section_collapsed)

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

            if (uiState.hasWatchForAlerts) {
                // 通知の設定は先に済ませられるが、心拍が届くまでは通知も届かない。つなぎ方の入口を添える
                if (uiState.needsWatchSetup) {
                    ListItem(
                        leadingContent = { Icon(painterResource(R.drawable.ic_watch_rounded), contentDescription = null) },
                        headlineContent = { Text(stringResource(R.string.settings_watch_not_connected)) },
                        supportingContent = { Text(stringResource(R.string.watch_guide_open)) },
                        trailingContent = {
                            Icon(painterResource(R.drawable.ic_keyboard_arrow_right_rounded), contentDescription = null)
                        },
                        modifier = Modifier.clickable(onClick = onOpenWatchSetup)
                    )
                }
                ListItem(
                    leadingContent = { Icon(painterResource(R.drawable.ic_notifications_active_rounded), contentDescription = null) },
                    headlineContent = { Text(stringResource(R.string.settings_alerts_toggle)) },
                    supportingContent = { Text(stringResource(R.string.settings_alerts_on_watch)) },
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
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp)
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
                                text = stringResource(R.string.settings_threshold_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                            // 左寄せだと見出し（同じ色・大きさ）に見え、下のおやすみ時間の見出しのように読めるため右寄せにする
                            TextButton(
                                onClick = { thresholdDetailExpanded = !thresholdDetailExpanded },
                                contentPadding = PaddingValues(start = 12.dp),
                                modifier = Modifier
                                    .align(Alignment.End)
                                    .semantics {
                                        stateDescription = if (thresholdDetailExpanded) expandedLabel else collapsedLabel
                                    }
                            ) {
                                Text(
                                    stringResource(
                                        if (thresholdDetailExpanded) {
                                            R.string.settings_threshold_detail_hide
                                        } else {
                                            R.string.settings_threshold_detail_show
                                        }
                                    )
                                )
                            }
                            AnimatedVisibility(
                                visible = thresholdDetailExpanded,
                                enter = if (animationsEnabled) fadeIn() + expandVertically() else EnterTransition.None,
                                exit = if (animationsEnabled) fadeOut() + shrinkVertically() else ExitTransition.None
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_threshold_reserve_note),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )
                            }
                        }

                        ListItem(
                            leadingContent = { Icon(painterResource(R.drawable.ic_hotel_rounded), contentDescription = null) },
                            headlineContent = { Text(stringResource(R.string.settings_quiet_hours)) },
                            // 時刻は見出しに括弧で入れると、大きな文字で切れ目がなく数字の途中で割れる
                            supportingContent = { Text(stringResource(R.string.settings_quiet_hours_range)) },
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
            } else {
                ListItem(
                    leadingContent = { Icon(painterResource(R.drawable.ic_watch_rounded), contentDescription = null) },
                    headlineContent = { Text(stringResource(R.string.settings_alerts_needs_watch)) },
                    supportingContent = { Text(stringResource(R.string.settings_alerts_needs_watch_detail)) },
                    trailingContent = {
                        Icon(painterResource(R.drawable.ic_keyboard_arrow_right_rounded), contentDescription = null)
                    },
                    modifier = Modifier.clickable(onClick = onOpenWatchSetup)
                )
            }

            SectionHeader(text = stringResource(R.string.settings_breathing_section))

            ListItem(
                leadingContent = { Icon(painterResource(R.drawable.ic_vibration_rounded), contentDescription = null) },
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

            CollapsibleSectionHeader(
                text = stringResource(R.string.settings_integrations_section),
                expanded = dataExpanded,
                onToggle = { dataExpanded = !dataExpanded },
                status = stringResource(
                    if (hasAnyIntegration) {
                        R.string.settings_integrations_connected
                    } else {
                        R.string.settings_integrations_not_set
                    }
                )
            )

            AnimatedVisibility(
                visible = dataExpanded,
                enter = if (animationsEnabled) fadeIn() + expandVertically() else EnterTransition.None,
                exit = if (animationsEnabled) fadeOut() + shrinkVertically() else ExitTransition.None
            ) {
                Column {
                    HealthDataItem(
                        uiState = uiState,
                        onRequest = onRequestHealthData,
                        onOpenSettings = onOpenHealthConnectSettings,
                        onUpdate = onUpdateHealthConnect
                    )

                    if (uiState.healthConnectAvailability == HealthConnectAvailability.AVAILABLE) {
                        if (uiState.signalReviews.isNotEmpty()) {
                            SignalReviewItem(uiState.signalReviews)
                        }
                        // 月経記録はとくに個人的なため、ほかの健康データとまとめず個別に許可してもらう
                        val openPeriodSettings = uiState.shouldOpenPeriodSettings
                        ActionListItem(
                            icon = R.drawable.ic_water_drop_rounded,
                            headline = stringResource(R.string.feeling_period_settings_title),
                            supporting = {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(stringResource(R.string.feeling_period_settings_summary))
                                    if (uiState.hasPeriodPermission) {
                                        Text(stringResource(R.string.settings_health_data_all))
                                    }
                                }
                            },
                            action = {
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
                                                R.string.hc_grant_btn
                                            }
                                        )
                                    )
                                }
                            }
                        )
                    }

                    // 端末AIの診断3点セット（状態表示／モデル準備／生成を試す）。
                    // 使えない状態でも隠さず、理由と次の手が見えるように常時表示する。
                    ActionListItem(
                        icon = R.drawable.ic_auto_awesome_rounded,
                        headline = stringResource(R.string.ai_nano_title),
                        supporting = {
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
                        action = {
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

            CollapsibleSectionHeader(
                text = stringResource(R.string.settings_guide_demo_section),
                expanded = guideDemoExpanded,
                onToggle = { guideDemoExpanded = !guideDemoExpanded },
                status = if (uiState.isSimulated) demoModeLabel else null
            )

            AnimatedVisibility(
                visible = guideDemoExpanded,
                enter = if (animationsEnabled) fadeIn() + expandVertically() else EnterTransition.None,
                exit = if (animationsEnabled) fadeOut() + shrinkVertically() else ExitTransition.None
            ) {
                Column {
                    ListItem(
                        leadingContent = { Icon(painterResource(R.drawable.ic_help_outline_rounded), contentDescription = null) },
                        headlineContent = { Text(stringResource(R.string.settings_replay_onboarding)) },
                        trailingContent = {
                            Icon(painterResource(R.drawable.ic_keyboard_arrow_right_rounded), contentDescription = null)
                        },
                        modifier = Modifier.clickable(onClick = onReplayOnboarding)
                    )

                    ListItem(
                        leadingContent = { Icon(painterResource(R.drawable.ic_restart_alt_rounded), contentDescription = null) },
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
                        Text(
                            text = stringResource(R.string.settings_demo_state_label),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.semantics { heading() }
                        )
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

            SectionHeader(text = stringResource(R.string.settings_about_section))

            ListItem(
                leadingContent = { Icon(painterResource(R.drawable.ic_lock_rounded), contentDescription = null) },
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
 * 安静時心拍・気持ちの記録・今日の余裕に使う読み取りを、まとめて許可する行。
 * どのデータを読むかは Health Connect の許可画面で一つずつ選べる。
 */
@Composable
private fun HealthDataItem(
    uiState: MobileUiState,
    onRequest: () -> Unit,
    onOpenSettings: () -> Unit,
    onUpdate: () -> Unit
) {
    val availability = uiState.healthConnectAvailability
    ActionListItem(
        icon = R.drawable.ic_health_and_safety_rounded,
        headline = stringResource(R.string.settings_health_data_title),
        supporting = {
            when (availability) {
                HealthConnectAvailability.UPDATE_REQUIRED -> Text(stringResource(R.string.hc_update_required))
                HealthConnectAvailability.UNAVAILABLE -> Text(stringResource(R.string.hc_unavailable))
                HealthConnectAvailability.AVAILABLE ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(stringResource(R.string.settings_health_data_purpose))
                        Text(healthDataStatus(uiState))
                    }
            }
        },
        action = if (availability == HealthConnectAvailability.UNAVAILABLE) {
            null
        } else {
            {
                val updateRequired = availability == HealthConnectAvailability.UPDATE_REQUIRED
                val openSettings = uiState.shouldOpenHealthDataSettings
                TextButton(
                    onClick = when {
                        updateRequired -> onUpdate
                        openSettings -> onOpenSettings
                        else -> onRequest
                    }
                ) {
                    Text(
                        stringResource(
                            when {
                                updateRequired -> R.string.hc_update_btn
                                openSettings -> R.string.hc_open_settings_btn
                                else -> R.string.hc_grant_btn
                            }
                        )
                    )
                }
            }
        }
    )
}

/**
 * 右端に操作ボタンを持つ行。文字を大きくした狭い画面では、ボタンが本文を細い列に押し込んで
 * 1 文字ずつ折り返すので、本文の下（右寄せ）に移す。
 */
@Composable
private fun ActionListItem(
    @DrawableRes icon: Int,
    headline: String,
    supporting: @Composable () -> Unit,
    action: (@Composable () -> Unit)?
) {
    BoxWithConstraints {
        val stacked = action != null && maxWidth < STACKED_ACTION_WIDTH * LocalDensity.current.fontScale
        ListItem(
            leadingContent = { Icon(painterResource(icon), contentDescription = null) },
            headlineContent = { Text(headline) },
            supportingContent = if (stacked) {
                {
                    Column {
                        supporting()
                        Box(modifier = Modifier.align(Alignment.End)) { action?.invoke() }
                    }
                }
            } else {
                supporting
            },
            trailingContent = if (stacked) null else action
        )
    }
}

/** 文字の拡大率を掛けたこの幅より狭いと、操作ボタンを本文の下に置く（360dp・1.3 倍で切り替わる）。 */
private val STACKED_ACTION_WIDTH = 300.dp

/** 許可の状況を、件数の記号ではなく文で伝える。 */
@Composable
private fun healthDataStatus(uiState: MobileUiState): String {
    val restingBpm = uiState.healthConnectRestingBpm
    return when (uiState.healthDataAccess) {
        HealthDataAccess.ALL -> if (restingBpm != null) {
            stringResource(R.string.settings_health_data_all_with_baseline, restingBpm)
        } else {
            stringResource(R.string.settings_health_data_all)
        }
        HealthDataAccess.PARTIAL -> stringResource(R.string.settings_health_data_partial)
        HealthDataAccess.NONE -> stringResource(
            if (uiState.shouldOpenHealthDataSettings) {
                R.string.hc_denied_recovery
            } else {
                R.string.settings_health_data_none
            }
        )
    }
}

/**
 * 表情プレビュー。静止画ではなく実際のアバターを 4 状態で並べ、ホームと同じ動き・タップ反応で見比べられるようにする。
 * 通知の設定より大きく見せないよう、小さいペットの横に状態名を置いた 2 列にする。
 * 文字が大きく状態名が語の途中で割れる幅では 1 列にする。
 */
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
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.semantics { heading() }
    )
    BoxWithConstraints(
        modifier = Modifier
            .widthIn(max = 440.dp)
            .fillMaxWidth()
    ) {
        val labelWidth = (maxWidth - 8.dp) / 2 - PREVIEW_AVATAR_SIZE - 8.dp
        val columns = if (labelWidth >= PREVIEW_LABEL_WIDTH * LocalDensity.current.fontScale) 2 else 1
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            expressions.chunked(columns).forEach { rowExpressions ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowExpressions.forEach { (visualState, label) ->
                        val labelText = stringResource(label)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            // 読み上げはアバター側（状態名＋「ペットとふれあう」）に一本化し、ラベルは視覚専用にする
                            OmamoriPetMobileAvatar(
                                visualState = visualState,
                                description = labelText,
                                size = PREVIEW_AVATAR_SIZE
                            )
                            Text(
                                text = labelText,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier
                                    .weight(1f)
                                    .clearAndSetSemantics {}
                            )
                        }
                    }
                }
            }
        }
    }
}

private val PREVIEW_AVATAR_SIZE = 48.dp

// 表情プレビューの状態名に要る幅（文字 1 倍で「かなり高め」の 5 文字）
private val PREVIEW_LABEL_WIDTH = 62.dp

/** 体のサインが本人の気持ちの記録と合っているか。外したサインがあることも隠さない。 */
@Composable
private fun SignalReviewItem(reviews: List<SignalReview>) {
    ListItem(
        leadingContent = { Icon(painterResource(R.drawable.ic_fact_check_rounded), contentDescription = null) },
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
                        SignalVerdict.ONE_SIDED_FEELINGS -> stringResource(R.string.review_one_sided)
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
