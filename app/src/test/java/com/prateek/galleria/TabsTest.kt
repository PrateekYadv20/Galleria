package com.prateek.galleria

import com.prateek.galleria.data.settings.Grouping
import com.prateek.galleria.util.step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TabsTest {

    private val tabs = listOf(
        Grouping.NONE to "All",
        Grouping.DAY to "Days",
        Grouping.MONTH to "Months",
        Grouping.YEAR to "Years",
    )

    @Test
    fun `swiping steps to the neighbouring tab`() {
        assertEquals(Grouping.DAY, tabs.step(Grouping.NONE, 1))
        assertEquals(Grouping.MONTH, tabs.step(Grouping.YEAR, -1))
    }

    @Test
    fun `swiping past either end does nothing`() {
        assertNull(tabs.step(Grouping.NONE, -1))
        assertNull(tabs.step(Grouping.YEAR, 1))
    }

    @Test
    fun `from a grouping without a tab, a swipe goes to the first tab`() {
        assertEquals(Grouping.NONE, tabs.step(Grouping.FOLDER, 1))
    }
}
