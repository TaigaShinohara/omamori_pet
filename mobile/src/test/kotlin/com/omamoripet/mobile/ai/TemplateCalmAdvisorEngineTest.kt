package com.omamoripet.mobile.ai

import com.omamoripet.shared.model.MotionState
import com.omamoripet.shared.model.OmamoriState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TemplateCalmAdvisorEngineTest {

    private val engine = TemplateCalmAdvisorEngine()

    /** 画面に出る組み合わせをすべて：状態 × 今日の深呼吸の有無 × 前後の心拍の変化。 */
    private fun allInputs(japanese: Boolean) = OmamoriState.entries.flatMap { state ->
        listOf(0 to null, 1 to null, 1 to -7, 2 to 3).map { (count, delta) ->
            AdvisorInput(
                omamoriState = state,
                motionState = MotionState.STILL_CONFIRMED,
                todayBreathingCount = count,
                lastBreathingDeltaBpm = delta,
                isJapanese = japanese
            )
        }
    }

    private fun note(input: AdvisorInput) = runBlocking { engine.generateReflection(input) }

    @Test
    fun `notes never repeat numbers, heart rate, the breathing button or the calm state name`() {
        for (japanese in listOf(true, false)) {
            for (input in allInputs(japanese)) {
                val output = note(input)
                assertFalse(output.text, repeatsHeroCard(output.text, input.omamoriState))
                assertFalse(output.usedGeminiNano)
                assertTrue(output.text, output.text.length <= if (japanese) 40 else 80)
            }
        }
    }

    @Test
    fun `notes never use alarming words or assume walking`() {
        for (japanese in listOf(true, false)) {
            for (input in allInputs(japanese)) {
                val text = note(input.copy(motionState = MotionState.RECENT_MOVEMENT)).text
                listOf("危険", "異常", "心配いりません", "歩いた", "danger", "abnormal", "walk").forEach {
                    assertFalse(text, text.contains(it, ignoreCase = true))
                }
            }
        }
    }

    private fun input(state: OmamoriState, count: Int, delta: Int?) = AdvisorInput(
        omamoriState = state,
        motionState = MotionState.STILL_CONFIRMED,
        todayBreathingCount = count,
        lastBreathingDeltaBpm = delta,
        isJapanese = true
    )

    @Test
    fun `without a record there is nothing new to say, so the home card stays hidden`() {
        for (state in listOf(OmamoriState.CALM, OmamoriState.ELEVATED_AT_REST, OmamoriState.RESTING)) {
            for (japanese in listOf(true, false)) {
                assertEquals("", note(input(state, 0, null).copy(isJapanese = japanese)).text)
            }
        }
    }

    @Test
    fun `refresh is offered only when a new note can differ`() {
        assertTrue(canRegenerateAdvice(AiBackendStatus.GEMINI_NANO_AVAILABLE, MotionState.STILL_CONFIRMED))
        assertFalse(canRegenerateAdvice(AiBackendStatus.GEMINI_NANO_AVAILABLE, MotionState.RECENT_MOVEMENT))
        assertFalse(canRegenerateAdvice(AiBackendStatus.GEMINI_NANO_DOWNLOADABLE, MotionState.STILL_CONFIRMED))
        assertFalse(canRegenerateAdvice(AiBackendStatus.FALLBACK_ONLY, MotionState.STILL_CONFIRMED))
    }

    @Test
    fun `today's record is reflected, and easing is mentioned only when the heart rate went down`() {
        val eased = note(input(OmamoriState.ELEVATED_AT_REST, 1, -6)).text
        assertEquals("今日のひと息のあと、リズムがゆるみました。", eased)
        val notEased = note(input(OmamoriState.ELEVATED_AT_REST, 1, 2)).text
        assertEquals("今日は、ひと息つく時間がありました。", notEased)
        assertEquals(notEased, note(input(OmamoriState.CALM, 2, null)).text)
    }

    @Test
    fun `during breathing the note stays with the exhale`() {
        assertTrue(note(input(OmamoriState.BREATHING, 1, -6)).text.contains("吐く息"))
    }
}
