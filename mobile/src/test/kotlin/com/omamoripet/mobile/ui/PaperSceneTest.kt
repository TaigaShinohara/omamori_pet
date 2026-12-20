package com.omamoripet.mobile.ui

import com.omamoripet.mobile.ui.components.Season
import com.omamoripet.mobile.ui.components.Sky
import com.omamoripet.mobile.ui.components.sceneAt
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class PaperSceneTest {
    @Test fun localClockBoundaries() {
        val start = LocalDateTime.of(2026, 12, 31, 0, 0)
        val hours = listOf(4, 6, 11, 16, 18, 23)
        hours.forEachIndexed { i, hour ->
            val at = start.withHour(hour)
            assertEquals(Sky.entries[i], sceneAt(at).sky)
            assertEquals(Sky.entries[(i + 5) % 6], sceneAt(at.minusSeconds(1)).sky)
        }
        assertEquals(Sky.MIDNIGHT, sceneAt(start.plusDays(1)).sky)
    }

    @Test fun seasonsChangeAtMidnight() {
        listOf(3, 6, 9, 12).forEachIndexed { i, month ->
            val at = LocalDateTime.of(2028, month, 1, 0, 0)
            assertEquals(Season.entries[i], sceneAt(at).season)
            assertEquals(Season.entries[(i + 3) % 4], sceneAt(at.minusSeconds(1)).season)
        }
    }
}
