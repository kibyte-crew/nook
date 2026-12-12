package io.github.kibyte_crew.nook.data.sync

import android.database.sqlite.SQLiteDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

/** The face data in a database copy that belongs to what is being restored. */
internal class RestoredFaces(
    private val people: Rows,
    private val faces: Rows,
    private val rejections: Rows,
    private val scans: Rows
) {
    val hasPeople get() = people.isNotEmpty()

    /** The items these refer to have to be in already. */
    fun write(live: SupportSQLiteDatabase) {
        insert(live, "people", people)
        insert(live, "faces", faces)
        insert(live, "face_rejections", rejections)
        insert(live, "face_scans", scans)
    }
}

/** Empty for a copy made before there was face recognition. */
internal fun readFaces(source: SQLiteDatabase, itemIds: Set<String>): RestoredFaces {
    val tables = rows(source, "sqlite_master").map { it.getAsString("name") }.toSet()
    fun read(table: String) = if (table in tables) rows(source, table) else emptyList()

    val faces = read("faces").filter { it.getAsString("itemId") in itemIds }
    val personIds = faces.mapNotNull { it.getAsString("personId") }.toSet()
    val people = read("people").filter { it.getAsString("id") in personIds }
    val faceIds = faces.map { it.getAsString("id") }.toSet()
    people.forEach {
        if (it.getAsString("coverFaceId") != null && it.getAsString("coverFaceId") !in faceIds) {
            it.putNull("coverFaceId")
            it.putNull("cover")
        }
    }
    return RestoredFaces(
        people,
        faces,
        read("face_rejections").filter {
            it.getAsString("faceId") in faceIds && it.getAsString("personId") in personIds
        },
        read("face_scans").filter { it.getAsString("itemId") in itemIds }
    )
}
