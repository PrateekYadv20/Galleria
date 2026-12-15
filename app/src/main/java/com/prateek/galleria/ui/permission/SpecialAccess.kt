package com.prateek.galleria.ui.permission

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect

/**
 * The access Android grants on its own settings pages rather than in a permission pop-up. The
 * welcome page asks for each on first run, and Settings lists them all.
 */
enum class SpecialAccess(
    val title: String,
    /** Its one grey line, in Settings and on the welcome page. */
    val settingsHint: String,
    private val minSdk: Int,
) {
    /**
     * "All files access" (Android 11+). With it Galleria renames, rotates, moves, favourites,
     * deletes and recycles files itself, straight after its own dialog, so Android never asks.
     */
    ALL_FILES(
        title = "All files access",
        settingsHint = "Edit files without system prompts",
        minSdk = Build.VERSION_CODES.R,
    ),

    /**
     * "Media management" (Android 12+). Android then grants Galleria's change requests without
     * its own confirmation; Galleria falls back to those requests whenever it can't change a file
     * itself.
     */
    MEDIA_MANAGEMENT(
        title = "Media management",
        settingsHint = "Skip system confirmations",
        minSdk = Build.VERSION_CODES.S,
    ),
    ;

    val supported: Boolean get() = Build.VERSION.SDK_INT >= minSdk

    fun allowed(context: Context): Boolean = when (this) {
        ALL_FILES -> Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()
        MEDIA_MANAGEMENT -> Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && MediaStore.canManageMedia(context)
    }

    /** Opens the system page where the user turns it on for Galleria. */
    fun openSystemPage(context: Context) {
        val app = "package:${context.packageName}".toUri()
        val pages = buildList {
            if (this@SpecialAccess == ALL_FILES && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, app))
                add(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
            if (this@SpecialAccess == MEDIA_MANAGEMENT && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Intent(Settings.ACTION_REQUEST_MANAGE_MEDIA, app))
            }
            add(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app))
        }
        // Some phones lack a page; the next one (finally the app info screen) does instead.
        for (page in pages) {
            try {
                context.startActivity(page)
                return
            } catch (_: ActivityNotFoundException) {
            }
        }
    }

    companion object {
        /** Each access this phone has that is still off, in the order Galleria asks for them. */
        fun missing(context: Context): List<SpecialAccess> = entries.filter { it.supported && !it.allowed(context) }
    }
}

/** Each access this phone supports, with whether it is on; checked again whenever the app comes back to the front. */
@Composable
fun rememberAccessStates(): List<Pair<SpecialAccess, Boolean>> {
    val context = LocalContext.current
    fun states() = SpecialAccess.entries.filter { it.supported }.map { it to it.allowed(context) }
    var states by remember { mutableStateOf(states()) }
    LifecycleResumeEffect(Unit) {
        states = states()
        onPauseOrDispose { }
    }
    return states
}

/** [SpecialAccess.missing], checked again whenever the app comes back to the front. */
@Composable
fun rememberMissingAccess(): List<SpecialAccess> {
    val context = LocalContext.current
    var missing by remember { mutableStateOf(SpecialAccess.missing(context)) }
    LifecycleResumeEffect(Unit) {
        missing = SpecialAccess.missing(context)
        onPauseOrDispose { }
    }
    return missing
}
