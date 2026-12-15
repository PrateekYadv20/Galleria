package com.prateek.galleria.ui.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PermMedia
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prateek.galleria.BuildConfig
import com.prateek.galleria.ui.LocalAppContainer
import com.prateek.galleria.ui.permission.DefaultApp
import com.prateek.galleria.ui.permission.SpecialAccess
import com.prateek.galleria.ui.permission.rememberAccessStates
import com.prateek.galleria.ui.permission.rememberIsDefaultApp

/**
 * The main Settings page, laid out like the reference recording: big title, search field, and
 * grouped cards whose rows open an option page each.
 */
@Composable
fun SettingsScreen(onBack: () -> Unit, onOpenPage: (SettingsPage) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val pages = SettingsPage.entries.filter { it.available }
    val context = LocalContext.current
    val accessStates = rememberAccessStates()
    val photosDefault = rememberIsDefaultApp(DefaultApp.Kind.PHOTOS)
    val videosDefault = rememberIsDefaultApp(DefaultApp.Kind.VIDEOS)
    val library = LocalAppContainer.current.mediaRepository
    val requestDefault = { kind: DefaultApp.Kind -> DefaultApp.request(context, kind, kind.sampleFrom(library.media.value)) }

    // Each permission: its row, on (locked: Galleria can't hand it back from here) or off (tap to allow).
    @Composable
    fun Permission(title: String, divider: Boolean) {
        when (title) {
            Labels.DEFAULT_PHOTOS_APP -> PermissionRow(
                icon = Icons.Outlined.Image,
                title = Labels.DEFAULT_PHOTOS_APP,
                subtitle = DEFAULT_PHOTOS_HINT,
                granted = photosDefault,
                onRequest = { requestDefault(DefaultApp.Kind.PHOTOS) },
            )
            Labels.DEFAULT_VIDEOS_APP -> PermissionRow(
                icon = Icons.Outlined.VideoLibrary,
                title = Labels.DEFAULT_VIDEOS_APP,
                subtitle = DEFAULT_VIDEOS_HINT,
                granted = videosDefault,
                onRequest = { requestDefault(DefaultApp.Kind.VIDEOS) },
            )
            else -> {
                val (access, allowed) = accessStates.first { it.first.title == title }
                PermissionRow(
                    icon = when (access) {
                        SpecialAccess.ALL_FILES -> Icons.Outlined.FolderOpen
                        SpecialAccess.MEDIA_MANAGEMENT -> Icons.Outlined.PermMedia
                    },
                    title = access.title,
                    subtitle = access.settingsHint,
                    granted = allowed,
                    onRequest = { access.openSystemPage(context) },
                )
            }
        }
        if (divider) OptionDivider()
    }
    val permissions = listOf(Labels.DEFAULT_PHOTOS_APP, Labels.DEFAULT_VIDEOS_APP) + accessStates.map { it.first.title }

    SettingsFrame(title = "Settings", onBack = onBack) {
        // Every gap between boxes on this page (search field included) is a section label's gap.
        item(key = "search", contentType = "search") {
            SettingsSearchField(query) { query = it }
        }
        val text = query.trim()
        if (text.isNotEmpty()) {
            // Every option whose name (or page name) matches, each opening its page.
            val matches = pages.flatMap { page ->
                val pageMatches = page.title.contains(text, ignoreCase = true)
                page.options
                    .filter { pageMatches || it.contains(text, ignoreCase = true) }
                    .map { option -> page to option }
            }
            val permissionMatches = permissions.filter { it.contains(text, ignoreCase = true) || "Permissions".contains(text, ignoreCase = true) }
            item(key = "results", contentType = "card") {
                MainSectionLabel("Results")
                if (matches.isEmpty() && permissionMatches.isEmpty()) {
                    Text(
                        "No settings match “$text”",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(start = TextInset, top = 8.dp),
                    )
                } else {
                    MainCard {
                        permissionMatches.forEachIndexed { i, title ->
                            Permission(title, divider = i < permissionMatches.lastIndex || matches.isNotEmpty())
                        }
                        matches.forEachIndexed { i, (page, option) ->
                            NavRow(
                                icon = page.icon,
                                title = option,
                                subtitle = page.title,
                                onClick = { onOpenPage(page) },
                                divider = i < matches.lastIndex,
                            )
                        }
                    }
                }
            }
            return@SettingsFrame
        }

        item(key = "look", contentType = "card") {
            MainSectionLabel("App look")
            MainCard {
                PageRow(SettingsPage.APPEARANCE, onOpenPage, divider = true)
                PageRow(SettingsPage.CUSTOMIZATIONS, onOpenPage, divider = false)
            }
        }
        item(key = "viewer", contentType = "card") {
            MainSectionLabel("Viewer")
            MainCard {
                PageRow(SettingsPage.FULLSCREEN, onOpenPage, divider = true)
                PageRow(SettingsPage.VIDEOS, onOpenPage, divider = false)
            }
        }
        if (SettingsPage.RECYCLE_BIN.available) {
            item(key = "storage", contentType = "card") {
                MainSectionLabel("Storage")
                MainCard { PageRow(SettingsPage.RECYCLE_BIN, onOpenPage, divider = false) }
            }
        }
        // Last, under Storage (the Recycle Bin). Always listed: what's on stays on (locked), what's off can be allowed from here.
        item(key = "permissions", contentType = "card") {
            MainSectionLabel("Permissions")
            MainCard {
                permissions.forEachIndexed { i, title -> Permission(title, divider = i < permissions.lastIndex) }
            }
        }
        item(key = "footer", contentType = "footer") {
            SettingsFooter("Galleria ${BuildConfig.VERSION_NAME}", byline = "By Sezario")
        }
    }
}

@Composable
private fun PageRow(page: SettingsPage, onOpenPage: (SettingsPage) -> Unit, divider: Boolean) {
    NavRow(icon = page.icon, title = page.title, subtitle = page.summary, onClick = { onOpenPage(page) }, divider = divider)
}

/** Under "Default App for Photos" / "… for Videos", here and on the Welcome page. */
internal const val DEFAULT_PHOTOS_HINT = "Opens Images directly in this app"
internal const val DEFAULT_VIDEOS_HINT = "Opens Videos directly in this app"
