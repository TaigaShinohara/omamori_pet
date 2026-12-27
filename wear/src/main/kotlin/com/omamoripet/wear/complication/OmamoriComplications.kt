package com.omamoripet.wear.complication

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.MonochromaticImage
import androidx.wear.watchface.complications.data.MonochromaticImageComplicationData
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.RangedValueComplicationData
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.data.SmallImage
import androidx.wear.watchface.complications.data.SmallImageComplicationData
import androidx.wear.watchface.complications.data.SmallImageType
import androidx.wear.watchface.complications.data.TimeRange
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import com.omamoripet.shared.model.MotionState
import com.omamoripet.shared.model.OmamoriState
import com.omamoripet.shared.model.PetHeartRateColor
import com.omamoripet.wear.MainActivity
import com.omamoripet.wear.OmamoriWearApplication
import com.omamoripet.wear.R
import com.omamoripet.wear.data.currentSleepScore
import com.omamoripet.wear.data.forGlance
import com.omamoripet.wear.data.glanceJudgement
import com.omamoripet.wear.data.glanceExpiresAt
import com.omamoripet.wear.ui.resolvePetDrawableRes
import com.omamoripet.wear.ui.resolvePetStateLabelRes
import java.time.Instant

private fun readingValidity(expiresAt: Long?) =
    expiresAt?.let { TimeRange.before(Instant.ofEpochMilli(it)) } ?: TimeRange.ALWAYS

// NEW_TASK は Activity 外 Context / 通知・コンプリケーションの PendingIntent からの起動に必須。Manifest の taskAffinity="" と launchMode=singleTop で Recents の重複は防いでいる。
@SuppressLint("WearRecents")
private fun launchWatchAppPendingIntent(context: Context, openBreathing: Boolean): PendingIntent {
    val intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra(MainActivity.EXTRA_OPEN_BREATHING, openBreathing)
    }
    return PendingIntent.getActivity(
        context,
        if (openBreathing) 12 else 11,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}

internal fun resolvePetComplicationCode(
    state: OmamoriState,
    petHeartRateColor: PetHeartRateColor? = null
): Float = when (state) {
    OmamoriState.CALM -> 0f
    // Older watch faces render all values in this band as the green elevated face.
    OmamoriState.ELEVATED_AT_REST -> when (petHeartRateColor) {
        PetHeartRateColor.YELLOW -> 1.125f
        PetHeartRateColor.RED -> 1.25f
        PetHeartRateColor.PURPLE -> 1.375f
        null -> 1f
    }
    OmamoriState.RESTING -> 2f
    OmamoriState.BREATHING -> when (petHeartRateColor) {
        PetHeartRateColor.YELLOW -> 2.625f
        PetHeartRateColor.RED -> 2.75f
        PetHeartRateColor.PURPLE -> 2.875f
        null -> 3f
    }
}

internal fun resolveHeartRateDisplayText(
    context: Context,
    bpm: Int?,
    delta: Int?,
    motion: MotionState,
    state: OmamoriState
): String = when {
    bpm == null || motion == MotionState.OFF_BODY -> "-- bpm"
    motion == MotionState.RECENT_MOVEMENT ->
        context.getString(R.string.comp_moving_bpm, bpm)
    state == OmamoriState.ELEVATED_AT_REST && delta != null ->
        context.getString(R.string.comp_still_elevated_bpm, bpm, delta)
    delta != null -> {
        val sign = if (delta >= 0) "+" else ""
        context.getString(R.string.comp_calm_bpm, bpm, "$sign$delta")
    }
    else -> "$bpm bpm"
}

class PetStateComplicationService : SuspendingComplicationDataSourceService() {

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData {
        val repository = (application as OmamoriWearApplication).repository
        repository.awaitInitialized()
        val uiState = repository.uiState.value.forGlance()
        val (state, petHeartRateColor) = uiState.glanceJudgement()

        val stateLabel = getString(resolvePetStateLabelRes(state, petHeartRateColor))
        val tapAction = launchWatchAppPendingIntent(
            context = this,
            openBreathing = false
        )
        val contentDescription = PlainComplicationText.Builder(stateLabel).build()
        val validRange = readingValidity(uiState.glanceExpiresAt)

        fun colorIcon() = Icon.createWithResource(
            this,
            resolvePetDrawableRes(state = state, petHeartRateColor = petHeartRateColor)
        )

        fun monoIcon() = Icon.createWithResource(
            this,
            resolvePetDrawableRes(state = state, monochromatic = true, petHeartRateColor = petHeartRateColor)
        )

        return when (request.complicationType) {
            ComplicationType.RANGED_VALUE -> RangedValueComplicationData.Builder(
                value = resolvePetComplicationCode(state, petHeartRateColor),
                min = 0f,
                max = 3f,
                contentDescription = contentDescription
            )
                .setSmallImage(SmallImage.Builder(colorIcon(), SmallImageType.ICON).build())
                .setMonochromaticImage(MonochromaticImage.Builder(monoIcon()).build())
                .setText(PlainComplicationText.Builder(stateLabel).build())
                .setValidTimeRange(validRange)
                .setTapAction(tapAction)
                .build()

            ComplicationType.SMALL_IMAGE -> SmallImageComplicationData.Builder(
                smallImage = SmallImage.Builder(colorIcon(), SmallImageType.ICON).build(),
                contentDescription = contentDescription
            )
                .setValidTimeRange(validRange)
                .setTapAction(tapAction)
                .build()

            ComplicationType.MONOCHROMATIC_IMAGE -> MonochromaticImageComplicationData.Builder(
                monochromaticImage = MonochromaticImage.Builder(monoIcon()).build(),
                contentDescription = contentDescription
            )
                .setValidTimeRange(validRange)
                .setTapAction(tapAction)
                .build()

            else -> ShortTextComplicationData.Builder(
                text = PlainComplicationText.Builder(stateLabel).build(),
                contentDescription = contentDescription
            )
                .setValidTimeRange(validRange)
                .setTapAction(tapAction)
                .build()
        }
    }

    override fun getPreviewData(type: ComplicationType): ComplicationData {
        val label = getString(resolvePetStateLabelRes(OmamoriState.CALM))
        val desc = PlainComplicationText.Builder(label).build()
        return when (type) {
            ComplicationType.RANGED_VALUE -> RangedValueComplicationData.Builder(
                value = resolvePetComplicationCode(OmamoriState.CALM),
                min = 0f,
                max = 3f,
                contentDescription = desc
            )
                .setSmallImage(SmallImage.Builder(Icon.createWithResource(this, R.drawable.pet_calm), SmallImageType.ICON).build())
                .setMonochromaticImage(MonochromaticImage.Builder(Icon.createWithResource(this, R.drawable.pet_calm_mono)).build())
                .setText(PlainComplicationText.Builder(label).build())
                .build()

            ComplicationType.SMALL_IMAGE -> SmallImageComplicationData.Builder(
                smallImage = SmallImage.Builder(Icon.createWithResource(this, R.drawable.pet_calm), SmallImageType.ICON).build(),
                contentDescription = desc
            ).build()

            ComplicationType.MONOCHROMATIC_IMAGE -> MonochromaticImageComplicationData.Builder(
                monochromaticImage = MonochromaticImage.Builder(Icon.createWithResource(this, R.drawable.pet_calm_mono)).build(),
                contentDescription = desc
            ).build()

            else -> ShortTextComplicationData.Builder(
                text = PlainComplicationText.Builder(label).build(),
                contentDescription = desc
            ).build()
        }
    }
}

class HeartRateComplicationService : SuspendingComplicationDataSourceService() {

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData {
        val repository = (application as OmamoriWearApplication).repository
        repository.awaitInitialized()
        val uiState = repository.uiState.value.forGlance()
        val bpm = uiState.snapshot.currentHeartRateBpm
        val delta = uiState.evaluation.deltaFromRestingBpm
        val calmScore = uiState.evaluation.calmScore.toFloat().coerceIn(0f, 100f)
        val motion = uiState.snapshot.motionState
        val state = uiState.evaluation.state

        val display = resolveHeartRateDisplayText(
            context = this,
            bpm = bpm,
            delta = delta,
            motion = motion,
            state = state
        )
        val tapAction = launchWatchAppPendingIntent(
            context = this,
            openBreathing = false
        )
        val text = PlainComplicationText.Builder(display).build()

        return when (request.complicationType) {
            ComplicationType.RANGED_VALUE -> RangedValueComplicationData.Builder(
                value = calmScore,
                min = 0f,
                max = 100f,
                contentDescription = text
            )
                .setText(text)
                .setValidTimeRange(readingValidity(uiState.glanceExpiresAt))
                .setTapAction(tapAction)
                .build()

            else -> ShortTextComplicationData.Builder(
                text = text,
                contentDescription = text
            )
                .setValidTimeRange(readingValidity(uiState.glanceExpiresAt))
                .setTapAction(tapAction)
                .build()
        }
    }

    override fun getPreviewData(type: ComplicationType): ComplicationData {
        val previewLabel = getString(R.string.comp_calm_bpm, 68, "+2")
        val text = PlainComplicationText.Builder(previewLabel).build()
        return when (type) {
            ComplicationType.RANGED_VALUE -> RangedValueComplicationData.Builder(
                value = 88f,
                min = 0f,
                max = 100f,
                contentDescription = text
            ).setText(text).build()
            else -> ShortTextComplicationData.Builder(
                text = text,
                contentDescription = text
            ).build()
        }
    }
}

/** 心拍の数値（text）と、いまの状態の言葉（title）。文字盤の左のゲージと中央の枠が、それぞれ片方を使う。 */
class WatchFaceHeartRateComplicationService : SuspendingComplicationDataSourceService() {

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData {
        val repository = (application as OmamoriWearApplication).repository
        repository.awaitInitialized()
        val uiState = repository.glanceState()
        val judged = uiState.glanceJudgement()
        return buildData(
            request.complicationType,
            resolveWatchFaceHeartRateDisplay(
                uiState.snapshot.currentHeartRateBpm,
                uiState.snapshot.motionState,
                judged.state,
                uiState.monitoringPause,
                judged.petHeartRateColor,
                uiState.snapshot.activityLevel
            ),
            launchWatchAppPendingIntent(this, openBreathing = false),
            uiState.glanceExpiresAt
        )
    }

    override fun getPreviewData(type: ComplicationType): ComplicationData? =
        if (type == ComplicationType.SHORT_TEXT || type == ComplicationType.RANGED_VALUE) {
            buildData(type, resolveWatchFaceHeartRateDisplay(68, MotionState.STILL_CONFIRMED, OmamoriState.CALM))
        } else null

    /**
     * RANGED_VALUE の値は文字盤のハートが打つ間隔（bpm）。文字盤は文字列を数値にできないため、
     * 数値はこの値で渡し、表示用の文字と状況は従来どおり text / title で渡す。
     * 心拍が高めかどうかは値の小数部に入れる（[WatchFaceHeartRateDisplay.gaugeValue]）。
     * 言葉の下に添える動きは、同じ理由で範囲の下限に入れる（[WatchFaceMovement.code]）。
     */
    private fun buildData(
        type: ComplicationType,
        display: WatchFaceHeartRateDisplay,
        tapAction: PendingIntent? = null,
        expiresAt: Long? = null
    ): ComplicationData {
        val contextLabel = getString(display.contextLabelRes)
        val text = PlainComplicationText.Builder(display.bpmText).build()
        val description = PlainComplicationText.Builder(
            display.movement.labelRes?.let {
                getString(R.string.comp_heart_description_moving, display.bpmText, getString(it), contextLabel)
            } ?: getString(R.string.comp_heart_description, display.bpmText, contextLabel)
        ).build()
        val title = PlainComplicationText.Builder(contextLabel).build()
        return if (type == ComplicationType.RANGED_VALUE) {
            RangedValueComplicationData.Builder(
                value = display.gaugeValue,
                min = display.movement.code,
                max = 200f,
                contentDescription = description
            )
                .setText(text)
                .setTitle(title)
                .setValidTimeRange(readingValidity(expiresAt))
                .setTapAction(tapAction)
                .build()
        } else {
            ShortTextComplicationData.Builder(text = text, contentDescription = description)
                .setValidTimeRange(readingValidity(expiresAt))
                .setTitle(title)
                .setTapAction(tapAction)
                .build()
        }
    }
}

/** 前夜の睡眠スコア。phone から届いた値を、日付が変わるまで出す。 */
/**
 * 右のゲージの色を選ぶ値。文字盤は文字列や真偽値を受け取れないので、範囲の下限に入れる。
 * `watchface.xml` の条件と対になっている。記録がなければ 0（弧を描かない）。
 */
internal fun sleepGaugeCode(score: Int?, short: Boolean): Float = when {
    score == null -> 0f
    short -> -2f
    else -> -1f
}

class SleepScoreComplicationService : SuspendingComplicationDataSourceService() {

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        val repository = (application as OmamoriWearApplication).repository
        repository.awaitInitialized()
        val uiState = repository.uiState.value
        val score = uiState.currentSleepScore()
        return buildData(
            request.complicationType,
            score,
            uiState.sleepShort,
            launchWatchAppPendingIntent(this, openBreathing = false),
            uiState.sleepScoreValidUntilEpochMs.takeIf { score != null }
        )
    }

    override fun getPreviewData(type: ComplicationType): ComplicationData? = buildData(type, 82, short = false)

    private fun buildData(
        type: ComplicationType,
        score: Int?,
        short: Boolean,
        tapAction: PendingIntent? = null,
        expiresAt: Long? = null
    ): ComplicationData? {
        val text = PlainComplicationText.Builder(score?.toString() ?: "--").build()
        val description = PlainComplicationText.Builder(
            when {
                score == null -> getString(R.string.comp_sleep_missing)
                short -> getString(R.string.comp_sleep_description_short, score)
                else -> getString(R.string.comp_sleep_description, score)
            }
        ).build()
        val icon = MonochromaticImage.Builder(Icon.createWithResource(this, R.drawable.ic_sleep_complication)).build()
        return when (type) {
            ComplicationType.RANGED_VALUE -> RangedValueComplicationData.Builder(
                value = (score ?: 0).toFloat(),
                min = sleepGaugeCode(score, short),
                max = 100f,
                contentDescription = description
            )
                .setText(text)
                .setMonochromaticImage(icon)
                .setValidTimeRange(readingValidity(expiresAt))
                .setTapAction(tapAction)
                .build()

            ComplicationType.SHORT_TEXT -> ShortTextComplicationData.Builder(text, description)
                .setMonochromaticImage(icon)
                .setValidTimeRange(readingValidity(expiresAt))
                .setTapAction(tapAction)
                .build()

            else -> null
        }
    }
}
