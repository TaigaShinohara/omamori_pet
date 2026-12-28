package com.omamoripet.wear.watchface

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.omamoripet.shared.model.PetPalette
import com.omamoripet.wear.complication.sleepGaugeCode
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
    private val paper = File("src/main/res/drawable/paper_backdrop.xml")
    private val face = File("../watchface/src/main/res/raw/watchface.xml")
    private val preview = File("../watchface/src/main/res/drawable/watchface_preview.xml")
    /** 左右の弧の色：心拍の赤み、睡眠の青み、睡眠が目標より短いときの赤み。 */
    private val gaugeColors = listOf("EAA6AD", "9DBBEA", "EE8168")
    private val paperPalettes = File("../scripts/watchface_paper.py")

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
                val image = part.getElementsByTagName("Image").item(0) as? Element
                image?.getAttribute("resource") == "paper_dusk"
            }
        val backdrop = layers.single()
        assertEquals(0, ambientAlpha(backdrop))
        assertEquals(225, backdrop.getAttribute("x").toInt() + backdrop.getAttribute("width").toInt() / 2)
        assertTrue(File(preview.parentFile, "paper_dusk.png").isFile)
        val previewXml = preview.readText()
        val paths = parse(paper).getElementsByTagName("path")
        for (index in 0 until paths.length) {
            val path = paths.item(index) as Element
            assertTrue(previewXml.contains(path.getAttribute("android:pathData")))
        }
    }

    /** ペットの状態が届いたら、体と同じ色みの切り絵を枠いっぱいに重ねる。範囲の外は実機で切れる。 */
    @Test
    fun paperFollowsThePetColor() {
        val slots = parse(face).getElementsByTagName("ComplicationSlot")
        val slot = (0 until slots.length).map { slots.item(it) as Element }.single { it.getAttribute("slotId") == "1" }
        val bounds = slot.getElementsByTagName("BoundingRoundBox").item(0) as Element
        val images = slot.getElementsByTagName("PartImage")
        val papers = (0 until images.length).map { images.item(it) as Element }.filter { resource(it).startsWith("paper_") }
        for (part in papers) {
            for (side in listOf("width", "height")) {
                assertEquals(slot.getAttribute(side), part.getAttribute(side))
                assertEquals(slot.getAttribute(side), bounds.getAttribute(side))
            }
            assertEquals(0, ambientAlpha(part))
            assertTrue(File(preview.parentFile, "${resource(part)}.png").isFile)
        }

        val expressions = slot.getElementsByTagName("Expression")
        val conditions = (0 until expressions.length).map { expressions.item(it) as Element }
            .associate { it.getAttribute("name") to it.textContent.trim() }
        val paperByBranch = papers.associate { part ->
            (part.parentNode as Element).getAttribute("expression") to resource(part)
        }
        assertEquals(
            mapOf(
                "paper_state_yellow" to "paper_yellow",
                "paper_state_red" to "paper_red",
                "paper_state_purple" to "paper_purple",
                "paper_state_resting" to "paper_gray",
                "paper_state_breathing" to "paper_mist",
                "" to "paper_green"
            ),
            paperByBranch
        )
        // 体の色と背景の色が、同じ値で切り替わる
        for (branch in paperByBranch.keys - "") {
            assertEquals(conditions.getValue(branch.removePrefix("paper_")), conditions.getValue(branch))
        }
    }

    /** 切り絵・テーマの役割の色か、ペット固有の色（体・眠りの姿）か、目の白と常時表示の黒だけを使う。 */
    @Test
    fun colorsComeFromTheThemeOrThePet() {
        val themeColors = listOf(
            theme.background, theme.surfaceContainer, theme.surfaceContainerHigh, theme.outline,
            theme.outlineVariant, theme.onSurface, theme.onSurfaceVariant, theme.primary, theme.secondary,
            theme.tertiary, theme.error
        ).map { it.rgb() }
        val petColors = listOf(
            PetPalette.BODY_GREEN_ARGB, PetPalette.BODY_YELLOW_ARGB, PetPalette.BODY_RED_ARGB, PetPalette.BODY_PURPLE_ARGB
        ).map { "%06X".format(it and 0xFFFFFF) }
        val restingPet = colorsIn(File("src/main/res/drawable/pet_resting.xml"))
        val allowed = (themeColors + petColors + restingPet + colorsIn(paper) + colorsIn(paperPalettes) + gaugeColors + "FFFFFF" + "000000").toSet()

        listOf(face, preview).forEach { file ->
            assertEquals("${file.name} のテーマにない色", emptyList<String>(), colorsIn(file).filter { it !in allowed }.distinct())
        }
    }

    /** 左右の目印は白で、ふだんは塗り、心拍が高めか睡眠が短いときだけ輪郭にする。 */
    @Test
    fun gaugeIconsAreFilledUnlessHighOrShort() {
        val images = parse(face).getElementsByTagName("PartImage")
        val icons = (0 until images.length).map { images.item(it) as Element }.filter { image ->
            resource(image).let { it.startsWith("ic_watchface_heart") || it.startsWith("ic_watchface_sleep") }
        }
        val outlinedIn = icons.filter { resource(it).endsWith("_outline") }.associate { icon ->
            resource(icon) to generateSequence(icon.parentNode) { it.parentNode }.filterIsInstance<Element>()
                .first { it.tagName == "Compare" }.getAttribute("expression")
        }
        assertEquals(mapOf("ic_watchface_heart_outline" to "heart_high", "ic_watchface_sleep_outline" to "sleep_short"), outlinedIn)
        // 専用心拍・短文・未設定、睡眠が足りている・未設定では塗り
        assertEquals(3, icons.count { resource(it) == "ic_watchface_heart" })
        assertEquals(2, icons.count { resource(it) == "ic_watchface_sleep" })
        for (icon in icons) {
            assertEquals("#FFFFFFFF", icon.getAttribute("tintColor"))
            // 図形なので、常時表示の黒地でも 3:1 以上
            val ratio = contrastOnBlack(0xFFFFFFFF, ambientAlpha(icon) / 255.0)
            assertTrue("常時表示の目印が ${"%.2f".format(ratio)}:1", ratio >= 3.0)
        }
    }

    /** 左右のゲージは下から上へ伸び、値がなければ描かず、常時表示では隠す。 */
    @Test
    fun sideGaugesFillUpwardAndDisappearInAmbient() {
        val slots = parse(face).getElementsByTagName("ComplicationSlot")
        val gauges = (0 until slots.length).map { slots.item(it) as Element }.filter { it.getAttribute("slotId") in setOf("4", "5") }
        assertEquals(listOf("heart_gauge_slot", "sleep_gauge_slot"), gauges.map { it.getAttribute("name") })
        for ((slot, start) in gauges.zip(listOf("236", "124"))) {
            // 実機はタップ範囲の外を描かないので、弧の下端まで枠全体を含める
            val bounds = slot.getElementsByTagName("BoundingBox").item(0) as Element
            assertEquals(slot.getAttribute("height"), bounds.getAttribute("height"))
            assertEquals(slot.getAttribute("width"), bounds.getAttribute("width"))
            val arcs = slot.getElementsByTagName("Arc")
            assertTrue(arcs.length > 0)
            for (index in 0 until arcs.length) {
                val arc = arcs.item(index) as Element
                assertEquals(start, arc.getAttribute("startAngle"))
                val part = arc.parentNode as Element
                val hidden = generateSequence(part) { it.parentNode as? Element }.take(2).any { ambientAlpha(it) == 0 }
                assertTrue("常時表示で弧が残る", hidden)
                if (arc.getElementsByTagName("Transform").length > 0) {
                    val transforms = part.getElementsByTagName("Transform")
                    assertTrue((0 until transforms.length).any { (transforms.item(it) as Element).getAttribute("target") == "alpha" })
                }
            }
        }
    }

    /** 弧の色は、提供元が渡す範囲の下限と対になっている。他社の値と記録なしは色を付けない。 */
    @Test
    fun gaugeColorsFollowTheProviderCodes() {
        val arcs = parse(face).getElementsByTagName("Arc")
        val colorByBranch = (0 until arcs.length).map { arcs.item(it) as Element }.mapNotNull { arc ->
            val branch = generateSequence(arc as Node) { it.parentNode }.filterIsInstance<Element>()
                .firstOrNull { it.tagName == "Compare" } ?: return@mapNotNull null
            val stroke = arc.getElementsByTagName("Stroke").item(0) as Element
            branch.getAttribute("expression") to stroke.getAttribute("color").takeLast(6)
        }.toMap()
        assertEquals(mapOf("dedicated_bpm" to "EAA6AD", "sleep_enough" to "9DBBEA", "sleep_short" to "EE8168"), colorByBranch)

        val expressions = parse(face).getElementsByTagName("Expression")
        val conditions = (0 until expressions.length).map { expressions.item(it) as Element }
            .associate { it.getAttribute("name") to it.textContent.trim() }
        for ((branch, short) in listOf("sleep_enough" to false, "sleep_short" to true)) {
            val code = sleepGaugeCode(80, short).toInt()
            assertTrue(conditions.getValue(branch).endsWith("[COMPLICATION.RANGED_VALUE_MIN] == $code"))
        }
        assertEquals(0f, sleepGaugeCode(null, true))
    }

    /** 弧の鼓動は、測れていない（0）ときに止まる。 */
    @Test
    fun heartGaugeBeatsOnlyWhileMeasured() {
        val transforms = parse(face).getElementsByTagName("Transform")
        val swell = (0 until transforms.length).map { transforms.item(it) as Element }
            .single { it.getAttribute("target") == "thickness" }
        assertTrue(swell.getAttribute("value").startsWith("8 + 4 * ([COMPLICATION.RANGED_VALUE_VALUE] > 0 ?"))
        assertTrue(swell.getAttribute("value").endsWith(": 0)"))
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

    private fun resource(part: Element) =
        (part.getElementsByTagName("Image").item(0) as Element).getAttribute("resource")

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
