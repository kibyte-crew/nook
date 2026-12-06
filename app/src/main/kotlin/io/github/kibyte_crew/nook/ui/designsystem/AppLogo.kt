package io.github.kibyte_crew.nook.ui.designsystem

import androidx.compose.runtime.staticCompositionLocalOf
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.datastore.AppIcon

/** The logo drawn on lock and welcome screens. It follows the colour chosen for the launcher icon. */
val LocalAppLogo = staticCompositionLocalOf { R.drawable.app_art }

val AppIcon.art: Int
    get() = when (this) {
        AppIcon.PLUM -> R.drawable.app_art
        AppIcon.SUNSET -> R.drawable.app_art_sunset
        AppIcon.MINT -> R.drawable.app_art_mint
        AppIcon.OCEAN -> R.drawable.app_art_ocean
        AppIcon.GRAPHITE -> R.drawable.app_art_graphite
        AppIcon.ROSE -> R.drawable.app_art_rose
        AppIcon.BLACK -> R.drawable.app_art_black
        AppIcon.WHITE -> R.drawable.app_art_white
    }

val AppIcon.label: Int
    get() = when (this) {
        AppIcon.PLUM -> R.string.icon_plum
        AppIcon.SUNSET -> R.string.icon_sunset
        AppIcon.MINT -> R.string.icon_mint
        AppIcon.OCEAN -> R.string.icon_ocean
        AppIcon.GRAPHITE -> R.string.icon_graphite
        AppIcon.ROSE -> R.string.icon_rose
        AppIcon.BLACK -> R.string.icon_black
        AppIcon.WHITE -> R.string.icon_white
    }
