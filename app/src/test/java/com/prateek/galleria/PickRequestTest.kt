package com.prateek.galleria

import com.prateek.galleria.ui.picker.PickRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PickRequestTest {
    @Test
    fun profilePictureTakesPhotosOnly() {
        val r = PickRequest.of(type = "image/*", extraMimeTypes = null, data = null, allowMultiple = false)
        assertTrue(r.photos)
        assertFalse(r.videos)
        assertTrue(r.accepts("image/jpeg"))
        assertFalse(r.accepts("video/mp4"))
        assertEquals("Choose a photo", r.title)
    }

    @Test
    fun extraMimeTypesWinOverTheType() {
        val r = PickRequest.of(type = "*/*", extraMimeTypes = listOf("image/png", "video/*"), data = null, allowMultiple = true)
        assertTrue(r.accepts("image/png"))
        assertFalse(r.accepts("image/jpeg"))
        assertTrue(r.accepts("video/mp4"))
        assertEquals("Choose photos or videos", r.title)
    }

    @Test
    fun anythingMeansEveryPhotoAndVideo() {
        val r = PickRequest.of(type = "*/*", extraMimeTypes = null, data = null, allowMultiple = false)
        assertTrue(r.photos && r.videos)
        assertTrue(r.accepts("image/gif"))
        assertTrue(r.accepts("video/webm"))
    }

    @Test
    fun pickFromMediaStoreFolderType() {
        val images = PickRequest.of("vnd.android.cursor.dir/image", null, null, false)
        assertTrue(images.photos)
        assertFalse(images.videos)
        val videos = PickRequest.of(null, null, "content://media/external/video/media", false)
        assertTrue(videos.videos)
        assertFalse(videos.photos)
        assertEquals("Choose a video", videos.title)
        val fromUri = PickRequest.of(null, null, "content://media/external/images/media", false)
        assertTrue(fromUri.photos)
        assertFalse(fromUri.videos)
    }

    @Test
    fun nothingSaidMeansPhotosAndVideos() {
        val r = PickRequest.of(null, null, null, false)
        assertTrue(r.photos && r.videos)
        assertEquals("Choose a photo or video", r.title)
    }

    @Test
    fun otherFileTypesAreNotOffered() {
        val r = PickRequest.of("application/pdf", null, null, false)
        assertFalse(r.photos)
        assertFalse(r.videos)
        assertFalse(r.accepts("image/jpeg"))
    }

    @Test
    fun cropIsForStillPhotosTheAppCanTake() {
        val photos = PickRequest.of("image/*", null, null, false)
        assertTrue(photos.canCrop("image/jpeg"))
        assertTrue(photos.canCrop("image/heic"))
        assertFalse(photos.canCrop("image/gif"))
        assertFalse(photos.canCrop("video/mp4"))
        assertEquals("image/jpeg", photos.croppedMimeType(hasAlpha = false))
        assertEquals("image/png", photos.croppedMimeType(hasAlpha = true))
        val pngOnly = PickRequest.of("image/png", null, null, false)
        assertEquals("image/png", pngOnly.croppedMimeType(hasAlpha = false))
        val webpOnly = PickRequest.of("image/webp", null, null, false)
        assertFalse(webpOnly.canCrop("image/webp"))
    }
}
