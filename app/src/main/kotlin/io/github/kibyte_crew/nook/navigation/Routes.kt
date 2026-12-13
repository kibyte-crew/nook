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

@Serializable data object StatsRoute

@Serializable data class AlbumDetailRoute(val albumId: String)

/** Gallery in "pick items for this album" mode. */
@Serializable data class AddToAlbumRoute(val albumId: String)

/** Everyone Nook knows. */
@Serializable data object PeopleRoute

/** Yes or no, face by face. */
@Serializable data object FaceReviewRoute

@Serializable data class PersonRoute(val personId: String)

/** Photos with all of [people] (ids, comma separated) in them. */
@Serializable data class TogetherRoute(val people: String = "")

/** Naming the unnamed, one after another. */
@Serializable data object NamePeopleRoute

/** Swipes within [albumId], [personId] or Trash ([trashed]); with none of those, within all items. */
@Serializable data class ViewerRoute(
    val itemId: String,
    val albumId: String? = null,
    val trashed: Boolean = false,
    val personId: String? = null,
    /** People ids, comma separated: swipes within the photos of them all. */
    val together: String? = null
)

/** An album, one person's photos through the years, or a highlight (its period's key). */
@Serializable data class SlideshowRoute(
    val albumId: String? = null,
    val personId: String? = null,
    val highlight: String? = null
)

@Serializable data object BackupRoute

@Serializable data object ExportRoute

@Serializable data object RestoreRoute
