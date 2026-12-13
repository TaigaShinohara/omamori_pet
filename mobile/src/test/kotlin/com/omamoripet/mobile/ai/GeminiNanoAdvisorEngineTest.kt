package com.omamoripet.mobile.ai

import com.google.mlkit.genai.common.FeatureStatus
import com.omamoripet.shared.model.MotionState
import com.omamoripet.shared.model.OmamoriState
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 端末AIの状態機械（ガイド準拠：probe／1回再試行／タイムアウト／診断保全）を
 * フェイククライアントで検証する。実機・実モデルは不要。
 */
class GeminiNanoAdvisorEngineTest {

    private class FakeNanoClient(
        var status: Int = FeatureStatus.AVAILABLE,
        var statusError: Exception? = null,
        var statusDelayMs: Long = 0,
        var generateResults: ArrayDeque<Result<String?>> = ArrayDeque()
    ) : NanoTextClient {
        var generateCalls = 0
        var downloadCalls = 0
        var lastPrompt: String? = null

        override suspend fun checkStatus(): Int {
            if (statusDelayMs > 0) delay(statusDelayMs)
            statusError?.let { throw it }
            return status
        }

        override suspend fun download() {
            downloadCalls++
            status = FeatureStatus.AVAILABLE
        }

        override suspend fun generate(prompt: String): String? {
            generateCalls++
            lastPrompt = prompt
            val next = if (generateResults.isEmpty()) Result.success("Calm words.") else generateResults.removeFirst()
            return next.getOrThrow()
        }

        override fun close() = Unit
    }

    private fun input() = AdvisorInput(
        omamoriState = OmamoriState.CALM,
        motionState = MotionState.STILL_CONFIRMED,
        todayBreathingCount = 1,
        lastBreathingDeltaBpm = -3,
        isJapanese = false
    )

    private fun engine(client: FakeNanoClient) = GeminiNanoAdvisorEngine(
        client = client,
        statusTimeoutMs = 100,
        generateTimeoutMs = 2_000,
        retryDelayMs = 1
    )

    @Test
    fun available_generateSucceeds() = runBlocking {
        val client = FakeNanoClient(generateResults = ArrayDeque(listOf(Result.success("Nano words."))))
        val output = engine(client).generateReflection(input())
        assertTrue(output.usedGeminiNano)
        assertEquals("Nano words.", output.text)
        assertEquals(AiBackendStatus.GEMINI_NANO_AVAILABLE, output.backendStatus)
    }

    @Test
    fun checkFails_probeGenerateSucceeds_promotesToAvailable() = runBlocking {
        val client = FakeNanoClient(
            statusError = IllegalStateException("status api broken"),
            generateResults = ArrayDeque(listOf(Result.success("Probe words.")))
        )
        val output = engine(client).generateReflection(input())
        assertTrue(output.usedGeminiNano)
        assertEquals(AiBackendStatus.GEMINI_NANO_AVAILABLE, output.backendStatus)
        assertEquals(1, client.generateCalls)
    }

    @Test
    fun checkFails_probeAlsoFails_fallsBackAndKeepsDetail() = runBlocking {
        val client = FakeNanoClient(
            statusError = IllegalStateException("status api broken"),
            generateResults = ArrayDeque(
                listOf(
                    Result.failure(IllegalStateException("aicore init failed")),
                    Result.failure(IllegalStateException("aicore init failed again"))
                )
            )
        )
        val engine = engine(client)
        val output = engine.generateReflection(input())
        assertFalse(output.usedGeminiNano)
        assertEquals(AiBackendStatus.FALLBACK_ONLY, output.backendStatus)
        assertEquals(2, client.generateCalls) // 1回だけ再試行
        assertNotNull(engine.lastGenerationErrorDetail())
    }

    @Test
    fun firstGenerateThrows_secondAttemptSucceeds() = runBlocking {
        val client = FakeNanoClient(
            generateResults = ArrayDeque(
                listOf(
                    Result.failure(IllegalStateException("first init failure")),
                    Result.success("Recovered words.")
                )
            )
        )
        val output = engine(client).generateReflection(input())
        assertTrue(output.usedGeminiNano)
        assertEquals("Recovered words.", output.text)
        assertEquals(2, client.generateCalls)
    }

    @Test
    fun downloadable_neverGeneratesInNormalFlow() = runBlocking {
        val client = FakeNanoClient(status = FeatureStatus.DOWNLOADABLE)
        val output = engine(client).generateReflection(input())
        assertFalse(output.usedGeminiNano)
        assertEquals(AiBackendStatus.GEMINI_NANO_DOWNLOADABLE, output.backendStatus)
        assertEquals(0, client.generateCalls)
        assertEquals(0, client.downloadCalls) // 通常フローで勝手にDLしない
    }

    @Test
    fun blankResponse_fallsBackWithDetail() = runBlocking {
        val client = FakeNanoClient(generateResults = ArrayDeque(listOf(Result.success("   "))))
        val engine = engine(client)
        val output = engine.generateReflection(input())
        assertFalse(output.usedGeminiNano)
        assertTrue(engine.lastGenerationErrorDetail()?.contains("empty") == true)
    }

    @Test
    fun statusTimeout_goesToProbe() = runBlocking {
        val client = FakeNanoClient(
            statusDelayMs = 500,
            generateResults = ArrayDeque(listOf(Result.success("Probe after timeout.")))
        )
        val output = engine(client).generateReflection(input())
        assertTrue(output.usedGeminiNano)
        assertEquals("Probe after timeout.", output.text)
    }

    @Test
    fun verifyGeneration_probeSuccess() = runBlocking {
        val client = FakeNanoClient(
            statusError = IllegalStateException("status api broken"),
            generateResults = ArrayDeque(listOf(Result.success("Sample words.")))
        )
        val result = engine(client).verifyGeneration()
        assertTrue(result.success)
        assertEquals(AiBackendStatus.GEMINI_NANO_AVAILABLE, result.backendStatus)
    }

    @Test
    fun verifyGeneration_downloadable_reportsNotReady() = runBlocking {
        val client = FakeNanoClient(status = FeatureStatus.DOWNLOADABLE)
        val result = engine(client).verifyGeneration()
        assertFalse(result.success)
        assertEquals(AiBackendStatus.GEMINI_NANO_DOWNLOADABLE, result.backendStatus)
        assertEquals(0, client.generateCalls)
    }

    @Test
    fun prepare_downloadable_downloadsAndBecomesAvailable() = runBlocking {
        val client = FakeNanoClient(status = FeatureStatus.DOWNLOADABLE)
        val prepared = engine(client).prepareGeminiNano()
        assertTrue(prepared)
        assertEquals(1, client.downloadCalls)
    }

    @Test
    fun longGeneration_isTrimmedToFirstSentence() = runBlocking {
        val long = "Take one slow breath out. Then another one if you like, and let your shoulders drop a little."
        val client = FakeNanoClient(generateResults = ArrayDeque(listOf(Result.success(long))))
        val output = engine(client).generateReflection(input())
        assertTrue(output.usedGeminiNano)
        assertEquals("Take one slow breath out.", output.text)

        val ja = "ゆっくり息を吐いてみましょう。そのあと肩の力をぬいて、もう一度ゆっくり吸ってみてください。"
        val jaClient = FakeNanoClient(generateResults = ArrayDeque(listOf(Result.success(ja))))
        assertEquals("ゆっくり息を吐いてみましょう。", engine(jaClient).generateReflection(input()).text)
    }

    @Test
    fun shortOrUnterminated_isKeptAsIs_andClosingQuoteStaysWithSentence() = runBlocking {
        val short = "Breathe out slowly. Then rest."
        assertEquals(short, engine(FakeNanoClient(generateResults = ArrayDeque(listOf(Result.success(short))))).generateReflection(input()).text)
        val noStop = "ゆっくり息を吐いてみましょう そのあと肩の力をぬいて もう一度ゆっくり吸ってみてください ね"
        assertEquals(noStop, engine(FakeNanoClient(generateResults = ArrayDeque(listOf(Result.success(noStop))))).generateReflection(input()).text)
        val quoted = "「ゆっくり息を吐いてみましょう。」そのあと肩の力をぬいて、もう一度ゆっくり吸ってみてください。"
        assertEquals("「ゆっくり息を吐いてみましょう。」", engine(FakeNanoClient(generateResults = ArrayDeque(listOf(Result.success(quoted))))).generateReflection(input()).text)
    }

    /** 主役カードと同じこと（数値・心拍・深呼吸の提案・状態名）を言う文は、定型文に差し替える。 */
    @Test
    fun repeatingTheHeroCard_fallsBackToTemplate() = runBlocking {
        val repeats = listOf("62 bpm です。", "心拍は落ち着いています。", "深呼吸しませんか。", "穏やかな時間ですね。", "You seem calm.")
        for (text in repeats) {
            val client = FakeNanoClient(generateResults = ArrayDeque(listOf(Result.success(text))))
            val output = engine(client).generateReflection(input())
            assertFalse(text, output.usedGeminiNano)
            assertEquals(AiBackendStatus.GEMINI_NANO_AVAILABLE, output.backendStatus)
        }
    }

    /** 端末AIには、主役カードが出している心拍の数値を渡さない。 */
    @Test
    fun prompt_doesNotCarryHeartRateNumbers() = runBlocking {
        val client = FakeNanoClient()
        engine(client).generateReflection(input().copy(lastBreathingDeltaBpm = -13, isJapanese = true))
        assertFalse(client.lastPrompt!!.contains("13"))
        assertTrue(client.lastPrompt!!.contains("少しゆるんだ"))
    }
}
