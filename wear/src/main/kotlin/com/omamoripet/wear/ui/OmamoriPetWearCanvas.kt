package com.omamoripet.wear.ui

import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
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
import androidx.compose.ui.graphics.drawscope.withTransform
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
import com.omamoripet.shared.model.PetBodyEase
import com.omamoripet.shared.model.PetBodyPose
import com.omamoripet.shared.model.PetBodyScripts
import com.omamoripet.shared.model.PetBodyTone
import com.omamoripet.shared.model.PetBreathingEye
import com.omamoripet.shared.model.PetExpressionMode
import com.omamoripet.shared.model.PetEyePose
import com.omamoripet.shared.model.PetEyeScripts
import com.omamoripet.shared.model.PetHeartRateColor
import com.omamoripet.shared.model.PetPalette
import com.omamoripet.shared.model.PetReaction
import com.omamoripet.shared.model.PetTapStreak
import com.omamoripet.shared.model.PetVisualState
import com.omamoripet.shared.model.resolvePetVisualState
import com.omamoripet.wear.R
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.random.Random

/**
 * Wear OS 円形ディスプレイに最適化したお守りボットアイコン（後方互換オーバーロード）。
 */
@Composable
fun OmamoriPetWearAvatar(
    state: OmamoriState,
    modifier: Modifier = Modifier,
    petHeartRateColor: PetHeartRateColor? = null,
    isDataMissing: Boolean = (state == OmamoriState.RESTING),
    feeling: Feeling? = null,
    contentDescriptionText: String? = null,
    breathProgressProvider: () -> Float = { 0.5f },
    interactive: Boolean = true,
    size: Dp = 64.dp,
    celebrateTrigger: Int = 0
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
        celebrateTrigger = celebrateTrigger,
        modifier = modifier
    )
}

/**
 * Wear OS 円形ディスプレイに最適化したお守りボットアイコン。
 * 顔色（[PetBodyTone]）とモード表情（[PetExpressionMode] / [Feeling]）を独立した2軸で表現する。
 * 目の姿勢・待ち時間・固有色は `:shared` の [PetEyeScripts] / [PetPalette] を正本とし、
 * 体の動きは [PetBodyScripts] を正本とする。
 * Wear では電池のため保持時間（目・体とも）を [PetEyeScripts.WEAR_DWELL_SCALE] 倍に伸ばす。
 * [celebrateTrigger] を増やすと深呼吸完了のよろこび（2 回の跳ね・笑顔の目）を 1 回起こす。
 * 深呼吸の時間（[inBreathingSession]）は心拍の色を引きずらず、体を青磁（secondary）にそろえる。
 * 既定は呼吸中の表情だけ。深呼吸の画面は、完了のよろこびまで true を渡す。
 */
@Composable
fun OmamoriPetWearAvatar(
    visualState: PetVisualState,
    modifier: Modifier = Modifier,
    feeling: Feeling? = null,
    contentDescriptionText: String? = null,
    breathProgressProvider: () -> Float = { 0.5f },
    interactive: Boolean = true,
    size: Dp = 64.dp,
    celebrateTrigger: Int = 0,
    inBreathingSession: Boolean = visualState.mode == PetExpressionMode.BREATHING
) {
    val animationsEnabled = LocalWearAnimationsEnabled.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val tapLabel = stringResource(R.string.avatar_tap_action)
    val isBreathingMode = visualState.mode == PetExpressionMode.BREATHING
    val activeFeeling = if (isBreathingMode) null else feeling

    var targetPose by remember { mutableStateOf(PetEyeScripts.DEFAULT_POSE) }
    var targetBody by remember { mutableStateOf(PetBodyPose.REST) }
    var bodyEase by remember { mutableStateOf(PetBodyEase.SLOW) }
    // 一度きりの反応の最中は視線の傾きを外し、揺れの上限を守る
    var reacting by remember { mutableStateOf(false) }

    // 一度きりの反応（タップ・深呼吸完了）。reactionId が増えるたびに目と体の台本が 1 回ずつ消費する
    var reaction by remember { mutableStateOf(PetReaction.TAP) }
    var reactionId by remember { mutableIntStateOf(0) }
    val tapStreak = remember { PetTapStreak() }
    val eyeHandledReaction = remember { intArrayOf(0) }
    val bodyHandledReaction = remember { intArrayOf(0) }
    val bodyScript = remember(visualState, activeFeeling) {
        PetBodyScripts.scriptFor(visualState, activeFeeling).withDwellScale(PetEyeScripts.WEAR_DWELL_SCALE)
    }

    LaunchedEffect(celebrateTrigger) {
        if (celebrateTrigger > 0) {
            reaction = PetReaction.CELEBRATE
            reactionId++
        }
    }

    LaunchedEffect(visualState, activeFeeling, animationsEnabled, reactionId, lifecycleOwner) {
        // 深呼吸中は反応を消費せずに保留し、深呼吸が明けてから再生する
        val pending = if (reactionId != eyeHandledReaction[0] && !isBreathingMode) reaction else null
        if (!isBreathingMode) eyeHandledReaction[0] = reactionId
        // 動きを減らす設定では体が動かないため、連続タップでもウインクだけは必ず返す
        val streakForEye = if (animationsEnabled) tapStreak.count else 1
        var oneShot = pending?.let { PetEyeScripts.reactionEye(it, streakForEye, isBreathingMode) }

        if (!animationsEnabled) {
            // 動きを減らす設定：ウインク・笑顔の目は即時に切り替えるだけ
            oneShot?.let {
                targetPose = it.pose
                delay(it.holdMs)
            }
            targetPose = PetEyeScripts.staticPose(visualState, activeFeeling)
            return@LaunchedEffect
        }

        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            oneShot?.let {
                targetPose = it.pose
                delay(it.holdMs)
                oneShot = null
            }
            val frames = PetEyeScripts.frames(
                visualState, activeFeeling, Random.Default, dwellScale = PetEyeScripts.WEAR_DWELL_SCALE
            )
            for (frame in frames) {
                targetPose = frame.pose
                delay(frame.holdMs)
            }
        }
    }

    LaunchedEffect(visualState, activeFeeling, animationsEnabled, reactionId, lifecycleOwner) {
        val pending = if (reactionId != bodyHandledReaction[0] && !isBreathingMode) reaction else null
        if (!isBreathingMode) bodyHandledReaction[0] = reactionId
        reacting = false
        if (!animationsEnabled || isBreathingMode) {
            targetBody = PetBodyPose.REST
            bodyEase = PetBodyEase.SLOW
            return@LaunchedEffect
        }
        var oneShot = pending?.let { PetBodyScripts.reaction(it, tapStreak.count, visualState.tone) }
        // 反応のあとは状態の導入（イライラの揺れなど）を繰り返さない
        var playIntro = oneShot == null
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            oneShot?.let { frames ->
                reacting = true
                for (frame in frames) {
                    bodyEase = frame.ease
                    targetBody = frame.pose
                    delay(frame.holdMs)
                }
                oneShot = null
                reacting = false
            }
            if (playIntro) {
                for (frame in bodyScript.intro) {
                    bodyEase = frame.ease
                    targetBody = frame.pose
                    delay(frame.holdMs)
                }
                playIntro = false
            }
            if (bodyScript.loop.isEmpty()) return@repeatOnLifecycle
            while (true) {
                for (frame in bodyScript.loop) {
                    bodyEase = frame.ease
                    targetBody = frame.pose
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

    // 体の動き（アート方針 1.8）。跳ねはタップと深呼吸完了の BOUNCY だけ
    val bodySpec: AnimationSpec<Float> = remember(animationsEnabled, bodyEase) {
        if (!animationsEnabled) {
            snap()
        } else {
            when (bodyEase) {
                PetBodyEase.SLOW -> spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessVeryLow)
                PetBodyEase.BRISK -> spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium)
                PetBodyEase.BOUNCY -> spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium)
            }
        }
    }
    val bodyOffsetXState = animateFloatAsState(targetBody.offsetX, animationSpec = bodySpec, label = "wBodyOffsetX")
    val bodyOffsetYState = animateFloatAsState(targetBody.offsetY, animationSpec = bodySpec, label = "wBodyOffsetY")
    val bodyTiltState = animateFloatAsState(targetBody.tiltDeg, animationSpec = bodySpec, label = "wBodyTilt")
    val bodyScaleXState = animateFloatAsState(targetBody.scaleX, animationSpec = bodySpec, label = "wBodyScaleX")
    val bodyScaleYState = animateFloatAsState(targetBody.scaleY, animationSpec = bodySpec, label = "wBodyScaleY")
    val bodyHaloState = animateFloatAsState(targetBody.haloScale, animationSpec = bodySpec, label = "wBodyHalo")
    // 視線の傾きの入り切りも体と同じばねで補間する（状態の切り替えで体が跳ばない）
    val gazeWeightState = animateFloatAsState(
        targetValue = if (bodyScript.followsGaze && !reacting && animationsEnabled) 1f else 0f,
        animationSpec = bodySpec,
        label = "wGazeWeight"
    )

    val colorScheme = MaterialTheme.colorScheme
    val targetBodyColor = if (inBreathingSession) {
        colorScheme.secondary
    } else {
        when (visualState.tone) {
            // Keep the original avatar palette independent of paper and action colors.
            PetBodyTone.DATA_MISSING -> Color(0xFF59699F)
            PetBodyTone.GREEN -> Color(PetPalette.BODY_GREEN_ARGB)
            PetBodyTone.YELLOW -> Color(PetPalette.BODY_YELLOW_ARGB)
            PetBodyTone.RED -> Color(PetPalette.BODY_RED_ARGB)
            PetBodyTone.PURPLE -> Color(PetPalette.BODY_PURPLE_ARGB)
        }
    }
    val bodyColorState = animateColorAsState(
        targetValue = targetBodyColor,
        animationSpec = if (animationsEnabled) MaterialTheme.motionScheme.defaultEffectsSpec() else snap(),
        label = "wBodyColor"
    )
    val eyeColor = Color.White
    val interactionSource = remember { MutableInteractionSource() }
    // 動きを減らす設定でもタップでき、目のウインクだけが即時に返る
    val canTap = interactive && !isBreathingMode
    val showOuterRing = !inBreathingSession && activeFeeling == null &&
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
                onClick = {
                    tapStreak.register(SystemClock.uptimeMillis())
                    reaction = PetReaction.TAP
                    reactionId++
                }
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
                        (1.0f + 0.03f * abs(gazeY)) * bodyHaloState.value
                    }

                    // 外周オーラと高めの輪は体が動いても中心に留まる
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

                    // 体の変換：移動・傾き（中心軸）・伸縮（底を軸）。動きを減らす設定では恒等変換
                    val bodyDx: Float
                    val bodyDy: Float
                    val bodyTilt: Float
                    val bodySx: Float
                    val bodySy: Float
                    if (!animationsEnabled) {
                        bodyDx = 0f; bodyDy = 0f; bodyTilt = 0f; bodySx = 1f; bodySy = 1f
                    } else if (isBreathingMode) {
                        bodyDx = 0f
                        bodyDy = PetBodyScripts.breathOffsetY(breathProgress) * w
                        bodyTilt = 0f; bodySx = 1f; bodySy = 1f
                    } else {
                        bodyDx = bodyOffsetXState.value * w
                        bodyDy = bodyOffsetYState.value * w
                        bodyTilt = PetBodyScripts.totalTiltDeg(bodyTiltState.value, gazeX, gazeWeightState.value)
                        bodySx = bodyScaleXState.value
                        bodySy = bodyScaleYState.value
                    }

                    withTransform({
                        translate(left = bodyDx, top = bodyDy)
                        rotate(degrees = bodyTilt, pivot = Offset(cx, cy))
                        scale(scaleX = bodySx, scaleY = bodySy, pivot = Offset(cx, cy + bodyRadius))
                    }) {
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
            }
    )
}
