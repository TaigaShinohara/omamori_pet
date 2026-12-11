package com.omamoripet.mobile.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AdviceDisplayTest {

    @Test
    fun `short japanese advice is shown whole`() {
        val text = "いまは 84 bpm（普段より +20）。吐く息だけ長めにしてみましょう。"
        val (lead, rest) = splitAdviceForDisplay(text)
        assertEquals(text, lead)
        assertNull(rest)
    }

    @Test
    fun `long japanese advice is split at the first sentence`() {
        val text = "今は静かに、ご自身のペースでいる時間です。ゆっくりと呼吸を整えながら、穏やかな気持ちで過ごしてくださいね。"
        val (lead, rest) = splitAdviceForDisplay(text)
        assertEquals("今は静かに、ご自身のペースでいる時間です。", lead)
        assertEquals("ゆっくりと呼吸を整えながら、穏やかな気持ちで過ごしてくださいね。", rest)
    }

    @Test
    fun `long english advice splits only at a sentence boundary followed by a space`() {
        val text = "Your heart rate is 62.5 bpm and steady around your usual pace this evening. Take a slow breath whenever you like."
        val (lead, rest) = splitAdviceForDisplay(text)
        assertEquals("Your heart rate is 62.5 bpm and steady around your usual pace this evening.", lead)
        assertEquals("Take a slow breath whenever you like.", rest)
    }

    @Test
    fun `a single long sentence is not split`() {
        val text = "ゆっくりと呼吸を整えながら穏やかな気持ちで過ごしていただければ、それだけで今日は十分だと思います"
        val (lead, rest) = splitAdviceForDisplay(text)
        assertEquals(text, lead)
        assertNull(rest)
    }

    @Test
    fun `blank advice stays blank`() {
        val (lead, rest) = splitAdviceForDisplay("   ")
        assertEquals("", lead)
        assertNull(rest)
    }
}
