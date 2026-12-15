package com.prateek.galleria

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prateek.galleria.ui.LocalAppContainer
import com.prateek.galleria.ui.components.LocalAnimateGifs
import com.prateek.galleria.ui.components.LocalHighPerformance
import com.prateek.galleria.ui.navigation.GalleriaNavHost
import com.prateek.galleria.ui.permission.DefaultApp
import com.prateek.galleria.ui.permission.MediaAccess
import com.prateek.galleria.ui.permission.MediaPermissionGate
import com.prateek.galleria.ui.theme.GalleriaTheme
import com.prateek.galleria.ui.theme.isDarkTheme
import com.prateek.galleria.ui.viewer.ExternalOpen
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    /** A photo or video another app asked Galleria to open, until the viewer has it. */
    private val externalOpens = MutableStateFlow<ExternalOpen?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        // Draw behind the status and navigation bars; our blurred bars provide the contrast.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        // Galleria picked in the "Open with" sheet that Settings → Default App for Photos / Videos showed:
        // Android starts a second copy for the sample photo. It only says how it went and
        // closes, leaving Settings where it was.
        if (DefaultApp.isSetupIntent(intent)) {
            DefaultApp.confirmSetup(this, intent)
            finish()
            return
        }

        val container = (application as GalleriaApp).container
        // Only a fresh start: after the system recreates the activity the viewer is already open.
        if (savedInstanceState == null) externalOpens.value = ExternalOpen.from(intent)
        setContent {
            val settings by container.settings.state.collectAsStateWithLifecycle()
            val dark = isDarkTheme(settings.themeMode)
            // The app theme can differ from the system's: match the status/navigation bar icons to it.
            DisposableEffect(dark) {
                val style = if (dark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.isNavigationBarContrastEnforced = false
                }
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
                    LocalHighPerformance provides settings.highPerformance,
                ) {
                    MediaPermissionGate(
                        onAccessChanged = { access ->
                            if (access != MediaAccess.NONE) container.mediaRepository.refresh()
                        },
                    ) { access, requestMore ->
                        GalleriaNavHost(access = access, requestMoreAccess = requestMore, externalOpens = externalOpens)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (DefaultApp.isSetupIntent(intent)) {
            DefaultApp.confirmSetup(this, intent)
            return
        }
        ExternalOpen.from(intent, newIntent = true)?.let { externalOpens.value = it }
    }
}
