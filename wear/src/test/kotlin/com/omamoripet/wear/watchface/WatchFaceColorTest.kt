package com.omamoripet.wear.watchface

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.omamoripet.shared.model.PetPalette
import com.omamoripet.wear.ui.OmamoriWearColorScheme
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import org.w3c.dom.Node

/**
 * Watch Face Format はアプリのテーマを参照できないため、watchface モジュールは色を手で写している。
 * ウォッチフェイスは JVM で描けないので、書かれた値を Wear テーマと照合する。
 */
class WatchFaceColorTest {

    private val theme = OmamoriWearColorScheme
    private val face = File("../watchface/src/main/res/raw/watchface.xml")
    private val preview = File("../watchface/src/main/res/drawable/watchface_preview.xml")

    @Test
    fun backgroundIsTheThemeBackground() {
        val scene = parse(face).getElementsByTagName("Scene").item(0) as Element
        assertEquals("#FF${theme.background.rgb()}", scene.getAttribute("backgroundColor"))
        assertEquals(theme.background.rgb(), colorsIn(preview).first())
    }

    @Test
    fun paperLayersStayBehindTheComplicationAndDisappearInAmbient() {
        val scene = parse(face).getElementsByTagName("Scene").item(0) as Element
        val children = scene.childNodes
        val layers = (0 until children.length).mapNotNull { children.item(it) as? Element }
            .takeWhile { it.tagName != "ComplicationSlot" }
            .filter { part ->
                val oval = part.getElementsByTagName("Ellipse").item(0) as? Element
                oval?.getAttribute("height")?.toIntOrNull() in 80..96
            }
        assertEquals(3, layers.size)
        layers.forEach { assertEquals(0, ambientAlpha(it)) }
    }

    /** テーマの役割の色か、ペット固有の色（体・眠りの姿）か、目の白と常時表示の黒だけを使う。 */
    @Test
    fun colorsComeFromTheThemeOrThePet() {
        val themeColors = listOf(
            theme.background, theme.surfaceContainer, theme.surfaceContainerHigh, theme.outline,
            theme.outlineVariant, theme.onSurface, theme.onSurfaceVariant, theme.primary, theme.secondary,
            theme.tertiary, theme.error
        ).map { it.rgb() }
        val petColors = listOf(
            PetPalette.BODY_YELLOW_ARGB, PetPalette.BODY_RED_ARGB, PetPalette.BODY_PURPLE_ARGB
        ).map { "%06X".format(it and 0xFFFFFF) }
        val restingPet = colorsIn(File("src/main/res/drawable/pet_resting.xml"))
        val allowed = (themeColors + petColors + restingPet + "FFFFFF" + "000000").toSet()

        listOf(face, preview).forEach { file ->
            assertEquals("${file.name} のテーマにない色", emptyList<String>(), colorsIn(file).filter { it !in allowed }.distinct())
        }
    }

    /** 心拍のハートは Wear ホームと同じ `onSurfaceVariant`。緑はペットの状態の色なので、目印には使わない。 */
    @Test
    fun heartMatchesTheHomeScreen() {
        val expected = "#FF${theme.onSurfaceVariant.rgb()}"
        val images = parse(face).getElementsByTagName("PartImage")
        // 枠の種類（RANGED_VALUE・SHORT_TEXT・EMPTY）ごとに 1 つずつ、すべて同じ色で描く
        val hearts = (0 until images.length).map { images.item(it) as Element }
            .filter { image ->
                (image.getElementsByTagName("Image").item(0) as Element).getAttribute("resource") == "ic_watchface_heart"
            }
        assertEquals(3, hearts.size)
        for (heart in hearts) {
            assertEquals(expected, heart.getAttribute("tintColor"))
            // 図形なので、常時表示の黒地でも 3:1 以上
            val ratio = contrastOnBlack(expected.removePrefix("#").toLong(16), ambientAlpha(heart) / 255.0)
            assertTrue("常時表示のハートが ${"%.2f".format(ratio)}:1", ratio >= 3.0)
        }

        val paths = parse(preview).getElementsByTagName("path")
        val previewHeart = (0 until paths.length).map { paths.item(it) as Element }
            .single { it.getAttribute("android:pathData").startsWith("M87,149 ") }
        assertEquals("#${theme.onSurfaceVariant.rgb()}", previewHeart.getAttribute("android:strokeColor"))
    }

    /** 常時表示は黒地に薄めて出すので、読ませる文字は 4.5:1 以上を保つ。 */
    @Test
    fun ambientTextStaysReadable() {
        val fonts = parse(face).getElementsByTagName("Font")
        var checked = 0
        for (index in 0 until fonts.length) {
            val font = fonts.item(index) as Element
            val argb = font.getAttribute("color").removePrefix("#").toLong(16)
            var alpha = (argb shr 24 and 0xFF) / 255.0
            var node: Node? = font.parentNode
            while (node is Element) {
                alpha *= ambientAlpha(node) / 255.0
                node = node.parentNode
            }
            if (alpha == 0.0) continue
            checked++
            val ratio = contrastOnBlack(argb, alpha)
            assertTrue("常時表示の文字 ${font.getAttribute("color")} が ${"%.2f".format(ratio)}:1", ratio >= 4.5)
        }
        assertTrue("常時表示の文字が見つからない", checked > 0)
    }

    /** その要素の常時表示の濃さ。指定がなければ通常時の alpha（省略は 255）。 */
    private fun ambientAlpha(element: Element): Int {
        val children = element.childNodes
        for (index in 0 until children.length) {
            val child = children.item(index) as? Element ?: continue
            if (child.tagName == "Variant" && child.getAttribute("mode") == "AMBIENT" &&
                child.getAttribute("target") == "alpha"
            ) {
                return child.getAttribute("value").toInt()
            }
        }
        return element.getAttribute("alpha").ifEmpty { "255" }.toInt()
    }

    private fun contrastOnBlack(argb: Long, alpha: Double): Double {
        fun linear(shift: Int): Double {
            val value = (argb shr shift and 0xFF) * alpha / 255.0
            return if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
        }
        val luminance = 0.2126 * linear(16) + 0.7152 * linear(8) + 0.0722 * linear(0)
        return (luminance + 0.05) / 0.05
    }

    private fun Color.rgb(): String = "%06X".format(toArgb() and 0xFFFFFF)

    /** `#RRGGBB` と `#AARRGGBB` の色の部分。コメントは除く。 */
    private fun colorsIn(file: File): List<String> =
        Regex("#(?:[0-9A-Fa-f]{2})?([0-9A-Fa-f]{6})\\b")
            .findAll(file.readText().replace(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), ""))
            .map { it.groupValues[1].uppercase() }
            .toList()

    private fun parse(file: File) = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
}
