package com.prateek.galleria.ui.permission

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.prateek.galleria.data.model.Media

/**
 * "Default App for Photos" and "Default App for Videos": whether photos (or videos) other apps
 * open go straight to Galleria. Android has no switch an app can flip for this: the user picks
 * Galleria with "Always" in Android's "Open with" sheet, which [request] brings up.
 *
 * Android keeps that "Always" per file type, so a sheet shown for one JPEG only covers JPEGs (a
 * PNG or an MKV then asks again). [request] shows the sheet for "any photo" (`image/…`) or "any
 * video" (`video/…`) instead, which Android then applies to every format of that kind.
 */
object DefaultApp {
    enum class Kind(
        /** What the "Open with" sheet is shown for: every format of this kind. */
        val anyType: String,
        /** The formats checked to tell whether Galleria opens this kind. */
        val checkedTypes: List<String>,
        /** Where a stand-in item lives when the library has none of this kind. */
        val collection: Uri,
        /** "photos" / "videos", for messages. */
        val noun: String,
    ) {
        PHOTOS(
            anyType = "image/*",
            checkedTypes = listOf("image/jpeg", "image/png", "image/webp", "image/heic"),
            collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            noun = "photos",
        ),
        VIDEOS(
            anyType = "video/*",
            checkedTypes = listOf("video/mp4", "video/x-matroska", "video/webm", "video/3gpp"),
            collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            noun = "videos",
        ),
        ;

        val other: Kind get() = if (this == PHOTOS) VIDEOS else PHOTOS

        /** A library item to show the sheet for: the first photo (or video) there is. */
        fun sampleFrom(library: List<Media>?): Media? =
            library?.firstOrNull { if (this == VIDEOS) it.isVideo else !it.isVideo && !it.isGif }
    }

    private fun viewIntent(kind: Kind, type: String): Intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(Uri.withAppendedPath(kind.collection, "1"), type)

    /** The app that opens [type] without asking, or null while Android asks each time. */
    private fun holder(context: Context, kind: Kind, type: String): String? {
        val info = context.packageManager.resolveActivity(viewIntent(kind, type), PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo
            ?: return null
        // The "Open with" sheet itself: nothing is the default.
        if (info.packageName == "android" || "Resolver" in info.name || "Chooser" in info.name) return null
        return info.packageName
    }

    /** Whether every checked format of [kind] opens in Galleria. */
    fun isDefault(context: Context, kind: Kind): Boolean =
        kind.checkedTypes.all { holder(context, kind, it) == context.packageName }

    /**
     * Starts making Galleria the default for [kind]. When another app is the default for any of
     * its formats, opens that app's info page ("Open by default" → "Clear defaults" frees them).
     * Otherwise shows Android's "Open with" sheet for any item of that kind (pick Galleria, then
     * "Always"), using [sample] from the library when there is one.
     */
    fun request(context: Context, kind: Kind, sample: Media?) {
        val ours = context.packageName
        val holders = kind.checkedTypes.map { holder(context, kind, it) }
        if (holders.all { it == ours }) {
            Toast.makeText(context, "Galleria already opens your ${kind.noun}", Toast.LENGTH_SHORT).show()
            return
        }
        val other = holders.firstOrNull { it != null && it != ours }
        if (other != null) {
            Toast.makeText(context, "Clear this app's defaults under “Open by default”, then try again", Toast.LENGTH_LONG).show()
            openAppInfo(context, other)
            return
        }
        // Galleria already opens some formats (an older "Always" for one file type): Android would
        // then skip the sheet for "any photo" and open Galleria straight away, so those older
        // choices are cleared first. They can only belong to Galleria here.
        if (holder(context, kind, kind.anyType) == ours) {
            otherWasDefault = isDefault(context, kind.other)
            @Suppress("DEPRECATION") // still clears the calling app's own choices
            runCatching { context.packageManager.clearPackagePreferredActivities(ours) }
            if (holder(context, kind, kind.anyType) == ours) {
                Toast.makeText(context, "Clear Galleria's defaults under “Open by default”, then try again", Toast.LENGTH_LONG).show()
                openAppInfo(context, ours)
                return
            }
        }
        Toast.makeText(context, "Choose Galleria, then “Always”", Toast.LENGTH_LONG).show()
        val intent = Intent(Intent.ACTION_VIEW)
            .putExtra(EXTRA_SETUP, kind.name)
        if (sample != null) {
            intent.setDataAndType(sample.uri, kind.anyType).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } else {
            // Nothing of this kind in the library yet: the sheet only needs something to show for.
            intent.setDataAndType(Uri.withAppendedPath(kind.collection, "1"), kind.anyType)
        }
        open(context, intent)
    }

    /** Set when [request] had to clear Galleria's older choices while the other kind was set. */
    private var otherWasDefault = false

    /** The "Open with" sheet [request] showed has come back to Galleria (it was picked). */
    fun isSetupIntent(intent: Intent?): Boolean = intent?.hasExtra(EXTRA_SETUP) == true

    /** Says how the choice turned out, once Android has recorded it. */
    fun confirmSetup(context: Context, intent: Intent) {
        val kind = intent.getStringExtra(EXTRA_SETUP)?.let { name -> Kind.entries.firstOrNull { it.name == name } } ?: Kind.PHOTOS
        val text = when {
            !isDefault(context, kind) -> "Galleria opened just once. Choose “Always” to make it the default"
            otherWasDefault && !isDefault(context, kind.other) -> "Galleria now opens your ${kind.noun}. Set it again for ${kind.other.noun}"
            else -> "Galleria now opens your ${kind.noun}"
        }
        otherWasDefault = false
        Toast.makeText(context, text, Toast.LENGTH_LONG).show()
    }

    private fun openAppInfo(context: Context, packageName: String) =
        open(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri()))

    private fun open(context: Context, intent: Intent) {
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "Android's settings for this couldn't be opened", Toast.LENGTH_SHORT).show()
        } catch (_: SecurityException) {
            Toast.makeText(context, "Android's settings for this couldn't be opened", Toast.LENGTH_SHORT).show()
        }
    }

    private const val EXTRA_SETUP = "com.prateek.galleria.extra.DEFAULT_APP_SETUP"
}

/** Whether Galleria is the default app for [kind]; checked again whenever the app comes back to the front. */
@Composable
fun rememberIsDefaultApp(kind: DefaultApp.Kind): Boolean {
    val context = LocalContext.current
    var isDefault by remember { mutableStateOf(DefaultApp.isDefault(context, kind)) }
    LifecycleResumeEffect(kind) {
        isDefault = DefaultApp.isDefault(context, kind)
        onPauseOrDispose { }
    }
    return isDefault
}
