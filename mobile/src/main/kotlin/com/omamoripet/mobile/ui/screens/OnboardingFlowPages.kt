package com.omamoripet.mobile.ui.screens

import com.omamoripet.mobile.ui.components.PaperHills
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.omamoripet.mobile.ui.components.PaperWindow
import com.omamoripet.mobile.R
import com.omamoripet.mobile.ui.components.OmamoriPetMobileAvatar
import com.omamoripet.shared.model.OmamoriState
import com.omamoripet.shared.model.PraiseTier
import androidx.activity.compose.BackHandler
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun HookPage(
    isCurrentPage: Boolean,
    animationsEnabled: Boolean,
    onNext: () -> Unit
) {
    // 入場時に一度だけ穏やかに脈打つ（気づきと寄り添いを伝える）
    val pulseScale = remember { Animatable(1f) }
    LaunchedEffect(isCurrentPage, animationsEnabled) {
        if (isCurrentPage && animationsEnabled) {
            pulseScale.snapTo(1f)
            pulseScale.animateTo(1.045f, tween(340, easing = FastOutSlowInEasing))
            pulseScale.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
        } else {
            pulseScale.snapTo(1f)
        }
    }

    StandardInfoPage(
        paneLabel = stringResource(R.string.ob_p1_title),
        title = stringResource(R.string.ob_p1_title),
        body = stringResource(R.string.ob_p1_body),
        animationsEnabled = animationsEnabled,
        visualContent = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.graphicsLayer {
                    scaleX = pulseScale.value
                    scaleY = pulseScale.value
                }
            ) {
                // 正面を向いた縦棒 2 本（心拍が少し高めの目）は一時停止の印に見えるため、
                // ホームと同じ、あちこちを見るおだやかの顔にする
                PaperWindow {
                    OmamoriPetMobileAvatar(
                        state = OmamoriState.CALM,
                        description = null,
                        interactive = false,
                        size = 136.dp
                    )
                }
            }
        },
        onNext = onNext
    )
}

/** 使い方の 3 つを 1 ページにまとめる。行の絵は、本体で実際に目にするもの（ペット・深呼吸の葉・気持ちの顔）に合わせる。 */
@Composable
internal fun StepsPage(
    animationsEnabled: Boolean,
    onNext: () -> Unit
) {
    val title = stringResource(R.string.ob_steps_title)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp)
            .semantics {
                isTraversalGroup = true
                paneTitle = title
            }
    ) {
        PaperHills(compact = true)
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(top = 8.dp)
                .semantics { heading() }
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp)
        ) {
            StepRow(R.string.ob_p9_title, R.string.ob_p9_body) {
                Image(painterResource(R.drawable.pet_calm), contentDescription = null, modifier = Modifier.size(56.dp))
            }
            StepRow(R.string.ob_p10_title, R.string.ob_p10_body) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = CircleShape
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_spa_rounded),
                        contentDescription = null,
                        modifier = Modifier
                            .padding(12.dp)
                            .size(32.dp)
                    )
                }
            }
            StepRow(R.string.ob_p11_title, R.string.ob_p11_body) {
                Image(painterResource(R.drawable.pet_feeling_good), contentDescription = null, modifier = Modifier.size(56.dp))
            }
        }
        SmallBounceButton(
            text = stringResource(R.string.ob_next),
            animationsEnabled = animationsEnabled,
            onClick = onNext
        )
    }
}

@Composable
private fun StepRow(
    @StringRes title: Int,
    @StringRes body: Int,
    picture: @Composable () -> Unit
) {
    // 大きな文字では絵の横の幅が足りず、本文が語の途中で折り返すので、絵を文の上に置く
    val stacked = LocalDensity.current.fontScale >= 1.5f
    val pictureBox: @Composable () -> Unit = {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(56.dp)) { picture() }
    }
    val words: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = stringResource(title), style = MaterialTheme.typography.titleMedium)
            Text(
                text = stringResource(body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
    ) {
        if (stacked) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                pictureBox()
                words()
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                pictureBox()
                words()
            }
        }
    }
}

/**
 * 最後のページ。大きなボタン（またはペット）で短い呼吸を 1 回試し、終えたら同じ場所のボタンが
 * 本番の 1 分の深呼吸に変わる。「あとで試す」は回答を保存せず設定に戻る。
 */
@Composable
internal fun TryItBreathingPage(
    completed: Boolean,
    hapticsEnabled: Boolean,
    animationsEnabled: Boolean,
    onLockChange: (Boolean) -> Unit,
    onCompletedTry: () -> Unit,
    onStartBreathing: () -> Unit,
    onGoHome: () -> Unit,
    onTryLater: () -> Unit
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var practice by remember { mutableStateOf<Job?>(null) }
    var miniCueLabel by remember { mutableStateOf<String?>(null) }
    val breathAnim = remember { Animatable(0.4f) }
    val isBreathingMini = practice != null

    fun stopTry() {
        practice?.cancel()
        practice = null
        miniCueLabel = null
        onLockChange(false)
    }

    BackHandler(enabled = isBreathingMini) { stopTry() }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE && practice != null) stopTry()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            if (practice != null) stopTry()
        }
    }

    val inhaleText = stringResource(R.string.ob_p12_inhale)
    val holdText = stringResource(R.string.ob_p12_hold)
    val exhaleText = stringResource(R.string.ob_p12_exhale)
    val tryLabel = stringResource(R.string.ob_p12_tap_label)
    val stopLabel = stringResource(R.string.breathing_stop)
    val title = stringResource(if (completed) R.string.ob_p13_title else R.string.ob_p12_title)

    // 動きの倍率に関係なく 2・1・3 秒。中断はジョブごと止め、最後まで進んだ場合だけ完了を返す。
    suspend fun phase(label: String, durationMs: Int, target: Float? = null) = coroutineScope {
        miniCueLabel = label
        if (hapticsEnabled) performStandardHaptic(view, PraiseTier.SMALL)
        val movement = if (animationsEnabled && target != null) launch {
            breathAnim.animateTo(target, tween(durationMs, easing = LinearEasing))
        } else null
        delay(durationMs.toLong())
        movement?.cancel()
    }

    fun startTry() {
        if (practice != null || completed || !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
        onLockChange(true)
        practice = scope.launch {
            breathAnim.snapTo(0.25f)
            phase(inhaleText, 2_000, 1f)
            phase(holdText, 1_000)
            phase(exhaleText, 3_000, 0.15f)
            practice = null
            miniCueLabel = null
            onLockChange(false)
            onCompletedTry()
            if (hapticsEnabled) performStandardHaptic(view, PraiseTier.MEDIUM)
        }
    }

    val breath = { if (isBreathingMini && animationsEnabled) breathAnim.value else 0.4f }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp)
            .semantics {
                isTraversalGroup = true
                paneTitle = title
            }
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(top = 8.dp)
                .semantics {
                    heading()
                    traversalIndex = 0f
                }
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .padding(vertical = 16.dp)
                .semantics { traversalIndex = 1f }
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .size(196.dp)
                    .clip(CircleShape)
                    .then(
                        if (completed) Modifier else Modifier
                            .semantics { contentDescription = if (isBreathingMini) stopLabel else tryLabel }
                            .clickable(role = Role.Button) {
                                if (isBreathingMini) stopTry() else startTry()
                            }
                    )
            ) {
                PaperWindow(breath = breath, compact = true) {
                    OmamoriPetMobileAvatar(
                        state = if (isBreathingMini || completed) OmamoriState.BREATHING else OmamoriState.CALM,
                        description = null,
                        breathFractionProvider = breath,
                        interactive = false,
                        size = 152.dp
                    )
                }
            }

            AnimatedContent(
                targetState = miniCueLabel.orEmpty(),
                transitionSpec = {
                    if (animationsEnabled) {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                    } else {
                        EnterTransition.None togetherWith ExitTransition.None
                    }
                },
                label = "tryStatus"
            ) { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
                .semantics { traversalIndex = 2f }
        ) {
            if (completed) {
                Button(
                    onClick = onStartBreathing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_spa_rounded),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.ob_p15_cta))
                }
                TextButton(
                    onClick = onGoHome,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(stringResource(R.string.ob_home_secondary))
                }
            } else {
                // 練習中の操作は停止だけにする。ペットとボタンの位置は保つ。
                if (isBreathingMini) {
                    TextButton(
                        onClick = { stopTry() },
                        modifier = Modifier.defaultMinSize(minHeight = 56.dp)
                    ) { Text(stopLabel) }
                    Spacer(Modifier.height(48.dp))
                } else {
                    Button(
                        onClick = { startTry() },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 56.dp)
                    ) { Text(tryLabel) }
                    TextButton(
                        onClick = onTryLater,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) { Text(stringResource(R.string.ob_try_later)) }
                }
            }
        }
    }
}
