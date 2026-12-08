package io.github.kibyte_crew.nook.disguise

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import io.github.kibyte_crew.nook.MainActivity
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.datastore.AppIcon
import io.github.kibyte_crew.nook.ui.share.ShareReceiverActivity

/**
 * What the home screen shows instead of Nook. [NOOK] means no disguise. Each way of showing the app
 * is an activity-alias in the manifest, one of them enabled; Android remembers which, so nothing
 * else is stored.
 */
enum class Disguise(val alias: String, val label: Int, val icon: Int) {
    NOOK("LauncherNook", R.string.disguise_off, R.drawable.app_art),
    CALCULATOR("LauncherCalculator", R.string.disguise_calculator, R.drawable.ic_calculator_preview),
    NOTES("LauncherNotes", R.string.disguise_notes, R.drawable.ic_notes_preview),
    DEVICE_HEALTH("LauncherDeviceHealth", R.string.disguise_device_health, R.drawable.ic_device_health_preview),
    SYSTEM_TOOLS("LauncherSystemTools", R.string.disguise_system_tools, R.drawable.ic_system_tools_preview),
    FILE_MANAGER("LauncherFileManager", R.string.disguise_file_manager, R.drawable.ic_file_manager_preview),
    CLOCK("LauncherClock", R.string.disguise_clock, R.drawable.ic_clock_preview),
    COMPASS("LauncherCompass", R.string.disguise_compass, R.drawable.ic_compass_preview);

    private fun isOn(context: Context): Boolean =
        context.packageManager.getComponentEnabledSetting(component(context, alias)) ==
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED

    companion object {
        fun current(context: Context): Disguise =
            entries.firstOrNull { it != NOOK && it.isOn(context) } ?: NOOK

        /** Shows [chosen] if it is a disguise, otherwise the Nook icon in colour [icon]. */
        fun apply(context: Context, chosen: Disguise, icon: AppIcon) {
            val shown = if (chosen == NOOK) iconAlias(icon) else chosen.alias
            val all = entries.filter { it != NOOK }.map { it.alias } + AppIcon.entries.map(::iconAlias)
            // The new one first, so there is never a moment with no way to open the app.
            set(context, component(context, shown), true)
            all.filter { it != shown }.forEach { set(context, component(context, it), false) }
            // The share list shows the same name and icon as the home screen, never "Nook" under a disguise.
            showShareTarget(context, chosen)
        }

        /** Makes the share list entry match what the phone is showing now. Safe to call often. */
        fun syncShareTarget(context: Context) = showShareTarget(context, current(context))

        /** Every way Nook can appear in a share list, for leaving them out when Nook itself shares. */
        fun shareTargets(context: Context): Array<ComponentName> =
            entries.map { shareTarget(context, it) }.toTypedArray()

        private fun showShareTarget(context: Context, shown: Disguise) {
            val pm = context.packageManager
            entries.forEach { which ->
                val target = shareTarget(context, which)
                val wanted = which == shown
                val state = pm.getComponentEnabledSetting(target)
                val enabled = state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                    (state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && which == NOOK)
                if (enabled != wanted) set(context, target, wanted)
            }
        }

        private fun shareTarget(context: Context, which: Disguise) = when (which) {
            NOOK -> ComponentName(context, ShareReceiverActivity::class.java)
            CALCULATOR -> component(context, "ShareCalculator")
            NOTES -> component(context, "ShareNotes")
            DEVICE_HEALTH -> component(context, "ShareDeviceHealth")
            SYSTEM_TOOLS -> component(context, "ShareSystemTools")
            FILE_MANAGER -> component(context, "ShareFileManager")
            CLOCK -> component(context, "ShareClock")
            COMPASS -> component(context, "ShareCompass")
        }

        /** Beside MainActivity, whose name the manifest keeps as it is. */
        private fun component(context: Context, alias: String) =
            ComponentName(context.packageName, MainActivity::class.java.name.substringBeforeLast('.') + ".$alias")

        private fun iconAlias(icon: AppIcon) = when (icon) {
            AppIcon.PLUM -> "LauncherNook"
            AppIcon.SUNSET -> "LauncherSunset"
            AppIcon.MINT -> "LauncherMint"
            AppIcon.OCEAN -> "LauncherOcean"
            AppIcon.GRAPHITE -> "LauncherGraphite"
            AppIcon.ROSE -> "LauncherRose"
            AppIcon.BLACK -> "LauncherBlack"
            AppIcon.WHITE -> "LauncherWhite"
        }

        private fun set(context: Context, component: ComponentName, on: Boolean) {
            context.packageManager.setComponentEnabledSetting(
                component,
                if (on) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                } else {
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                },
                PackageManager.DONT_KILL_APP
            )
        }
    }
}
