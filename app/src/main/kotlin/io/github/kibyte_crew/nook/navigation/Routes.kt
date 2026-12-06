package io.github.kibyte_crew.nook.navigation

import kotlinx.serialization.Serializable

// Type-safe routes.

@Serializable data object WelcomeRoute

/** [task] is a PinTask name. */
@Serializable data class PinRoute(val task: String)

@Serializable data object GalleryRoute

@Serializable data object AlbumsRoute

@Serializable data object SettingsRoute

@Serializable data object TrashRoute

@Serializable data class AlbumDetailRoute(val albumId: String)

/** Gallery in "pick items for this album" mode. */
@Serializable data class AddToAlbumRoute(val albumId: String)

/** [albumId] null = all items; otherwise swipe within that album. [trashed] swipes within Trash. */
@Serializable data class ViewerRoute(val itemId: String, val albumId: String? = null, val trashed: Boolean = false)

@Serializable data class SlideshowRoute(val albumId: String)

@Serializable data object BackupRoute

@Serializable data object ExportRoute

@Serializable data object RestoreRoute
