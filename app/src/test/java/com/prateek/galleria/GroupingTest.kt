package com.prateek.galleria

import com.prateek.galleria.ui.components.GridEntry
import com.prateek.galleria.util.groupByDay
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneOffset

class GroupingTest {
    @Test
    fun `inserts one header per day`() {
        val now = System.currentTimeMillis()
        val items = listOf(
            media(1, "a.jpg", daysAgo = 0, now = now),
            media(2, "b.jpg", daysAgo = 0, now = now),
            media(3, "c.jpg", daysAgo = 1, now = now),
        )
        val entries = groupByDay(items, ZoneOffset.UTC)
        assertEquals(5, entries.size)
        assertEquals(2, entries.count { it is GridEntry.Header })
        assertEquals(listOf(1L, 2L, 3L), entries.filterIsInstance<GridEntry.Item>().map { it.media.id })
    }
}
