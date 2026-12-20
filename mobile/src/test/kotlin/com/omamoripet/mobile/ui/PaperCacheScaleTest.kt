package com.omamoripet.mobile.ui

import com.omamoripet.mobile.ui.components.paperCacheScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaperCacheScaleTest {
    @Test fun nativeResolutionThroughBudget() {
        assertEquals(1f, paperCacheScale(948f, 759f), 0f)
        assertEquals(1f, paperCacheScale(1200f, 1000f), 0f)
    }

    @Test fun denseScreensStayWithinBudgetWithUniformScaling() {
        val scale = paperCacheScale(1422f, 1139f)
        assertTrue(scale in 0.85f..0.87f)
        assertEquals(1_200_000f, 1422f * scale * 1139f * scale, 1f)
        assertEquals(0.5f, paperCacheScale(2400f, 2000f), 0f)
        assertTrue(paperCacheScale(3000f, 2000f) < 0.5f)
    }
}
