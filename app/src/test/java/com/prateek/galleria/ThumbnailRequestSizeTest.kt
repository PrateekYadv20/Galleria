package com.prateek.galleria

import com.prateek.galleria.image.thumbnailRequestSize
import org.junit.Assert.assertEquals
import org.junit.Test

class ThumbnailRequestSizeTest {
    @Test
    fun aSmallVideosPreviewIsAskedAtItsOwnSize() {
        assertEquals(624 to 612, thumbnailRequestSize(1080, 2354, 624, 612))
    }

    @Test
    fun biggerMediaAndGridTilesAreAskedAsWanted() {
        assertEquals(1080 to 2354, thumbnailRequestSize(1080, 2354, 1920, 1080))
        assertEquals(270 to 270, thumbnailRequestSize(270, 270, 624, 612))
        // Size unknown: as wanted.
        assertEquals(1080 to 2354, thumbnailRequestSize(1080, 2354, 0, 0))
    }
}
