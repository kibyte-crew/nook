@file:OptIn(ExperimentalSharedTransitionApi::class)

package io.github.kibyte_crew.nook.ui.designsystem

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import io.github.kibyte_crew.nook.data.model.ItemId

val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

/** The enter/exit scope of the current navigation destination. */
val LocalDestinationScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/** One duration for screens and for the photo that moves between them, so both finish together. */
const val MOTION_MS = 250

/**
 * Links a grid thumbnail with the same item in the viewer, so opening grows the photo out of its
 * cell and going back shrinks it into place. Both ends must crop to their own bounds, so only one
 * image is ever drawn. Does nothing outside the vault's navigation host.
 */
@Composable
fun Modifier.itemTransition(id: ItemId, enabled: Boolean = true): Modifier {
    val shared = LocalSharedTransitionScope.current
    val destination = LocalDestinationScope.current
    if (!enabled || shared == null || destination == null) return this
    return with(shared) {
        this@itemTransition.sharedElement(
            sharedContentState = rememberSharedContentState(key = id.value),
            animatedVisibilityScope = destination,
            boundsTransform = { _, _ -> tween(MOTION_MS) }
        )
    }
}

/**
 * The moving photo is drawn in an overlay above its screen. Controls that must stay on top of it
 * join that overlay, fading with their destination.
 */
@Composable
fun Modifier.aboveItemTransition(): Modifier {
    val shared = LocalSharedTransitionScope.current
    val destination = LocalDestinationScope.current
    if (shared == null || destination == null) return this
    return with(shared) {
        with(destination) {
            this@aboveItemTransition
                .renderInSharedTransitionScopeOverlay(zIndexInOverlay = 1f)
                .animateEnterExit(fadeIn(tween(MOTION_MS)), fadeOut(tween(MOTION_MS)))
        }
    }
}

/** True while this destination, or a photo moving to or from it, is still animating. */
@Composable
fun isInTransition(): Boolean {
    val screen = LocalDestinationScope.current?.transition?.let { it.currentState != it.targetState } == true
    return screen || LocalSharedTransitionScope.current?.isTransitionActive == true
}

/** Memory-cache key for a grid thumbnail, so the viewer can show it on its very first frame. */
fun thumbnailCacheKey(id: ItemId): String = "thumb-${id.value}"

/** Kept apart, so a clear copy is never shown where a censored one belongs. */
fun censoredCacheKey(id: ItemId): String = "censored-${id.value}"
