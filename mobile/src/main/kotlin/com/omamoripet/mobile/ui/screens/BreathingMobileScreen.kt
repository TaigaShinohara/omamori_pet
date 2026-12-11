package com.omamoripet.mobile.ui.screens

import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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
    hapticsEnabled: Boolean = true,
    isFirstBreathing: Boolean = false,
    onBack: () -> Unit,
    onCompleted: (BreathingSessionRecord) -> Unit,
    readBpmAt: (Long) -> Int? = { null },
    simulated: Boolean = false,
    modifier: Modifier = Modifier,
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
    val latestHapticsEnabled by rememberUpdatedState(hapticsEnabled)
    val latestAnimationsEnabled by rememberUpdatedState(animationsEnabled)
    val latestOnCompleted by rememberUpdatedState(onCompleted)
    val latestClock by rememberUpdatedState(elapsedRealtimeMs)
    var sessionId by rememberSaveable { mutableStateOf(UUID.randomUUID().toString()) }
    var startedElapsedMs by rememberSaveable { mutableStateOf(elapsedRealtimeMs()) }
    var startedAtEpochMs by rememberSaveable { mutableStateOf(System.currentTimeMillis()) }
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
    val phaseProgressAnim = remember { Animatable(0f) }
    val phaseDurations = remember { listOf(4_000, 2_000, 6_000) }

    // The monotonic clock owns the session; frames only draw its current position.
    // Save the start and completion so rotation never restarts or re-records it.
    LaunchedEffect(running, sessionId) {
        if (!running) return@LaunchedEffect
        while (true) {
            val now = latestClock()
            val elapsed = if (now >= startedElapsedMs) now - startedElapsedMs
                else (System.currentTimeMillis() - startedAtEpochMs).coerceAtLeast(0L)
            val position = BreathingTimeline.at(elapsed)
            if (phaseIndex != position.phaseIndex) phaseIndex = position.phaseIndex
            if (cycle != position.cycle) cycle = position.cycle
            phaseProgressAnim.snapTo(position.progress)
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
            if (latestAnimationsEnabled) withFrameNanos { } else kotlinx.coroutines.delay(100L)
        }
    }

    val breathFractionProvider = remember {
        {
            if (!running) {
                0.5f
            } else {
                val progress = phaseProgressAnim.value.coerceIn(0f, 1f)
                when (phaseIndex) {
                    0 -> progress
                    1 -> 1f
                    else -> 1f - progress
                }
            }
        }
    }
    val linearProgressProvider = remember {
        { phaseProgressAnim.value.coerceIn(0f, 1f) }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .padding(24.dp)
        ) {
            OmamoriPetMobileAvatar(
                visualState = if (running) visualState.copy(mode = PetExpressionMode.BREATHING) else visualState,
                description = null,
                breathFractionProvider = breathFractionProvider,
                interactive = false,
                size = 160.dp,
                celebrateTrigger = celebrateCount
            )

            AnimatedContent(
                targetState = if (completed) -1 else phaseIndex,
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
                val targetCueText = when (targetPhase) {
                    -1 -> stringResource(R.string.breathing_complete)
                    0 -> stringResource(R.string.breathing_inhale)
                    1 -> stringResource(R.string.breathing_hold)
                    else -> stringResource(R.string.breathing_exhale)
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (targetPhase == -1 && wasFirstBreathing) {
                        Text(
                            text = stringResource(R.string.ob_praise_complete_2),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center
                        )
                    }
                    Text(
                        text = targetCueText,
                        style = MaterialTheme.typography.headlineMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }
            }

            if (running) {
                val cycleSummary = stringResource(R.string.breathing_cycle_progress, cycle, totalCycles)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    BreathingCountdownText(
                        phaseDurationMs = phaseDurations[phaseIndex],
                        progressProvider = linearProgressProvider
                    )
                    LinearProgressIndicator(
                        progress = linearProgressProvider,
                        modifier = Modifier
                            .fillMaxWidth(0.72f)
                            .height(6.dp)
                    )
                    // サイクル位置の穏やかなインジケータ（セット数テキストの重複をなくしドットに一本化）
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.semantics(mergeDescendants = true) {
                            contentDescription = cycleSummary
                        }
                    ) {
                        for (index in 1..totalCycles) {
                            val dotColor = when {
                                index < cycle -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                                index == cycle -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.outlineVariant
                            }
                            Box(
                                modifier = Modifier
                                    .size(width = if (index == cycle) 18.dp else 8.dp, height = 8.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                        }
                    }
                }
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
                        TextButton(
                            onClick = {
                                running = false
                                vibrator?.cancel()
                                onBack()
                            },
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
