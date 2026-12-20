package com.omamoripet.mobile.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.omamoripet.mobile.ui.theme.LocalAnimationsEnabled

// Decorative paper only. Health and feeling colours belong to the avatar.
private val sunrise = listOf(0xFF71344C, 0xFFA8444C, 0xFFDF7755, 0xFFF7AA70, 0xFFFFDC9E).map { Color(it) }
private val moonlight = listOf(0xFF30365F, 0xFF46497D, 0xFF59699F, 0xFF758CC2, 0xFFA7B9DE).map { Color(it) }
private val mist = listOf(0xFF366D66, 0xFF659E91, 0xFF94C3AB, 0xFFCCDDBF, 0xFFFFF3D5).map { Color(it) }
private val nightMist = listOf(0xFF203C49, 0xFF2A5057, 0xFF37676B, 0xFF497D78, 0xFF63958C).map { Color(it) }

private fun paperColors(dark: Boolean, breathing: Boolean) = when {
    dark && breathing -> nightMist
    breathing -> mist
    dark -> moonlight
    else -> sunrise
}

private fun sprig() = Path().apply {
    moveTo(0f, 0f)
    quadraticTo(3f, -38f, -20f, -80f)
    quadraticTo(6f, -38f, 2f, 0f)
    close()
    repeat(3) { index ->
        val x = -index * index * 2f
        val y = -14f - index * 17f
        moveTo(x, y)
        quadraticTo(x - 23, y - 3, x - 28, y - 24)
        quadraticTo(x - 4, y - 22, x, y)
        moveTo(x, y - 4)
        quadraticTo(x - 2, y - 26, x + 14, y - 34)
        quadraticTo(x + 20, y - 15, x, y - 4)
    }
    moveTo(-13f, -64f)
    quadraticTo(-34f, -70f, -32f, -96f)
    quadraticTo(-12f, -85f, -13f, -64f)
}

private fun DrawScope.sheet(path: Path, color: Color) {
    translate(top = 3.dp.toPx()) { drawPath(path, Color.Black.copy(alpha = 0.13f)) }
    translate(top = 1.dp.toPx()) { drawPath(path, Color.Black.copy(alpha = 0.10f)) }
    drawPath(path, color)
}

/** The same phase clock drives both the window and the pet. No independent timer. */
@Composable
internal fun PaperWindow(
    breath: (() -> Float)? = null,
    content: @Composable () -> Unit
) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val colors = paperColors(dark, breath != null)
    val animate = LocalAnimationsEnabled.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxWidth().height(if (breath == null) 196.dp else 276.dp)
            .drawWithCache {
                val leaf = sprig()
                val sides = floatArrayOf(-1f, 1f)
                val layers = colors.indices.map { index ->
                    val x = size.width * (0.49f - index * 0.049f)
                    val y = size.height * (0.47f - index * 0.042f)
                    val tilt = if (index % 2 == 0) 0.12f else -0.10f
                    Path().apply {
                        moveTo(-x, 0f)
                        cubicTo(-x, -y * 0.66f, -x * 0.50f, -y, x * tilt, -y)
                        cubicTo(x * 0.67f, -y, x, -y * 0.58f, x, -y * tilt)
                        cubicTo(x, y * 0.65f, x * 0.41f, y, -x * tilt, y)
                        cubicTo(-x * 0.68f, y, -x, y * 0.54f, -x, 0f)
                    }
                }
                onDrawBehind {
                    val opening = if (animate && breath != null) 0.76f + 0.24f * breath() else 1f
                    translate(center.x, center.y) {
                        scale(opening, pivot = Offset.Zero) {
                            layers.forEachIndexed { i, layer -> sheet(layer, colors[i]) }
                            if (breath == null) {
                                val light = Offset(size.width * 0.225f, -size.height * 0.17f)
                                drawCircle(Color(0xFFFFF1C3), 16.dp.toPx(), light)
                                if (dark) drawCircle(colors.last(), 15.dp.toPx(), light + Offset(6.dp.toPx(), -4.dp.toPx()))
                            }
                        }
                        val unit = minOf(size.width / 342f, size.height / 200f)
                        for (side in sides) {
                            translate(side * size.width * 0.325f, size.height * 0.31f) {
                                scale(-side * unit, unit, pivot = Offset.Zero) {
                                    sheet(leaf, colors[2])
                                    translate(19f, 15f) { sheet(leaf, if (dark) colors.first() else Color(0xFFFFF3D9)) }
                                }
                            }
                        }
                    }
                }
            }
    ) { content() }
}

@Composable
internal fun PaperHills() {
    val colors = paperColors(MaterialTheme.colorScheme.surface.luminance() < 0.5f, false)
    Spacer(Modifier.fillMaxWidth().height(54.dp).drawWithCache {
        val sky = Brush.verticalGradient(listOf(colors.last(), colors[3]))
        val w = size.width
        val h = size.height
        val hills = (0..2).map { i ->
            val y = h * (0.42f + i * 0.2f)
            val rise = if (i == 1) -h else h
            Path().apply {
                moveTo(0f, y)
                cubicTo(w * 0.35f, y - rise, w * 0.56f, y + rise, w, y - rise / 4)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
        }
        onDrawBehind {
            drawRect(sky)
            drawCircle(Color(0xFFFFF1C3), h * 0.25f, Offset(w * 0.68f, h * 0.37f))
            hills.forEachIndexed { i, path -> drawPath(path, colors[2 - i]) }
        }
    })
}
