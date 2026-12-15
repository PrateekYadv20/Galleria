package com.prateek.galleria

import com.prateek.galleria.data.MediaLists.Companion.withoutFolders
import com.prateek.galleria.data.settings.Exclusion
import com.prateek.galleria.util.folderPathOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExcludedPathsTest {

    @Test
    fun `picked folders become storage-relative paths`() {
        val storage = "com.android.externalstorage.documents"
        assertEquals("DCIM/Camera/", folderPathOf(storage, "primary:DCIM/Camera"))
        assertEquals("Movies/", folderPathOf(storage, "1234-ABCD:Movies"))
        assertEquals("", folderPathOf(storage, "primary:"))
        val downloads = "com.android.providers.downloads.documents"
        assertEquals("Download/", folderPathOf(downloads, "downloads"))
        assertEquals("Download/Clips/", folderPathOf(downloads, "raw:/storage/emulated/0/Download/Clips"))
        assertNull(folderPathOf("com.google.android.apps.docs.storage", "abc"))
    }

    @Test
    fun `a picked folder hides itself and every folder inside it`() {
        val items = listOf(
            media(1, "a.jpg", bucket = "Camera"),
            media(2, "b.jpg", bucket = "WhatsApp Images"),
            media(3, "c.jpg", bucket = "Screenshots"),
        ).map { it.copy(relativePath = if (it.bucketName == "WhatsApp Images") "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images/" else it.relativePath) }
        val hidden = Exclusion(buckets = emptySet(), paths = setOf("android/media/com.whatsapp/"))
        assertEquals(listOf(1L, 3L), items.withoutFolders(hidden).map { it.id })
        val byId = Exclusion(buckets = setOf(items[2].bucketId), paths = setOf("DCIM/Camera/"))
        assertEquals(listOf(2L), items.withoutFolders(byId).map { it.id })
    }
}
