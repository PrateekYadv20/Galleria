package com.prateek.galleria

import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.ui.LocalAppContainer
import com.prateek.galleria.ui.components.LocalAnimateGifs
import com.prateek.galleria.ui.permission.MediaAccess
import com.prateek.galleria.ui.permission.MediaPermissionGate
import com.prateek.galleria.ui.picker.PickRequest
import com.prateek.galleria.ui.picker.PickerScreen
import com.prateek.galleria.ui.theme.GalleriaTheme
import com.prateek.galleria.ui.theme.isDarkTheme
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Galleria as a photo and video picker for other apps: listed under "More apps" (or in the
 * "Choose from" sheet) when an app asks for a photo — WhatsApp's profile picture, an attachment.
 * It opens on top of that app, and the photo or video picked goes back to it — a photo cropped
 * first, if wanted.
 */
class PickerActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        setResult(RESULT_CANCELED)

        val request = PickRequest.of(
            type = intent.type,
            extraMimeTypes = intent.getStringArrayExtra(Intent.EXTRA_MIME_TYPES)?.toList(),
            data = intent.data?.toString(),
            allowMultiple = intent.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false),
        )
        val caller = callingPackage?.let { pkg ->
            runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrNull()
        }

        // Old-style "crop" extras: the shape the app wants (a square for a profile picture).
        val aspectX = intent.getIntExtra("aspectX", 0)
        val aspectY = intent.getIntExtra("aspectY", 0)
        val cropAspect = if (aspectX > 0 && aspectY > 0) aspectX.toFloat() / aspectY else null
        clearOldCrops()

        val container = (application as GalleriaApp).container
        setContent {
            val settings by container.settings.state.collectAsStateWithLifecycle()
            val dark = isDarkTheme(settings.themeMode)
            DisposableEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = false
                onDispose { }
            }
            GalleriaTheme(
                darkTheme = dark,
                dynamicColor = settings.dynamicColor,
                extraDark = settings.extraDark,
                palette = settings.palette,
                appFont = settings.appFont,
                customFontFile = settings.customFontFile,
            ) {
                CompositionLocalProvider(
                    LocalAppContainer provides container,
                    LocalAnimateGifs provides settings.animateGifThumbnails,
                ) {
                    MediaPermissionGate(
                        onAccessChanged = { access ->
                            if (access != MediaAccess.NONE) container.mediaRepository.refresh()
                        },
                    ) { _, _ ->
                        PickerScreen(
                            request = request,
                            caller = caller,
                            onPicked = ::sendBack,
                            onPickedCropped = { media, cropped -> sendBackCropped(request, media, cropped) },
                            onCancel = ::finish,
                            cropAspect = cropAspect,
                        )
                    }
                }
            }
        }
    }

    /** Hands [picked] to the app that asked, allowed to read them, and closes. */
    private fun sendBack(picked: List<Media>) {
        if (picked.isEmpty()) return
        val uris = picked.map { it.uri }
        val result = Intent().apply {
            setDataAndType(uris.first(), picked.first().mimeType)
            clipData = ClipData.newUri(contentResolver, picked.first().name, uris.first()).also { clip ->
                uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        setResult(RESULT_OK, result)
        finish()
    }

    /**
     * Saves [cropped] (cut from [media]) in Galleria's own cache and hands that file to the app
     * that asked. The photo itself is never changed.
     */
    private fun sendBackCropped(request: PickRequest, media: Media, cropped: Bitmap) {
        if (sendingCrop) return
        sendingCrop = true
        // PNG only for a photo that really can be see-through; everything else goes as JPEG.
        val seeThrough = cropped.hasAlpha() && (media.mimeType == "image/png" || media.mimeType == "image/webp")
        val mimeType = request.croppedMimeType(seeThrough) ?: "image/jpeg"
        val png = mimeType == "image/png"
        lifecycleScope.launch {
            val file = withContext(Dispatchers.IO) {
                runCatching {
                    val folder = File(cacheDir, CROPS_FOLDER).apply { mkdirs() }
                    val name = media.name.substringBeforeLast('.').ifEmpty { "photo" }
                    File(folder, "${name}_cropped_${System.currentTimeMillis()}.${if (png) "png" else "jpg"}").also { out ->
                        out.outputStream().use { stream ->
                            cropped.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, CROP_JPEG_QUALITY, stream)
                        }
                    }
                }.getOrNull()
            }
            if (file == null) {
                sendingCrop = false
                Toast.makeText(this@PickerActivity, "Couldn't save the cropped photo", Toast.LENGTH_LONG).show()
                return@launch
            }
            val uri = FileProvider.getUriForFile(this@PickerActivity, "$packageName.picked", file)
            val result = Intent().apply {
                setDataAndType(uri, mimeType)
                clipData = ClipData.newUri(contentResolver, file.name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            setResult(RESULT_OK, result)
            finish()
        }
    }

    private var sendingCrop = false

    /** Cropped photos handed over more than a day ago: the other app has long since copied them. */
    private fun clearOldCrops() {
        lifecycleScope.launch(Dispatchers.IO) {
            val cutoff = System.currentTimeMillis() - CROPS_KEPT_MS
            File(cacheDir, CROPS_FOLDER).listFiles()?.forEach { if (it.lastModified() < cutoff) it.delete() }
        }
    }

    private companion object {
        const val CROPS_FOLDER = "picked"
        const val CROP_JPEG_QUALITY = 95
        const val CROPS_KEPT_MS = 24L * 60 * 60 * 1000
    }
}
