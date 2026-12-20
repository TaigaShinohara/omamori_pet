package com.omamoripet.mobile.ui.components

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
import androidx.compose.material3.MaterialTheme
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
import com.omamoripet.mobile.R
import com.omamoripet.mobile.ui.theme.LocalAnimationsEnabled
import com.omamoripet.mobile.ui.theme.OmamoriMotion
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
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.random.Random

/**
 * 角丸スクエア／カプセル型の目が立体球面上で穏やかに動くお守りボットアイコン。
 * 体の色は [PetVisualState.tone]（緑 / 黄 / 赤 / 紫、未装着・データ欠損時のみグレー）で決まる。
 * ただし深呼吸の時間（[inBreathingSession]）は心拍の色を引きずらず、青磁（secondary）にそろえる。
 * 表情は [PetVisualState.mode] と [feeling] に沿って描画する。
 * 目の姿勢・待ち時間・体の動き・固有色の数値は `:shared` の [PetEyeScripts] / [PetBodyScripts] /
 * [PetPalette] が正本で、この Composable は描画とアニメーション駆動だけを持つ。
 * [celebrateTrigger] を増やすと深呼吸完了のよろこび（2 回の跳ね・笑顔の目）を 1 回起こす。
 * 気分記録中（[feeling] != null）も体の健康色は維持される。
 * [inBreathingSession] の既定は呼吸中の表情だけ。深呼吸の画面は、完了のよろこびまで true を渡す。
 */
@Composable
fun OmamoriPetMobileAvatar(
    visualState: PetVisualState,
    modifier: Modifier = Modifier,
    feeling: Feeling? = null,
    description: String? = null,
    breathFractionProvider: () -> Float = { 0.5f },
    interactive: Boolean = true,
    size: Dp = 112.dp,
    celebrateTrigger: Int = 0,
    inBreathingSession: Boolean = visualState.mode == PetExpressionMode.BREATHING,
    onTapReaction: () -> Unit = {}
) {
    val animationsEnabled = LocalAnimationsEnabled.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val tapLabel = stringResource(R.string.avatar_tap_action)
    val isBreathing = visualState.mode == PetExpressionMode.BREATHING
    val activeFeeling = if (isBreathing) null else feeling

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
    val bodyScript = remember(visualState, activeFeeling) { PetBodyScripts.scriptFor(visualState, activeFeeling) }

    LaunchedEffect(celebrateTrigger) {
        if (celebrateTrigger > 0) {
            reaction = PetReaction.CELEBRATE
            reactionId++
        }
    }

    LaunchedEffect(visualState, activeFeeling, animationsEnabled, reactionId, lifecycleOwner) {
        // 深呼吸中は反応を消費せずに保留し、深呼吸が明けてから再生する
        val pending = if (reactionId != eyeHandledReaction[0] && !isBreathing) reaction else null
        if (!isBreathing) eyeHandledReaction[0] = reactionId
        // 動きを減らす設定では体が動かないため、連続タップでもウインクだけは必ず返す
        val streakForEye = if (animationsEnabled) tapStreak.count else 1
        var oneShot = pending?.let { PetEyeScripts.reactionEye(it, streakForEye, isBreathing) }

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
            for (frame in PetEyeScripts.frames(visualState, activeFeeling, Random.Default)) {
                targetPose = frame.pose
                delay(frame.holdMs)
            }
        }
    }

    LaunchedEffect(visualState, activeFeeling, animationsEnabled, reactionId, lifecycleOwner) {
        val pending = if (reactionId != bodyHandledReaction[0] && !isBreathing) reaction else null
        if (!isBreathing) bodyHandledReaction[0] = reactionId
        reacting = false
        if (!animationsEnabled || isBreathing) {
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

    val effectiveTarget: PetEyePose = if (isBreathing) PetEyeScripts.BREATHING_REST_POSE else targetPose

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

    // Draw フェーズでのみ .value を読み取り、アニメーション中の毎フレーム Recomposition を防ぐ
    val gazeXState = animateFloatAsState(effectiveTarget.gazeX, animationSpec = eyeSpring, label = "gazeX")
    val gazeYState = animateFloatAsState(effectiveTarget.gazeY, animationSpec = eyeSpring, label = "gazeY")
    val leftHState = animateFloatAsState(effectiveTarget.leftHeightScale, animationSpec = blinkSpec, label = "leftH")
    val rightHState = animateFloatAsState(effectiveTarget.rightHeightScale, animationSpec = blinkSpec, label = "rightH")
    val widthScaleState = animateFloatAsState(effectiveTarget.widthScale, animationSpec = eyeSpring, label = "widthScale")
    val cornerFactorState = animateFloatAsState(effectiveTarget.cornerFactor, animationSpec = eyeSpring, label = "corner")
    val leftTiltState = animateFloatAsState(effectiveTarget.leftTiltDeg, animationSpec = eyeSpring, label = "leftTilt")
    val rightTiltState = animateFloatAsState(effectiveTarget.rightTiltDeg, animationSpec = eyeSpring, label = "rightTilt")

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
    val bodyOffsetXState = animateFloatAsState(targetBody.offsetX, animationSpec = bodySpec, label = "bodyOffsetX")
    val bodyOffsetYState = animateFloatAsState(targetBody.offsetY, animationSpec = bodySpec, label = "bodyOffsetY")
    val bodyTiltState = animateFloatAsState(targetBody.tiltDeg, animationSpec = bodySpec, label = "bodyTilt")
    val bodyScaleXState = animateFloatAsState(targetBody.scaleX, animationSpec = bodySpec, label = "bodyScaleX")
    val bodyScaleYState = animateFloatAsState(targetBody.scaleY, animationSpec = bodySpec, label = "bodyScaleY")
    val bodyHaloState = animateFloatAsState(targetBody.haloScale, animationSpec = bodySpec, label = "bodyHalo")
    // 視線の傾きの入り切りも体と同じばねで補間する（状態の切り替えで体が跳ばない）
    val gazeWeightState = animateFloatAsState(
        targetValue = if (bodyScript.followsGaze && !reacting && animationsEnabled) 1f else 0f,
        animationSpec = bodySpec,
        label = "gazeWeight"
    )

    val cs = MaterialTheme.colorScheme
    val targetBodyColor = if (inBreathingSession) {
        cs.secondary
    } else {
        when (visualState.tone) {
            PetBodyTone.DATA_MISSING -> cs.outline
            PetBodyTone.GREEN -> cs.primary
            PetBodyTone.YELLOW -> Color(PetPalette.BODY_YELLOW_ARGB)
            PetBodyTone.RED -> Color(PetPalette.BODY_RED_ARGB)
            PetBodyTone.PURPLE -> Color(PetPalette.BODY_PURPLE_ARGB)
        }
    }
    val bodyColorState = animateColorAsState(
        targetValue = targetBodyColor,
        animationSpec = if (animationsEnabled) OmamoriMotion.effectsDefault() else snap(),
        label = "bodyColor"
    )
    val eyeColor = Color.White
    val interactionSource = remember { MutableInteractionSource() }
    // 動きを減らす設定でもタップでき、目のウインクだけが即時に返る
    val canTap = interactive && !isBreathing
    val showElevatedRing = !inBreathingSession && activeFeeling == null &&
        visualState.mode == PetExpressionMode.ELEVATED &&
        (visualState.tone == PetBodyTone.RED || visualState.tone == PetBodyTone.PURPLE)

    val semanticsModifier = when {
        canTap -> Modifier
            .semantics {
                if (!description.isNullOrBlank()) {
                    contentDescription = description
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
                    onTapReaction()
                }
            )
        !description.isNullOrBlank() -> Modifier.semantics { contentDescription = description }
        else -> Modifier.clearAndSetSemantics {}
    }

    Spacer(
        modifier = modifier
            .size(size)
            .then(semanticsModifier)
            .drawWithCache {
                val elevatedRingStroke = Stroke(width = this.size.width * 0.024f)
                onDrawBehind {
                    val w = this.size.width
                    val cx = w / 2f
                    val cy = this.size.height / 2f

                    val breathFraction = if (isBreathing) breathFractionProvider().coerceIn(0f, 1f) else 0.5f

                    val gazeX: Float
                    val gazeY: Float
                    val leftH: Float
                    val rightH: Float
                    val widthScale: Float
                    val cornerFactor: Float
                    val leftTilt: Float
                    val rightTilt: Float
                    if (isBreathing) {
                        gazeX = 0f
                        gazeY = PetBreathingEye.gazeY(breathFraction)
                        leftH = PetBreathingEye.heightScale(breathFraction)
                        rightH = leftH
                        widthScale = PetBreathingEye.widthScale(breathFraction)
                        cornerFactor = PetBreathingEye.cornerFactor(breathFraction)
                        leftTilt = 0f
                        rightTilt = 0f
                    } else {
                        gazeX = gazeXState.value
                        gazeY = gazeYState.value
                        leftH = leftHState.value
                        rightH = rightHState.value
                        widthScale = widthScaleState.value
                        cornerFactor = cornerFactorState.value
                        leftTilt = leftTiltState.value
                        rightTilt = rightTiltState.value
                    }

                    val bodyColor = bodyColorState.value
                    val haloScale = if (!animationsEnabled) {
                        1f
                    } else if (isBreathing) {
                        PetBreathingEye.haloScale(breathFraction)
                    } else {
                        (1.0f + 0.03f * abs(gazeY)) * bodyHaloState.value
                    }

                    // 穏やかな外周オーラ（体が動いても中心に留まる）
                    drawCircle(
                        color = bodyColor.copy(alpha = 0.20f),
                        radius = w * 0.46f * haloScale,
                        center = Offset(cx, cy)
                    )

                    // シンプルな球体シルエット
                    val bodyRadius = w * 0.36f *
                        (if (isBreathing && animationsEnabled) PetBreathingEye.bodyScale(breathFraction) else 1f)

                    if (showElevatedRing) {
                        drawCircle(
                            color = bodyColor.copy(alpha = 0.55f),
                            radius = bodyRadius * 1.15f,
                            center = Offset(cx, cy),
                            style = elevatedRingStroke
                        )
                    }

                    // 体の変換：移動・傾き（中心軸）・伸縮（底を軸）。動きを減らす設定では恒等変換
                    val bodyDx: Float
                    val bodyDy: Float
                    val bodyTilt: Float
                    val bodySx: Float
                    val bodySy: Float
                    if (!animationsEnabled) {
                        bodyDx = 0f; bodyDy = 0f; bodyTilt = 0f; bodySx = 1f; bodySy = 1f
                    } else if (isBreathing) {
                        bodyDx = 0f
                        bodyDy = PetBodyScripts.breathOffsetY(breathFraction) * w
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

                        // 立体球面上の目の配置と透視縮小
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
                            val lh = (baseEyeH * leftH * leftScale).coerceAtLeast(w * 0.028f)
                            val lCorner = minOf(lw, lh) * cornerFactor
                            rotate(degrees = leftTilt, pivot = leftCenter) {
                                drawRoundRect(
                                    color = eyeColor,
                                    topLeft = Offset(leftCenter.x - lw / 2f, leftCenter.y - lh / 2f),
                                    size = Size(lw, lh),
                                    cornerRadius = CornerRadius(lCorner, lCorner)
                                )
                            }

                            val rw = baseEyeW * rightPerspX * rightScale
                            val rh = (baseEyeH * rightH * rightScale).coerceAtLeast(w * 0.028f)
                            val rCorner = minOf(rw, rh) * cornerFactor
                            rotate(degrees = rightTilt, pivot = rightCenter) {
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

/**
 * 既存の [OmamoriState] ベース呼び出し元（オンボーディング等）向けの後方互換オーバーロード。
 */
@Composable
fun OmamoriPetMobileAvatar(
    state: OmamoriState,
    modifier: Modifier = Modifier,
    description: String? = null,
    breathFractionProvider: () -> Float = { 0.5f },
    interactive: Boolean = true,
    size: Dp = 112.dp,
    petHeartRateColor: PetHeartRateColor? = null,
    isDataMissing: Boolean = (state == OmamoriState.RESTING),
    feeling: Feeling? = null,
    celebrateTrigger: Int = 0
) {
    OmamoriPetMobileAvatar(
        visualState = resolvePetVisualState(
            state = state,
            petHeartRateColor = petHeartRateColor,
            isDataMissing = isDataMissing
        ),
        feeling = feeling,
        description = description,
        breathFractionProvider = breathFractionProvider,
        interactive = interactive,
        size = size,
        celebrateTrigger = celebrateTrigger,
        modifier = modifier
    )
}
