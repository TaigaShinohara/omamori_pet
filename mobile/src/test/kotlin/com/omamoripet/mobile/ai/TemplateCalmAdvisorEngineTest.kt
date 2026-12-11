package com.omamoripet.mobile.ai

import com.omamoripet.shared.model.MotionState
import com.omamoripet.shared.model.OmamoriState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TemplateCalmAdvisorEngineTest {

    @Test
    fun unconfirmedRestReportsTheReadingWithoutAssumingWalking() = runBlocking {
        val input = AdvisorInput(OmamoriState.CALM, 145, 65, MotionState.RECENT_MOVEMENT, 0, 1, -7)
        for (japanese in listOf(true, false)) {
            val result = engine.generateReflection(input.copy(isJapanese = japanese))
            assertTrue(result.text.contains("145"))
            assertFalse(result.text.contains("歩いた") || result.text.contains("心配いりません"))
            assertFalse(result.text.contains("walk", ignoreCase = true))
        }
    }

    private val engine = TemplateCalmAdvisorEngine()

    @Test
    fun `japanese elevated advice reassures gently without alarming words`() = runBlocking {
        val output = engine.generateReflection(
            AdvisorInput(
                omamoriState = OmamoriState.ELEVATED_AT_REST,
                currentBpm = 84,
                restingBaselineBpm = 64,
                motionState = MotionState.STILL_CONFIRMED,
                todayElevatedCount = 1,
                todayBreathingCount = 0,
                lastBreathingDeltaBpm = null,
                isJapanese = true
            )
        )
        // 心拍と差分は主役カードが表示するため、ひとことでは数値を繰り返さず次の 1 手だけを添える
        assertFalse(output.text.contains("84"))
        assertTrue(output.text.contains("静止中"))
        assertTrue(output.text.contains("吐く息"))
        assertFalse(output.text.contains("危険"))
        assertFalse(output.text.contains("異常"))
        assertFalse(output.usedGeminiNano)
    }

    @Test
    fun `japanese post breathing advice uses positive bpm reduction`() = runBlocking {
        val output = engine.generateReflection(
            AdvisorInput(
                omamoriState = OmamoriState.CALM,
                currentBpm = 66,
                restingBaselineBpm = 64,
                motionState = MotionState.STILL_CONFIRMED,
                todayElevatedCount = 1,
                todayBreathingCount = 1,
                lastBreathingDeltaBpm = -6,
                isJapanese = true
            )
        )
        assertTrue(output.text.contains("6 bpm 落ち着きました"))
        assertFalse(output.text.contains("-6 bpm"))
    }

    @Test
    fun `english calm advice reflects post-breathing heart rate reduction`() = runBlocking {
        val output = engine.generateReflection(
            AdvisorInput(
                omamoriState = OmamoriState.CALM,
                currentBpm = 66,
                restingBaselineBpm = 64,
                motionState = MotionState.STILL_CONFIRMED,
                todayElevatedCount = 1,
                todayBreathingCount = 1,
                lastBreathingDeltaBpm = -7,
                isJapanese = false
            )
        )
        assertTrue(output.text.contains("7 bpm"))
        assertFalse(output.usedGeminiNano)
    }

    @Test
    fun `english elevated advice stays short and never prints a double sign`() = runBlocking {
        val output = engine.generateReflection(
            AdvisorInput(
                omamoriState = OmamoriState.ELEVATED_AT_REST,
                currentBpm = 60,
                restingBaselineBpm = 65,
                motionState = MotionState.STILL_CONFIRMED,
                todayElevatedCount = 1,
                todayBreathingCount = 0,
                lastBreathingDeltaBpm = null,
                isJapanese = false
            )
        )
        assertTrue(output.text.contains("exhale"))
        assertFalse(output.text.contains("+-"))
        assertTrue(output.text.length <= 80)
    }

    @Test
    fun `resting advice differs cleanly between phone-only and connected watch`() = runBlocking {
        val phoneOnly = engine.generateReflection(
            AdvisorInput(
                omamoriState = OmamoriState.RESTING,
                currentBpm = null,
                restingBaselineBpm = 65,
                motionState = MotionState.OFF_BODY,
                todayElevatedCount = 0,
                todayBreathingCount = 0,
                lastBreathingDeltaBpm = null,
                isWatchConnected = false,
                isJapanese = true
            )
        )
        assertTrue(phoneOnly.text.contains("時計がなくても"))
        assertFalse(phoneOnly.text.contains("Watch を手首につけると"))

        val watchConnected = engine.generateReflection(
            AdvisorInput(
                omamoriState = OmamoriState.RESTING,
                currentBpm = null,
                restingBaselineBpm = 65,
                motionState = MotionState.OFF_BODY,
                todayElevatedCount = 0,
                todayBreathingCount = 0,
                lastBreathingDeltaBpm = null,
                isWatchConnected = true,
                isJapanese = true
            )
        )
        assertTrue(watchConnected.text.contains("手首につけると"))
    }
}
