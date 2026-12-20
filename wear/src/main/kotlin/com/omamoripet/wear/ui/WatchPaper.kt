package com.omamoripet.wear.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate

// Keep the original pet's touch target and the height of the scrolling list.
// Only draw beside the avatar, never into the time or caption above/below it.
internal fun Modifier.watchPaper(breath: (() -> Float)? = null): Modifier = drawWithCache {
    val colors = if (breath == null) {
        listOf(Color(0xFF293458), Color(0xFF3C4976), Color(0xFF59699F))
    } else {
        listOf(Color(0xFF203C49), Color(0xFF2A5057), Color(0xFF37676B))
    }
    val layers = colors.indices.map { i ->
        val x = size.width * (0.91f - i * 0.17f)
        val y = size.height * (0.49f - i * 0.035f)
        Path().apply {
            moveTo(-x, 0f)
            cubicTo(-x, -y * 0.65f, -x * 0.45f, -y, 0f, -y)
            cubicTo(x * 0.58f, -y, x, -y * 0.4f, x, 0f)
            cubicTo(x, y * 0.7f, x * 0.3f, y, 0f, y)
            cubicTo(-x * 0.54f, y, -x, y * 0.46f, -x, 0f)
            close()
        }
    }
    onDrawBehind {
        val opening = breath?.invoke() ?: 1f
        translate(center.x, center.y) {
            layers.forEachIndexed { i, layer ->
                scale(1f - (1f - opening) * (0.18f - i * 0.03f), 1f, Offset.Zero) {
                    drawPath(layer, colors[i])
                }
            }
            if (breath == null) {
                val moon = Offset(size.width * 0.62f, -size.height * 0.12f)
                drawCircle(Color(0xFFFFE7B5), size.width * 0.083f, moon)
                drawCircle(colors[1], size.width * 0.073f, moon + Offset(size.width * 0.032f, -size.height * 0.023f))
            }
        }
    }
}
