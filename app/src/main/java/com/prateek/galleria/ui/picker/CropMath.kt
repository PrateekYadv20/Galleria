package com.prateek.galleria.ui.picker

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** The part of a photo that is kept, in the photo's own pixels. */
data class CropRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

/** Where a finger took hold of the crop frame. */
enum class CropHandle(val x: Int, val y: Int) {
    TOP_LEFT(-1, -1), TOP(0, -1), TOP_RIGHT(1, -1),
    LEFT(-1, 0), INSIDE(0, 0), RIGHT(1, 0),
    BOTTOM_LEFT(-1, 1), BOTTOM(0, 1), BOTTOM_RIGHT(1, 1),
}

/**
 * The crop frame's geometry, for a photo [w] × [h] pixels: the frame never leaves the photo,
 * never gets smaller than a minimum, and with an aspect (width / height) set, keeps that shape.
 */
object CropMath {
    /** The biggest frame of [aspect] that fits, centred; the whole photo without one. */
    fun full(w: Float, h: Float, aspect: Float?): CropRect {
        if (aspect == null || aspect <= 0f) return CropRect(0f, 0f, w, h)
        val width = min(w, h * aspect)
        val height = width / aspect
        return CropRect((w - width) / 2f, (h - height) / 2f, (w + width) / 2f, (h + height) / 2f)
    }

    /** Which part of [rect] is within [slop] of ([x], [y]); null when the touch is outside it. */
    fun handleAt(rect: CropRect, x: Float, y: Float, slop: Float): CropHandle? {
        if (x < rect.left - slop || x > rect.right + slop || y < rect.top - slop || y > rect.bottom + slop) return null
        // A small frame keeps a middle to move it by: the edges' reach shrinks with it.
        val reachX = min(slop, rect.width / 3f)
        val reachY = min(slop, rect.height / 3f)
        val hx = when {
            abs(x - rect.left) <= reachX || x < rect.left -> -1
            abs(x - rect.right) <= reachX || x > rect.right -> 1
            else -> 0
        }
        val hy = when {
            abs(y - rect.top) <= reachY || y < rect.top -> -1
            abs(y - rect.bottom) <= reachY || y > rect.bottom -> 1
            else -> 0
        }
        return CropHandle.entries.first { it.x == hx && it.y == hy }
    }

    /** [rect] slid by ([dx], [dy]), stopping at the photo's edges. */
    fun move(rect: CropRect, dx: Float, dy: Float, w: Float, h: Float): CropRect {
        val x = (rect.left + dx).coerceIn(0f, max(0f, w - rect.width))
        val y = (rect.top + dy).coerceIn(0f, max(0f, h - rect.height))
        return CropRect(x, y, x + rect.width, y + rect.height)
    }

    /** [rect] with [handle] dragged by ([dx], [dy]). */
    fun resize(rect: CropRect, handle: CropHandle, dx: Float, dy: Float, w: Float, h: Float, aspect: Float?, minSize: Float): CropRect {
        if (handle == CropHandle.INSIDE) return move(rect, dx, dy, w, h)
        if (aspect == null || aspect <= 0f) {
            val minW = min(minSize, w)
            val minH = min(minSize, h)
            var l = rect.left
            var t = rect.top
            var r = rect.right
            var b = rect.bottom
            if (handle.x < 0) l = (l + dx).coerceIn(0f, r - minW)
            if (handle.x > 0) r = (r + dx).coerceIn(l + minW, w)
            if (handle.y < 0) t = (t + dy).coerceIn(0f, b - minH)
            if (handle.y > 0) b = (b + dy).coerceIn(t + minH, h)
            return CropRect(l, t, r, b)
        }
        // Shaped: the side or corner opposite the handle stays put, and the width decides.
        val wantW = rect.width + handle.x * dx
        val wantH = rect.height + handle.y * dy
        var width = when {
            handle.x != 0 && handle.y != 0 -> max(wantW, wantH * aspect)
            handle.x != 0 -> wantW
            else -> wantH * aspect
        }
        val cx = (rect.left + rect.right) / 2f
        val cy = (rect.top + rect.bottom) / 2f
        // Room to grow into: from the fixed side to the photo's edge (both ways from the
        // middle for a handle on a side).
        val roomW = when {
            handle.x < 0 -> rect.right
            handle.x > 0 -> w - rect.left
            else -> 2f * min(cx, w - cx)
        }
        val roomH = when {
            handle.y < 0 -> rect.bottom
            handle.y > 0 -> h - rect.top
            else -> 2f * min(cy, h - cy)
        }
        val maxW = min(roomW, roomH * aspect)
        val minW = min(max(minSize, minSize * aspect), maxW)
        width = width.coerceIn(minW, maxW)
        val height = width / aspect
        val l = when {
            handle.x < 0 -> rect.right - width
            handle.x > 0 -> rect.left
            else -> cx - width / 2f
        }
        val t = when {
            handle.y < 0 -> rect.bottom - height
            handle.y > 0 -> rect.top
            else -> cy - height / 2f
        }
        return CropRect(l, t, l + width, t + height)
    }
}
