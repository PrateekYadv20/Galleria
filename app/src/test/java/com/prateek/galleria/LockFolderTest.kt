package com.prateek.galleria

import com.prateek.galleria.data.locked.LockKey
import com.prateek.galleria.data.locked.LockedStore
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LockFolderTest {
    @Test
    fun passwordHashIsStableAndSalted() {
        val salt = ByteArray(16) { it.toByte() }
        val a = LockKey.hash("1234", salt, 1_000)
        assertArrayEquals(a, LockKey.hash("1234", salt, 1_000))
        assertFalse(a.contentEquals(LockKey.hash("1235", salt, 1_000)))
        assertFalse(a.contentEquals(LockKey.hash("1234", ByteArray(16), 1_000)))
        assertEquals(32, a.size)
    }

    @Test
    fun wrongTriesWaitLongerAndLonger() {
        assertEquals(0L, LockKey.waitAfter(4))
        assertEquals(30_000L, LockKey.waitAfter(5))
        assertEquals(60_000L, LockKey.waitAfter(6))
        assertEquals(600_000L, LockKey.waitAfter(40))
    }

    @Test
    fun lockedIdsAreNegativeStableAndDistinct() {
        val a = LockedStore.lockedId("album/IMG_1.jpg")
        assertTrue(a < 0)
        assertEquals(a, LockedStore.lockedId("album/IMG_1.jpg"))
        assertNotEquals(a, LockedStore.lockedId("album/IMG_2.jpg"))
        val ids = (0 until 10_000).map { LockedStore.lockedId("a/$it.jpg") }.toSet()
        assertEquals(10_000, ids.size)
    }

    @Test
    fun albumsGoBackWhereAndroidAllows() {
        assertEquals("DCIM/Camera/", LockedStore.restoreFolder("DCIM/Camera/", "Camera", isVideo = false))
        assertEquals("Pictures/Trips/", LockedStore.restoreFolder("Pictures/Trips/", "Trips", isVideo = false))
        assertEquals("Movies/Clips/", LockedStore.restoreFolder("Movies/Clips/", "Clips", isVideo = true))
        // Photos can't be added under Movies, nor anything under Download or Android/media.
        assertEquals("Pictures/Clips/", LockedStore.restoreFolder("Movies/Clips/", "Clips", isVideo = false))
        assertEquals(
            "Pictures/WhatsApp Images/",
            LockedStore.restoreFolder("Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images/", "WhatsApp Images", isVideo = false),
        )
        assertEquals("Pictures/Restored/", LockedStore.restoreFolder("", "", isVideo = false))
    }

    @Test
    fun freeFileAddsANumberWhenTaken() {
        val dir = Files.createTempDirectory("locked").toFile()
        try {
            assertEquals("a.jpg", LockedStore.freeFile(dir, "a.jpg").name)
            File(dir, "a.jpg").writeText("x")
            assertEquals("a (1).jpg", LockedStore.freeFile(dir, "a.jpg").name)
            File(dir, "a (1).jpg").writeText("x")
            assertEquals("a (2).jpg", LockedStore.freeFile(dir, "a.jpg").name)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun namesHandedOutForParallelCopiesNeverClash() {
        val taken = mutableSetOf("img.jpg")
        assertEquals("IMG (1).jpg", LockedStore.freeName(taken, "IMG.jpg"))
        assertEquals("IMG (2).jpg", LockedStore.freeName(taken, "IMG.jpg"))
        assertEquals("clip.mp4", LockedStore.freeName(taken, "clip.mp4"))
        assertEquals("clip (1).mp4", LockedStore.freeName(taken, "clip.mp4"))
    }
}
