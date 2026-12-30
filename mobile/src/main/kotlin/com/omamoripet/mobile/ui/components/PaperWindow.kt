package com.omamoripet.mobile.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import com.omamoripet.mobile.ui.theme.LocalAnimationsEnabled
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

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

private val skies = mapOf(
    Sky.DAWN to listOf(0xFF78495F, 0xFFA66878, 0xFFDB9293, 0xFFFFC8B2, 0xFFFFE6CD).map { Color(it) },
    Sky.MORNING to sunrise,
    Sky.DAY to listOf(0xFF225367, 0xFF34778D, 0xFF5FA7B2, 0xFF9AD5D7, 0xFFDBF0DF).map { Color(it) },
    Sky.DUSK to listOf(0xFF542E56, 0xFF8B355B, 0xFFC45054, 0xFFF78859, 0xFFFFCA83).map { Color(it) },
    Sky.NIGHT to moonlight,
    Sky.MIDNIGHT to listOf(0xFF171E3B, 0xFF242E57, 0xFF34426F, 0xFF485D8E, 0xFF829ACA).map { Color(it) }
)

private fun DrawScope.seasonDetail(season: Season, ink: Color) {
    when (season) {
        Season.SPRING -> {
            repeat(5) {
                rotate(it * 72f, Offset.Zero) {
                    drawOval(ink, Offset(-4f, -12f), Size(8f, 13f))
                }
            }
            drawCircle(Color(0xFFF4AB69), 2.5f, Offset.Zero)
        }
        Season.SUMMER -> {
            drawCircle(ink, 3f, Offset.Zero)
            drawCircle(ink, 1.6f, Offset(11f, -12f))
            drawCircle(ink, 2f, Offset(-12f, -22f))
        }
        Season.AUTUMN -> repeat(5) {
            rotate((it - 2) * 28f, Offset.Zero) {
                drawOval(ink, Offset(-3f, -18f), Size(6f, 19f))
            }
        }
        Season.WINTER -> repeat(3) {
            rotate(it * 60f, Offset.Zero) {
                drawLine(ink, Offset(0f, -8f), Offset(0f, 8f), 1.7f)
            }
        }
    }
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

// Generate fibres only on cache invalidation. A stable seed keeps the grain still during breathing.
private fun fibres(width: Float, height: Float, unit: Float): Path = Path().apply {
    val random = Random(41)
    repeat(900) {
        val x = (random.nextFloat() - 0.5f) * width
        val y = (random.nextFloat() - 0.5f) * height
        moveTo(x, y)
        relativeLineTo(unit * (1f + random.nextFloat() * 3f), unit * (random.nextFloat() - 0.5f) * 3f)
    }
}

// Bound the paper buffers at the previous pixel budget. Keep the pet at native resolution.
internal fun paperCacheScale(width: Float, height: Float): Float =
    sqrt(1_200_000f / (width * height)).coerceAtMost(1f)

private fun DrawScope.drawCentered(layer: GraphicsLayer) {
    translate(-layer.size.width / 2f, -layer.size.height / 2f) { drawLayer(layer) }
}

private fun DrawScope.sheet(path: Path, color: Color) {
    translate(top = 2.dp.toPx()) { drawPath(path, Color.Black.copy(alpha = 0.12f)) }
    drawPath(path, color)
}

// Each cut has its own ridge and valley. The outer sheets extend to the sides of the page.
private fun cut(x: Float, y: Float, i: Int) = Path().apply {
    val bend = if (i % 2 == 0) 0.12f else -0.11f
    moveTo(-x, -y * 0.18f)
    cubicTo(-x, -y * (0.74f + bend), -x * 0.37f, -y * 1.05f, x * bend, -y * 0.95f)
    cubicTo(x * 0.58f, -y * (1f - bend), x * 1.05f, -y * 0.54f, x, y * bend)
    cubicTo(x * 0.96f, y * 0.54f, x * (0.42f + bend), y * 0.99f, -x * bend, y * 0.97f)
    cubicTo(-x * 0.53f, y * (0.91f + bend), -x, y * 0.49f, -x, -y * 0.18f)
    close()
}

/** 開始と停止の両方を見せるため、文字サイズに先立って絵の面積を調整する。 */
@Composable
internal fun useShortPaperWindow(): Boolean {
    val height = LocalWindowInfo.current.containerSize.height
    return with(LocalDensity.current) {
        height > 0 && (height.toDp() < 640.dp || (height.toDp() < 760.dp && fontScale >= 1.5f))
    }
}

@Composable
internal fun PaperWindow(
    breath: (() -> Float)? = null,
    reaction: Int = 0,
    idle: Boolean = false,
    compact: Boolean = false,
    shortWindow: Boolean = false,
    scroll: ScrollState? = null,
    tap: Int = 0,
    content: @Composable () -> Unit
) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val scene = if (breath == null) LocalPaperScene.current else null
    val colors = remember(scene, dark, breath != null) {
        if (scene == null) paperColors(dark, breath != null)
        else skies.getValue(scene.sky).map {
            if (dark) lerp(it, Color(0xFF101935), 0.36f) else it
        }
    }
    val surface = MaterialTheme.colorScheme.surface
    val animate = LocalAnimationsEnabled.current
    val tilt = if (scroll != null) paperTilt(tap, animate) else null
    val ripple = remember { Animatable(0f) }
    val breeze = remember { Animatable(0f) }
    val lifecycle = LocalLifecycleOwner.current
    LaunchedEffect(idle, animate, lifecycle) {
        breeze.snapTo(0f)
        if (idle && animate) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                breeze.snapTo(0f)
                while (true) {
                    delay(24_000L)
                    breeze.animateTo(0f, keyframes {
                        durationMillis = 2_600
                        1f at 1_300
                    })
                }
            }
        }
    }
    LaunchedEffect(reaction, animate) {
        ripple.snapTo(0f)
        if (animate && reaction > 0) {
            ripple.animateTo(0f, keyframes {
                durationMillis = 900
                1f at 210
                0.24f at 560
            })
        }
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxWidth().height(
            when {
                shortWindow -> 120.dp
                breath == null || compact -> 196.dp
                else -> 276.dp
            }
        )
            .clipToBounds()
    ) {
        // ペットの瞬きや視線移動では切り絵を再描画しない。
        // 深呼吸では各層の倍率が違うため、背景全体は固定しない。
        val paper = if (animate && breath == null) {
            Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        } else Modifier
        Spacer(Modifier.matchParentSize().then(paper)
            .drawWithCache {
                val leaf = sprig()
                val center = Offset(size.width / 2, size.height / 2)
                val sides = floatArrayOf(-1f, 1f)
                val unit = min(size.width / 342f, size.height / 200f)
                val grain = fibres(size.width, size.height, unit)
                val stroke = Stroke(width = 0.55f * unit)
                val shadows = List(3) { Stroke((it + 1) * 3f * unit) }
                val layers = colors.indices.map { i ->
                    cut(size.width * (0.60f - i * 0.082f), size.height * (0.49f - i * 0.044f), i)
                }
                val light = Offset(size.width * 0.24f, -size.height * 0.18f)
                val night = scene?.let { it.sky == Sky.NIGHT || it.sky == Sky.MIDNIGHT } ?: dark
                val leafInk = when (scene?.season) {
                    Season.SPRING -> Color(0xFFFFDBE1)
                    Season.SUMMER -> Color(0xFF98CBA1)
                    Season.AUTUMN -> Color(0xFFE99A50)
                    Season.WINTER -> Color(0xFFD2E3F4)
                    null -> colors[2]
                }
                val glow = Brush.radialGradient(
                    listOf(Color(0xFFFFF9D9), Color.Transparent), light, size.minDimension * 0.65f
                )
                val shade = Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.18f), Color.Transparent, Color.White.copy(alpha = 0.1f)),
                    startY = -center.y, endY = center.y
                )
                fun DrawScope.drawSheet(i: Int, layer: Path) {
                    drawPath(layer, colors[i])
                    drawPath(layer, shade)
                    // A narrow inset shadow along each cut edge.
                    clipPath(layer) {
                        for (shadow in shadows) {
                            drawPath(layer, Color.Black.copy(alpha = 0.065f), style = shadow)
                        }
                    }
                }
                fun DrawScope.drawTexture(pulse: Float) {
                    clipPath(layers.first()) {
                        drawPath(grain, Color.White.copy(alpha = 0.18f), style = stroke)
                        drawPath(layers.first(), glow, alpha = (if (dark) 0.12f else 0.30f) + pulse * 0.36f)
                    }
                }
                // 縮小すると画面外の端も見えるので、紙全体を原点の周りに記録する。
                val paperScale = paperCacheScale(size.width, size.height)
                fun recordPaper(path: Path, paint: DrawScope.() -> Unit): GraphicsLayer {
                    val bounds = path.getBounds()
                    val w = ceil(maxOf(-bounds.left, bounds.right) * paperScale).toInt() + 1
                    val h = ceil(maxOf(-bounds.top, bounds.bottom) * paperScale).toInt() + 1
                    return obtainGraphicsLayer().apply {
                        compositingStrategy = androidx.compose.ui.graphics.layer.CompositingStrategy.Offscreen
                        record(size = IntSize(w * 2, h * 2)) {
                            translate(w.toFloat(), h.toFloat()) {
                                scale(paperScale, pivot = Offset.Zero) { paint() }
                            }
                        }
                    }
                }
                // 1分間の呼吸用。半分未満の解像度になる場合、初回の短い体験、動きの軽減時は追加バッファを使わない。
                val cacheBreath = animate && breath != null && !compact && paperScale >= 0.5f
                val sheets = if (cacheBreath) layers.mapIndexed { i, path ->
                    recordPaper(path) { drawSheet(i, path) }
                } else null
                val texture = if (cacheBreath) recordPaper(layers.first()) { drawTexture(0f) } else null
                val hollow = Path().apply {
                    moveTo(-center.x, size.height * 0.11f)
                    cubicTo(-center.x * 0.54f, size.height * 0.14f, -center.x * 0.35f, center.y, 0f, center.y)
                    cubicTo(center.x * 0.41f, center.y, center.x * 0.64f, size.height * 0.32f, center.x, size.height * 0.18f)
                    lineTo(center.x, center.y)
                    lineTo(-center.x, center.y)
                    close()
                }
                val frame = if (breath != null && !compact) {
                    if (dark) Color(0xFF142932) else Color(0xFFEEF2E5)
                } else surface
                onDrawBehind {
                    val closed = if (animate && breath != null) 1f - breath().coerceIn(0f, 1f) else 0f
                    val pulse = if (animate) ripple.value else 0f
                    val wind = if (animate && idle) breeze.value * 3f else 0f
                    val dx = if (animate) (tilt?.value ?: 0f) * unit else 0f
                    val dy = if (animate) min((scroll?.value ?: 0) * 0.05f, unit * 8f) else 0f
                    translate(center.x, center.y) {
                        layers.forEachIndexed { i, layer ->
                            val opening = 1f - closed * (0.13f + i * 0.048f)
                            translate(dx * i, dy * i / 4f) {
                                scale(opening, pivot = Offset.Zero) {
                                    val cached = sheets?.get(i)
                                    if (cached == null) drawSheet(i, layer)
                                    else scale(1f / paperScale, pivot = Offset.Zero) { drawCentered(cached) }
                                }
                            }
                        }
                        scale(1f - closed * 0.13f, pivot = Offset.Zero) {
                            if (texture != null && pulse == 0f) {
                                scale(1f / paperScale, pivot = Offset.Zero) { drawCentered(texture) }
                            } else drawTexture(pulse)
                        }
                        if (breath == null) {
                            val sun = light + Offset(dx * 4f, dy)
                            val ivory = Color(0xFFFFF1C3)
                            drawCircle(ivory, 16f * unit, sun)
                            if (night && scene?.season != Season.AUTUMN) {
                                drawCircle(colors.last(), 15f * unit, sun + Offset(6f * unit, -4f * unit))
                            }
                            if (scene?.sky == Sky.DAWN) {
                                val fog = ivory.copy(alpha = 0.46f)
                                drawOval(fog, sun + Offset(-30f, 4f) * unit, Size(67f * unit, 5f * unit))
                                drawOval(fog, sun + Offset(-22f, 11f) * unit, Size(42f * unit, 3f * unit))
                            }
                            if (scene?.sky == Sky.DAY && scene.season == Season.SUMMER) {
                                val cloud = Offset(-0.266f * size.width, -34f * unit)
                                drawCircle(ivory, 9f * unit, cloud)
                                drawCircle(ivory, 6f * unit, cloud + Offset(10f, 3f) * unit)
                                drawOval(ivory, cloud + Offset(-20f, 2f) * unit, Size(40f * unit, 8f * unit))
                            }
                            if (scene?.sky == Sky.MIDNIGHT) {
                                repeat(7) { i ->
                                    drawCircle(ivory, unit * (1f + i % 2 * 0.5f),
                                        Offset(-size.width * (0.19f + i * 0.031f), -unit * (22 + i * 17 % 31)))
                                }
                            }
                        }
                        for (side in sides) {
                            translate(side * size.width * 0.35f - dx * 3f, size.height * 0.34f - dy * 0.3f) {
                                rotate(wind + side * (8f + pulse * 10f + closed * 5f), Offset.Zero) {
                                    scale(-side * unit, unit * (1f + side * 0.12f), pivot = Offset.Zero) {
                                        sheet(leaf, leafInk)
                                        if (scene != null) translate(-12f, -87f) {
                                            seasonDetail(scene.season, if (scene.season == Season.AUTUMN)
                                                Color(0xFFB64936) else Color(0xFFFFF4D5))
                                        }
                                        translate(26f, 15f) {
                                            rotate(24f, Offset.Zero) {
                                                sheet(leaf, if (dark) colors.first() else Color(0xFFFFF3D9))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        drawPath(hollow, frame)
                    }
                }
            }
        )
        content()
    }
}

@Composable
internal fun PaperHills(
    compact: Boolean = false,
    shortWindow: Boolean = false,
    moon: Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.5f,
    watch: Boolean = false
) {
    val colors = paperColors(moon, false)
    Spacer(Modifier.fillMaxWidth().height(if (compact) 32.dp else 54.dp).drawWithCache {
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
            val sun = Offset(w * 0.68f, h * 0.35f)
            drawCircle(Color(0xFFFFF1C3), h * 0.25f, sun)
            if (moon) drawCircle(colors.last(), h * 0.23f, sun + Offset(h * 0.10f, -h * 0.06f))
            hills.forEachIndexed { i, path -> sheet(path, colors[2 - i]) }
            if (watch) {
                val strap = Color(0xFFFFEBC8)
                drawRoundRect(strap, center - Offset(h * 0.15f, h * 0.46f),
                    Size(h * 0.30f, h * 0.92f), CornerRadius(h * 0.08f))
                drawCircle(colors.first(), h * 0.32f)
                drawCircle(strap, h * 0.26f)
                drawLine(colors.first(), center, center + Offset(0f, -h * 0.17f), 2.dp.toPx())
                drawLine(colors.first(), center, center + Offset(h * 0.11f, h * 0.06f), 2.dp.toPx())
            }
        }
    })
}
