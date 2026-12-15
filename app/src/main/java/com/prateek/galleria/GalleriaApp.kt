package com.prateek.galleria

import android.app.Application
import android.os.Build
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import coil3.memory.MemoryCache
import coil3.request.crossfade
import coil3.svg.SvgDecoder
import coil3.video.VideoFrameDecoder
import com.prateek.galleria.data.AlbumCovers
import com.prateek.galleria.data.MediaLists
import com.prateek.galleria.data.MediaRepository
import com.prateek.galleria.data.VideoPositions
import com.prateek.galleria.data.settings.SettingsRepository
import com.prateek.galleria.image.LegacyThumbnailMapper
import com.prateek.galleria.ui.components.DeleteSession
import com.prateek.galleria.image.MediaKeyer
import com.prateek.galleria.image.ThumbnailFetcherFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import com.prateek.galleria.data.locked.LockKey
import com.prateek.galleria.data.locked.LockRequests
import com.prateek.galleria.data.locked.LockedStore

/** Manual dependency container: tiny app graph, no DI framework startup cost. */
class AppContainer(app: Application) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val mediaRepository = MediaRepository(app, appScope)
    val settings = SettingsRepository(app, appScope)
    val albumCovers = AlbumCovers(app)
    val lockedStore = LockedStore(app)
    val lockKey = LockKey(app)
    val lockRequests = LockRequests()
    val mediaLists = MediaLists(mediaRepository, settings, albumCovers, lockedStore)
    val videoPositions = VideoPositions(app)
    val deleteSession = DeleteSession()
}

/** Images loaded at once; enough to fill a screen of tiles quickly. */
private const val THUMBNAIL_THREADS = 4

class GalleriaApp : Application(), SingletonImageLoader.Factory {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(ThumbnailFetcherFactory())
                add(LegacyThumbnailMapper())
                add(MediaKeyer())
                add(VideoFrameDecoder.Factory())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(AnimatedImageDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
                add(SvgDecoder.Factory())
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.30)
                    .build()
            }
            // Everything is local; a disk cache would only duplicate files already on disk.
            .diskCache(null)
            // A handful of thumbnail loads at a time, not dozens: a fast first scroll otherwise
            // floods the CPU (and the system's thumbnail service) and starves the UI thread.
            .fetcherCoroutineContext(Dispatchers.IO.limitedParallelism(THUMBNAIL_THREADS))
            .decoderCoroutineContext(Dispatchers.IO.limitedParallelism(THUMBNAIL_THREADS))
            .crossfade(false)
            .build()
}
