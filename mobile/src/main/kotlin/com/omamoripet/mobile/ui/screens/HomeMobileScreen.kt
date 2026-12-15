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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalDensity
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
import com.omamoripet.mobile.ai.canRegenerateAdvice
import com.omamoripet.mobile.ai.splitAdviceLead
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
    modifier: Modifier = Modifier,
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
    onUndoFeeling: suspend (String) -> Unit
) {
    val latestRecord = uiState.feelingRecords.firstOrNull()
    val feeling = activeFeelingFace(latestRecord)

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
    // 状況で出る案内は一度に 1 枚だけ。今日の体の状況 → Watch の接続 → Health Connect の順に譲る
    val notice = when {
        uiState.dayReserve.isNoteworthy -> HomeNotice.DAY_RESERVE
        showWatchGuide -> HomeNotice.WATCH_GUIDE
        needsHealthConnectAction -> HomeNotice.HEALTH_CONNECT
        else -> null
    }
    // 補助に出すものがない広い画面では、空の右列を作らず主役を中央に置く
    val hasSupport = notice != null || uiState.aiAdviceText.isNotBlank()

    // 主役（体の状態と次の一手）と、そのすぐ下の気持ちの記録（体とは別の軸）
    val primary: @Composable () -> Unit = {
        HeroStatusCard(
            uiState = uiState,
            feeling = feeling,
            onOpenBreathing = onOpenBreathing,
            onTriggerWatchBreathing = onTriggerWatchBreathing,
            onExitDemo = onExitDemo
        )
        FeelingRecordCard(
            activeFeeling = feeling,
            onRecord = onRecordFeeling,
            onUndo = { latestRecord?.let { onUndoFeeling(it.id) } }
        )
    }
    val support: @Composable () -> Unit = {
        when (notice) {
            HomeNotice.DAY_RESERVE -> DayReserveCard(
                reserve = uiState.dayReserve,
                watchAlerts = uiState.isWatchConnected && uiState.preferences.alertsEnabled
            )
            HomeNotice.WATCH_GUIDE -> WatchSetupGuideCard(onDismiss = onDismissWatchGuide)
            else -> Unit
        }
        AiReflectionCard(
            uiState = uiState,
            onRefreshAi = onRefreshAi
        )
        // 連携済みの日常利用時やスマホ単体希望時は設定側へ任せ、必要時だけ穏やかに案内を出す
        if (notice == HomeNotice.HEALTH_CONNECT) {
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

    if (isExpanded) {
        // Expanded 画面 (>= 840dp): 主役と気持ちの記録を左に、補助を Supporting Pane として右に並置
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = modifier.fillMaxSize()
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
                modifier = Modifier
                    .widthIn(max = 1120.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 16.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = if (hasSupport) Modifier.weight(1.1f) else Modifier.widthIn(max = 680.dp).fillMaxWidth()
                ) {
                    primary()
                }
                if (hasSupport) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.weight(0.9f)
                    ) {
                        support()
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
                primary()
                support()

                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

/** ホームに状況で出る案内。同時には 1 枚だけ。 */
private enum class HomeNotice { DAY_RESERVE, WATCH_GUIDE, HEALTH_CONNECT }

/**
 * 主役カード：ペットと今の状態、数値、次の一手（深呼吸）だけを中央に 1 列で並べる。
 * 気持ちの記録は別の軸なので、下の [FeelingRecordCard] に分ける。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroStatusCard(
    uiState: MobileUiState,
    feeling: Feeling?,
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

    val heartRate = uiState.currentHeartRateBpm.takeUnless { isPhoneOnlyIdle }
    // ウォッチがない人には体の状態がないので、見出しと説明のひと続きでアプリの使いどころを言う。
    // ウォッチとつながって心拍を待つ間は、ほかの画面と同じ「待機中」にする
    val stateTitle = if (uiState.isWithoutWatch) {
        stringResource(R.string.state_phone_ready_title)
    } else {
        stringResource(resolvePetStateLabelRes(uiState.omamoriState, uiState.petHeartRateColor))
    }
    // 見出し・数値・ボタンが言うことは繰り返さず、状況か気持ちだけを添える
    val stateDesc = when {
        uiState.isWithoutWatch -> stringResource(R.string.state_phone_ready_desc)
        isPhoneOnlyIdle -> stringResource(R.string.state_watch_paired_waiting_desc)
        uiState.omamoriState == OmamoriState.ELEVATED_AT_REST -> stringResource(R.string.state_elevated_desc)
        uiState.omamoriState == OmamoriState.RESTING && uiState.motionState == MotionState.OFF_BODY ->
            stringResource(R.string.state_off_wrist_desc)
        else -> ""
    }
    // 心拍が届く前に出す Health Connect の安静時心拍
    val idleHcBaseline = uiState.healthConnectRestingBpm.takeIf { isPhoneOnlyIdle }
    // 静止の行は心拍の数値の根拠なので、数値がないとき（手首から外れている・届いていない）は出さない
    val showMotionLine = heartRate != null && uiState.motionState != MotionState.OFF_BODY
    val isRecentMovement = uiState.motionState == MotionState.RECENT_MOVEMENT
    val timeFormatter = remember { DateFormat.getTimeInstance(DateFormat.SHORT) }
    val formattedWatchSyncTime = remember(uiState.lastWatchSyncMs, timeFormatter) {
        uiState.lastWatchSyncMs?.let { timeFormatter.formatUnbroken(Date(it)) }
    }
    val syncStatusText = when {
        uiState.isSimulated -> stringResource(R.string.watch_badge_demo)
        formattedWatchSyncTime != null ->
            stringResource(R.string.watch_badge_connected, formattedWatchSyncTime)
        else -> ""
    }
    // 手首で呼吸している間は、もう一度始める操作を出さず、画面をスマホで開くだけにする
    val isBreathing = uiState.omamoriState == OmamoriState.BREATHING
    val canOpenOnWatch = uiState.isWatchConnected && !uiState.isSimulated && !isBreathing &&
        (!hasWatchData || uiState.motionState != MotionState.OFF_BODY)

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
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            if (syncStatusText.isNotEmpty()) {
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

            // 主役はペット。気持ちを記録した直後は表情だけを変え、名前は体の状態と並ばないよう下の記録カードに出す
            OmamoriPetMobileAvatar(
                visualState = visualState,
                feeling = feeling,
                description = stringResource(R.string.app_name),
                size = HERO_PET_SIZE
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                // 状態変更時だけ穏やかに切り替え（心拍数値の頻繁な更新で揺れないようにキーを state に限定）
                AnimatedContent(
                    targetState = stateTitle,
                    contentAlignment = Alignment.Center,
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
                        style = MaterialTheme.typography.headlineMedium,
                        textAlign = TextAlign.Center
                    )
                }
                if (heartRate != null) {
                    // 何の数字かを前に書く。大きな文字で入りきらなければ語と数値の 2 行にし、数値と単位は離さない
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        itemVerticalAlignment = Alignment.Bottom,
                        modifier = Modifier.semantics(mergeDescendants = true) {}
                    ) {
                        Text(
                            text = stringResource(R.string.heart_rate_label),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = heartRate.toString(),
                                style = MaterialTheme.typography.displaySmall
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.heart_rate_unit),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                    }
                }
                if (showMotionLine) {
                    val motionStyle = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum")
                    // 狭いときは「·」の後ろで 2 行にする。アイコンは 1 行目の文と同じ項目に置き、離さない
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                        itemVerticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.semantics(mergeDescendants = true) {}
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                painter = painterResource(
                                    if (isRecentMovement) {
                                        R.drawable.ic_directions_walk_rounded
                                    } else {
                                        R.drawable.ic_self_improvement_rounded
                                    }
                                ),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            val motionText = stringResource(
                                if (isRecentMovement) R.string.motion_moving else R.string.motion_still
                            )
                            Text(text = "$motionText\u00A0·", style = motionStyle)
                        }
                        Text(
                            text = stringResource(R.string.baseline_format, uiState.restingBaselineBpm),
                            style = motionStyle
                        )
                    }
                } else if (idleHcBaseline != null && !uiState.isWithoutWatch) {
                    HealthConnectBaselineText(idleHcBaseline)
                }
            }

            if (stateDesc.isNotEmpty()) {
                Text(
                    text = stateDesc,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center
                )
            }

            // ウォッチがない人の見出しと説明はひと続きなので、目安は間に挟まず説明の下に置く
            if (idleHcBaseline != null && uiState.isWithoutWatch) {
                HealthConnectBaselineText(idleHcBaseline)
            }

            // 次の一手。ウォッチで開くは同じ深呼吸の別の始め方なので、主ボタンのすぐ下に置く
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isBreathing) {
                    TextButton(
                        onClick = onOpenBreathing,
                        colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(painter = painterResource(R.drawable.ic_spa_rounded), contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.cta_breathe_open_phone), textAlign = TextAlign.Center)
                    }
                } else {
                    Button(
                        onClick = onOpenBreathing,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = cs.primary,
                            contentColor = cs.onPrimary
                        ),
                        // 塗りのボタンは 1 つだけなので幅は文字なりにし、ペットより重くしない。
                        // とても大きな文字では左右の余白を詰めて、2 行の大きな面になるのを避ける
                        contentPadding = PaddingValues(
                            horizontal = if (LocalDensity.current.fontScale > 1.5f) 16.dp else 32.dp,
                            vertical = 8.dp
                        ),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(painter = painterResource(R.drawable.ic_spa_rounded), contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.cta_breathe_phone), textAlign = TextAlign.Center)
                    }
                }
                if (canOpenOnWatch) {
                    TextButton(
                        onClick = onTriggerWatchBreathing,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = contentColor
                        ),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(painter = painterResource(R.drawable.ic_watch_rounded), contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.cta_breathe_watch), textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

@Composable
private fun HealthConnectBaselineText(bpm: Int) {
    Text(
        text = stringResource(R.string.baseline_hc_only, bpm),
        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")
    )
}

/**
 * 気持ちの記録。体の状態（実測）とは別の話なので、主役カードの色の面に載せず、
 * 中立の面に青い顔を並べる。
 */
@Composable
private fun FeelingRecordCard(
    activeFeeling: Feeling?,
    onRecord: suspend (Feeling) -> Unit,
    onUndo: suspend () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        FeelingQuickRecordRow(
            activeFeeling = activeFeeling,
            contentColor = MaterialTheme.colorScheme.onSurface,
            onRecord = onRecord,
            onUndo = onUndo,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp)
        )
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

/**
 * 今日の記録からの気づきや端末内AIの言葉。届ける中身があるときだけ出す。
 * 端末AIの準備中・失敗は設定の「ひとことの言葉づくり」が伝えるので、ここには出さない。
 */
@Composable
private fun AiReflectionCard(
    uiState: MobileUiState,
    onRefreshAi: () -> Unit
) {
    val animationsEnabled = LocalAnimationsEnabled.current
    // 利用者が更新を押した後に届く言葉は読み上げでも知らせる（自動の更新は知らせない）
    var requestedByUser by remember { mutableStateOf(false) }
    // 後から届いた言葉は静かに広がって現れる。なくなるときは、空の面を見せないようすぐ消す
    AnimatedVisibility(
        visible = uiState.aiAdviceText.isNotBlank(),
        enter = if (animationsEnabled) fadeIn() + expandVertically() else EnterTransition.None,
        exit = ExitTransition.None
    ) {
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
                    // 更新ボタンがない端末でも、見出しの位置をそろえる
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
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
                    if (canRegenerateAdvice(uiState.aiBackendStatus, uiState.motionState)) {
                        AdviceRefreshButton(
                            refreshing = uiState.isAiRefreshing,
                            onClick = {
                                requestedByUser = true
                                onRefreshAi()
                            }
                        )
                    }
                }

                AdviceBody(
                    text = uiState.aiAdviceText,
                    announceChanges = requestedByUser,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
        }
    }
}

/** 更新中もボタンの場所と名前は変えず、中の印だけを差し替える（カードの高さは変わらない）。 */
@Composable
private fun AdviceRefreshButton(refreshing: Boolean, onClick: () -> Unit) {
    val label = stringResource(R.string.ai_refresh)
    val refreshingLabel = stringResource(R.string.ai_refreshing)
    IconButton(
        onClick = onClick,
        enabled = !refreshing,
        modifier = Modifier.semantics {
            contentDescription = label
            if (refreshing) stateDescription = refreshingLabel
        }
    ) {
        if (refreshing) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        } else {
            Icon(
                painter = painterResource(R.drawable.ic_refresh_rounded),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * 「ひとこと」の本文。夜に開いても読む量が増えないよう、既定は先頭の 1 文だけを見せ、
 * 続きがあるときだけ「もっと読む」で開く。
 */
@Composable
private fun AdviceBody(text: String, announceChanges: Boolean, modifier: Modifier = Modifier) {
    val (lead, rest) = remember(text) { splitAdviceForDisplay(text) }
    var expanded by rememberSaveable(text) { mutableStateOf(false) }
    Column(modifier = modifier) {
        Text(
            text = if (expanded || rest == null) text else lead,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = if (announceChanges) {
                Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            } else {
                Modifier
            }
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
internal fun splitAdviceForDisplay(text: String): Pair<String, String?> = splitAdviceLead(text)

private val HERO_PET_SIZE = 152.dp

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
                    Text(primaryLabel, textAlign = TextAlign.Center)
                }
                TextButton(
                    onClick = onDismiss,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(stringResource(R.string.hc_later_btn), textAlign = TextAlign.Center)
                }
            }
        }
    }
}
