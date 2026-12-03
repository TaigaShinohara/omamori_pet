package com.omamoripet.shared.sync

import org.junit.Assert.*
import org.junit.Test

class StoredListTest {
    @Test
    fun `one unreadable element keeps the others and is reported`() {
        val good = OmamoriJson.encode(PendingHistoryItem("a", "b"))
        val result = decodeStoredList<PendingHistoryItem>("[$good,{\"path\":1}]")
        assertEquals(listOf(PendingHistoryItem("a", "b")), result.items)
        assertTrue(result.lossy)
    }

    @Test
    fun `broken text is lossy but missing or empty data is not`() {
        assertTrue(decodeStoredList<PendingHistoryItem>("{broken").lossy)
        assertFalse(decodeStoredList<PendingHistoryItem>(null).lossy)
        assertFalse(decodeStoredList<PendingHistoryItem>("[]").lossy)
    }
}
