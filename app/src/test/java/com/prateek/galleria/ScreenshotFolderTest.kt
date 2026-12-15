package com.prateek.galleria

import com.prateek.galleria.ui.viewer.isTopLevelScreenshots
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotFolderTest {
    @Test
    fun thePhonesOwnScreenshotFoldersCount() {
        assertTrue("DCIM/Screenshots/".isTopLevelScreenshots())
        assertTrue("Pictures/Screenshots/".isTopLevelScreenshots())
        assertTrue("Pictures/screenshots/".isTopLevelScreenshots())
    }

    @Test
    fun otherAppsScreenshotFoldersDont() {
        assertFalse("Pictures/Instagram/Screenshots/".isTopLevelScreenshots())
        assertFalse("Download/Screenshots/".isTopLevelScreenshots())
        assertFalse("DCIM/Camera/".isTopLevelScreenshots())
    }
}
