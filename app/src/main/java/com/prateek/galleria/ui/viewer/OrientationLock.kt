package com.prateek.galleria.ui.viewer

import android.content.pm.ActivityInfo
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ScreenLockRotation
import androidx.compose.material.icons.outlined.ScreenRotationAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/**
 * The screen orientation lock on fullscreen media and in the video player (the button left of
 * ⋮): locked, the screen stays exactly as it is — the phone turning, the media's shape or the
 * rotation setting don't turn it. Shared by both, for as long as the app runs.
 */
object OrientationLock {
    var locked by mutableStateOf(false)
        private set

    /**
     * What the screen is held at while locked: just as it was when locked, or the way it was
     * turned since by hand ("Change orientation", the player's Rotate).
     */
    var hold by mutableIntStateOf(ActivityInfo.SCREEN_ORIENTATION_LOCKED)
        private set

    fun toggle() {
        locked = !locked
        hold = ActivityInfo.SCREEN_ORIENTATION_LOCKED
    }

    /** Turned by hand while locked: held that way instead. */
    fun turnTo(landscape: Boolean) {
        hold = if (landscape) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }
}

/** The lock button: an open rotation sign while the screen may turn, a locked one while it's held. */
@Composable
fun OrientationLockButton(modifier: Modifier = Modifier, onClick: () -> Unit = {}) {
    val locked = OrientationLock.locked
    IconButton(
        onClick = {
            OrientationLock.toggle()
            onClick()
        },
        modifier = modifier,
    ) {
        Icon(
            if (locked) Icons.Outlined.ScreenLockRotation else Icons.Outlined.ScreenRotationAlt,
            contentDescription = if (locked) "Unlock screen orientation" else "Lock screen orientation",
            tint = Color.White,
        )
    }
}
