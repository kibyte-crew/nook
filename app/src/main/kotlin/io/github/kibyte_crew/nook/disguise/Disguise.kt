package io.github.kibyte_crew.nook.disguise

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import io.github.kibyte_crew.nook.MainActivity
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.ui.share.ShareReceiverActivity

/**
 * The name and icon on the home screen. Each is an activity-alias in the manifest, one of them
 * enabled; Android remembers which, so nothing else is stored.
 */
enum class Disguise(private val alias: String, val label: Int, val icon: Int) {
    NOOK("LauncherNook", R.string.app_name, R.drawable.app_art),
    CALCULATOR("LauncherCalculator", R.string.disguise_calculator, R.drawable.ic_calculator_preview),
    NOTES("LauncherNotes", R.string.disguise_notes, R.drawable.ic_notes_preview);

    /** Beside MainActivity, whose name the manifest keeps as it is. */
    private fun component(context: Context) =
        ComponentName(context.packageName, MainActivity::class.java.name.substringBeforeLast('.') + ".$alias")

    private fun isOn(context: Context): Boolean =
        when (context.packageManager.getComponentEnabledSetting(component(context))) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> this == NOOK
            else -> false
        }

    companion object {
        fun current(context: Context): Disguise = entries.firstOrNull { it.isOn(context) } ?: NOOK

        fun apply(context: Context, chosen: Disguise) {
            // The new one first, so there is never a moment with no way to open the app.
            set(context, chosen.component(context), true)
            entries.filter { it != chosen }.forEach { set(context, it.component(context), false) }
            // "Nook" in other apps' share lists would give it away.
            set(context, ComponentName(context, ShareReceiverActivity::class.java), chosen == NOOK)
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
