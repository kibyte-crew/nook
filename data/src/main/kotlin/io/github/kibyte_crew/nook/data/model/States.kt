package io.github.kibyte_crew.nook.data.model

// Item state is split into independent dimensions. Names are persisted in Room, so never
// rename an entry; add new ones at the end.

enum class ItemKind { PHOTO, VIDEO }

enum class ProcessingState {
    PENDING,
    PROCESSING,
    DONE,
    KEPT_AS_IS
    ;

    val isTerminal: Boolean get() = this == DONE || this == KEPT_AS_IS
}

enum class BackupState { NOT_BACKED_UP, QUEUED, UPLOADING, VERIFYING, BACKED_UP, BLOCKED_QUOTA, FAILED }

enum class Residency { LOCAL_FULL, THUMB_ONLY, CACHED }

enum class Lifecycle { ACTIVE, TRASHED, PURGE_PENDING, PURGED }
