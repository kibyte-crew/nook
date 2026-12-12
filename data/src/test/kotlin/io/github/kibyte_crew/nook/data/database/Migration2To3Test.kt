package io.github.kibyte_crew.nook.data.database

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class Migration2To3Test {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    /** A database as version 2 made it, built from its exported schema. */
    private fun createVersion2(name: String): SQLiteDatabase {
        val schema = File("schemas/io.github.kibyte_crew.nook.data.database.NookDatabase/2.json").readText()
        val database = Json.parseToJsonElement(schema).jsonObject.getValue("database").jsonObject
        val file = context.getDatabasePath(name).apply { parentFile?.mkdirs() }
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        database.getValue("entities").jsonArray.map { it.jsonObject }.forEach { entity ->
            val table = entity.getValue("tableName").jsonPrimitive.content
            fun run(sql: String) = db.execSQL(sql.replace("\${TABLE_NAME}", table))
            run(entity.getValue("createSql").jsonPrimitive.content)
            entity["indices"]?.jsonArray?.forEach { run(it.jsonObject.getValue("createSql").jsonPrimitive.content) }
        }
        database.getValue("setupQueries").jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
        db.version = 2
        return db
    }

    @Test fun `keeps what was there, drops the album lock and adds empty face tables`() {
        createVersion2("m.db").use {
            it.execSQL(
                "INSERT INTO items (id, kind, mime, sourceSha256, sourceName, importedAt, width, height, " +
                    "mediaExt, mediaSizeBytes, mediaMd5, updatedAt) " +
                    "VALUES ('x', 'PHOTO', 'image/jpeg', 's', 'n', 1, 1, 1, 'webp', 1, 'm', 1)"
            )
            it.execSQL(
                "INSERT INTO albums (id, name, createdAt, updatedAt, locked) VALUES ('a', 'Private', 1, 1, 1)"
            )
        }

        // Opening runs the migration and checks the result against the current schema.
        val room = Room.databaseBuilder(context, NookDatabase::class.java, "m.db").allowMainThreadQueries().build()
        val db = room.openHelper.writableDatabase
        fun count(table: String) = db.query("SELECT COUNT(*) FROM $table").use {
            it.moveToFirst()
            it.getInt(0)
        }

        assertEquals(4, db.version)
        assertEquals(1, count("items"))
        assertEquals(1, count("albums"))
        db.query("SELECT * FROM albums").use { assertFalse("locked" in it.columnNames) }
        listOf("people", "faces", "face_rejections", "face_scans").forEach { assertEquals(0, count(it), it) }
        assertTrue(db.query("SELECT name FROM albums").use { it.moveToFirst() && it.getString(0) == "Private" })
        db.execSQL("INSERT INTO people (id, name, createdAt, updatedAt) VALUES ('p', 'Anna', 1, 1)")
        db.query("SELECT hidden FROM people").use { assertTrue(it.moveToFirst() && it.getInt(0) == 0) }
        room.close()
    }
}
