package com.omamoripet.mobile.ui.screens

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.omamoripet.mobile.R
import com.omamoripet.mobile.ui.theme.LocalAnimationsEnabled
import com.omamoripet.shared.model.PraiseTier
import com.omamoripet.shared.model.WINDOW_DOTS_TRACK_WIDTH_DP
import com.omamoripet.shared.model.WINDOW_DOT_SIZE_DP
import com.omamoripet.shared.model.computeWindowDotLayout
import kotlinx.coroutines.delay

@Composable
fun OnboardingWindowDots(
    currentPage: Int,
    totalPages: Int,
    modifier: Modifier = Modifier
) {
    val layout = remember(currentPage, totalPages) {
        computeWindowDotLayout(currentPage = currentPage, totalPages = totalPages, maxVisibleDots = 5)
    }
    val isCompletedPage = currentPage >= totalPages - 1
    val animationsEnabled = LocalAnimationsEnabled.current
    val cs = MaterialTheme.colorScheme

    // 視覚専用の窓ドット（総数を読み上げず、見出し側の章名で現在地を伝える）。
    // 全ページ分のドットを 1 本の帯に並べ、窓がずれるページでは帯ごと横へ流す（止まって見えるページを作らない）。
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .clearAndSetSemantics {}
            .size(width = WINDOW_DOTS_TRACK_WIDTH_DP.dp, height = WINDOW_DOT_SIZE_DP.dp)
            .clipToBounds()
    ) {
        for (spec in layout) {
            key(spec.page) {
                val floatSpec = if (animationsEnabled) tween<Float>(240, easing = FastOutSlowInEasing) else snap()
                val x by animateFloatAsState(spec.xDp, floatSpec, label = "dotX")
                val width by animateFloatAsState(spec.widthDp, floatSpec, label = "dotW")
                val height by animateFloatAsState(spec.heightDp, floatSpec, label = "dotH")
                val alpha by animateFloatAsState(if (spec.visible) 1f else 0f, floatSpec, label = "dotA")
                val color by animateColorAsState(
                    targetValue = if (isCompletedPage || spec.active) cs.primary else cs.outlineVariant,
                    animationSpec = if (animationsEnabled) tween(240) else snap(),
                    label = "dotC"
                )
                Box(
                    modifier = Modifier
                        .offset { IntOffset(x.dp.roundToPx(), 0) }
                        .size(width = width.dp, height = height.dp)
                        .graphicsLayer { this.alpha = alpha }
                        .clip(CircleShape)
                        .background(color)
                )
            }
        }
    }
}

@Composable
fun OnboardingChoiceCard(
    text: String,
    selected: Boolean,
    enabled: Boolean,
    animationsEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = if (selected && animationsEnabled) 1.02f else 1f,
        animationSpec = if (animationsEnabled) {
            spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium)
        } else {
            snap()
        },
        label = "choiceBounce"
    )
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = if (animationsEnabled) tween(220) else snap(),
        label = "choiceBg"
    )
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val border = if (selected) {
        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    }

    OutlinedCard(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.outlinedCardColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        border = border,
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .defaultMinSize(minHeight = 64.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                Icon(
                    painter = painterResource(R.drawable.ic_check_circle_outline_rounded),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
internal fun SmallBounceButton(
    text: String,
    animationsEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && animationsEnabled) 0.97f else 1f,
        animationSpec = if (animationsEnabled) tween(140) else snap(),
        label = "smallBtnScale"
    )
    Button(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .padding(top = 16.dp, bottom = 8.dp)
            .defaultMinSize(minHeight = 52.dp)
    ) {
        Text(text)
    }
}

@Composable
internal fun StandardInfoPage(
    paneLabel: String,
    title: String,
    body: String,
    animationsEnabled: Boolean,
    visualContent: @Composable () -> Unit,
    onNext: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onNext
            )
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp)
            .semantics {
                isTraversalGroup = true
                paneTitle = paneLabel
            }
    ) {
        Spacer(Modifier.height(8.dp))

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 200.dp)
                .semantics { traversalIndex = 2f }
        ) {
            visualContent()
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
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

        SmallBounceButton(
            text = stringResource(R.string.ob_next),
            animationsEnabled = animationsEnabled,
            onClick = onNext,
            modifier = Modifier.semantics { traversalIndex = 3f }
        )
    }
}

@Composable
internal fun SequentialResultPage(
    paneLabel: String,
    topLine: String?,
    title: String,
    body: String,
    isCurrentPage: Boolean,
    animationsEnabled: Boolean,
    visualContent: @Composable () -> Unit,
    onNext: () -> Unit
) {
    // 結果ページの順次入場：見出し/映し返し → 主役図形 → 補足・宣言（各160msずらし、Reduced Motion時も順序保持）
    var stage by remember { mutableIntStateOf(0) }
    LaunchedEffect(isCurrentPage, paneLabel) {
        if (isCurrentPage) {
            stage = 1
            delay(160L)
            stage = 2
            delay(160L)
            stage = 3
        }
    }

    val stage1Alpha by animateFloatAsState(
        targetValue = if (stage >= 1) 1f else 0f,
        animationSpec = if (animationsEnabled) tween(220) else snap(),
        label = "resStage1"
    )
    val stage2Alpha by animateFloatAsState(
        targetValue = if (stage >= 2) 1f else 0f,
        animationSpec = if (animationsEnabled) tween(220) else snap(),
        label = "resStage2"
    )
    val stage3Alpha by animateFloatAsState(
        targetValue = if (stage >= 3) 1f else 0f,
        animationSpec = if (animationsEnabled) tween(220) else snap(),
        label = "resStage3"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onNext
            )
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp)
            .semantics {
                isTraversalGroup = true
                paneTitle = paneLabel
            }
    ) {
        if (topLine != null) {
            Text(
                text = topLine,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(top = 8.dp)
                    .alpha(stage1Alpha)
                    .semantics { traversalIndex = 0f }
            )
        } else {
            Spacer(Modifier.height(8.dp))
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .defaultMinSize(minHeight = 190.dp)
                .alpha(stage2Alpha)
                .semantics { traversalIndex = 2f }
        ) {
            visualContent()
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (topLine != null) stage3Alpha else stage1Alpha)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall.copy(lineBreak = LineBreak.Heading),
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics {
                    heading()
                    traversalIndex = if (topLine != null) 0.5f else 0f
                }
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyLarge.copy(lineBreak = LineBreak.Heading),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .alpha(stage3Alpha)
                    .semantics { traversalIndex = 1f }
            )
        }

        SmallBounceButton(
            text = stringResource(R.string.ob_next),
            animationsEnabled = animationsEnabled,
            onClick = onNext,
            modifier = Modifier.semantics { traversalIndex = 3f }
        )
    }
}

internal fun performStandardHaptic(view: View, tier: PraiseTier) {
    val constant = when (tier) {
        PraiseTier.SMALL -> HapticFeedbackConstants.CLOCK_TICK
        PraiseTier.MEDIUM, PraiseTier.LARGE -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.KEYBOARD_TAP
            }
        }
    }
    view.performHapticFeedback(constant)
}
