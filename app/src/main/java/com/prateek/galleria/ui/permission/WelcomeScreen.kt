package com.prateek.galleria.ui.permission

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PermMedia
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.prateek.galleria.ui.LocalAppContainer
import com.prateek.galleria.ui.settings.CardMargin
import com.prateek.galleria.ui.settings.DEFAULT_PHOTOS_HINT
import com.prateek.galleria.ui.settings.DEFAULT_VIDEOS_HINT
import com.prateek.galleria.ui.settings.Labels
import com.prateek.galleria.ui.settings.MainCard
import com.prateek.galleria.ui.settings.PermissionRow
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlinx.coroutines.delay

/** The Continue button's blue. */
private val WelcomeBlue = Color(0xFF3478F6)

/** Rising into place: quick to start, settling gently, like the launcher's app drawer. */
private val RiseEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

/** "Welcome" starts this far down, below the screen's bottom edge. */
private val WelcomeRise = 240.dp

/** "Welcome" takes about two seconds to rise; then the permissions come in slowly, one by one. */
private const val WELCOME_RISE_MS = 2_000
private const val FIRST_STEP_DELAY_MS = 1_900L
private const val STEP_STAGGER_MS = 420L
private const val STEP_RISE_MS = 1_100

/** Space between the permission boxes. */
private val BoxGap = 12.dp

/** One thing the welcome page asks for. */
private class Step(
    val icon: ImageVector,
    val title: String,
    /** One short line, as Settings words it. */
    val subtitle: String,
    val granted: Boolean,
    /** Galleria works without it; Continue doesn't wait for it. */
    val optional: Boolean,
    val onAllow: () -> Unit,
)

/**
 * The page a fresh install opens on, over a slowly flowing blend of colours. "Welcome" rises up
 * from the bottom edge; then each permission rises in under it, one after another, pushing it
 * up. Nothing is asked until its button is tapped. Once everything but the optional default app
 * is allowed, a blue Continue rises in too, and opens the gallery.
 *
 * Also shown, without the special access rows being required, if photo access is taken away later.
 */
@Composable
fun WelcomeScreen(
    access: MediaAccess,
    /** First run: all files access and media management have to be allowed too. */
    requireSpecialAccess: Boolean,
    onRequestMedia: () -> Unit,
    onContinue: () -> Unit,
) {
    val context = LocalContext.current
    val library = LocalAppContainer.current.mediaRepository
    val accessStates = rememberAccessStates()
    val photosDefault = rememberIsDefaultApp(DefaultApp.Kind.PHOTOS)
    val videosDefault = rememberIsDefaultApp(DefaultApp.Kind.VIDEOS)
    LightSystemBarIcons()

    val steps = buildList {
        add(
            Step(
                icon = Icons.Outlined.PhotoLibrary,
                title = "Photos and videos",
                subtitle = "Shows your Photos and Videos",
                granted = access != MediaAccess.NONE,
                optional = false,
                onAllow = onRequestMedia,
            ),
        )
        accessStates.forEach { (special, allowed) ->
            add(
                Step(
                    icon = when (special) {
                        SpecialAccess.ALL_FILES -> Icons.Outlined.FolderOpen
                        SpecialAccess.MEDIA_MANAGEMENT -> Icons.Outlined.PermMedia
                    },
                    title = special.title,
                    subtitle = special.settingsHint,
                    granted = allowed,
                    optional = !requireSpecialAccess,
                    onAllow = { special.openSystemPage(context) },
                ),
            )
        }
        add(
            Step(
                icon = Icons.Outlined.Image,
                title = Labels.DEFAULT_PHOTOS_APP,
                subtitle = "$DEFAULT_PHOTOS_HINT · Optional",
                granted = photosDefault,
                optional = true,
                onAllow = { DefaultApp.request(context, DefaultApp.Kind.PHOTOS, DefaultApp.Kind.PHOTOS.sampleFrom(library.media.value)) },
            ),
        )
        add(
            Step(
                icon = Icons.Outlined.VideoLibrary,
                title = Labels.DEFAULT_VIDEOS_APP,
                subtitle = "$DEFAULT_VIDEOS_HINT · Optional",
                granted = videosDefault,
                optional = true,
                onAllow = { DefaultApp.request(context, DefaultApp.Kind.VIDEOS, DefaultApp.Kind.VIDEOS.sampleFrom(library.media.value)) },
            ),
        )
    }
    val ready = steps.all { it.granted || it.optional }

    // The entrance: "Welcome" first, then the steps one by one, each pushing what's above it up.
    val welcomeRise = remember { Animatable(0f) }
    var revealed by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        welcomeRise.animateTo(1f, tween(WELCOME_RISE_MS, easing = RiseEasing))
    }
    LaunchedEffect(Unit) {
        delay(FIRST_STEP_DELAY_MS)
        while (revealed < steps.size) {
            revealed++
            delay(STEP_STAGGER_MS)
        }
    }

    Box(Modifier.fillMaxSize()) {
        FlowingBackground(Modifier.fillMaxSize())
        // Everything sits at the bottom and grows upwards; it scrolls on small screens.
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState(), reverseScrolling = true)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = CardMargin, vertical = 24.dp),
            verticalArrangement = Arrangement.Bottom,
        ) {
            Column(
                Modifier
                    .padding(start = 4.dp, bottom = 24.dp)
                    .graphicsLayer {
                        val p = welcomeRise.value
                        translationY = (1f - p) * WelcomeRise.toPx()
                        alpha = (p * 1.6f).coerceIn(0f, 1f)
                    },
            ) {
                Text(
                    "Welcome",
                    color = Color.White,
                    fontSize = 52.sp,
                    lineHeight = 56.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-1).sp,
                )
                AnimatedVisibility(visible = revealed > 0, enter = fadeIn(tween(500))) {
                    Text(
                        "Grant the permissions below to get started.",
                        color = Color.White.copy(alpha = 0.75f),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
            // Each permission in its own box, made exactly like Settings' rows: icon, name, one
            // grey line and the switch (on once allowed; tapping an off one asks for it).
            steps.forEachIndexed { i, step ->
                RisingIn(visible = revealed > i) {
                    MainCard(Modifier.padding(bottom = BoxGap)) {
                        PermissionRow(
                            icon = step.icon,
                            title = step.title,
                            subtitle = step.subtitle,
                            granted = step.granted,
                            onRequest = step.onAllow,
                        )
                    }
                }
            }
            RisingIn(visible = ready && revealed >= steps.size) {
                ContinueButton(onContinue, Modifier.padding(top = BoxGap))
            }
        }
    }
}

/** Rises in from below the screen's edge, its room opening up so what's above moves up with it. */
@Composable
private fun RisingIn(visible: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(tween(STEP_RISE_MS, easing = RiseEasing), expandFrom = Alignment.Top) +
            slideInVertically(tween(STEP_RISE_MS + 250, easing = RiseEasing)) { height -> height * 3 } +
            fadeIn(tween(STEP_RISE_MS)),
    ) {
        content()
    }
}

/** Boxy and blue, across the page. */
@Composable
private fun ContinueButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(WelcomeBlue)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text("Continue", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

/** The page is dark whatever the app's theme: white status and navigation bar icons on it. */
@Composable
private fun LightSystemBarIcons() {
    val view = LocalView.current
    val lightTheme = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f > 0.5f }
    DisposableEffect(view, lightTheme) {
        val window = (view.context as? android.app.Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            controller?.isAppearanceLightStatusBars = lightTheme
            controller?.isAppearanceLightNavigationBars = lightTheme
        }
    }
}

/** One soft patch of colour drifting around the background. */
private class Blob(
    val color: Color,
    val alpha: Float,
    /** Where it hovers (0..1 of the width and height) and how far it wanders from there. */
    val x: Float,
    val y: Float,
    val wanderX: Float,
    val wanderY: Float,
    /** How fast it wanders (radians per second), and where in its loop it starts. */
    val speedX: Float,
    val speedY: Float,
    val phase: Float,
    /** Its size, as a share of the screen's longer side. */
    val radius: Float,
)

/** Teal, lavender and slate drifting over near-black, like a music player's artwork glow. */
private val Blobs = listOf(
    Blob(Color(0xFF5A9CA0), 0.85f, 0.25f, 0.62f, 0.28f, 0.18f, 0.21f, 0.17f, 0.0f, 0.55f),
    Blob(Color(0xFF9E96BC), 0.80f, 0.78f, 0.72f, 0.24f, 0.20f, 0.17f, 0.23f, 1.7f, 0.55f),
    Blob(Color(0xFF6C7A99), 0.70f, 0.55f, 0.92f, 0.30f, 0.12f, 0.13f, 0.19f, 3.1f, 0.50f),
    Blob(Color(0xFF2F6670), 0.75f, 0.70f, 0.40f, 0.26f, 0.22f, 0.19f, 0.14f, 4.4f, 0.45f),
    Blob(Color(0xFF453C5E), 0.70f, 0.15f, 0.95f, 0.22f, 0.10f, 0.23f, 0.21f, 2.3f, 0.45f),
    // Darkness wandering through, so the colours come and go like in the reference.
    Blob(Color(0xFF050608), 0.72f, 0.45f, 0.55f, 0.34f, 0.26f, 0.15f, 0.12f, 5.2f, 0.52f),
)

/**
 * A slowly flowing blend of colours: soft patches drifting about over near-black, darker at the
 * top. Animated while drawing only, so it never recomposes anything.
 */
@Composable
fun FlowingBackground(modifier: Modifier = Modifier) {
    var seconds by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) {
            withFrameNanos { now -> seconds = (now - start) / 1_000_000_000f }
        }
    }
    Canvas(modifier) {
        val t = seconds
        drawRect(Color(0xFF0A0B0F))
        val longer = max(size.width, size.height)
        for (b in Blobs) {
            val center = Offset(
                size.width * (b.x + b.wanderX * sin(t * b.speedX + b.phase)),
                size.height * (b.y + b.wanderY * cos(t * b.speedY + b.phase * 0.7f)),
            )
            val radius = longer * b.radius
            drawCircle(
                Brush.radialGradient(
                    0f to b.color.copy(alpha = b.alpha),
                    0.55f to b.color.copy(alpha = b.alpha * 0.45f),
                    1f to b.color.copy(alpha = 0f),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
        }
        // Darker towards the top, where the screen is empty.
        drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.75f), 0.45f to Color.Transparent))
    }
}
