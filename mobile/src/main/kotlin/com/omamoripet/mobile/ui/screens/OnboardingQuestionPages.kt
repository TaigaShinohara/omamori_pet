package com.omamoripet.mobile.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.omamoripet.mobile.R
import com.omamoripet.mobile.ui.components.OmamoriPetMobileAvatar
import com.omamoripet.shared.model.OmamoriState
import com.omamoripet.shared.model.OnboardingAnswers
import com.omamoripet.shared.model.OnboardingConcern
import com.omamoripet.shared.model.OnboardingDeviceStyle
import com.omamoripet.shared.model.OnboardingHapticChoice
import com.omamoripet.shared.model.OnboardingValuePriority
import com.omamoripet.shared.model.PraiseSelector
import com.omamoripet.shared.model.PraiseTier
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** 選んでから次へ進むまで、選ばなかった側を薄める濃さ。薄い間も文字が 4.5:1 を保つ値（アート方針 §3）。 */
private const val UNSELECTED_DIM_ALPHA = 0.65f

/**
 * 質問のページ。載せるのは質問の見出しと選択肢だけ（補足や価値の説明は置かない）。
 * 選ぶと、その場で弾み・触覚・称賛を返し、余韻のあと自動で次へ進む。
 */
@Composable
internal fun ChoiceQuestionPage(
    title: String,
    options: List<String>,
    selectedIndex: Int?,
    praisePool: List<String>,
    praiseSelector: PraiseSelector,
    animationsEnabled: Boolean,
    onLockChange: (Boolean) -> Unit,
    onAnswered: (Int) -> Unit,
    onAdvance: () -> Unit
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var localSelected by remember(selectedIndex) { mutableStateOf(selectedIndex) }
    var praiseText by remember { mutableStateOf<String?>(null) }
    var interruptSignal by remember { mutableStateOf<CompletableDeferred<Unit>?>(null) }
    var isTransitioning by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            interruptSignal?.cancel()
            onLockChange(false)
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
                enabled = isTransitioning,
                onClick = { interruptSignal?.complete(Unit) }
            )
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
                .fillMaxWidth()
                .padding(top = 8.dp)
                .semantics {
                    heading()
                    traversalIndex = 0f
                }
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp)
                .semantics { traversalIndex = 2f }
        ) {
            options.forEachIndexed { index, optionText ->
                val isSelected = localSelected == index
                OnboardingChoiceCard(
                    text = optionText,
                    selected = isSelected,
                    enabled = true,
                    animationsEnabled = animationsEnabled,
                    modifier = Modifier.alpha(if (isTransitioning && !isSelected) UNSELECTED_DIM_ALPHA else 1f),
                    onClick = {
                        if (isTransitioning) return@OnboardingChoiceCard
                        isTransitioning = true
                        onLockChange(true)
                        localSelected = index
                        onAnswered(index)
                        performStandardHaptic(view, PraiseTier.MEDIUM)
                        praiseText = praisePool[praiseSelector.nextIndex(PraiseTier.MEDIUM, praisePool.size)]
                        val signal = CompletableDeferred<Unit>()
                        interruptSignal = signal
                        scope.launch {
                            // 反応（弾み・触覚・称賛）＋ 余韻（合計約1,000ms、タップで即割り込み可）
                            withTimeoutOrNull(1_000L) { signal.await() }
                            isTransitioning = false
                            onLockChange(false)
                            onAdvance()
                        }
                    }
                )
            }
        }

        // 「次へ」ボタンは置かず、称賛または案内のみを同位置に表示
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .semantics { traversalIndex = 3f }
        ) {
            AnimatedContent(
                targetState = praiseText,
                transitionSpec = {
                    if (animationsEnabled) {
                        fadeIn(tween(200)) togetherWith fadeOut(tween(150))
                    } else {
                        EnterTransition.None togetherWith ExitTransition.None
                    }
                },
                label = "choicePraise"
            ) { praise ->
                if (praise != null) {
                    Text(
                        text = praise,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
                    )
                } else {
                    Text(
                        text = stringResource(R.string.ob_select_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
internal fun MatchDeclarationPage(
    answers: OnboardingAnswers,
    isCurrentPage: Boolean,
    animationsEnabled: Boolean,
    onNext: () -> Unit
) {
    val (reflection, title, body) = resolveMatchStrings(answers)
    // 2つのお守り輪が左右から寄って重なる（合うことを伝える）
    var merged by remember(answers) { mutableStateOf(!animationsEnabled) }
    LaunchedEffect(isCurrentPage, answers, animationsEnabled) {
        if (!animationsEnabled) {
            merged = true
        } else if (isCurrentPage) {
            merged = false
            delay(200L)
            merged = true
        }
    }
    val ringOffset by animateDpAsState(
        targetValue = if (merged) 0.dp else 18.dp,
        animationSpec = if (animationsEnabled) tween(420, easing = FastOutSlowInEasing) else snap(),
        label = "matchRingMerge"
    )

    SequentialResultPage(
        paneLabel = title,
        topLine = reflection,
        title = title,
        body = body,
        isCurrentPage = isCurrentPage,
        animationsEnabled = animationsEnabled,
        visualContent = {
            Box(contentAlignment = Alignment.Center) {
                // ハートは心拍専用のため使わず、お守り輪の重なりで一致を表現
                Box(
                    modifier = Modifier
                        .offset { IntOffset(-ringOffset.roundToPx(), 0) }
                        .size(164.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                )
                Box(
                    modifier = Modifier
                        .offset { IntOffset(ringOffset.roundToPx(), 0) }
                        .size(136.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f))
                )
                OmamoriPetMobileAvatar(
                    state = OmamoriState.CALM,
                    description = null,
                    interactive = false,
                    size = 112.dp
                )
            }
        },
        onNext = onNext
    )
}

@Composable
private fun resolveMatchStrings(answers: OnboardingAnswers): Triple<String, String, String> {
    val isBothUndecided = answers.concern == OnboardingConcern.UNDECIDED &&
        answers.deviceStyle == OnboardingDeviceStyle.UNDECIDED
    val title = if (isBothUndecided) {
        stringResource(R.string.ob_p4_undecided_title)
    } else {
        stringResource(R.string.ob_p4_fit_title)
    }
    return when (answers.concern) {
        OnboardingConcern.CALM_DOWN -> when (answers.deviceStyle) {
            OnboardingDeviceStyle.HAS_WATCH -> Triple(
                stringResource(R.string.ob_p4_reflect_calm_watch),
                title,
                stringResource(R.string.ob_p4_body_calm_watch)
            )
            OnboardingDeviceStyle.PHONE_ONLY -> Triple(
                stringResource(R.string.ob_p4_reflect_calm_phone),
                title,
                stringResource(R.string.ob_p4_body_calm_phone)
            )
            OnboardingDeviceStyle.UNDECIDED -> Triple(
                stringResource(R.string.ob_p4_reflect_calm_undecided),
                title,
                stringResource(R.string.ob_p4_body_calm_undecided)
            )
        }
        OnboardingConcern.LEARN_BASELINE -> when (answers.deviceStyle) {
            OnboardingDeviceStyle.HAS_WATCH -> Triple(
                stringResource(R.string.ob_p4_reflect_learn_watch),
                title,
                stringResource(R.string.ob_p4_body_learn_watch)
            )
            OnboardingDeviceStyle.PHONE_ONLY -> Triple(
                stringResource(R.string.ob_p4_reflect_learn_phone),
                title,
                stringResource(R.string.ob_p4_body_learn_phone)
            )
            OnboardingDeviceStyle.UNDECIDED -> Triple(
                stringResource(R.string.ob_p4_reflect_learn_undecided),
                title,
                stringResource(R.string.ob_p4_body_learn_undecided)
            )
        }
        OnboardingConcern.UNDECIDED -> when (answers.deviceStyle) {
            OnboardingDeviceStyle.HAS_WATCH -> Triple(
                stringResource(R.string.ob_p4_reflect_open_watch),
                title,
                stringResource(R.string.ob_p4_body_open_watch)
            )
            OnboardingDeviceStyle.PHONE_ONLY -> Triple(
                stringResource(R.string.ob_p4_reflect_open_phone),
                title,
                stringResource(R.string.ob_p4_body_open_phone)
            )
            OnboardingDeviceStyle.UNDECIDED -> Triple(
                stringResource(R.string.ob_p4_reflect_open_undecided),
                title,
                stringResource(R.string.ob_p4_body_open_undecided)
            )
        }
    }
}

@Composable
internal fun ValuePage(
    priority: OnboardingValuePriority,
    isCurrentPage: Boolean,
    animationsEnabled: Boolean,
    onNext: () -> Unit
) {
    // 選んだ悩みに合う価値を1つだけ見せる（解決したいこと → その価値、の順）
    val title = stringResource(
        when (priority) {
            OnboardingValuePriority.FEELING_WEEK_FIRST -> R.string.ob_p6_week_title
            OnboardingValuePriority.WATCH_FILTER_FIRST -> R.string.ob_p6_watch_title
            OnboardingValuePriority.PHONE_BREATH_FIRST -> R.string.ob_p6_phone_title
        }
    )
    val body = stringResource(
        when (priority) {
            OnboardingValuePriority.FEELING_WEEK_FIRST -> R.string.ob_p6_week_body
            OnboardingValuePriority.WATCH_FILTER_FIRST -> R.string.ob_p6_watch_body
            OnboardingValuePriority.PHONE_BREATH_FIRST -> R.string.ob_p6_phone_body
        }
    )

    // 選択対象側の状態が一度だけ滑らかに切り替わる（違いを伝える）
    var highlighted by remember(priority) { mutableStateOf(!animationsEnabled) }
    LaunchedEffect(isCurrentPage, priority, animationsEnabled) {
        if (!animationsEnabled) {
            highlighted = true
        } else if (isCurrentPage) {
            highlighted = false
            delay(260L)
            highlighted = true
        }
    }

    StandardInfoPage(
        paneLabel = title,
        title = title,
        body = body,
        animationsEnabled = animationsEnabled,
        visualContent = {
            if (priority == OnboardingValuePriority.FEELING_WEEK_FIRST) {
                OnboardingWeekGlanceMock(
                    isCurrentPage = isCurrentPage,
                    animationsEnabled = animationsEnabled
                )
            } else if (priority == OnboardingValuePriority.WATCH_FILTER_FIRST) {
                val stillScale by animateFloatAsState(
                    targetValue = if (highlighted && animationsEnabled) 1.04f else 1f,
                    animationSpec = if (animationsEnabled) tween(360, easing = FastOutSlowInEasing) else snap(),
                    label = "valueStillScale"
                )
                val walkAlpha by animateFloatAsState(
                    targetValue = if (highlighted) 0.45f else 0.85f,
                    animationSpec = if (animationsEnabled) tween(360) else snap(),
                    label = "valueWalkAlpha"
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.alpha(walkAlpha)) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ),
                            shape = MaterialTheme.shapes.extraLarge,
                            modifier = Modifier.size(108.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_directions_walk_rounded),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(44.dp)
                                )
                            }
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            shape = CircleShape,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 6.dp, y = (-6).dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_notifications_paused_rounded),
                                contentDescription = null,
                                modifier = Modifier
                                    .padding(6.dp)
                                    .size(16.dp)
                            )
                        }
                    }
                    Box(modifier = Modifier.scale(stillScale)) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer
                            ),
                            shape = MaterialTheme.shapes.extraLarge,
                            modifier = Modifier.size(120.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_self_improvement_rounded),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(52.dp)
                                )
                            }
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shape = CircleShape,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .offset(x = 6.dp, y = 6.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_check_rounded),
                                contentDescription = null,
                                modifier = Modifier
                                    .padding(6.dp)
                                    .size(16.dp)
                            )
                        }
                    }
                }
            } else {
                val ringScale by animateFloatAsState(
                    targetValue = if (highlighted && animationsEnabled) 1.05f else 0.96f,
                    animationSpec = if (animationsEnabled) tween(480, easing = FastOutSlowInEasing) else snap(),
                    label = "valuePhoneRing"
                )
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(172.dp)
                            .scale(ringScale)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f))
                    )
                    OmamoriPetMobileAvatar(
                        state = OmamoriState.BREATHING,
                        description = null,
                        interactive = false,
                        size = 118.dp
                    )
                }
            }
        },
        onNext = onNext
    )
}

@Composable
internal fun HapticsResultPage(
    hapticChoice: OnboardingHapticChoice,
    isCurrentPage: Boolean,
    animationsEnabled: Boolean,
    onNext: () -> Unit
) {
    val title = when (hapticChoice) {
        OnboardingHapticChoice.WITH_HAPTICS -> stringResource(R.string.ob_p8_title_haptics)
        OnboardingHapticChoice.VISUAL_ONLY -> stringResource(R.string.ob_p8_title_visual)
        OnboardingHapticChoice.UNDECIDED -> stringResource(R.string.ob_p8_title_default)
    }
    val body = stringResource(R.string.ob_p8_body)
    val iconRes = if (hapticChoice == OnboardingHapticChoice.VISUAL_ONLY) {
        R.drawable.ic_visibility_rounded
    } else {
        R.drawable.ic_vibration_rounded
    }

    SequentialResultPage(
        paneLabel = title,
        topLine = null,
        title = title,
        body = body,
        isCurrentPage = isCurrentPage,
        animationsEnabled = animationsEnabled,
        visualContent = {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(164.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f))
                )
                OmamoriPetMobileAvatar(
                    state = OmamoriState.BREATHING,
                    description = null,
                    interactive = false,
                    size = 112.dp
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
                        painter = painterResource(iconRes),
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
