package com.omamoripet.mobile.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.omamoripet.mobile.R
import com.omamoripet.mobile.ui.components.OmamoriPetMobileAvatar
import com.omamoripet.shared.model.OmamoriState
import com.omamoripet.shared.model.PraiseSelector
import com.omamoripet.shared.model.PraiseTier
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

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
                modifier = Modifier.scale(pulseScale.value)
            ) {
                OmamoriPetMobileAvatar(
                    state = OmamoriState.ELEVATED_AT_REST,
                    description = null,
                    interactive = false,
                    size = 136.dp
                )
            }
        },
        onNext = onNext
    )
}

@Composable
internal fun IdentityPage(
    isCurrentPage: Boolean,
    animationsEnabled: Boolean,
    onNext: () -> Unit
) {
    // 静かにフェード入場（非威圧の安心感を伝える）
    val fade = remember { Animatable(if (animationsEnabled) 0f else 1f) }
    LaunchedEffect(isCurrentPage, animationsEnabled) {
        if (!animationsEnabled) {
            fade.snapTo(1f)
        } else if (isCurrentPage) {
            fade.snapTo(0.25f)
            fade.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
        }
    }

    StandardInfoPage(
        paneLabel = stringResource(R.string.ob_p5_title),
        title = stringResource(R.string.ob_p5_title),
        body = stringResource(R.string.ob_p5_body),
        animationsEnabled = animationsEnabled,
        visualContent = {
            // #4 マッチの同心円と差別化し、お守りカード＋盾バッジで非威圧の安心感を表現
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.alpha(fade.value)
            ) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    ),
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier.size(width = 168.dp, height = 188.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        OmamoriPetMobileAvatar(
                            state = OmamoriState.CALM,
                            description = null,
                            interactive = false,
                            size = 112.dp
                        )
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 8.dp, y = 8.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_shield_rounded),
                        contentDescription = null,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(20.dp)
                    )
                }
            }
        },
        onNext = onNext
    )
}

@Composable
internal fun StepPage(
    stepNumber: Int,
    title: String,
    body: String,
    iconRes: Int,
    isCurrentPage: Boolean,
    animationsEnabled: Boolean,
    onNext: () -> Unit
) {
    // ステップごとの意味のある1回限りアニメ：1=順表示、2=呼吸リング1回膨張収縮、3=記録行1行ずつ現れる
    var stepReveal by remember(stepNumber) { mutableIntStateOf(if (animationsEnabled) 0 else 3) }
    val breathScale = remember { Animatable(1f) }

    LaunchedEffect(isCurrentPage, stepNumber, animationsEnabled) {
        if (!animationsEnabled) {
            stepReveal = 3
            breathScale.snapTo(1f)
        } else if (isCurrentPage) {
            stepReveal = 1
            if (stepNumber == 2) {
                breathScale.snapTo(1f)
                breathScale.animateTo(1.08f, tween(520, easing = FastOutSlowInEasing))
                breathScale.animateTo(1f, tween(600, easing = FastOutSlowInEasing))
                stepReveal = 3
            } else {
                delay(160L)
                stepReveal = 2
                delay(160L)
                stepReveal = 3
            }
        }
    }

    StandardInfoPage(
        paneLabel = title,
        title = title,
        body = body,
        animationsEnabled = animationsEnabled,
        visualContent = {
            // ステップ 1〜3 で同一構図を保ち、変わる部分だけを動かす
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.fillMaxWidth(0.78f)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 26.dp, horizontal = 20.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = CircleShape
                    ) {
                        Text(
                            text = stepNumber.toString(),
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                    when (stepNumber) {
                        2 -> {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(64.dp)
                                    .scale(breathScale.value)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondaryContainer)
                            ) {
                                Icon(
                                    painter = painterResource(iconRes),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }
                        3 -> {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.fillMaxWidth(0.75f)
                            ) {
                                for (rowIdx in 1..3) {
                                    val rowAlpha by animateFloatAsState(
                                        targetValue = if (stepReveal >= rowIdx) 1f else 0f,
                                        animationSpec = if (animationsEnabled) tween(220) else snap(),
                                        label = "step3Row$rowIdx"
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.alpha(rowAlpha)
                                    ) {
                                        Icon(
                                            painter = painterResource(iconRes),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .height(8.dp)
                                                .weight(1f)
                                                .clip(CircleShape)
                                                .background(
                                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(
                                                        alpha = 0.25f + rowIdx * 0.12f
                                                    )
                                                )
                                        )
                                    }
                                }
                            }
                        }
                        else -> {
                            // ステップ1「1. みる」：ペットの色と表情で落ち着きを確かめることを直接示す
                            val iconAlpha by animateFloatAsState(
                                targetValue = if (stepReveal >= 2) 1f else 0f,
                                animationSpec = if (animationsEnabled) tween(240) else snap(),
                                label = "step1Pets"
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.alpha(iconAlpha)
                            ) {
                                OmamoriPetMobileAvatar(
                                    state = OmamoriState.CALM,
                                    description = null,
                                    interactive = false,
                                    size = 58.dp
                                )
                                OmamoriPetMobileAvatar(
                                    state = OmamoriState.ELEVATED_AT_REST,
                                    description = null,
                                    interactive = false,
                                    size = 58.dp
                                )
                            }
                        }
                    }
                }
            }
        },
        onNext = onNext
    )
}

@Composable
internal fun TryItBreathingPage(
    hapticsEnabled: Boolean,
    praisePool: List<String>,
    praiseSelector: PraiseSelector,
    animationsEnabled: Boolean,
    onLockChange: (Boolean) -> Unit,
    onCompletedTry: () -> Unit,
    onTryLater: () -> Unit
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var isBreathingMini by remember { mutableStateOf(false) }
    var isDone by remember { mutableStateOf(false) }
    var praiseText by remember { mutableStateOf<String?>(null) }
    var miniCueLabel by remember { mutableStateOf<String?>(null) }
    val breathAnim = remember { Animatable(0.4f) }
    var interruptMiniSignal by remember { mutableStateOf<CompletableDeferred<Unit>?>(null) }
    var interruptWaitSignal by remember { mutableStateOf<CompletableDeferred<Unit>?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            interruptMiniSignal?.cancel()
            interruptWaitSignal?.cancel()
            onLockChange(false)
        }
    }

    val inhaleText = stringResource(R.string.ob_p12_inhale)
    val holdText = stringResource(R.string.ob_p12_hold)
    val exhaleText = stringResource(R.string.ob_p12_exhale)
    val title = stringResource(R.string.ob_p12_title)

    fun finishTryAndAdvance() {
        isBreathingMini = false
        isDone = true
        if (hapticsEnabled) {
            performStandardHaptic(view, PraiseTier.MEDIUM)
        }
        praiseText = praisePool[praiseSelector.nextIndex(PraiseTier.MEDIUM, praisePool.size)]
        val waitSignal = CompletableDeferred<Unit>()
        interruptWaitSignal = waitSignal
        scope.launch {
            // 反応（称賛・触覚）＋ 余韻（約1,000ms、タップで即割り込み可）→ 結果ページへ
            withTimeoutOrNull(1_000L) { waitSignal.await() }
            onLockChange(false)
            onCompletedTry()
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = isDone,
                onClick = { interruptWaitSignal?.complete(Unit) }
            )
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp)
            .semantics {
                isTraversalGroup = true
                paneTitle = title
            }
    ) {
        // 試し操作ページは「見出し1行だけ」ルールを厳守（補足文なし、動作も1つだけ）
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(lineBreak = LineBreak.Heading),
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
            modifier = Modifier.semantics { traversalIndex = 2f }
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = if (!isBreathingMini && !isDone) {
                    BorderStroke(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                } else {
                    null
                },
                modifier = Modifier
                    .size(196.dp)
                    .clip(CircleShape)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = stringResource(R.string.ob_p12_tap_label)
                    ) {
                        if (isBreathingMini) {
                            // 途中タップで即完了へ割り込み可能
                            interruptMiniSignal?.complete(Unit)
                            return@clickable
                        }
                        if (isDone) {
                            interruptWaitSignal?.cancel()
                            isDone = false
                            praiseText = null
                        }
                        isBreathingMini = true
                        onLockChange(true)
                        if (hapticsEnabled) {
                            performStandardHaptic(view, PraiseTier.SMALL)
                        }
                        val miniInterrupt = CompletableDeferred<Unit>()
                        interruptMiniSignal = miniInterrupt
                        scope.launch {
                            // 1動作で体験できるミニ呼吸（吸う2s → 止める1s → 吐く3s）
                            miniCueLabel = inhaleText
                            if (animationsEnabled) {
                                breathAnim.snapTo(0.25f)
                                val inhaleJob = launch {
                                    breathAnim.animateTo(1f, tween(2_000, easing = LinearEasing))
                                }
                                withTimeoutOrNull(2_000L) { miniInterrupt.await() }
                                inhaleJob.cancel()
                            } else {
                                withTimeoutOrNull(2_000L) { miniInterrupt.await() }
                            }

                            if (!miniInterrupt.isCompleted) {
                                miniCueLabel = holdText
                                if (hapticsEnabled) {
                                    performStandardHaptic(view, PraiseTier.SMALL)
                                }
                                withTimeoutOrNull(1_000L) { miniInterrupt.await() }
                            }

                            if (!miniInterrupt.isCompleted) {
                                miniCueLabel = exhaleText
                                if (hapticsEnabled) {
                                    performStandardHaptic(view, PraiseTier.SMALL)
                                }
                                if (animationsEnabled) {
                                    val exhaleJob = launch {
                                        breathAnim.animateTo(0.15f, tween(3_000, easing = LinearEasing))
                                    }
                                    withTimeoutOrNull(3_000L) { miniInterrupt.await() }
                                    exhaleJob.cancel()
                                } else {
                                    withTimeoutOrNull(3_000L) { miniInterrupt.await() }
                                }
                            }
                            finishTryAndAdvance()
                        }
                    }
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    OmamoriPetMobileAvatar(
                        state = if (isBreathingMini || isDone) OmamoriState.BREATHING else OmamoriState.CALM,
                        description = null,
                        breathFractionProvider = { breathAnim.value },
                        interactive = false,
                        size = 152.dp
                    )
                }
            }

            AnimatedContent(
                targetState = praiseText ?: miniCueLabel ?: stringResource(R.string.ob_p12_tap_label),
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
                    color = if (praiseText != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
                .semantics { traversalIndex = 3f }
        ) {
            if (isDone) {
                SmallBounceButton(
                    text = stringResource(R.string.ob_next),
                    animationsEnabled = animationsEnabled,
                    onClick = {
                        interruptWaitSignal?.cancel()
                        onLockChange(false)
                        onCompletedTry()
                    }
                )
            } else {
                TextButton(
                    onClick = {
                        interruptMiniSignal?.cancel()
                        interruptWaitSignal?.cancel()
                        onLockChange(false)
                        onTryLater()
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(stringResource(R.string.ob_try_later))
                }
            }
        }
    }
}

@Composable
internal fun TryResultPage(
    isCurrentPage: Boolean,
    animationsEnabled: Boolean,
    onNext: () -> Unit
) {
    // 一度だけ優しく広がって収まる（達成を伝える、450ms）
    val settleScale = remember { Animatable(1f) }
    LaunchedEffect(isCurrentPage, animationsEnabled) {
        if (isCurrentPage && animationsEnabled) {
            settleScale.snapTo(0.95f)
            settleScale.animateTo(1.06f, tween(220, easing = FastOutSlowInEasing))
            settleScale.animateTo(1f, tween(230, easing = FastOutSlowInEasing))
        } else {
            settleScale.snapTo(1f)
        }
    }

    val title = stringResource(R.string.ob_p13_title)
    SequentialResultPage(
        paneLabel = title,
        topLine = null,
        title = title,
        body = stringResource(R.string.ob_p13_body),
        isCurrentPage = isCurrentPage,
        animationsEnabled = animationsEnabled,
        visualContent = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.scale(settleScale.value)
            ) {
                Box(
                    modifier = Modifier
                        .size(164.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                )
                OmamoriPetMobileAvatar(
                    state = OmamoriState.CALM,
                    description = null,
                    interactive = false,
                    size = 118.dp
                )
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = (-6).dp, y = (-6).dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check_rounded),
                        contentDescription = null,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(20.dp)
                    )
                }
            }
        },
        onNext = onNext
    )
}

@Composable
internal fun ExpectationPage(
    isCurrentPage: Boolean,
    animationsEnabled: Boolean,
    onNext: () -> Unit
) {
    // 3つの穏やかな記録印が順に浮かび上がる（これからの変化を伝える）
    var revealedCount by remember { mutableIntStateOf(if (animationsEnabled) 0 else 3) }
    LaunchedEffect(isCurrentPage, animationsEnabled) {
        if (!animationsEnabled) {
            revealedCount = 3
        } else if (isCurrentPage) {
            revealedCount = 1
            delay(180L)
            revealedCount = 2
            delay(180L)
            revealedCount = 3
        }
    }

    val title = stringResource(R.string.ob_p14_title)
    StandardInfoPage(
        paneLabel = title,
        title = title,
        body = stringResource(R.string.ob_p14_body),
        animationsEnabled = animationsEnabled,
        visualContent = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val sizes = listOf(56.dp, 70.dp, 84.dp)
                sizes.forEachIndexed { idx, circleSize ->
                    val visible = revealedCount >= idx + 1
                    val alpha by animateFloatAsState(
                        targetValue = if (visible) 1f else 0f,
                        animationSpec = if (animationsEnabled) tween(260) else snap(),
                        label = "expAlpha$idx"
                    )
                    val offsetY by animateDpAsState(
                        targetValue = if (visible) 0.dp else 8.dp,
                        animationSpec = if (animationsEnabled) tween(260, easing = FastOutSlowInEasing) else snap(),
                        label = "expOffset$idx"
                    )
                    Surface(
                        color = if (idx == 2) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f + idx * 0.15f)
                        },
                        shape = CircleShape,
                        modifier = Modifier
                            .size(circleSize)
                            .offset { IntOffset(0, offsetY.roundToPx()) }
                            .alpha(alpha)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(R.drawable.ic_spa_rounded),
                                contentDescription = null,
                                tint = if (idx == 2) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                },
                                modifier = Modifier.size((22 + idx * 6).dp)
                            )
                        }
                    }
                }
            }
        },
        onNext = onNext
    )
}

@Composable
internal fun ConnectPage(
    completePraise: String,
    tryItCompleted: Boolean,
    isCurrentPage: Boolean,
    animationsEnabled: Boolean,
    onStartBreathing: () -> Unit,
    onGoHome: () -> Unit
) {
    val title = stringResource(R.string.ob_p15_title)
    val body = stringResource(R.string.ob_p15_body)

    // 主ボタンが一度だけ静かに脈打つ（押してほしい場所への誘導）
    val ctaScale = remember { Animatable(1f) }
    LaunchedEffect(isCurrentPage, animationsEnabled) {
        if (isCurrentPage && animationsEnabled) {
            delay(260L)
            ctaScale.snapTo(1f)
            ctaScale.animateTo(1.03f, tween(300, easing = FastOutSlowInEasing))
            ctaScale.animateTo(1f, tween(320, easing = FastOutSlowInEasing))
        } else {
            ctaScale.snapTo(1f)
        }
    }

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
        Spacer(Modifier.height(8.dp))

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .defaultMinSize(minHeight = 190.dp)
                .semantics { traversalIndex = 2f }
        ) {
            OmamoriPetMobileAvatar(
                state = OmamoriState.CALM,
                description = null,
                interactive = false,
                size = 136.dp
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (tryItCompleted) {
                Text(
                    text = completePraise,
                    style = MaterialTheme.typography.titleSmall.copy(lineBreak = LineBreak.Heading),
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall.copy(lineBreak = LineBreak.Heading),
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics {
                    heading()
                    traversalIndex = 0f
                }
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyLarge.copy(lineBreak = LineBreak.Heading),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { traversalIndex = 1f }
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp, bottom = 8.dp)
                .semantics { traversalIndex = 3f }
        ) {
            Button(
                onClick = onStartBreathing,
                modifier = Modifier
                    .fillMaxWidth()
                    .scale(ctaScale.value)
                    .defaultMinSize(minHeight = 52.dp)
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
        }
    }
}
