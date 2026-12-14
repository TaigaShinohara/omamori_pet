package com.omamoripet.mobile.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.omamoripet.mobile.R
import com.omamoripet.shared.model.Feeling
import kotlinx.coroutines.delay
import java.time.DayOfWeek

/** ステップ 1〜3 で、ホームのどこを見ればよいかを示す。 */
internal enum class OnboardingMockFocus { PET, BREATH, FEELINGS }

/** 見本の中で、いまの主役でない部分の濃さ。 */
private const val MOCK_DIM_ALPHA = 0.32f

/** 見本の動きは、ページの入場（順番に現れる演出）が落ち着いてから始める。 */
private const val MOCK_START_DELAY_MS = 420L

/**
 * ホーム「いま」を簡略化した見本。
 *
 * 実際の画面と同じ並び（主役カード：ペットと状態 → 深呼吸ボタン、その下に気持ちの顔）を保ち、
 * ステップ 1〜3 では構図を変えずに [focus] の部分だけを明るくして、1回だけ動かす。
 * - PET：ペットの周りに輪が現れる（ここを見る、という注意の誘導）
 * - BREATH：ボタンが一度押され、ペットが落ち着いた姿に変わる（押す → 落ち着く、のつながり）
 * - FEELINGS：「いい感じ」の顔に淡い丸が付き、小さく弾む（1タップで残った状態）
 *
 * 文字は見出しと本文が伝えるため、見本は装飾として読み上げから外す。
 */
@Composable
internal fun OnboardingHomeMock(
    focus: OnboardingMockFocus,
    isCurrentPage: Boolean,
    animationsEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    // false = 動く前、true = 動いたあと。動きを切っているときは最初から結果を見せる
    var played by remember(focus) { mutableStateOf(!animationsEnabled) }
    val pressScale = remember { Animatable(1f) }
    val faceScale = remember { Animatable(1f) }

    LaunchedEffect(isCurrentPage, focus, animationsEnabled) {
        if (!animationsEnabled) {
            played = true
            pressScale.snapTo(1f)
            faceScale.snapTo(1f)
            return@LaunchedEffect
        }
        if (!isCurrentPage) return@LaunchedEffect
        played = false
        delay(MOCK_START_DELAY_MS)
        when (focus) {
            OnboardingMockFocus.PET -> played = true
            OnboardingMockFocus.BREATH -> {
                pressScale.animateTo(0.94f, tween(120, easing = FastOutSlowInEasing))
                pressScale.animateTo(1f, tween(200, easing = FastOutSlowInEasing))
                played = true
            }
            OnboardingMockFocus.FEELINGS -> {
                played = true
                faceScale.animateTo(1.18f, tween(160, easing = FastOutSlowInEasing))
                faceScale.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
            }
        }
    }

    val ringAlpha by animateFloatAsState(
        targetValue = if (focus == OnboardingMockFocus.PET && played) 1f else 0f,
        animationSpec = if (animationsEnabled) tween(320) else snap(),
        label = "mockPetRing"
    )
    val recordedAlpha by animateFloatAsState(
        targetValue = if (focus == OnboardingMockFocus.FEELINGS && played) 1f else 0f,
        animationSpec = if (animationsEnabled) tween(240) else snap(),
        label = "mockFaceRecorded"
    )
    val petRes = when (focus) {
        OnboardingMockFocus.PET -> R.drawable.pet_strain_yellow
        OnboardingMockFocus.BREATH -> if (played) R.drawable.pet_calm else R.drawable.pet_strain_yellow
        OnboardingMockFocus.FEELINGS -> R.drawable.pet_calm
    }
    val petRowAlpha = if (focus == OnboardingMockFocus.FEELINGS) MOCK_DIM_ALPHA else 1f
    val buttonAlpha = if (focus == OnboardingMockFocus.BREATH) 1f else MOCK_DIM_ALPHA
    val facesAlpha = if (focus == OnboardingMockFocus.FEELINGS) 1f else MOCK_DIM_ALPHA

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth(0.84f)
            .clearAndSetSemantics { }
    ) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = cs.primaryContainer,
                contentColor = cs.onPrimaryContainer
            ),
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = petRowAlpha }
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(84.dp)) {
                        Box(
                            modifier = Modifier
                                .size(84.dp)
                                .graphicsLayer { alpha = ringAlpha }
                                .border(2.dp, cs.primary, CircleShape)
                        )
                        Crossfade(
                            targetState = petRes,
                            animationSpec = if (animationsEnabled) tween(420) else snap(),
                            label = "mockPet"
                        ) { res ->
                            Image(
                                painter = painterResource(res),
                                contentDescription = null,
                                modifier = Modifier.size(72.dp)
                            )
                        }
                    }
                    MockTextBar(fraction = 0.46f, height = 12.dp, color = cs.onPrimaryContainer.copy(alpha = 0.42f))
                    MockTextBar(fraction = 0.32f, height = 8.dp, color = cs.onPrimaryContainer.copy(alpha = 0.26f))
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            alpha = buttonAlpha
                            scaleX = pressScale.value
                            scaleY = pressScale.value
                        }
                        .height(40.dp)
                        .clip(CircleShape)
                        .background(cs.primary)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_spa_rounded),
                        contentDescription = null,
                        tint = cs.onPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .width(72.dp)
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(cs.onPrimary.copy(alpha = 0.7f))
                    )
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerLow),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp)
                    .graphicsLayer { alpha = facesAlpha }
            ) {
                Feeling.entries.forEach { feeling ->
                    val isRecordTarget = feeling == Feeling.GOOD
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(42.dp)
                            .graphicsLayer {
                                if (isRecordTarget) {
                                    scaleX = faceScale.value
                                    scaleY = faceScale.value
                                }
                            }
                            .background(
                                color = if (isRecordTarget) {
                                    cs.onSurface.copy(alpha = 0.14f * recordedAlpha)
                                } else {
                                    Color.Transparent
                                },
                                shape = CircleShape
                            )
                    ) {
                        Image(
                            painter = painterResource(feeling.faceRes),
                            contentDescription = null,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MockTextBar(fraction: Float, height: Dp, color: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth(fraction)
            .height(height)
            .clip(CircleShape)
            .background(color)
    )
}

/** 1週間の見本：残した気持ちの顔（空の日は小さな点）と、深呼吸した日の葉。 */
private val MockWeekFaces: List<Feeling?> = listOf(
    Feeling.GOOD, null, Feeling.ANXIOUS, Feeling.GOOD, Feeling.LOW, null, Feeling.GOOD
)
private val MockWeekBreaths: List<Boolean> = listOf(true, false, true, false, true, false, true)

/**
 * きろくの「この7日」を簡略化した見本。点数は出さず、気持ちの顔と深呼吸の葉を曜日ごとに並べる。
 * 入場時に左の曜日から1日ずつ現れる（7日分が積み重なって流れになる、という内容を伝える）。
 * 動きを切っているときは最初から全部を見せる。読み上げは見出しと本文に任せる。
 */
@Composable
internal fun OnboardingWeekGlanceMock(
    isCurrentPage: Boolean,
    animationsEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val dayCount = MockWeekFaces.size
    var revealed by remember { mutableIntStateOf(if (animationsEnabled) 0 else dayCount) }

    LaunchedEffect(isCurrentPage, animationsEnabled) {
        if (!animationsEnabled) {
            revealed = dayCount
            return@LaunchedEffect
        }
        if (!isCurrentPage) return@LaunchedEffect
        revealed = 0
        delay(MOCK_START_DELAY_MS - 160L)
        for (i in 1..dayCount) {
            revealed = i
            delay(90L)
        }
    }

    val platformLocale = LocalLocale.current.platformLocale
    // 月曜はじまりの固定の1週間（見本なので日付に左右されない）。右端を「今日」として強調する
    val days = (0 until dayCount).map { DayOfWeek.MONDAY.plus(it.toLong()) }

    Card(
        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerLow),
        shape = MaterialTheme.shapes.extraLarge,
        modifier = modifier
            .fillMaxWidth(0.9f)
            .clearAndSetSemantics { }
    ) {
        BoxWithConstraints {
            // 横の余白 12dp ずつを除いた幅を 7 列で分ける
            val dayLabels = fittingWeekdayLabels(days, platformLocale, (maxWidth - 24.dp) / dayCount)
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 18.dp)
            ) {
                for (i in 0 until dayCount) {
                    val isToday = i == dayCount - 1
                    val dayAlpha by animateFloatAsState(
                        targetValue = if (revealed > i) 1f else 0f,
                        animationSpec = if (animationsEnabled) tween(220) else snap(),
                        label = "mockWeekDay$i"
                    )
                    val dayScale by animateFloatAsState(
                        targetValue = if (revealed > i) 1f else 0.7f,
                        animationSpec = if (animationsEnabled) tween(260, easing = FastOutSlowInEasing) else snap(),
                        label = "mockWeekScale$i"
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = dayLabels[i],
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal
                            ),
                            color = if (isToday) cs.primary else cs.onSurfaceVariant,
                            maxLines = 1
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .graphicsLayer {
                                    alpha = dayAlpha
                                    scaleX = dayScale
                                    scaleY = dayScale
                                }
                        ) {
                            val face = MockWeekFaces[i]
                            if (face != null) {
                                Image(
                                    painter = painterResource(face.faceRes),
                                    contentDescription = null,
                                    modifier = Modifier.size(32.dp)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(cs.outlineVariant)
                                )
                            }
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(16.dp)
                                .graphicsLayer { alpha = dayAlpha }
                        ) {
                            if (MockWeekBreaths[i]) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_spa_rounded),
                                    contentDescription = null,
                                    tint = cs.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
