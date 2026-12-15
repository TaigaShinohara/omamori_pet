package com.omamoripet.shared.model

import com.omamoripet.shared.sync.OmamoriJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeelingContextTest {
    private val context = FeelingContext(
        1_700_000_000_000L, 64, BaselineSource.WATCH_LEARNED,
        List(FEELING_MINUTE_COUNT) { index ->
            when (index) {
                0 -> FeelingMinute(72, 1, MotionState.STILL_CONFIRMED)
                30 -> FeelingMinute(109, 9, MotionState.RECENT_MOVEMENT)
                44 -> FeelingMinute(motion = MotionState.OFF_BODY)
                else -> FeelingMinute()
            }
        }
    )

    @Test
    fun `missing and observed minutes survive the trip to the phone`() {
        val received = OmamoriJson.decodeOrNull<FeelingContext>(OmamoriJson.encode(context))
        assertEquals(context, received)
        assertTrue(received!!.isValid())
    }

    @Test
    fun `malformed or empty data is not accepted`() {
        assertFalse(context.copy(minutes = context.minutes.dropLast(1)).isValid())
        assertFalse(context.copy(baselineSource = null).isValid())
        assertFalse(context.copy(baselineBpm = 10).isValid())
        assertFalse(context.copy(minutes = context.minutes.replaceFirst(FeelingMinute(medianBpm = 80))).isValid())
        assertFalse(context.copy(minutes = context.minutes.replaceFirst(FeelingMinute(300, 1))).isValid())
        assertFalse(context.copy(minutes = List(FEELING_MINUTE_COUNT) { FeelingMinute() }).isValid())
    }

    private fun List<FeelingMinute>.replaceFirst(minute: FeelingMinute) = listOf(minute) + drop(1)
}
