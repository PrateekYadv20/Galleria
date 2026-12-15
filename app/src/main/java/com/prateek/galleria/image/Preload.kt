package com.prateek.galleria.image

import android.content.Context
import coil3.SingletonImageLoader
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import coil3.size.Precision
import coil3.size.Scale
import com.prateek.galleria.data.model.Media
import java.util.Collections

/*
 * Screen-sized previews, loaded before a photo is opened — the way Google Photos has a photo
 * sharp the moment it opens. A preview is the photo decoded to fit the screen (a video's frame,
 * likewise), kept in memory; the viewer draws it while it opens and until its zoomable full
 * photo takes over, so a preloaded photo never shows a blurry thumbnail first.
 *
 * Grids ask for previews when a finger comes down on a tile (before the tap has even finished)
 * and, with High Performance Usage, for the few items in the middle of the screen once it stops
 * scrolling.
 */

/** Memory-cache key of [media]'s screen-sized preview. */
fun previewCacheKey(media: Media): String = "preview:${media.id}:${media.dateModified}"

/** Whether a preview of [media] is worth loading (animated GIFs and SVGs aren't). */
fun previewable(media: Media): Boolean = !media.isGif && !media.isSvg

/**
 * [media] decoded to fit the screen: the photo itself (a video: its frame from the system's
 * thumbnails), under [previewCacheKey], with the grid's thumbnail standing in while it loads.
 */
fun previewRequest(context: Context, media: Media): ImageRequest {
    val metrics = context.resources.displayMetrics
    return ImageRequest.Builder(context)
        .data(if (media.isVideo) media else media.uri)
        .memoryCacheKey(previewCacheKey(media))
        .placeholderMemoryCacheKey(thumbnailCacheKeyOf(media))
        .size(metrics.widthPixels, metrics.heightPixels)
        .scale(Scale.FIT)
        .precision(Precision.INEXACT)
        .build()
}

/** Previews being loaded right now, so a second touch doesn't start another. */
private val loading: MutableSet<String> = Collections.synchronizedSet(HashSet())

/** Starts loading [media]'s preview in the background unless it's in memory or on its way. */
fun preloadPreview(context: Context, media: Media) {
    if (!previewable(media)) return
    val key = previewCacheKey(media)
    val loader = SingletonImageLoader.get(context)
    if (loader.memoryCache?.get(MemoryCache.Key(key)) != null) return
    if (!loading.add(key)) return
    val request = previewRequest(context, media).newBuilder()
        .listener(
            onCancel = { loading.remove(key) },
            onError = { _, _ -> loading.remove(key) },
            onSuccess = { _, _ -> loading.remove(key) },
        )
        .build()
    loader.enqueue(request)
}

/** Same key as the grid's (see `thumbnailCacheKey`), kept here so this file has no UI dependency. */
private fun thumbnailCacheKeyOf(media: Media): String = "thumb:${media.id}:${media.dateModified}"
