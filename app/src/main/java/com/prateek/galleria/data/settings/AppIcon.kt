package com.prateek.galleria.data.settings

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.prateek.galleria.MainActivity

/** "App icon": the launcher icon, one `activity-alias` per choice in the manifest. */
enum class AppIcon(internal val alias: String, val label: String, internal val enabledByDefault: Boolean) {
    DARK("LauncherDark", "Dark", enabledByDefault = true),
    BLUE("LauncherBlue", "Blue", enabledByDefault = false),

    /** The alias keeps the old Light icon's name, so that choice carries over to White. */
    WHITE("LauncherLight", "White", enabledByDefault = false),
}

/**
 * Switches the launcher icon by enabling one launcher alias and disabling the others; the
 * enabled alias is the stored choice. Galleria keeps running; the home screen may take a few
 * seconds to show the new icon.
 */
object AppIcons {
    fun current(context: Context): AppIcon =
        AppIcon.entries.firstOrNull { isEnabled(context, it) } ?: AppIcon.DARK

    fun set(context: Context, icon: AppIcon) {
        if (current(context) == icon) return
        val pm = context.packageManager
        // The new entry first, so there is never a moment without a launcher icon.
        AppIcon.entries.sortedBy { it != icon }.forEach { entry ->
            pm.setComponentEnabledSetting(
                component(context, entry),
                if (entry == icon) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                } else {
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                },
                PackageManager.DONT_KILL_APP,
            )
        }
    }

    private fun isEnabled(context: Context, icon: AppIcon): Boolean =
        when (context.packageManager.getComponentEnabledSetting(component(context, icon))) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> icon.enabledByDefault
            else -> false
        }

    /** The alias lives next to MainActivity (the manifest's `.LauncherDark` etc.). */
    private fun component(context: Context, icon: AppIcon) =
        ComponentName(context.packageName, MainActivity::class.java.name.substringBeforeLast('.') + "." + icon.alias)
}
