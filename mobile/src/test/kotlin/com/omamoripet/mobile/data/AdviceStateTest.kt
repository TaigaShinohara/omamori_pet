package com.omamoripet.mobile.data

import com.omamoripet.mobile.ai.AdvisorOutput
import com.omamoripet.mobile.ai.AiBackendStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class AdviceStateTest {
    private val shown = MobileUiState(aiAdviceText = "今日もそばで見ています。", usedGeminiNano = true, isAiRefreshing = true)
    private val nothing = AdvisorOutput("", usedGeminiNano = false, backendStatus = AiBackendStatus.GEMINI_NANO_AVAILABLE)

    @Test
    fun `a failed user refresh keeps the note on screen`() {
        val next = shown.withAdvice(nothing, keepPreviousIfEmpty = true)
        assertEquals(shown.aiAdviceText, next.aiAdviceText)
        assertEquals(true, next.usedGeminiNano)
        assertFalse(next.isAiRefreshing)
    }

    @Test
    fun `an automatic refresh with nothing to say removes the outdated note`() {
        assertEquals("", shown.withAdvice(nothing, keepPreviousIfEmpty = false).aiAdviceText)
    }

    @Test
    fun `a new note replaces the old one`() {
        val output = AdvisorOutput("今日は、ひと息つく時間がありました。", false, AiBackendStatus.FALLBACK_ONLY)
        assertEquals(output.text, shown.withAdvice(output, keepPreviousIfEmpty = true).aiAdviceText)
    }
}
