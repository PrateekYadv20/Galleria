package com.prateek.galleria

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.prateek.galleria.data.settings.GallerySettings
import com.prateek.galleria.data.settings.ThemePalette
import com.prateek.galleria.ui.theme.colors
import com.prateek.galleria.ui.theme.onStrongAccent
import com.prateek.galleria.ui.theme.strongAccent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PaletteTest {

    private fun contrast(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05f) / (lo + 0.05f)
    }

    @Test
    fun `a fresh install uses Graphite, Graphite first`() {
        val defaults = GallerySettings()
        assertEquals(ThemePalette.GRAPHITE, defaults.palette)
        assertFalse(defaults.dynamicColor)
        assertEquals(ThemePalette.GRAPHITE, ThemePalette.entries.first())
    }

    @Test
    fun `ticks and labels stay readable on every palette's accent`() {
        for (palette in ThemePalette.entries) {
            for (dark in listOf(false, true)) {
                val scheme = palette.colors(dark)
                val ratio = contrast(scheme.strongAccent, scheme.onStrongAccent)
                assertTrue("$palette dark=$dark: $ratio", ratio >= 3f)
            }
        }
    }

    @Test
    fun `Graphite is greys only`() {
        for (dark in listOf(false, true)) {
            val accent = ThemePalette.GRAPHITE.colors(dark).strongAccent
            assertEquals(accent.red, accent.green, 0.01f)
            assertEquals(accent.green, accent.blue, 0.01f)
        }
    }
}
