package io.github.kibyte_crew.nook.data.sync

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

/** Rows carried over from a database copy, column by column. */
internal typealias Rows = List<ContentValues>

internal fun rows(source: SQLiteDatabase, table: String): Rows =
    source.rawQuery("SELECT * FROM $table", null).use { cursor ->
        buildList {
            while (cursor.moveToNext()) add(valuesOf(cursor))
        }
    }

private fun valuesOf(cursor: Cursor): ContentValues = ContentValues().apply {
    for (column in 0 until cursor.columnCount) {
        val name = cursor.getColumnName(column)
        when (cursor.getType(column)) {
            Cursor.FIELD_TYPE_NULL -> putNull(name)
            Cursor.FIELD_TYPE_INTEGER -> put(name, cursor.getLong(column))
            Cursor.FIELD_TYPE_FLOAT -> put(name, cursor.getDouble(column))
            Cursor.FIELD_TYPE_BLOB -> put(name, cursor.getBlob(column))
            else -> put(name, cursor.getString(column))
        }
    }
}

internal fun insert(live: SupportSQLiteDatabase, table: String, rows: Rows) {
    // A copy made by another version of Nook may differ in columns; missing ones take their defaults.
    val columns = live.query("PRAGMA table_info(`$table`)").use { cursor ->
        buildSet {
            while (cursor.moveToNext()) add(cursor.getString(cursor.getColumnIndexOrThrow("name")))
        }
    }
    rows.forEach { row ->
        row.keySet().filter { it !in columns }.forEach(row::remove)
        live.insert(table, SQLiteDatabase.CONFLICT_ABORT, row)
    }
}
