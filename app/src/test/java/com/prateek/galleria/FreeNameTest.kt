package com.prateek.galleria

import com.prateek.galleria.ui.components.freeName
import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.file.Files

class FreeNameTest {
    @Test
    fun keepsTheNameWhenTheFolderHasNoSuchFile() {
        val folder = Files.createTempDirectory("move").toFile()
        assertEquals("IMG_1.jpg", freeName(folder, "IMG_1.jpg").name)
    }

    @Test
    fun numbersTheNameWhenItIsTaken() {
        val folder = Files.createTempDirectory("move").toFile()
        folder.resolve("IMG_1.jpg").createNewFile()
        folder.resolve("IMG_1 (1).jpg").createNewFile()
        assertEquals("IMG_1 (2).jpg", freeName(folder, "IMG_1.jpg").name)
        folder.resolve("notes").createNewFile()
        assertEquals("notes (1)", freeName(folder, "notes").name)
    }
}
