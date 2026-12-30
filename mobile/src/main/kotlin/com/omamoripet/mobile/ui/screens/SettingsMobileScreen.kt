package com.omamoripet.mobile.ui.screens

import com.omamoripet.mobile.ui.components.PaperHills
import androidx.annotation.DrawableRes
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.omamoripet.mobile.R
import com.omamoripet.mobile.data.HealthDataAccess
import com.omamoripet.mobile.data.MobileDemoMode
import com.omamoripet.mobile.data.MobileUiState
import com.omamoripet.mobile.ui.theme.LocalAnimationsEnabled
import java.text.DateFormat
import com.omamoripet.shared.model.AlertPreferences

/**
 * 設定の最初の画面。緑の見出しは押せない区切りだけに使い、押せるものは黒い文字とアイコンの行にする。
 * 健康データと見本の画面は、行を押して別の画面で開く。
 */
@Composable
fun SettingsMobileScreen(
    uiState: MobileUiState,
    onUpdatePreferences: (AlertPreferences) -> Unit,
    onOpenHealthData: () -> Unit,
    onOpenSamples: () -> Unit,
    onOpenPrivacyRationale: () -> Unit,
    onReplayOnboarding: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenWatchSetup: () -> Unit = {},
    onUpdateSleepGoal: (Int) -> Unit = {}
) {
    val prefs = uiState.preferences
    val animationsEnabled = LocalAnimationsEnabled.current
    val hasAnyIntegration = uiState.healthDataAccess != HealthDataAccess.NONE || uiState.hasPeriodPermission

    SettingsColumn(modifier) {
        if (uiState.hasWatchForAlerts) {
            SectionHeader(text = stringResource(R.string.settings_alerts_section))
            // 直せるのはウォッチの画面だけなので、押せる行にはしない
            if (uiState.needsWatchBackgroundPermission) {
                ListItem(
                    leadingContent = { Icon(painterResource(R.drawable.ic_watch_rounded), contentDescription = null) },
                    headlineContent = { Text(stringResource(R.string.watch_permission_title)) },
                    supportingContent = { Text(stringResource(R.string.watch_permission_detail)) }
                )
            }
            // 通知の設定は先に済ませられるが、心拍が届くまでは通知も届かない。つなぎ方の入口を添える
            if (uiState.needsWatchSetup) {
                SettingsNavigationRow(
                    icon = R.drawable.ic_watch_rounded,
                    headline = stringResource(R.string.settings_watch_not_connected),
                    supporting = stringResource(R.string.watch_guide_open),
                    onClick = onOpenWatchSetup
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

            // 通知 OFF 時は関連する感度を折りたたみ、無効状態のノイズをなくす
            AnimatedVisibility(
                visible = prefs.alertsEnabled,
                enter = if (animationsEnabled) fadeIn() + expandVertically() else EnterTransition.None,
                exit = if (animationsEnabled) fadeOut() + shrinkVertically() else ExitTransition.None
            ) {
                AlertAmountChoices(
                    selectedBpm = prefs.elevationThresholdBpm,
                    onSelect = { onUpdatePreferences(prefs.copy(elevationThresholdBpm = it)) }
                )
            }

            // おやすみ時間は計測も休むので、通知を切っていても文字盤に効く。通知の折りたたみには入れない
            QuietHoursSettings(prefs = prefs, onUpdatePreferences = onUpdatePreferences)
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

        SectionHeader(text = stringResource(R.string.settings_data_section))

        if (!uiState.hasWatchForAlerts) {
            SettingsNavigationRow(
                icon = R.drawable.ic_watch_rounded,
                headline = stringResource(R.string.watch_guide_title),
                supporting = stringResource(R.string.settings_alerts_needs_watch_detail),
                onClick = onOpenWatchSetup
            )
        }
        SettingsNavigationRow(
            icon = R.drawable.ic_health_and_safety_rounded,
            headline = stringResource(R.string.settings_integrations_section),
            supporting = stringResource(
                if (hasAnyIntegration) {
                    R.string.settings_integrations_connected
                } else {
                    R.string.settings_integrations_not_set
                }
            ),
            onClick = onOpenHealthData
        )
        // 効くのは文字盤の睡眠ゲージだけなので、ウォッチがある人にだけ出す
        if (uiState.hasWatchForAlerts) {
            SleepGoalSetting(goalMinutes = uiState.sleepGoalMinutes, onUpdate = onUpdateSleepGoal)
        }
        SettingsNavigationRow(
            icon = R.drawable.ic_lock_rounded,
            headline = stringResource(R.string.settings_privacy_item),
            onClick = onOpenPrivacyRationale
        )

        SectionHeader(text = stringResource(R.string.settings_usage_section))

        SettingsNavigationRow(
            icon = R.drawable.ic_help_outline_rounded,
            headline = stringResource(R.string.settings_replay_onboarding),
            onClick = onReplayOnboarding
        )
        SettingsNavigationRow(
            icon = R.drawable.ic_visibility_rounded,
            headline = stringResource(R.string.settings_samples_row),
            // 見本を出したままなら、ここでも分かるようにする
            supporting = if (uiState.demoMode != MobileDemoMode.LIVE_WATCH) {
                stringResource(R.string.settings_samples_showing, demoModeLabel(uiState.demoMode))
            } else {
                null
            },
            onClick = onOpenSamples
        )

        Text(
            text = stringResource(R.string.settings_disclaimer_short),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
        )
    }
}

/** 通知を始める心拍の差と、呼び名。数字が小さいほど早く知らせるので、通知は多くなる。 */
private val ALERT_AMOUNT_OPTIONS = listOf(
    10 to R.string.settings_threshold_more,
    15 to R.string.settings_threshold_normal,
    20 to R.string.settings_threshold_less,
    25 to R.string.settings_threshold_least
)

/** 通知の回数は、どちらが多いかを言葉で書いた 4 つから選ぶ。 */
/** おやすみ時間のオンオフと、始まり・終わりの時。時刻はオンのときだけ出す。 */
@Composable
private fun QuietHoursSettings(prefs: AlertPreferences, onUpdatePreferences: (AlertPreferences) -> Unit) {
    val animationsEnabled = LocalAnimationsEnabled.current
    val timeFormatter = remember { DateFormat.getTimeInstance(DateFormat.SHORT) }
    // どちらの時刻を選んでいるか。閉じているときは null
    var editingStart by rememberSaveable { mutableStateOf<Boolean?>(null) }

    ListItem(
        leadingContent = { Icon(painterResource(R.drawable.ic_hotel_rounded), contentDescription = null) },
        headlineContent = { Text(stringResource(R.string.settings_quiet_hours)) },
        supportingContent = { Text(stringResource(R.string.settings_quiet_hours_note)) },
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
    AnimatedVisibility(
        visible = prefs.quietHoursEnabled,
        enter = if (animationsEnabled) fadeIn() + expandVertically() else EnterTransition.None,
        exit = if (animationsEnabled) fadeOut() + shrinkVertically() else ExitTransition.None
    ) {
        Column {
            QuietHourRow(
                label = stringResource(R.string.settings_quiet_hours_start),
                time = timeFormatter.formatHourUnbroken(prefs.quietHoursStartHour),
                onClick = { editingStart = true }
            )
            QuietHourRow(
                label = stringResource(R.string.settings_quiet_hours_end),
                time = timeFormatter.formatHourUnbroken(prefs.quietHoursEndHour),
                onClick = { editingStart = false }
            )
        }
    }

    editingStart?.let { isStart ->
        OptionPickerDialog(
            title = stringResource(
                if (isStart) R.string.settings_quiet_hours_start else R.string.settings_quiet_hours_end
            ),
            // 0〜23 時
            options = (0..23).toList(),
            selected = if (isStart) prefs.quietHoursStartHour else prefs.quietHoursEndHour,
            // 始まりと終わりが同じだと、おやすみ時間がなくなる
            disabled = if (isStart) prefs.quietHoursEndHour else prefs.quietHoursStartHour,
            format = { timeFormatter.formatHourUnbroken(it) },
            onSelect = { hour ->
                onUpdatePreferences(
                    if (isStart) prefs.copy(quietHoursStartHour = hour) else prefs.copy(quietHoursEndHour = hour)
                )
                editingStart = null
            },
            onDismiss = { editingStart = null }
        )
    }
}

/** 選べる睡眠時間の目標（分）。5〜9時間を30分ごと。 */
private val SLEEP_GOAL_OPTIONS = (300..540 step 30).toList()

/** 睡眠時間の目標。押すと一覧から選ぶ。 */
@Composable
private fun SleepGoalSetting(goalMinutes: Int, onUpdate: (Int) -> Unit) {
    var editing by rememberSaveable { mutableStateOf(false) }
    ListItem(
        leadingContent = { Icon(painterResource(R.drawable.ic_bedtime_rounded), contentDescription = null) },
        headlineContent = { Text(stringResource(R.string.settings_sleep_goal)) },
        supportingContent = {
            Column {
                Text(formatSleepDuration(goalMinutes))
                Text(stringResource(R.string.settings_sleep_goal_note))
            }
        },
        modifier = Modifier.clickable(role = Role.Button) { editing = true }
    )
    if (editing) {
        OptionPickerDialog(
            title = stringResource(R.string.settings_sleep_goal),
            options = SLEEP_GOAL_OPTIONS,
            selected = goalMinutes,
            format = { formatSleepDuration(it) },
            onSelect = {
                onUpdate(it)
                editing = false
            },
            onDismiss = { editing = false }
        )
    }
}

/** 時刻は見出しの横に置くと大きな文字で割れるので、下の行に出す。左は上の行のアイコンの幅だけ空ける。 */
@Composable
private fun QuietHourRow(label: String, time: String, onClick: () -> Unit) {
    ListItem(
        leadingContent = { Spacer(Modifier.size(24.dp)) },
        headlineContent = { Text(label) },
        supportingContent = { Text(time) },
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick)
    )
}

/** 一覧から 1 つ選ぶ。選ぶとすぐ閉じる。 */
@Composable
private fun OptionPickerDialog(
    title: String,
    options: List<Int>,
    selected: Int,
    format: @Composable (Int) -> String,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
    disabled: Int? = null
) {
    // 開いたとき、いまの値が見える位置から始める
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (options.indexOf(selected) - 2).coerceAtLeast(0))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .heightIn(max = 320.dp)
                    .selectableGroup()
            ) {
                items(options) { option ->
                    val isSelected = option == selected
                    val enabled = option != disabled
                    ListItem(
                        leadingContent = { RadioButton(selected = isSelected, onClick = null, enabled = enabled) },
                        headlineContent = {
                            Text(
                                text = format(option),
                                color = if (enabled) Color.Unspecified else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.selectable(
                            selected = isSelected,
                            enabled = enabled,
                            role = Role.RadioButton,
                            onClick = { onSelect(option) }
                        )
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
        }
    )
}

@Composable
private fun AlertAmountChoices(selectedBpm: Int, onSelect: (Int) -> Unit) {
    val animationsEnabled = LocalAnimationsEnabled.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    val expandedLabel = stringResource(R.string.section_expanded)
    val collapsedLabel = stringResource(R.string.section_collapsed)
    val detailState = if (expanded) expandedLabel else collapsedLabel
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) -90f else 90f,
        animationSpec = if (animationsEnabled) tween(180) else snap(),
        label = "alertDetailArrowRotation"
    )
    val selectedLabel = ALERT_AMOUNT_OPTIONS.firstOrNull { it.first == selectedBpm }?.second
    Column {
        ListItem(
            leadingContent = { Icon(painterResource(R.drawable.ic_waves_rounded), contentDescription = null) },
            headlineContent = { Text(stringResource(R.string.settings_threshold_title)) },
            supportingContent = if (expanded) null else {
                {
                    val threshold = stringResource(R.string.settings_threshold_from, selectedBpm)
                    Text(if (selectedLabel == null) threshold else "${stringResource(selectedLabel)} · $threshold")
                }
            },
            trailingContent = {
                Icon(
                    painterResource(R.drawable.ic_keyboard_arrow_right_rounded),
                    contentDescription = null,
                    modifier = Modifier.rotate(arrowRotation)
                )
            },
            modifier = Modifier
                .semantics { stateDescription = detailState }
                .clickable(role = Role.Button) { expanded = !expanded }
        )
        if (!expanded) return@Column
        Column(modifier = Modifier.selectableGroup()) {
            ALERT_AMOUNT_OPTIONS.forEach { (bpm, label) ->
                val selected = bpm == selectedBpm
                ListItem(
                    leadingContent = { RadioButton(selected = selected, onClick = null) },
                    headlineContent = { Text(stringResource(label)) },
                    supportingContent = { Text(stringResource(R.string.settings_threshold_from, bpm)) },
                    modifier = Modifier.selectable(
                        selected = selected,
                        role = Role.RadioButton,
                        onClick = { if (!selected) onSelect(bpm) }
                    )
                )
            }
        }
        Text(
            text = stringResource(R.string.settings_threshold_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )
        var detailExpanded by rememberSaveable { mutableStateOf(false) }
        TextButton(
            onClick = { detailExpanded = !detailExpanded },
            modifier = Modifier.padding(horizontal = 8.dp).semantics {
                stateDescription = if (detailExpanded) expandedLabel else collapsedLabel
            }
        ) {
            Text(stringResource(if (detailExpanded) R.string.settings_threshold_detail_hide else R.string.settings_threshold_detail_show))
        }
        if (detailExpanded) {
            Text(
                text = stringResource(R.string.settings_threshold_reserve_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}

/** 別の画面を開く行。右向きの矢印で「移る」ことを示す。 */
@Composable
private fun SettingsNavigationRow(
    @DrawableRes icon: Int,
    headline: String,
    onClick: () -> Unit,
    supporting: String? = null
) {
    ListItem(
        leadingContent = { Icon(painterResource(icon), contentDescription = null) },
        headlineContent = { Text(headline) },
        supportingContent = supporting?.let { { Text(it) } },
        trailingContent = {
            Icon(painterResource(R.drawable.ic_keyboard_arrow_right_rounded), contentDescription = null)
        },
        modifier = Modifier.clickable(onClick = onClick)
    )
}

/** 設定の各画面の本文。広い画面では 720dp の幅で中央に置く。 */
@Composable
private fun SettingsColumn(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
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
            PaperHills(compact = true)
            content()
        }
    }
}

/**
 * 設定から開く画面の共通の形。題と「もどる」を上に置く。
 * 状態バーなどの余白は MainActivity の Scaffold が空けるので、ここでは足さない（足すと上が二重に空く）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsSubScreen(
    title: String,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painterResource(R.drawable.ic_arrow_back_rounded),
                            contentDescription = stringResource(R.string.settings_back)
                        )
                    }
                }
            )
        }
    ) { padding ->
        SettingsColumn(Modifier.padding(padding), content)
    }
}

/** 見本の状態の呼び名。ウォッチの体験デモと同じ語にする。 */
@Composable
internal fun demoModeLabel(mode: MobileDemoMode): String = stringResource(
    when (mode) {
        MobileDemoMode.LIVE_WATCH -> R.string.demo_live
        MobileDemoMode.DEMO_CALM -> R.string.demo_calm
        MobileDemoMode.DEMO_ELEVATED_AT_REST -> R.string.demo_elevated
        MobileDemoMode.DEMO_MOVING -> R.string.demo_moving
    }
)
