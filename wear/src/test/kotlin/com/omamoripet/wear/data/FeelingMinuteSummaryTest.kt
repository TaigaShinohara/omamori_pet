package com.omamoripet.wear.data

import com.omamoripet.shared.model.FeelingMinute
import com.omamoripet.shared.model.MotionState
import org.junit.Assert.assertEquals
import org.junit.Test

class FeelingMinuteSummaryTest {
    @Test
    fun `minute summarizes observations without creating a value for missing heart rate`() {
        assertEquals(FeelingMinute(), summarizeFeelingMinute(emptyList(), emptyList()))
        assertEquals(
            FeelingMinute(81, 2, MotionState.RECENT_MOVEMENT),
            summarizeFeelingMinute(listOf(60, 101), listOf(MotionState.STILL_CONFIRMED, MotionState.RECENT_MOVEMENT))
        )
        assertEquals(
            FeelingMinute(motion = MotionState.OFF_BODY),
            summarizeFeelingMinute(emptyList(), listOf(MotionState.OFF_BODY))
        )
    }
}
