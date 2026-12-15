package com.prateek.galleria.ui.permission

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect

enum class MediaAccess { FULL, PARTIAL, NONE }

object MediaPermissions {
    val requested: Array<String> = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
        )
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO,
        )
        else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    fun access(context: Context): MediaAccess {
        fun granted(p: String) =
            ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                (granted(Manifest.permission.READ_MEDIA_IMAGES) || granted(Manifest.permission.READ_MEDIA_VIDEO)) ->
                MediaAccess.FULL
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) -> MediaAccess.PARTIAL
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU &&
                granted(Manifest.permission.READ_EXTERNAL_STORAGE) -> MediaAccess.FULL
            else -> MediaAccess.NONE
        }
    }
}

/** Whether the welcome page has been through (Continue tapped), kept with the other first-run flags. */
private object Welcome {
    private const val PREFS = "onboarding"
    private const val DONE = "welcome_done"

    /**
     * Noted on the very first start: Galleria installed before the welcome page existed (photos
     * already allowed) counts as through it. Kept, so a restart halfway through the welcome page
     * (say Android stopped Galleria while one of its settings pages was open) comes back to it.
     */
    fun done(context: Context, access: MediaAccess): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.contains(DONE)) prefs.edit { putBoolean(DONE, access != MediaAccess.NONE) }
        return prefs.getBoolean(DONE, false)
    }

    fun markDone(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean(DONE, true) }
    }
}

/** After this many turned-down requests Android stops showing its prompt; Allow opens the app's settings instead. */
private const val PROMPTS_BEFORE_SETTINGS = 2

/**
 * A fresh install opens on the welcome page ([WelcomeScreen]), which asks for each permission
 * only when its button is tapped, and leaves for [content] on Continue. Later, the welcome page
 * comes back only if photo access is taken away. Re-checks on every resume, because users can
 * change access from system settings at any time.
 */
@Composable
fun MediaPermissionGate(
    onAccessChanged: (MediaAccess) -> Unit,
    content: @Composable (access: MediaAccess, requestMore: () -> Unit) -> Unit,
) {
    val context = LocalContext.current
    var access by remember { mutableStateOf(MediaPermissions.access(context)) }
    // First run is only over once Continue is tapped, even with everything allowed meanwhile.
    var welcomed by remember { mutableStateOf(Welcome.done(context, access)) }

    // Partial access can change (user picks more photos) without the level changing, so
    // partial always refreshes; otherwise only real changes do.
    fun update() {
        val now = MediaPermissions.access(context)
        if (now != access || now == MediaAccess.PARTIAL) {
            access = now
            onAccessChanged(now)
        }
    }

    var turnedDown by remember { mutableIntStateOf(0) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        update()
        if (access == MediaAccess.NONE) turnedDown++
    }

    LaunchedEffect(Unit) { onAccessChanged(access) }

    LifecycleResumeEffect(Unit) {
        update()
        onPauseOrDispose { }
    }

    val request = { launcher.launch(MediaPermissions.requested) }
    // Turned down for good: Android won't show its prompt again, so Allow opens Galleria's settings.
    val requestFromWelcome = {
        if (turnedDown >= PROMPTS_BEFORE_SETTINGS) {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()),
            )
        } else {
            request()
        }
    }
    val showWelcome = !welcomed || access == MediaAccess.NONE
    AnimatedContent(
        targetState = showWelcome,
        transitionSpec = { fadeIn(tween(450)).togetherWith(fadeOut(tween(300))) },
        label = "welcome",
    ) { welcome ->
        if (welcome) {
            WelcomeScreen(
                access = access,
                requireSpecialAccess = !welcomed,
                onRequestMedia = requestFromWelcome,
                onContinue = {
                    Welcome.markDone(context)
                    welcomed = true
                },
            )
        } else {
            content(access, request)
        }
    }
}
