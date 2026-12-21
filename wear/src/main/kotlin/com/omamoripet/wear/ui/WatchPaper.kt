package com.omamoripet.wear.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.painterResource
import com.omamoripet.wear.R

// Keep the pet and its touch target at their original size. The vector is cached at
// full width so the breath only changes the canvas transform, never the layout.
@Composable
internal fun Modifier.watchPaper(breath: (() -> Float)? = null): Modifier {
    val paper = painterResource(if (breath == null) R.drawable.paper_backdrop else R.drawable.paper_mist)
    return drawWithCache {
        val landscape = Size(size.height * 300f / 116f, size.height)
        val left = (size.width - landscape.width) / 2f
        onDrawBehind {
            val opening = breath?.invoke()?.coerceIn(0f, 1f) ?: 1f
            scale(0.84f + opening * 0.16f, 1f) {
                translate(left = left) {
                    with(paper) { draw(landscape) }
                }
            }
        }
    }
}
