package com.prateek.galleria

import com.prateek.galleria.ui.picker.CropHandle
import com.prateek.galleria.ui.picker.CropMath
import com.prateek.galleria.ui.picker.CropRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CropMathTest {
    private val w = 4000f
    private val h = 3000f

    private fun assertInside(r: CropRect) {
        assertTrue("$r", r.left >= -0.01f && r.top >= -0.01f && r.right <= w + 0.01f && r.bottom <= h + 0.01f)
        assertTrue("$r", r.width > 0f && r.height > 0f)
    }

    @Test
    fun fullWithoutAShapeIsTheWholePhoto() {
        assertEquals(CropRect(0f, 0f, w, h), CropMath.full(w, h, null))
    }

    @Test
    fun fullSquareIsCentred() {
        assertEquals(CropRect(500f, 0f, 3500f, 3000f), CropMath.full(w, h, 1f))
        // Wider than the photo: full width, less height.
        val wide = CropMath.full(w, h, 2f)
        assertEquals(4000f, wide.width, 0.01f)
        assertEquals(2000f, wide.height, 0.01f)
        assertEquals(500f, wide.top, 0.01f)
    }

    @Test
    fun movingStopsAtTheEdges() {
        val r = CropRect(100f, 100f, 1100f, 1100f)
        assertEquals(CropRect(0f, 0f, 1000f, 1000f), CropMath.move(r, -500f, -500f, w, h))
        assertEquals(CropRect(3000f, 2000f, 4000f, 3000f), CropMath.move(r, 9000f, 9000f, w, h))
    }

    @Test
    fun freeResizeKeepsTheOtherSidesAndAMinimum() {
        val r = CropRect(1000f, 1000f, 2000f, 2000f)
        val grown = CropMath.resize(r, CropHandle.BOTTOM_RIGHT, 300f, 200f, w, h, null, 100f)
        assertEquals(CropRect(1000f, 1000f, 2300f, 2200f), grown)
        val squashed = CropMath.resize(r, CropHandle.LEFT, 5000f, 0f, w, h, null, 100f)
        assertEquals(CropRect(1900f, 1000f, 2000f, 2000f), squashed)
        val out = CropMath.resize(r, CropHandle.TOP, 0f, -5000f, w, h, null, 100f)
        assertEquals(0f, out.top, 0.01f)
        assertEquals(2000f, out.bottom, 0.01f)
    }

    @Test
    fun shapedResizeKeepsTheShapeAndStaysInside() {
        val start = CropMath.full(w, h, 1f)
        for (handle in CropHandle.entries) {
            for ((dx, dy) in listOf(-9000f to -9000f, 9000f to 9000f, -700f to 300f, 250f to -900f)) {
                val r = CropMath.resize(start, handle, dx, dy, w, h, 1f, 100f)
                assertInside(r)
                assertEquals("$handle $dx $dy", 1f, r.width / r.height, 0.001f)
                assertTrue(r.width >= 99.9f)
            }
        }
    }

    @Test
    fun shapedCornerKeepsTheOppositeCorner() {
        val r = CropRect(1000f, 1000f, 2000f, 1500f) // 2:1
        val out = CropMath.resize(r, CropHandle.TOP_LEFT, -200f, 0f, w, h, 2f, 100f)
        assertEquals(2000f, out.right, 0.01f)
        assertEquals(1500f, out.bottom, 0.01f)
        assertEquals(1200f, out.width, 0.01f)
        assertEquals(600f, out.height, 0.01f)
    }

    @Test
    fun handles() {
        val r = CropRect(1000f, 1000f, 2000f, 2000f)
        assertEquals(CropHandle.TOP_LEFT, CropMath.handleAt(r, 990f, 1010f, 60f))
        assertEquals(CropHandle.RIGHT, CropMath.handleAt(r, 2030f, 1500f, 60f))
        assertEquals(CropHandle.INSIDE, CropMath.handleAt(r, 1500f, 1500f, 60f))
        assertNull(CropMath.handleAt(r, 500f, 500f, 60f))
        // A tiny frame still has a middle.
        val tiny = CropRect(1000f, 1000f, 1090f, 1090f)
        assertEquals(CropHandle.INSIDE, CropMath.handleAt(tiny, 1045f, 1045f, 60f))
    }
}
