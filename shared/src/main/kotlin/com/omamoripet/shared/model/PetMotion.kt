package com.omamoripet.shared.model

import kotlin.math.abs
import kotlin.random.Random

/**
 * お守りペットの目の姿勢。Mobile と Wear の描画はこの値だけを読み、数値を持たない。
 *
 * - [gazeX] / [gazeY]：視線（-1..1、体の半径に対する割合）
 * - [leftHeightScale] / [rightHeightScale]：目の高さ（1 = 開いた状態、0.1 前後 = 閉じた状態）
 * - [widthScale]：目の横幅
 * - [cornerFactor]：角丸の強さ（0.5 で完全なカプセル）
 * - [leftTiltDeg] / [rightTiltDeg]：各目の傾き（度）
 */
data class PetEyePose(
    val gazeX: Float,
    val gazeY: Float,
    val leftHeightScale: Float,
    val rightHeightScale: Float,
    val widthScale: Float,
    val cornerFactor: Float,
    val leftTiltDeg: Float = 0f,
    val rightTiltDeg: Float = 0f
)

/** 目の姿勢と、その姿勢を保つ時間（ms）。 */
data class PetEyeKeyframe(
    val pose: PetEyePose,
    val holdMs: Long
)

/**
 * ペットの目の動きの正本。表情（[PetExpressionMode] / [PetBodyTone] / [Feeling]）ごとの
 * ループ用キーフレームと、動きを減らす設定時の静止姿勢を 1 か所で定義する。
 *
 * Wear は電池のため、まばたき以外の保持時間を [WEAR_DWELL_SCALE] 倍に伸ばして使う。
 */
object PetEyeScripts {
    /** まばたき判定の上限。これ以下の保持時間は [withDwellScale] で伸ばさない。 */
    const val BLINK_MAX_HOLD_MS = 400L

    /** Wear OS での保持時間の倍率（まばたきを除く）。 */
    const val WEAR_DWELL_SCALE = 1.4f

    /** 起動直後・デフォルトの姿勢（おだやか、右上を見る）。 */
    val DEFAULT_POSE = PetEyePose(0.34f, -0.24f, 1f, 1f, 1f, 0.42f)

    /** タップ反応の片目ウインク。 */
    val WINK_POSE = PetEyePose(0.18f, -0.10f, 1.05f, 0.20f, 1.05f, 0.48f)
    const val WINK_HOLD_MS = 360L

    /** 深呼吸中にアニメーション状態が落ち着く先（描画は [PetBreathingEye] の補間を使う）。 */
    val BREATHING_REST_POSE = PetEyePose(0f, 0.01f, 0.67f, 0.67f, 1.11f, 0.44f)

    /** 深呼吸を終えたときの笑顔の目（細めて外側を持ち上げる。形は角丸四角のまま）。 */
    val SMILE_POSE = PetEyePose(0.00f, -0.08f, 0.34f, 0.34f, 1.18f, 0.50f, leftTiltDeg = 14f, rightTiltDeg = -14f)

    /** まばたきの間隔（ms）。この範囲で毎回ばらつかせる。 */
    const val BLINK_GAP_MIN_MS = 2_000L
    const val BLINK_GAP_MAX_MS = 5_000L

    /** まばたき 1 回の閉じている時間と、2 回連続のときの間の開き時間（ms）。 */
    const val BLINK_MS = 140L
    const val DOUBLE_BLINK_OPEN_MS = 110L

    /** まばたきが 2 回連続になる確率。 */
    const val DOUBLE_BLINK_CHANCE = 0.25f

    /**
     * おだやか（CALM）の視線の巡り。まばたきは含めず、[calmFrames] が不規則な間隔で差し込む。
     * 4 つ目は片目をつむるいたずらっぽい視線。
     */
    val CALM_LOOKS: List<PetEyeKeyframe> = listOf(
        PetEyePose(0.34f, -0.24f, 1.00f, 1.00f, 1.00f, 0.42f) hold 2100L,
        PetEyePose(0.00f, -0.04f, 1.00f, 1.00f, 1.05f, 0.38f) hold 1800L,
        PetEyePose(-0.32f, -0.18f, 1.00f, 1.00f, 1.00f, 0.42f) hold 1900L,
        PetEyePose(-0.24f, 0.12f, 1.05f, 0.20f, 1.05f, 0.48f) hold 480L,
        PetEyePose(0.18f, 0.18f, 1.08f, 1.08f, 0.96f, 0.44f) hold 1600L
    )

    /**
     * おだやかの目の無限列。[CALM_LOOKS] を巡りながら、[BLINK_GAP_MIN_MS]〜[BLINK_GAP_MAX_MS] の
     * 不規則な間隔でまばたきを入れ、[DOUBLE_BLINK_CHANCE] の確率で 2 回続ける。
     * 片目をつむっている間は割り込まず、その直後にまばたきする。
     */
    fun calmFrames(random: Random, dwellScale: Float = 1f): Sequence<PetEyeKeyframe> = sequence {
        // 視線の保持もまばたきの間隔も分割前に同じ倍率で伸ばす（分割後に伸ばすと断片ごとに倍率が揃わない）
        fun scaled(ms: Long): Long = if (dwellScale == 1f) ms else (ms * dwellScale).toLong()
        val looks = CALM_LOOKS.map { it.copy(holdMs = scaled(it.holdMs)) }
        var untilBlink = scaled(nextBlinkGap(random))
        while (true) {
            for (look in looks) {
                val isWink = abs(look.pose.leftHeightScale - look.pose.rightHeightScale) > 0.3f
                if (isWink) {
                    yield(look)
                    untilBlink = (untilBlink - look.holdMs).coerceAtLeast(0L)
                    continue
                }
                var remaining = look.holdMs
                while (remaining > 0L) {
                    if (untilBlink >= remaining) {
                        yield(look.pose hold remaining)
                        untilBlink -= remaining
                        remaining = 0L
                    } else {
                        if (untilBlink > 0L) yield(look.pose hold untilBlink)
                        remaining -= untilBlink
                        val closed = look.pose.closed()
                        yield(closed hold BLINK_MS)
                        if (random.nextFloat() < DOUBLE_BLINK_CHANCE) {
                            yield(look.pose hold DOUBLE_BLINK_OPEN_MS)
                            yield(closed hold BLINK_MS)
                        }
                        untilBlink = scaled(nextBlinkGap(random))
                    }
                }
            }
        }
    }

    private fun nextBlinkGap(random: Random): Long =
        random.nextLong(BLINK_GAP_MIN_MS, BLINK_GAP_MAX_MS + 1)

    private fun PetEyePose.closed(): PetEyePose =
        copy(leftHeightScale = 0.12f, rightHeightScale = 0.12f, widthScale = 1.08f, cornerFactor = 0.50f)

    val SLEEPING: List<PetEyeKeyframe> = listOf(
        PetEyePose(0.00f, 0.17f, 0.14f, 0.14f, 1.28f, 0.50f) hold 2800L,
        PetEyePose(0.00f, 0.19f, 0.17f, 0.17f, 1.26f, 0.50f) hold 2400L
    )

    fun elevated(tone: PetBodyTone): List<PetEyeKeyframe> = when (tone) {
        PetBodyTone.YELLOW -> listOf(
            PetEyePose(0.00f, 0.02f, 0.88f, 0.88f, 1.06f, 0.44f, leftTiltDeg = -10f, rightTiltDeg = 10f) hold 1900L,
            PetEyePose(0.00f, 0.02f, 0.14f, 0.14f, 1.10f, 0.50f, leftTiltDeg = -10f, rightTiltDeg = 10f) hold 150L,
            PetEyePose(0.06f, 0.04f, 0.84f, 0.84f, 1.06f, 0.44f, leftTiltDeg = -12f, rightTiltDeg = 12f) hold 1700L,
            PetEyePose(-0.06f, 0.04f, 0.84f, 0.84f, 1.06f, 0.44f, leftTiltDeg = -12f, rightTiltDeg = 12f) hold 1700L
        )
        PetBodyTone.RED -> listOf(
            PetEyePose(0.00f, 0.02f, 0.50f, 0.50f, 1.16f, 0.46f, leftTiltDeg = 14f, rightTiltDeg = -14f) hold 1800L,
            PetEyePose(0.00f, 0.02f, 0.14f, 0.14f, 1.18f, 0.50f, leftTiltDeg = 14f, rightTiltDeg = -14f) hold 150L,
            PetEyePose(0.00f, 0.04f, 0.46f, 0.46f, 1.18f, 0.46f, leftTiltDeg = 16f, rightTiltDeg = -16f) hold 1800L
        )
        PetBodyTone.PURPLE -> listOf(
            PetEyePose(0.00f, 0.10f, 0.24f, 0.24f, 1.24f, 0.50f) hold 2400L,
            PetEyePose(0.00f, 0.12f, 0.18f, 0.18f, 1.26f, 0.50f) hold 2200L
        )
        PetBodyTone.GREEN, PetBodyTone.DATA_MISSING -> listOf(
            PetEyePose(0.00f, -0.04f, 0.96f, 0.96f, 1.04f, 0.44f) hold 1800L,
            PetEyePose(0.00f, -0.04f, 0.14f, 0.14f, 1.08f, 0.50f) hold 150L,
            PetEyePose(0.08f, -0.02f, 0.94f, 0.94f, 1.04f, 0.44f) hold 1600L,
            PetEyePose(-0.08f, -0.02f, 0.94f, 0.94f, 1.04f, 0.44f) hold 1600L,
            PetEyePose(0.00f, 0.00f, 0.96f, 0.96f, 1.04f, 0.44f) hold 1500L
        )
    }

    fun feeling(feeling: Feeling): List<PetEyeKeyframe> = when (feeling) {
        // いい感じ：少し細めた目を外側へ持ち上げ、ゆっくりまばたき（くつろぎ）
        Feeling.GOOD -> listOf(
            PetEyePose(0.00f, -0.02f, 0.78f, 0.78f, 1.08f, 0.46f, leftTiltDeg = 10f, rightTiltDeg = -10f) hold 2600L,
            PetEyePose(0.00f, -0.02f, 0.14f, 0.14f, 1.12f, 0.50f, leftTiltDeg = 10f, rightTiltDeg = -10f) hold 160L,
            PetEyePose(0.10f, -0.06f, 0.80f, 0.80f, 1.08f, 0.46f, leftTiltDeg = 10f, rightTiltDeg = -10f) hold 2200L,
            PetEyePose(-0.10f, -0.06f, 0.80f, 0.80f, 1.08f, 0.46f, leftTiltDeg = 10f, rightTiltDeg = -10f) hold 2200L
        )
        Feeling.ANXIOUS -> listOf(
            PetEyePose(0.00f, 0.04f, 0.86f, 0.86f, 1.06f, 0.44f, leftTiltDeg = -14f, rightTiltDeg = 14f) hold 1800L,
            PetEyePose(0.00f, 0.04f, 0.14f, 0.14f, 1.10f, 0.50f, leftTiltDeg = -14f, rightTiltDeg = 14f) hold 140L,
            PetEyePose(-0.08f, 0.06f, 0.82f, 0.82f, 1.06f, 0.44f, leftTiltDeg = -16f, rightTiltDeg = 16f) hold 1500L,
            PetEyePose(0.08f, 0.06f, 0.82f, 0.82f, 1.06f, 0.44f, leftTiltDeg = -16f, rightTiltDeg = 16f) hold 1500L
        )
        Feeling.LOW -> listOf(
            PetEyePose(0.00f, 0.14f, 0.42f, 0.42f, 1.18f, 0.48f, leftTiltDeg = -8f, rightTiltDeg = 8f) hold 2400L,
            PetEyePose(0.00f, 0.16f, 0.14f, 0.14f, 1.22f, 0.50f, leftTiltDeg = -8f, rightTiltDeg = 8f) hold 220L,
            PetEyePose(0.00f, 0.16f, 0.38f, 0.38f, 1.20f, 0.48f, leftTiltDeg = -10f, rightTiltDeg = 10f) hold 2200L
        )
        Feeling.IRRITATED -> listOf(
            PetEyePose(0.00f, -0.02f, 0.62f, 0.62f, 1.12f, 0.42f, leftTiltDeg = 18f, rightTiltDeg = -18f) hold 1900L,
            PetEyePose(0.00f, -0.02f, 0.14f, 0.14f, 1.14f, 0.50f, leftTiltDeg = 18f, rightTiltDeg = -18f) hold 140L,
            PetEyePose(0.06f, -0.02f, 0.58f, 0.58f, 1.12f, 0.42f, leftTiltDeg = 20f, rightTiltDeg = -20f) hold 1600L,
            PetEyePose(-0.06f, -0.02f, 0.58f, 0.58f, 1.12f, 0.42f, leftTiltDeg = 20f, rightTiltDeg = -20f) hold 1600L
        )
    }

    /**
     * 現在の状態で流す目のキーフレーム列（無限）。気持ちの記録中はそれを優先し、
     * 深呼吸中は描画側が [PetBreathingEye] で補間するため空を返す。
     * おだやかは [calmFrames] で不規則にまばたきし、ほかは固定の列を繰り返す。
     */
    fun frames(
        visualState: PetVisualState,
        feeling: Feeling?,
        random: Random,
        dwellScale: Float = 1f
    ): Sequence<PetEyeKeyframe> {
        if (visualState.mode == PetExpressionMode.BREATHING) return emptySequence()
        val loop = when {
            feeling != null -> feeling(feeling)
            visualState.mode == PetExpressionMode.CALM -> return calmFrames(random, dwellScale)
            visualState.mode == PetExpressionMode.ELEVATED -> elevated(visualState.tone)
            else -> SLEEPING
        }.withDwellScale(dwellScale)
        // 空の列を無限に繰り返すと止まらないため、空なら空を返す
        if (loop.isEmpty()) return emptySequence()
        return generateSequence { loop }.flatten()
    }

    /**
     * 一度きりの反応で目が取る姿勢。深呼吸中・反応を弱める連続タップでは null（目は変えない）。
     */
    fun reactionEye(reaction: PetReaction, tapStreak: Int, isBreathing: Boolean): PetEyeKeyframe? {
        if (isBreathing) return null
        return when (reaction) {
            PetReaction.TAP -> if (PetBodyScripts.tapWinks(tapStreak)) WINK_POSE hold WINK_HOLD_MS else null
            PetReaction.CELEBRATE -> SMILE_POSE hold PetBodyScripts.CELEBRATE_DURATION_MS
        }
    }

    /** 動きを減らす設定時の静止姿勢。 */
    fun staticPose(visualState: PetVisualState, feeling: Feeling?): PetEyePose {
        if (visualState.mode == PetExpressionMode.BREATHING) {
            return PetEyePose(0f, 0.05f, 0.35f, 0.35f, 1.15f, 0.5f)
        }
        if (feeling != null) {
            return when (feeling) {
                Feeling.GOOD -> PetEyePose(0f, -0.02f, 0.78f, 0.78f, 1.08f, 0.46f, leftTiltDeg = 10f, rightTiltDeg = -10f)
                Feeling.ANXIOUS -> PetEyePose(0f, 0.04f, 0.84f, 0.84f, 1.06f, 0.44f, leftTiltDeg = -14f, rightTiltDeg = 14f)
                Feeling.LOW -> PetEyePose(0f, 0.14f, 0.42f, 0.42f, 1.18f, 0.48f, leftTiltDeg = -8f, rightTiltDeg = 8f)
                Feeling.IRRITATED -> PetEyePose(0f, -0.02f, 0.62f, 0.62f, 1.12f, 0.42f, leftTiltDeg = 18f, rightTiltDeg = -18f)
            }
        }
        return when (visualState.mode) {
            PetExpressionMode.CALM -> PetEyePose(0.32f, -0.22f, 1f, 1f, 1f, 0.42f)
            PetExpressionMode.SLEEPING -> PetEyePose(0f, 0.18f, 0.15f, 0.15f, 1.28f, 0.5f)
            PetExpressionMode.ELEVATED -> when (visualState.tone) {
                PetBodyTone.YELLOW -> PetEyePose(0f, 0.02f, 0.88f, 0.88f, 1.06f, 0.44f, leftTiltDeg = -10f, rightTiltDeg = 10f)
                PetBodyTone.RED -> PetEyePose(0f, 0.02f, 0.50f, 0.50f, 1.16f, 0.46f, leftTiltDeg = 14f, rightTiltDeg = -14f)
                PetBodyTone.PURPLE -> PetEyePose(0f, 0.10f, 0.24f, 0.24f, 1.24f, 0.50f)
                PetBodyTone.GREEN, PetBodyTone.DATA_MISSING -> PetEyePose(0f, -0.02f, 0.96f, 0.96f, 1.04f, 0.44f)
            }
            PetExpressionMode.BREATHING -> PetEyePose(0f, 0.05f, 0.35f, 0.35f, 1.15f, 0.5f)
        }
    }

    /** まばたき（[BLINK_MAX_HOLD_MS] 以下）を除く保持時間を [scale] 倍にする。 */
    fun List<PetEyeKeyframe>.withDwellScale(scale: Float): List<PetEyeKeyframe> {
        if (scale == 1f) return this
        return map { frame ->
            if (frame.holdMs <= BLINK_MAX_HOLD_MS) frame
            else frame.copy(holdMs = (frame.holdMs * scale).toLong())
        }
    }

    private infix fun PetEyePose.hold(ms: Long): PetEyeKeyframe = PetEyeKeyframe(this, ms)
}

/** 一度きりの反応の種類。 */
enum class PetReaction {
    /** ペットをタップした（嬉しい）。 */
    TAP,

    /** 深呼吸を終えた（よろこび）。 */
    CELEBRATE
}

/** 体の動きの速さ。描画側で spring に対応づける（数値は描画側に置かない）。 */
enum class PetBodyEase {
    /** ゆっくり（待機の上下・縮こまり・沈み）。dampingRatio 0.78、低い硬さ。 */
    SLOW,

    /** きびきび（震え・小刻みな揺れ）。dampingRatio 0.78、中くらいの硬さ。 */
    BRISK,

    /** はねる（タップと深呼吸完了だけ）。DampingRatioLowBouncy。 */
    BOUNCY
}

/**
 * お守りペットの体の姿勢。見た目（球体・目・色）は変えず、描画の変換だけに使う。
 *
 * - [offsetX] / [offsetY]：体の移動（キャンバスの一辺に対する割合。負の [offsetY] は上）
 * - [tiltDeg]：体の傾き（度、時計回りが正）。体の中心を軸にする
 * - [scaleX] / [scaleY]：体の伸縮。体の底を軸にする（座ったまま潰れて伸びる）
 * - [haloScale]：外周オーラの倍率
 */
data class PetBodyPose(
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val tiltDeg: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val haloScale: Float = 1f
) {
    companion object {
        /** 動きのない姿勢。動きを減らす設定・深呼吸中はこれに固定する。 */
        val REST = PetBodyPose()
    }
}

/** 体の姿勢と保持時間（ms）、そこへ向かう速さ。 */
data class PetBodyKeyframe(
    val pose: PetBodyPose,
    val holdMs: Long,
    val ease: PetBodyEase = PetBodyEase.SLOW
)

/**
 * 状態ごとの体の台本。[intro] を一度流したあと [loop] を繰り返す（空なら最後の姿勢で止まる）。
 * [followsGaze] が真のとき、描画側は視線に合わせて体を [PetBodyScripts.gazeTiltDeg] だけ傾ける。
 */
data class PetBodyScript(
    val intro: List<PetBodyKeyframe>,
    val loop: List<PetBodyKeyframe>,
    val followsGaze: Boolean = false
) {
    /** 保持時間（[PetEyeScripts.BLINK_MAX_HOLD_MS] 以下の短い動きを除く）を [scale] 倍にする。 */
    fun withDwellScale(scale: Float): PetBodyScript {
        if (scale == 1f) return this
        fun List<PetBodyKeyframe>.scaled() = map { frame ->
            if (frame.holdMs <= PetEyeScripts.BLINK_MAX_HOLD_MS) frame
            else frame.copy(holdMs = (frame.holdMs * scale).toLong())
        }
        return copy(intro = intro.scaled(), loop = loop.scaled())
    }
}

/**
 * ペットの体の動きの正本（アート方針 1.8）。状態ごとの常時の小さな動きと、
 * タップ・深呼吸完了の一度きりの反応を定義する。強さの上限は定数で示し、テストで守る。
 */
object PetBodyScripts {
    /** 待機の上下の振れ幅（山から谷まで、一辺に対する割合）の上限。 */
    const val MAX_IDLE_BOB = 0.02f

    /** 視線に合わせた体の傾きの上限（度）と、視線 1 あたりの傾き。 */
    const val MAX_GAZE_TILT_DEG = 3f
    const val GAZE_TILT_DEG_PER_GAZE = 8f

    /** タップの伸縮の上限と、1 往復の長さ（ms）。 */
    const val MAX_TAP_STRETCH = 0.08f
    const val TAP_DURATION_MS = 260L

    /** 連続タップの揺れの上限（度）。 */
    const val TAP_SWAY_DEG = 4f

    /** この間隔（ms）以内のタップを連続とみなす。 */
    const val TAP_STREAK_WINDOW_MS = 1_500L

    /** 何回目から揺れに変えるか／何回目から反応を弱めるか。 */
    const val TAP_STREAK_SWAY_FROM = 2
    const val TAP_STREAK_QUIET_FROM = 4

    /** 深呼吸完了の跳ねの高さの上限と、収まるまでの長さ（ms）。 */
    const val CELEBRATE_HOP = 0.06f

    /**
     * 跳ねの目標値。BOUNCY のばね（減衰比 0.75）は目標を約 3% 行き過ぎるため、
     * 行き過ぎても [CELEBRATE_HOP] を超えないよう目標を控えめにする。
     */
    const val CELEBRATE_HOP_TARGET = 0.058f
    private const val SPRING_OVERSHOOT = 0.03f
    const val CELEBRATE_DURATION_MS = 1_200L

    /** 震え・縮こまり・沈み・小刻みな揺れの上限。 */
    const val MAX_SHIVER = 0.01f
    const val MAX_SHRINK = 0.02f
    const val MAX_SINK = 0.03f
    const val MAX_IRRITATED_SHAKE_DEG = 2f
    const val MAX_SLEEPY_BOB = 0.01f

    /** 深呼吸で吸い切ったときに持ち上がる量（吐き切ると同じだけ沈む）。 */
    const val BREATH_LIFT = 0.01f

    private val REST = PetBodyPose.REST

    /** おだやか・いい感じ：約 4 秒周期でわずかに上下（山から谷まで 1.6%）。最初は静止姿勢から始める。 */
    private val GENTLE_BOB: List<PetBodyKeyframe> = listOf(
        REST hold 1000L,
        PetBodyPose(offsetY = -0.008f) hold 1100L,
        REST hold 900L,
        PetBodyPose(offsetY = 0.008f) hold 1100L
    )

    /** 待機中（データ欠損・眠り）：ゆっくり呼吸するように上下（山から谷まで 1%）。 */
    private val SLEEPY_BOB: List<PetBodyKeyframe> = listOf(
        REST hold 2000L,
        PetBodyPose(offsetY = -0.005f) hold 2200L,
        REST hold 2000L,
        PetBodyPose(offsetY = 0.005f) hold 2200L
    )

    /** 心拍が少し高め：ときどき小さく震える（左右 0.5%、山から谷まで 1%）。 */
    private val SHIVER: List<PetBodyKeyframe> = listOf(
        REST hold 3200L,
        PetBodyPose(offsetX = 0.005f) hold 90L ease PetBodyEase.BRISK,
        PetBodyPose(offsetX = -0.005f) hold 90L ease PetBodyEase.BRISK,
        PetBodyPose(offsetX = 0.003f) hold 90L ease PetBodyEase.BRISK,
        REST hold 2600L ease PetBodyEase.BRISK
    )

    /** 心拍が高め以上・不安：ゆっくり縮こまる（2%）。 */
    private val SHRINK_INTRO: List<PetBodyKeyframe> = listOf(
        PetBodyPose(scaleX = 0.99f, scaleY = 0.99f) hold 1600L
    )
    private val SHRINK_LOOP: List<PetBodyKeyframe> = listOf(
        PetBodyPose(scaleX = 0.98f, scaleY = 0.98f) hold 2600L,
        PetBodyPose(scaleX = 0.985f, scaleY = 0.985f) hold 2600L
    )

    /** 落ち込み：ゆっくり沈む（下 3%）。 */
    private val SINK_INTRO: List<PetBodyKeyframe> = listOf(
        PetBodyPose(offsetY = 0.015f) hold 1400L
    )
    private val SINK_LOOP: List<PetBodyKeyframe> = listOf(
        PetBodyPose(offsetY = 0.03f) hold 2600L,
        PetBodyPose(offsetY = 0.025f) hold 2600L
    )

    /** イライラ：短く小刻みに揺れて止まる（2°、1 回）。 */
    private val IRRITATED_SHAKE: List<PetBodyKeyframe> = listOf(
        PetBodyPose(tiltDeg = 2f) hold 80L ease PetBodyEase.BRISK,
        PetBodyPose(tiltDeg = -2f) hold 80L ease PetBodyEase.BRISK,
        PetBodyPose(tiltDeg = 1.5f) hold 80L ease PetBodyEase.BRISK,
        PetBodyPose(tiltDeg = -1f) hold 80L ease PetBodyEase.BRISK,
        REST hold 200L ease PetBodyEase.BRISK
    )

    /** 状態ごとの体の台本。気持ちの記録中はそれを優先し、深呼吸中は描画側の補間に任せて空にする。 */
    fun scriptFor(visualState: PetVisualState, feeling: Feeling?): PetBodyScript {
        if (visualState.mode == PetExpressionMode.BREATHING) return PetBodyScript(emptyList(), emptyList())
        if (feeling != null) {
            return when (feeling) {
                Feeling.GOOD -> PetBodyScript(emptyList(), GENTLE_BOB)
                Feeling.ANXIOUS -> PetBodyScript(SHRINK_INTRO, SHRINK_LOOP)
                Feeling.LOW -> PetBodyScript(SINK_INTRO, SINK_LOOP)
                Feeling.IRRITATED -> PetBodyScript(IRRITATED_SHAKE, emptyList())
            }
        }
        if (visualState.mode == PetExpressionMode.SLEEPING || visualState.tone == PetBodyTone.DATA_MISSING) {
            return PetBodyScript(emptyList(), SLEEPY_BOB)
        }
        return when (visualState.mode) {
            PetExpressionMode.CALM -> PetBodyScript(emptyList(), GENTLE_BOB, followsGaze = true)
            PetExpressionMode.ELEVATED -> when (visualState.tone) {
                PetBodyTone.YELLOW -> PetBodyScript(emptyList(), SHIVER)
                PetBodyTone.RED, PetBodyTone.PURPLE -> PetBodyScript(SHRINK_INTRO, SHRINK_LOOP)
                PetBodyTone.GREEN, PetBodyTone.DATA_MISSING -> PetBodyScript(emptyList(), GENTLE_BOB)
            }
            else -> PetBodyScript(emptyList(), SLEEPY_BOB)
        }
    }

    /** 視線（-1..1）に合わせた体の傾き（度）。上限 [MAX_GAZE_TILT_DEG]。 */
    fun gazeTiltDeg(gazeX: Float): Float =
        (gazeX * GAZE_TILT_DEG_PER_GAZE).coerceIn(-MAX_GAZE_TILT_DEG, MAX_GAZE_TILT_DEG)

    /**
     * 画面上の体の傾き（度）。台本の傾き [bodyTiltDeg] に視線の傾きを [gazeWeight]（0..1、
     * 入り切りを補間した重み）で足し、連続タップの揺れの上限 [TAP_SWAY_DEG] に収める。
     */
    fun totalTiltDeg(bodyTiltDeg: Float, gazeX: Float, gazeWeight: Float): Float =
        (bodyTiltDeg + gazeTiltDeg(gazeX) * gazeWeight.coerceIn(0f, 1f)).coerceIn(-TAP_SWAY_DEG, TAP_SWAY_DEG)

    /** 行き過ぎを含めた跳ねの最大の高さ（テスト用）。 */
    fun celebratePeakWithOvershoot(): Float = CELEBRATE_HOP_TARGET * (1f + SPRING_OVERSHOOT)

    /** 深呼吸中の体の上下（[fraction] 0 = 吐き切った、1 = 吸い切った）。吸うと持ち上がる。 */
    fun breathOffsetY(fraction: Float): Float = BREATH_LIFT * (0.5f - fraction)

    /** 連続タップのうち、片目ウインクをするか（反応を弱める回からはしない）。 */
    fun tapWinks(tapStreak: Int): Boolean = tapStreak < TAP_STREAK_QUIET_FROM

    /**
     * タップの体の反応。1 回目は横に潰れて縦に伸びる 1 往復とオーラの広がり、
     * 2〜3 回目はくすぐったそうに左右へ揺れ、4 回目以降は小さくうなずいて静かに戻る。
     */
    fun tapReaction(tapStreak: Int): List<PetBodyKeyframe> = when {
        tapStreak >= TAP_STREAK_QUIET_FROM -> listOf(
            PetBodyPose(scaleX = 1.02f, scaleY = 0.98f) hold 120L,
            REST hold 140L
        )
        tapStreak >= TAP_STREAK_SWAY_FROM -> listOf(
            PetBodyPose(tiltDeg = TAP_SWAY_DEG, scaleX = 1.03f, scaleY = 0.97f) hold 90L ease PetBodyEase.BOUNCY,
            PetBodyPose(tiltDeg = -TAP_SWAY_DEG) hold 90L ease PetBodyEase.BOUNCY,
            REST hold 80L ease PetBodyEase.BOUNCY
        )
        else -> listOf(
            PetBodyPose(scaleX = 1.08f, scaleY = 0.92f, haloScale = 1.06f) hold 90L ease PetBodyEase.BOUNCY,
            PetBodyPose(scaleX = 0.94f, scaleY = 1.06f, haloScale = 1.04f) hold 90L ease PetBodyEase.BOUNCY,
            REST hold 80L ease PetBodyEase.BOUNCY
        )
    }

    /** 深呼吸完了：小さく 2 回はねてオーラが一度ふわっと広がり、1.2 秒で収まる。 */
    val CELEBRATE: List<PetBodyKeyframe> = listOf(
        PetBodyPose(scaleX = 1.05f, scaleY = 0.95f) hold 90L ease PetBodyEase.BOUNCY,
        PetBodyPose(offsetY = -CELEBRATE_HOP_TARGET, scaleX = 0.97f, scaleY = 1.04f, haloScale = 1.08f) hold 220L ease PetBodyEase.BOUNCY,
        PetBodyPose(scaleX = 1.04f, scaleY = 0.96f, haloScale = 1.05f) hold 130L ease PetBodyEase.BOUNCY,
        PetBodyPose(offsetY = -0.038f, scaleX = 0.98f, scaleY = 1.03f, haloScale = 1.03f) hold 200L ease PetBodyEase.BOUNCY,
        PetBodyPose(scaleX = 1.02f, scaleY = 0.98f) hold 120L ease PetBodyEase.BOUNCY,
        REST hold 440L
    )

    /** 心拍が高め以上（赤・紫）で深呼吸を終えたときの跳ねの倍率。本人の判断（2026-12-12）で半分にする。 */
    const val CELEBRATE_SOFT_SCALE = 0.5f

    /**
     * 深呼吸完了：心拍がかなり高め・とても高めのときは、落ち着きたい場面ではしゃぎすぎないよう
     * 跳ねの高さと伸縮を半分にする。笑顔の目・オーラの広がり・長さはそのまま。
     */
    val CELEBRATE_SOFT: List<PetBodyKeyframe> = CELEBRATE.map { frame ->
        frame.copy(
            pose = frame.pose.copy(
                offsetY = frame.pose.offsetY * CELEBRATE_SOFT_SCALE,
                scaleX = 1f + (frame.pose.scaleX - 1f) * CELEBRATE_SOFT_SCALE,
                scaleY = 1f + (frame.pose.scaleY - 1f) * CELEBRATE_SOFT_SCALE
            )
        )
    }

    /** 体色に応じた完了のよろこび。赤・紫は控えめな [CELEBRATE_SOFT]。 */
    fun celebrateFor(tone: PetBodyTone): List<PetBodyKeyframe> = when (tone) {
        PetBodyTone.RED, PetBodyTone.PURPLE -> CELEBRATE_SOFT
        PetBodyTone.GREEN, PetBodyTone.YELLOW, PetBodyTone.DATA_MISSING -> CELEBRATE
    }

    /** 一度きりの反応の体のキーフレーム。[tone] は完了のよろこびの強さにだけ効く。 */
    fun reaction(reaction: PetReaction, tapStreak: Int, tone: PetBodyTone = PetBodyTone.GREEN): List<PetBodyKeyframe> =
        when (reaction) {
            PetReaction.TAP -> tapReaction(tapStreak)
            PetReaction.CELEBRATE -> celebrateFor(tone)
        }

    private infix fun PetBodyPose.hold(ms: Long): PetBodyKeyframe = PetBodyKeyframe(this, ms)
    private infix fun PetBodyKeyframe.ease(ease: PetBodyEase): PetBodyKeyframe = copy(ease = ease)
}

/**
 * 連続タップの数え方。[TAP_STREAK_WINDOW_MS][PetBodyScripts.TAP_STREAK_WINDOW_MS] 以内に
 * 続いたタップを数え、間があけば 1 に戻る。
 */
class PetTapStreak {
    private var lastTapMs: Long? = null

    /** 現在の連続回数（まだタップしていなければ 0）。 */
    var count: Int = 0
        private set

    /** タップを記録し、連続回数を返す。 */
    fun register(nowMs: Long): Int {
        val last = lastTapMs
        count = if (last != null && nowMs - last in 0..PetBodyScripts.TAP_STREAK_WINDOW_MS) count + 1 else 1
        lastTapMs = nowMs
        return count
    }
}

/**
 * 深呼吸中の目の補間。[fraction] は 0（吐き切った）〜1（吸い切った）。
 * 描画の毎フレームで呼ぶため、オブジェクトを生成しない関数に分けている。
 */
object PetBreathingEye {
    fun gazeY(fraction: Float): Float = 0.20f - 0.38f * fraction
    fun heightScale(fraction: Float): Float = 0.28f + 0.78f * fraction
    fun widthScale(fraction: Float): Float = 1.20f - 0.18f * fraction
    fun cornerFactor(fraction: Float): Float = 0.48f - 0.08f * fraction

    /** 体の半径の倍率（吸うと少し大きくなる）。 */
    fun bodyScale(fraction: Float): Float = 0.93f + 0.11f * fraction

    /** 外周オーラの倍率。 */
    fun haloScale(fraction: Float): Float = 0.90f + 0.22f * fraction
}

/**
 * ペット固有の配色（ARGB）。緑と待機中のグレーはテーマの primary / outline を使うため持たない。
 * `shared/src/main/android-res/drawable/pet_*.xml` の塗り色と一致させること。
 */
object PetPalette {
    /** 心拍が高め（淡い黄色）。 */
    const val BODY_YELLOW_ARGB = 0xFFDCCB8D
    /** 心拍がかなり高め（淡い赤）。 */
    const val BODY_RED_ARGB = 0xFFDDA0A0
    /** 心拍がとても高め（淡い紫）。 */
    const val BODY_PURPLE_ARGB = 0xFFBBA4DC
    /** 気持ちを記録した直後の青（静止画の `pet_feeling_*` で使用）。 */
    const val BODY_FEELING_BLUE_ARGB = 0xFF7CA8DD
    /** おだやかの緑（静止画・Tile で使用。Compose はテーマの primary を使う）。 */
    const val BODY_GREEN_ARGB = 0xFF8FD3B6
}
