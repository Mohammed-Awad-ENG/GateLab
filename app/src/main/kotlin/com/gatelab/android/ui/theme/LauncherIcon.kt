package com.gatelab.android.ui.theme

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.gatelab.android.R

/**
 * Launcher icon choices. Each variant is exposed through its own activity-alias in the
 * manifest, which lets Android update the home-screen icon without reinstalling the app.
 */
enum class LauncherIcon(
    val id: String,
    val label: String,
    val previewRes: Int,
    val alias: String
) {
    LIGHT("light", "Light", R.drawable.ic_launcher_light_preview, ".LauncherLight"),
    DARK("dark", "Dark", R.drawable.ic_launcher_dark_preview, ".LauncherDark"),
    BLUE("blue", "Blue", R.drawable.ic_launcher_blue_preview, ".LauncherBlue"),
    GREEN("green", "Green", R.drawable.ic_launcher_green_preview, ".LauncherGreen");

    companion object {
        val default: LauncherIcon = DARK

        fun fromId(id: String?): LauncherIcon =
            entries.firstOrNull { it.id == id } ?: default
    }
}

object LauncherIconManager {

    /**
     * Enables the selected alias before disabling the others so the launcher never has a
     * moment without a GateLab icon. The package manager keeps the process alive, and the
     * launcher refreshes the icon on its own schedule.
     */
    fun apply(context: Context, selected: LauncherIcon) {
        val packageManager = context.packageManager
        if (!setEnabled(packageManager, component(context, selected), true)) return
        LauncherIcon.entries.forEach { candidate ->
            if (candidate != selected) {
                setEnabled(packageManager, component(context, candidate), false)
            }
        }
    }

    private fun component(context: Context, icon: LauncherIcon): ComponentName =
        ComponentName(context.packageName, context.packageName + icon.alias)

    private fun setEnabled(
        packageManager: PackageManager,
        component: ComponentName,
        enabled: Boolean
    ): Boolean {
        val state = if (enabled) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        return runCatching {
            if (packageManager.getComponentEnabledSetting(component) != state) {
                packageManager.setComponentEnabledSetting(
                    component,
                    state,
                    PackageManager.DONT_KILL_APP
                )
            }
            true
        }.getOrDefault(false)
    }
}
