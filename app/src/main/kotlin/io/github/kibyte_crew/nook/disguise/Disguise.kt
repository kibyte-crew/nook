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
    NOTES("LauncherNotes", R.string.disguise_notes, R.drawable.ic_notes_preview);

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
            // "Nook" in other apps' share lists would give it away.
            set(context, ComponentName(context, ShareReceiverActivity::class.java), chosen == NOOK)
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
