package com.omamoripet.mobile.ui.screens

import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.omamoripet.mobile.ui.components.PaperWindow
import com.omamoripet.mobile.ui.components.useShortPaperWindow
import com.omamoripet.mobile.R
import com.omamoripet.mobile.ui.components.OmamoriPetMobileAvatar
import com.omamoripet.mobile.ui.theme.LocalAnimationsEnabled
import com.omamoripet.shared.domain.BreathingTimeline
import com.omamoripet.shared.model.BreathingSessionRecord
import com.omamoripet.shared.model.PetBodyTone
import com.omamoripet.shared.model.PetExpressionMode
import com.omamoripet.shared.model.PetVisualState
import java.util.UUID
import kotlin.math.ceil

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BreathingMobileScreen(
    modifier: Modifier = Modifier,
    hapticsEnabled: Boolean = true,
    isFirstBreathing: Boolean = false,
    onBack: () -> Unit,
    onCompleted: (BreathingSessionRecord) -> Unit,
    readBpmAt: (Long) -> Int? = { null },
    simulated: Boolean = false,
    visualState: PetVisualState = PetVisualState(PetBodyTone.GREEN, PetExpressionMode.CALM),
    elapsedRealtimeMs: () -> Long = { SystemClock.elapsedRealtime() }
) {
    val context = LocalContext.current
    val view = LocalView.current
    val animationsEnabled = LocalAnimationsEnabled.current
    val vibrator = remember { context.getSystemService(Vibrator::class.java) }

    BackHandler {
        vibrator?.cancel()
        onBack()
    }

    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose {
            view.keepScreenOn = false
            vibrator?.cancel()
        }
    }

    val wasFirstBreathing = rememberSaveable { isFirstBreathing }
    val shortWindow = useShortPaperWindow()
    val showWelcome = wasFirstBreathing && !shortWindow
    val latestHapticsEnabled by rememberUpdatedState(hapticsEnabled)
    val latestAnimationsEnabled by rememberUpdatedState(animationsEnabled)
    val latestOnCompleted by rememberUpdatedState(onCompleted)
    val latestClock by rememberUpdatedState(elapsedRealtimeMs)
    var sessionId by rememberSaveable { mutableStateOf(UUID.randomUUID().toString()) }
    var startedElapsedMs by rememberSaveable { mutableLongStateOf(elapsedRealtimeMs()) }
    var startedAtEpochMs by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    var startedInDemo by rememberSaveable { mutableStateOf(simulated) }
    var preBpm by rememberSaveable { mutableStateOf(if (startedInDemo) null else readBpmAt(startedAtEpochMs)) }
    val latestReadBpm by rememberUpdatedState(readBpmAt)
    var running by rememberSaveable { mutableStateOf(true) }
    var completed by rememberSaveable { mutableStateOf(false) }
    // 完了のよろこびはその場で 1 回だけ（画面の回転などで再生し直さないよう Saveable にしない）
    var celebrateCount by remember { mutableIntStateOf(0) }
    var lastCuedPhase by rememberSaveable { mutableIntStateOf(-1) }
    var phaseIndex by remember { mutableIntStateOf(0) }
    var cycle by remember { mutableIntStateOf(1) }
    val totalCycles = BreathingTimeline.TOTAL_CYCLES
    val phaseProgress = remember { mutableFloatStateOf(0f) }
    val phaseDurations = remember { listOf(4_000, 2_000, 6_000) }

    // The monotonic clock owns the session; frames only draw its current position.
    // Save the start and completion so rotation never restarts or re-records it.
    LaunchedEffect(running, sessionId) {
        if (!running) return@LaunchedEffect
        val pacer = BreathFramePacer()
        var frameNs = 0L
        while (true) {
            val now = latestClock()
            val elapsed = if (now >= startedElapsedMs) now - startedElapsedMs
                else (System.currentTimeMillis() - startedAtEpochMs).coerceAtLeast(0L)
            val position = BreathingTimeline.at(elapsed)
            val changed = phaseIndex != position.phaseIndex || cycle != position.cycle
            if (phaseIndex != position.phaseIndex) phaseIndex = position.phaseIndex
            if (cycle != position.cycle) cycle = position.cycle
            if (!latestAnimationsEnabled || pacer.shouldDraw(frameNs, position.cycle, changed)) {
                phaseProgress.floatValue = position.progress
            }
            if (position.completed) {
                running = false
                completed = true
                celebrateCount++
                val duration = BreathingTimeline.DURATION_SECONDS
                latestOnCompleted(BreathingSessionRecord(
                    id = sessionId, startedAtEpochMs = startedAtEpochMs, durationSeconds = duration,
                    preBpm = preBpm,
                    postBpm = if (startedInDemo) null else latestReadBpm(startedAtEpochMs + duration * 1_000L),
                    triggeredByAlert = false, isSimulated = startedInDemo
                ))
                if (latestHapticsEnabled) vibrateMobileCompletion(vibrator)
                break
            }
            val cue = (position.cycle - 1) * 3 + position.phaseIndex
            if (cue != lastCuedPhase) {
                lastCuedPhase = cue
                if (latestHapticsEnabled) vibrateMobileBreathCue(vibrator, position.phaseIndex)
            }
            if (!latestAnimationsEnabled || position.phaseIndex == 1) {
                // No animated pose during the hold. Wake at its boundary even after a late frame.
                kotlinx.coroutines.delay(minOf(100L, 1_000L - elapsed % 1_000L))
            } else {
                frameNs = withFrameNanos { it }
            }
        }
    }

    val breathFractionProvider = remember {
        {
            if (!running) {
                0.5f
            } else {
                when (phaseIndex) {
                    0 -> phaseProgress.floatValue
                    1 -> 1f // 静止中は進捗を読まず、紙とペットを再描画しない。
                    else -> 1f - phaseProgress.floatValue
                }
            }
        }
    }
    val phaseProgressProvider = remember {
        { phaseProgress.floatValue.coerceIn(0f, 1f) }
    }

    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(if (dark) Color(0xFF142932) else Color(0xFFEEF2E5))
            .verticalScroll(rememberScrollState())
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (shortWindow) 8.dp else 18.dp),
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .padding(if (shortWindow) 12.dp else 24.dp)
        ) {
            PaperWindow(breath = breathFractionProvider, reaction = celebrateCount, shortWindow = shortWindow) {
                OmamoriPetMobileAvatar(
                    visualState = if (running) visualState.copy(mode = PetExpressionMode.BREATHING) else visualState,
                    description = null,
                    breathFractionProvider = breathFractionProvider,
                    interactive = false,
                    size = if (shortWindow) 94.dp else 160.dp,
                    celebrateTrigger = celebrateCount,
                    // 完了のよろこびまで青磁のまま。よろこぶ瞬間に心拍の色へ戻さない
                    inBreathingSession = true
                )
            }

            val shownPhase = if (completed) -1 else phaseIndex
            val cueText = breathingCueText(shownPhase)
            val praiseText = if (completed && showWelcome) stringResource(R.string.ob_praise_complete_2) else null
            val cycleSummary = stringResource(R.string.breathing_cycle_progress, cycle, totalCycles)
            // 読み上げは「吸う」の始まりで何回目かも一緒に伝える（読み上げ同士が打ち消し合わないように 1 文にする）
            val announcement = when {
                praiseText != null -> "$praiseText $cueText"
                shownPhase == 0 -> stringResource(R.string.breathing_announce, cueText, cycleSummary)
                else -> cueText
            }.withoutLineBreakControls()
            // 中身は切り替えで作り直されるため、読み上げは作り直されない外側の要素が受け持つ
            Box(
                contentAlignment = Alignment.Center,
                // キーボードで開いたときも「止める」より先に最初の呼吸を案内する。
                modifier = Modifier.focusable().clearAndSetSemantics {
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = announcement
                }
            ) {
                AnimatedContent(
                    targetState = shownPhase,
                    transitionSpec = {
                        if (animationsEnabled) {
                            (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 8 }) togetherWith
                                fadeOut(tween(150))
                        } else {
                            EnterTransition.None togetherWith ExitTransition.None
                        }
                    },
                    label = "breathingCue"
                ) { targetPhase ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (targetPhase == -1 && showWelcome) {
                            Text(
                                text = stringResource(R.string.ob_praise_complete_2),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                textAlign = TextAlign.Center
                            )
                        }
                        Text(
                            text = breathingCueText(targetPhase),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            style = MaterialTheme.typography.headlineMedium,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            if (running) {
                // 進み具合はペットの呼吸が主。動きを減らす設定ではペットが伸縮しないので、代わりに残り秒数を出す
                if (!animationsEnabled) {
                    BreathingCountdownText(
                        phaseDurationMs = phaseDurations[phaseIndex],
                        progressProvider = phaseProgressProvider
                    )
                }
                BreathingCycleDots(cycle = cycle, totalCycles = totalCycles, description = cycleSummary)
            }

            Spacer(Modifier.height(4.dp))

            AnimatedContent(
                targetState = completed,
                transitionSpec = {
                    if (animationsEnabled) {
                        fadeIn(tween(220)) togetherWith fadeOut(tween(150))
                    } else {
                        EnterTransition.None togetherWith ExitTransition.None
                    }
                },
                label = "breathingControls"
            ) { isDone ->
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isDone) {
                        OutlinedButton(
                            onClick = {
                                sessionId = UUID.randomUUID().toString()
                                startedElapsedMs = elapsedRealtimeMs()
                                startedAtEpochMs = System.currentTimeMillis()
                                startedInDemo = simulated
                                preBpm = if (simulated) null else readBpmAt(startedAtEpochMs)
                                lastCuedPhase = -1
                                completed = false
                                running = true
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text(stringResource(R.string.breathing_restart))
                        }
                        Button(
                            onClick = onBack,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text(stringResource(R.string.breathing_done_back))
                        }
                    } else {
                        // 呼吸中に色を持つのはペットと点だけ。やめる操作は静かな色にする（Wear と同じ）
                        TextButton(
                            onClick = {
                                running = false
                                vibrator?.cancel()
                                onBack()
                            },
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(painter = painterResource(R.drawable.ic_arrow_back_rounded), contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.breathing_stop))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun breathingCueText(phase: Int): String = when (phase) {
    -1 -> stringResource(R.string.breathing_complete)
    0 -> stringResource(R.string.breathing_inhale)
    1 -> stringResource(R.string.breathing_hold)
    else -> stringResource(R.string.breathing_exhale)
}

/** 何回目かを示す点。済は塗り、今は横長、これからは輪郭だけにして、色がなくても見分けられるようにする。 */
@Composable
private fun BreathingCycleDots(cycle: Int, totalCycles: Int, description: String) {
    val accent = MaterialTheme.colorScheme.secondary
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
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

@Composable
private fun BreathingCountdownText(
    phaseDurationMs: Int,
    progressProvider: () -> Float
) {
    val remainingSec by remember(phaseDurationMs) {
        derivedStateOf {
            val p = progressProvider().coerceIn(0f, 1f)
            ceil(((1f - p) * phaseDurationMs) / 1000.0).toInt().coerceAtLeast(1)
        }
    }
    Text(
        text = stringResource(R.string.breathing_seconds_left, remainingSec),
        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

private val MOBILE_INHALE_EFFECT by lazy { VibrationEffect.createWaveform(longArrayOf(0, 50, 70, 70), intArrayOf(0, 40, 0, 65), -1) }
private val MOBILE_HOLD_EFFECT by lazy { VibrationEffect.createOneShot(30L, 30) }
private val MOBILE_EXHALE_EFFECT by lazy { VibrationEffect.createWaveform(longArrayOf(0, 90, 90, 50), intArrayOf(0, 60, 0, 35), -1) }
private val MOBILE_COMPLETE_EFFECT by lazy { VibrationEffect.createOneShot(100L, 60) }

private fun vibrateMobileBreathCue(vibrator: Vibrator?, phaseIndex: Int) {
    if (vibrator == null || !vibrator.hasVibrator()) return
    val effect = when (phaseIndex) {
        0 -> MOBILE_INHALE_EFFECT
        1 -> MOBILE_HOLD_EFFECT
        else -> MOBILE_EXHALE_EFFECT
    }
    vibrator.vibrate(effect)
}

private fun vibrateMobileCompletion(vibrator: Vibrator?) {
    if (vibrator == null || !vibrator.hasVibrator()) return
    vibrator.vibrate(MOBILE_COMPLETE_EFFECT)
}
