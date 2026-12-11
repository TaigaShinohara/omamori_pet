package com.omamoripet.wear.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.wear.compose.material3.MaterialTheme
import com.omamoripet.shared.model.Feeling
import com.omamoripet.shared.model.OmamoriState
import com.omamoripet.shared.model.PetBodyTone
import com.omamoripet.shared.model.PetBreathingEye
import com.omamoripet.shared.model.PetExpressionMode
import com.omamoripet.shared.model.PetEyePose
import com.omamoripet.shared.model.PetEyeScripts
import com.omamoripet.shared.model.PetEyeScripts.withDwellScale
import com.omamoripet.shared.model.PetHeartRateColor
import com.omamoripet.shared.model.PetPalette
import com.omamoripet.shared.model.PetVisualState
import com.omamoripet.shared.model.resolvePetVisualState
import com.omamoripet.wear.R
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * Wear OS 円形ディスプレイに最適化したお守りボットアイコン（後方互換オーバーロード）。
 */
@Composable
fun OmamoriPetWearAvatar(
    state: OmamoriState,
    petHeartRateColor: PetHeartRateColor? = null,
    isDataMissing: Boolean = (state == OmamoriState.RESTING),
    feeling: Feeling? = null,
    contentDescriptionText: String? = null,
    breathProgressProvider: () -> Float = { 0.5f },
    interactive: Boolean = true,
    size: Dp = 64.dp,
    modifier: Modifier = Modifier
) {
    OmamoriPetWearAvatar(
        visualState = resolvePetVisualState(
            state = state,
            petHeartRateColor = petHeartRateColor,
            isDataMissing = isDataMissing
        ),
        feeling = feeling,
        contentDescriptionText = contentDescriptionText,
        breathProgressProvider = breathProgressProvider,
        interactive = interactive,
        size = size,
        modifier = modifier
    )
}

/**
 * Wear OS 円形ディスプレイに最適化したお守りボットアイコン。
 * 顔色（[PetBodyTone]）とモード表情（[PetExpressionMode] / [Feeling]）を独立した2軸で表現する。
 * 目の姿勢・待ち時間・固有色は `:shared` の [PetEyeScripts] / [PetPalette] を正本とし、
 * Wear では電池のため保持時間を [PetEyeScripts.WEAR_DWELL_SCALE] 倍に伸ばす。
 */
@Composable
fun OmamoriPetWearAvatar(
    visualState: PetVisualState,
    feeling: Feeling? = null,
    contentDescriptionText: String? = null,
    breathProgressProvider: () -> Float = { 0.5f },
    interactive: Boolean = true,
    size: Dp = 64.dp,
    modifier: Modifier = Modifier
) {
    val animationsEnabled = LocalWearAnimationsEnabled.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val tapLabel = stringResource(R.string.avatar_tap_action)
    val isBreathingMode = visualState.mode == PetExpressionMode.BREATHING
    val activeFeeling = if (isBreathingMode) null else feeling

    var targetPose by remember { mutableStateOf(PetEyeScripts.DEFAULT_POSE) }
    var tapWinkTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(visualState, activeFeeling, animationsEnabled, tapWinkTrigger, lifecycleOwner) {
        if (!animationsEnabled) {
            targetPose = PetEyeScripts.staticPose(visualState, activeFeeling)
            return@LaunchedEffect
        }

        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (tapWinkTrigger > 0 && !isBreathingMode) {
                targetPose = PetEyeScripts.WINK_POSE
                delay(PetEyeScripts.WINK_HOLD_MS)
            }
            val loop = PetEyeScripts.loopFor(visualState, activeFeeling)
                .withDwellScale(PetEyeScripts.WEAR_DWELL_SCALE)
            if (loop.isEmpty()) return@repeatOnLifecycle
            while (true) {
                for (frame in loop) {
                    targetPose = frame.pose
                    delay(frame.holdMs)
                }
            }
        }
    }

    val effectiveTarget: PetEyePose = if (isBreathingMode) PetEyeScripts.BREATHING_REST_POSE else targetPose

    val eyeSpring = remember(animationsEnabled) {
        if (!animationsEnabled) {
            snap()
        } else {
            spring<Float>(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
        }
    }
    val blinkSpec = remember(animationsEnabled) {
        if (!animationsEnabled) {
            snap()
        } else {
            tween<Float>(160, easing = FastOutSlowInEasing)
        }
    }

    val gazeXState = animateFloatAsState(effectiveTarget.gazeX, animationSpec = eyeSpring, label = "wGazeX")
    val gazeYState = animateFloatAsState(effectiveTarget.gazeY, animationSpec = eyeSpring, label = "wGazeY")
    val leftHState = animateFloatAsState(effectiveTarget.leftHeightScale, animationSpec = blinkSpec, label = "wLeftH")
    val rightHState = animateFloatAsState(effectiveTarget.rightHeightScale, animationSpec = blinkSpec, label = "wRightH")
    val widthScaleState = animateFloatAsState(effectiveTarget.widthScale, animationSpec = eyeSpring, label = "wWidthScale")
    val cornerFactorState = animateFloatAsState(effectiveTarget.cornerFactor, animationSpec = eyeSpring, label = "wCorner")
    val leftRotState = animateFloatAsState(effectiveTarget.leftTiltDeg, animationSpec = eyeSpring, label = "wLeftRot")
    val rightRotState = animateFloatAsState(effectiveTarget.rightTiltDeg, animationSpec = eyeSpring, label = "wRightRot")

    val colorScheme = MaterialTheme.colorScheme
    val targetBodyColor = when (visualState.tone) {
        PetBodyTone.DATA_MISSING -> colorScheme.outline
        PetBodyTone.GREEN -> colorScheme.primary
        PetBodyTone.YELLOW -> Color(PetPalette.BODY_YELLOW_ARGB)
        PetBodyTone.RED -> Color(PetPalette.BODY_RED_ARGB)
        PetBodyTone.PURPLE -> Color(PetPalette.BODY_PURPLE_ARGB)
    }
    val bodyColorState = animateColorAsState(
        targetValue = targetBodyColor,
        animationSpec = if (animationsEnabled) MaterialTheme.motionScheme.defaultEffectsSpec() else snap(),
        label = "wBodyColor"
    )
    val eyeColor = Color.White
    val interactionSource = remember { MutableInteractionSource() }
    val canTap = interactive && !isBreathingMode && animationsEnabled
    val showOuterRing = activeFeeling == null &&
        visualState.mode == PetExpressionMode.ELEVATED &&
        (visualState.tone == PetBodyTone.RED || visualState.tone == PetBodyTone.PURPLE)

    val semanticsModifier = when {
        canTap -> Modifier
            .semantics {
                if (!contentDescriptionText.isNullOrBlank()) {
                    contentDescription = contentDescriptionText
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClickLabel = tapLabel,
                role = Role.Button,
                onClick = { tapWinkTrigger++ }
            )
        !contentDescriptionText.isNullOrBlank() -> Modifier.semantics { contentDescription = contentDescriptionText }
        else -> Modifier.clearAndSetSemantics {}
    }

    Spacer(
        modifier = modifier
            .size(size)
            .then(semanticsModifier)
            .drawWithCache {
                val outerRingStroke = Stroke(width = this.size.width * 0.03f)
                onDrawBehind {
                    val w = this.size.width
                    val cx = w / 2f
                    val cy = this.size.height / 2f

                    val breathProgress = if (isBreathingMode) breathProgressProvider().coerceIn(0f, 1f) else 0.5f

                    val gazeX: Float
                    val gazeY: Float
                    val leftH: Float
                    val rightH: Float
                    val widthScale: Float
                    val cornerFactor: Float
                    val leftEyeRot: Float
                    val rightEyeRot: Float
                    if (isBreathingMode) {
                        gazeX = 0f
                        gazeY = PetBreathingEye.gazeY(breathProgress)
                        leftH = PetBreathingEye.heightScale(breathProgress)
                        rightH = leftH
                        widthScale = PetBreathingEye.widthScale(breathProgress)
                        cornerFactor = PetBreathingEye.cornerFactor(breathProgress)
                        leftEyeRot = 0f
                        rightEyeRot = 0f
                    } else {
                        gazeX = gazeXState.value
                        gazeY = gazeYState.value
                        leftH = leftHState.value
                        rightH = rightHState.value
                        widthScale = widthScaleState.value
                        cornerFactor = cornerFactorState.value
                        leftEyeRot = leftRotState.value
                        rightEyeRot = rightRotState.value
                    }

                    val bodyColor = bodyColorState.value
                    val haloScale = if (!animationsEnabled) {
                        1f
                    } else if (isBreathingMode) {
                        PetBreathingEye.haloScale(breathProgress)
                    } else {
                        1.0f + 0.03f * abs(gazeY)
                    }

                    drawCircle(
                        color = bodyColor.copy(alpha = 0.22f),
                        radius = w * 0.46f * haloScale,
                        center = Offset(cx, cy)
                    )

                    if (showOuterRing) {
                        drawCircle(
                            color = bodyColor.copy(alpha = 0.55f),
                            radius = w * 0.41f,
                            center = Offset(cx, cy),
                            style = outerRingStroke
                        )
                    }

                    val bodyRadius = w * 0.36f *
                        (if (isBreathingMode && animationsEnabled) PetBreathingEye.bodyScale(breathProgress) else 1f)
                    drawCircle(
                        color = bodyColor,
                        radius = bodyRadius,
                        center = Offset(cx, cy)
                    )

                    val shiftX = gazeX * bodyRadius * 0.62f
                    val shiftY = gazeY * bodyRadius * 0.54f
                    val eyeGap = bodyRadius * 0.34f * (1f - abs(gazeX) * 0.22f)
                    val baseEyeW = bodyRadius * 0.21f * widthScale
                    val baseEyeH = bodyRadius * 0.44f

                    val leftPerspX = if (gazeX < 0f) 1f - abs(gazeX) * 0.36f else 1f
                    val rightPerspX = if (gazeX > 0f) 1f - abs(gazeX) * 0.36f else 1f
                    val leftScale = if (gazeX < 0f) 1f - abs(gazeX) * 0.14f else 1f
                    val rightScale = if (gazeX > 0f) 1f - abs(gazeX) * 0.14f else 1f

                    val tiltDegrees = gazeX * gazeY * -120f

                    val leftCenter = Offset(cx + shiftX - eyeGap, cy + shiftY)
                    val rightCenter = Offset(cx + shiftX + eyeGap, cy + shiftY)

                    rotate(degrees = tiltDegrees, pivot = Offset(cx + shiftX, cy + shiftY)) {
                        val lw = baseEyeW * leftPerspX * leftScale
                        val lh = (baseEyeH * leftH * leftScale).coerceAtLeast(w * 0.032f)
                        val lCorner = minOf(lw, lh) * cornerFactor
                        rotate(degrees = leftEyeRot, pivot = leftCenter) {
                            drawRoundRect(
                                color = eyeColor,
                                topLeft = Offset(leftCenter.x - lw / 2f, leftCenter.y - lh / 2f),
                                size = Size(lw, lh),
                                cornerRadius = CornerRadius(lCorner, lCorner)
                            )
                        }

                        val rw = baseEyeW * rightPerspX * rightScale
                        val rh = (baseEyeH * rightH * rightScale).coerceAtLeast(w * 0.032f)
                        val rCorner = minOf(rw, rh) * cornerFactor
                        rotate(degrees = rightEyeRot, pivot = rightCenter) {
                            drawRoundRect(
                                color = eyeColor,
                                topLeft = Offset(rightCenter.x - rw / 2f, rightCenter.y - rh / 2f),
                                size = Size(rw, rh),
                                cornerRadius = CornerRadius(rCorner, rCorner)
                            )
                        }
                    }
                }
            }
    )
}
