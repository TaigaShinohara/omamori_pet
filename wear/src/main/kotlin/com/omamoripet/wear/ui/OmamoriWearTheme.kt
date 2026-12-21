package com.omamoripet.wear.ui

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.LineBreak
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Typography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Wear の色の正本。タイル（ProtoLayout）も同じ値をここから読む。 */
internal val OmamoriWearColorScheme = ColorScheme(
    primary = Color(0xFFFFB69B),
    primaryDim = Color(0xFFDF917B),
    onPrimary = Color(0xFF411D22),
    primaryContainer = Color(0xFF65323B),
    onPrimaryContainer = Color(0xFFFFE1D3),
    secondary = Color(0xFF93C7B5),
    secondaryDim = Color(0xFF76AA98),
    onSecondary = Color(0xFF0B251D),
    secondaryContainer = Color(0xFF20434A),
    onSecondaryContainer = Color(0xFFD3EFEB),
    tertiary = Color(0xFFE8B878),
    tertiaryDim = Color(0xFFC8995C),
    onTertiary = Color(0xFF2E1E08),
    tertiaryContainer = Color(0xFF473317),
    onTertiaryContainer = Color(0xFFF7DEC0),
    background = Color(0xFF1B1222),
    onBackground = Color(0xFFF9E9D6),
    surfaceContainerLow = Color(0xFF291D30),
    surfaceContainer = Color(0xFF38263D),
    surfaceContainerHigh = Color(0xFF50334D),
    onSurface = Color(0xFFF9E9D6),
    onSurfaceVariant = Color(0xFFE8D2D7),
    outline = Color(0xFFB88496),
    outlineVariant = Color(0xFF80576C),
    error = Color(0xFFF2B8B5),
    errorDim = Color(0xFFD99B97),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC)
)

/**
 * 日本語の改行（アート方針 §5）。文節の切れ目で折り返す（語の途中で割らない）。
 * Wear OS 5（API 34）以降で文節の判定が効くが、判定が甘い語もあるので、
 * 割れては困る塊は文言側で WORD JOINER（U+2060）と NO-BREAK SPACE（U+00A0）でまとめる。
 */
private val HeadingLineBreak = LineBreak(
    strategy = LineBreak.Strategy.Balanced,
    strictness = LineBreak.Strictness.Strict,
    wordBreak = LineBreak.WordBreak.Phrase
)

private val BodyLineBreak = LineBreak(
    strategy = LineBreak.Strategy.HighQuality,
    strictness = LineBreak.Strictness.Strict,
    wordBreak = LineBreak.WordBreak.Phrase
)

/** 見出し系（display・title・numeral を除く）と本文系（body・label）に改行の決まりを当てる。 */
private val OmamoriWearTypography = Typography().let { t ->
    t.copy(
        displayLarge = t.displayLarge.copy(lineBreak = HeadingLineBreak),
        displayMedium = t.displayMedium.copy(lineBreak = HeadingLineBreak),
        displaySmall = t.displaySmall.copy(lineBreak = HeadingLineBreak),
        titleLarge = t.titleLarge.copy(lineBreak = HeadingLineBreak),
        titleMedium = t.titleMedium.copy(lineBreak = HeadingLineBreak),
        titleSmall = t.titleSmall.copy(lineBreak = HeadingLineBreak),
        labelLarge = t.labelLarge.copy(lineBreak = BodyLineBreak),
        labelMedium = t.labelMedium.copy(lineBreak = BodyLineBreak),
        labelSmall = t.labelSmall.copy(lineBreak = BodyLineBreak),
        bodyLarge = t.bodyLarge.copy(lineBreak = BodyLineBreak),
        bodyMedium = t.bodyMedium.copy(lineBreak = BodyLineBreak),
        bodySmall = t.bodySmall.copy(lineBreak = BodyLineBreak),
        bodyExtraSmall = t.bodyExtraSmall.copy(lineBreak = BodyLineBreak)
    )
}

/**
 * システムのアニメーション倍率設定（Reduced Motion）を Wear 画面へ伝達する CompositionLocal。
 */
val LocalWearAnimationsEnabled = compositionLocalOf { true }

@Composable
fun OmamoriWearTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val animationsEnabled by produceState(initialValue = true, context) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                Settings.Global.getFloat(
                    context.contentResolver,
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1f
                ) > 0f
            }.getOrDefault(true)
        }
    }

    CompositionLocalProvider(LocalWearAnimationsEnabled provides animationsEnabled) {
        MaterialTheme(
            colorScheme = OmamoriWearColorScheme,
            typography = OmamoriWearTypography,
            content = content
        )
    }
}
