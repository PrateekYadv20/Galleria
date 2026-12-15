package com.prateek.galleria.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Height of [GlassTopBar] below the status bar. */
val GlassTopBarHeight = 70.dp

/** Minimal top bar meant to sit on [GlassScaffold]'s blurred layer (it draws no background). */
@Composable
fun GlassTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    bottomContent: (@Composable () -> Unit)? = null,
    /** Replaces the title text, e.g. with a search field. */
    titleContent: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(
                WindowInsets.systemBarsAndCutout().only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            ),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(GlassTopBarHeight)
                // Content sits slightly above centre, like the reference bar.
                .padding(start = if (navigationIcon != null) 4.dp else 0.dp, end = 2.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (navigationIcon != null) navigationIcon()
            Column(
                Modifier
                    .weight(1f)
                    .padding(start = if (navigationIcon != null) 4.dp else 16.dp, end = 4.dp),
            ) {
                if (titleContent != null) {
                    titleContent()
                    return@Column
                }
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                // An empty one (an album with nothing left in it) would still take a line and push
                // the title up out of line with the buttons.
                if (!subtitle.isNullOrEmpty()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            actions()
        }
        bottomContent?.invoke()
    }
}
