package com.prateek.galleria

import com.prateek.galleria.util.BatchRename
import com.prateek.galleria.util.batchNames
import com.prateek.galleria.util.isValidNameText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BatchRenameTest {
    private val names = listOf("Sezario Logo.png", "IMG_0001.jpg", "clip.mp4")

    @Test
    fun `full rename numbers the files from the top, keeping each extension`() {
        assertEquals(
            listOf("Picture (1).png", "Picture (2).jpg", "Picture (3).mp4"),
            batchNames(names, BatchRename.NUMBERED, "Picture"),
        )
    }

    @Test
    fun `text goes after or before the name, never after the extension`() {
        assertEquals("IMG_0001_edit.jpg", batchNames(names, BatchRename.ADD_AFTER, "_edit")[1])
        assertEquals("Trip IMG_0001.jpg", batchNames(names, BatchRename.ADD_BEFORE, "Trip ")[1])
        assertEquals(".nomedia-x", batchNames(listOf(".nomedia"), BatchRename.ADD_AFTER, "-x")[0])
    }

    @Test
    fun `names can't hold slashes and the like`() {
        assertTrue(isValidNameText("Holiday 2026"))
        assertFalse(isValidNameText("a/b"))
        assertFalse(isValidNameText("   "))
    }
}
