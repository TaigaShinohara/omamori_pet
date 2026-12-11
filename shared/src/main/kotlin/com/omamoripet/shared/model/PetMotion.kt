package com.omamoripet.shared.model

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

    val CALM: List<PetEyeKeyframe> = listOf(
        PetEyePose(0.34f, -0.24f, 1.00f, 1.00f, 1.00f, 0.42f) hold 2100L,
        PetEyePose(0.34f, -0.24f, 0.12f, 0.12f, 1.08f, 0.50f) hold 140L,
        PetEyePose(0.00f, -0.04f, 1.00f, 1.00f, 1.05f, 0.38f) hold 1800L,
        PetEyePose(-0.32f, -0.18f, 1.00f, 1.00f, 1.00f, 0.42f) hold 1900L,
        PetEyePose(-0.24f, 0.12f, 1.05f, 0.20f, 1.05f, 0.48f) hold 480L,
        PetEyePose(0.18f, 0.18f, 1.08f, 1.08f, 0.96f, 0.44f) hold 1600L,
        PetEyePose(0.18f, 0.18f, 0.12f, 0.12f, 1.08f, 0.50f) hold 130L
    )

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
     * 現在の状態で繰り返すキーフレーム列。気持ちの記録中はそれを優先し、
     * 深呼吸中は描画側が [PetBreathingEye] で補間するため空を返す。
     */
    fun loopFor(visualState: PetVisualState, feeling: Feeling?): List<PetEyeKeyframe> {
        if (visualState.mode == PetExpressionMode.BREATHING) return emptyList()
        if (feeling != null) return feeling(feeling)
        return when (visualState.mode) {
            PetExpressionMode.CALM -> CALM
            PetExpressionMode.ELEVATED -> elevated(visualState.tone)
            PetExpressionMode.SLEEPING -> SLEEPING
            PetExpressionMode.BREATHING -> emptyList()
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
