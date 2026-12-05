package io.github.kibyte_crew.nook.data.model

import java.util.UUID

/** Random UUID v4 assigned at import. Used as the local and Drive file name. */
@JvmInline
value class ItemId(val value: String) {
    override fun toString(): String = value

    companion object {
        fun random(): ItemId = ItemId(UUID.randomUUID().toString())
    }
}

@JvmInline
value class AlbumId(val value: String) {
    override fun toString(): String = value

    companion object {
        fun random(): AlbumId = AlbumId(UUID.randomUUID().toString())
    }
}

@JvmInline
value class PackId(val value: String) {
    override fun toString(): String = value

    companion object {
        fun random(): PackId = PackId(UUID.randomUUID().toString())
    }
}
