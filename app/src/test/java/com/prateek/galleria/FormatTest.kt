package com.prateek.galleria

import com.prateek.galleria.data.settings.Grouping
import com.prateek.galleria.util.formatLongDateTime
import com.prateek.galleria.util.VIEWER_NAME_LENGTH
import com.prateek.galleria.util.scrollDateLabel
import com.prateek.galleria.util.shortName
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.Locale

class FormatTest {

    @Test
    fun `long names keep their first 12 characters and four dots`() {
        assertEquals("Screenshot_2....", shortName("Screenshot_2026-09-27-16-07-02-40.png"))
        assertEquals("Record_2026-....", shortName("Record_2026-11-03-22-50-15.mp4"))
    }

    @Test
    fun `the viewer's top bar keeps 17 characters and four dots`() {
        assertEquals("Screen Recording_....", shortName("Screen Recording_20261104_124119.mp4", VIEWER_NAME_LENGTH))
        assertEquals("IMG_20261104_1234....", shortName("IMG_20261104_1234.jpg", VIEWER_NAME_LENGTH))
        assertEquals("IMG_0001.jpg", shortName("IMG_0001.jpg", VIEWER_NAME_LENGTH))
    }

    @Test
    fun `short names are shown whole`() {
        assertEquals("IMG_0001.jpg", shortName("IMG_0001.jpg"))
        assertEquals("a.png", shortName("a.png"))
    }

    @Test
    fun `date and time read like November 3, 2026 at 6 25 PM`() {
        val ms = LocalDateTime.of(2026, 11, 3, 18, 25).toInstant(ZoneOffset.UTC).toEpochMilli()
        assertEquals("November 3, 2026 at 6:25 PM", formatLongDateTime(ms, ZoneOffset.UTC))
        val morning = LocalDateTime.of(2026, 1, 15, 9, 5).toInstant(ZoneOffset.UTC).toEpochMilli()
        assertEquals("January 15, 2026 at 9:05 AM", formatLongDateTime(morning, ZoneOffset.UTC))
    }

    @Test
    fun `the date while scrolling follows the tab`() {
        val ms = LocalDateTime.of(2026, 11, 3, 18, 25).toInstant(ZoneOffset.UTC).toEpochMilli()
        val utc = ZoneOffset.UTC
        assertEquals("Nov 3, 2026", scrollDateLabel(ms, Grouping.DAY, utc, Locale.US))
        assertEquals("Nov 3, 2026", scrollDateLabel(ms, Grouping.NONE, utc, Locale.US))
        assertEquals("November 2026", scrollDateLabel(ms, Grouping.MONTH, utc, Locale.US))
        assertEquals("2026", scrollDateLabel(ms, Grouping.YEAR, utc, Locale.US))
    }
}
