package io.github.toaakash.timeline.data

import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

/** Runs the real update statements in SQLite, against the database layouts that Room exported. */
class MigrationTest {
    private fun database(version: Int): Connection {
        val file = File("schemas/io.github.toaakash.timeline.data.TimelineDatabase/$version.json")
        val entities = Json.parseToJsonElement(file.readText()).jsonObject
            .getValue("database").jsonObject.getValue("entities").jsonArray.map { it.jsonObject }
        val db = DriverManager.getConnection("jdbc:sqlite::memory:")
        db.run("PRAGMA foreign_keys = ON")
        entities.forEach { entity ->
            val table = entity.getValue("tableName").jsonPrimitive.content
            fun sql(text: String) = text.replace("\${TABLE_NAME}", table)
            db.run(sql(entity.getValue("createSql").jsonPrimitive.content))
            entity["indices"]?.jsonArray?.forEach {
                db.run(sql(it.jsonObject.getValue("createSql").jsonPrimitive.content))
            }
        }
        return db
    }

    private fun Connection.run(sql: String) = createStatement().use { it.execute(sql) }

    private fun Connection.rows(sql: String): List<List<Any?>> = createStatement().use { statement ->
        val result = statement.executeQuery(sql)
        buildList {
            while (result.next()) add((1..result.metaData.columnCount).map { result.getObject(it) })
        }
    }

    private fun Connection.layout(): Map<String, List<Any?>> =
        rows("SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%'")
            .map { it.single() as String }
            .associateWith { table ->
                // Without the column's position, because an update adds columns at the end.
                rows("PRAGMA table_info(`$table`)").map { it.drop(1) }.sortedBy { it.first() as String } +
                    rows("PRAGMA foreign_key_list(`$table`)") +
                    rows("PRAGMA index_list(`$table`)").map { it.drop(1) }
            }

    @Test
    fun `an updated database has the same layout as a new one`() {
        val updated = database(2)
        TimelineDatabase.STATEMENTS_2_3.forEach { updated.run(it) }
        assertEquals(database(3).layout(), updated.layout())
    }

    @Test
    fun `updating keeps every timeline and card`() {
        val db = database(2)
        db.run("INSERT INTO timelines (id, name, startEpochDay, position) VALUES ('t', 'My life', 9691, 1)")
        db.run(
            "INSERT INTO cards (timelineId, title, startEpochDay, startPrecision, endEpochDay, endPrecision, type, " +
                "importance, notes, color, tags, emoji, timeMinuteOfDay, images, createdAt) VALUES " +
                "('t', 'Born', 9691, 'Day', NULL, NULL, 'Milestone', 5, 'n', 'Pink', 'a', NULL, 60, 'x.jpg', 7)",
        )
        val timelines = db.rows("SELECT id, name, startEpochDay, position FROM timelines")
        val cards = db.rows("SELECT * FROM cards")

        TimelineDatabase.STATEMENTS_2_3.forEach { db.run(it) }

        assertEquals(timelines, db.rows("SELECT id, name, startEpochDay, position FROM timelines"))
        assertEquals(cards.map { it + null }, db.rows("SELECT * FROM cards"))
        assertEquals(listOf(listOf("OnePhoto", "default")), db.rows("SELECT backgroundMode, background FROM timelines"))
    }

    @Test
    fun `updating from version 3 gives the same layout as a new database`() {
        val updated = database(3)
        TimelineDatabase.STATEMENTS_3_4.forEach { updated.run(it) }
        assertEquals(database(4).layout(), updated.layout())
    }

    @Test
    fun `updating from version 3 keeps the cards and gives each its own uid`() {
        val db = database(3)
        db.run("INSERT INTO timelines (id, name, startEpochDay, position) VALUES ('t', 'My life', 9691, 1)")
        listOf("Born", "School").forEach { title ->
            db.run(
                "INSERT INTO cards (timelineId, title, startEpochDay, startPrecision, type, importance, color, tags, " +
                    "images, createdAt, weather) VALUES ('t', '$title', 9691, 'Day', 'Event', 5, 'Pink', 'a', 'x.jpg', 7, 'Snow')",
            )
        }
        val old = "id, timelineId, title, startEpochDay, startPrecision, type, importance, color, tags, images, createdAt, weather"
        val before = db.rows("SELECT $old FROM cards")

        TimelineDatabase.STATEMENTS_3_4.forEach { db.run(it) }

        assertEquals(before, db.rows("SELECT $old FROM cards"))
        val uids = db.rows("SELECT uid FROM cards").map { it.single() as String }
        assertEquals(2, uids.filter { it.isNotEmpty() }.distinct().size)
        assertEquals(
            listOf(listOf(0, "", null, null)),
            db.rows("SELECT DISTINCT repeatsYearly, links, reminderDaysBefore, deletedAt FROM cards"),
        )
    }

    @Test
    fun `updating from version 4 gives the same layout as a new database and no favourites`() {
        val updated = database(4)
        updated.run("INSERT INTO timelines (id, name, startEpochDay, position, backgroundMode, background) VALUES ('t', 'My life', 1, 1, 'OnePhoto', 'default')")
        updated.run(
            "INSERT INTO cards (timelineId, title, startEpochDay, startPrecision, type, importance, color, tags, images, " +
                "createdAt) VALUES ('t', 'Born', 9691, 'Day', 'Event', 5, 'Pink', 'a', 'x.jpg', 7)",
        )
        TimelineDatabase.STATEMENTS_4_5.forEach { updated.run(it) }
        assertEquals(database(5).layout(), updated.layout())
        assertEquals(listOf(listOf<Any?>("Born", 0)), updated.rows("SELECT title, favourite FROM cards"))
    }

    @Test
    fun `updating from version 5 gives the same layout as a new database and keeps everything`() {
        val updated = database(5)
        listOf("india", "t").forEach {
            updated.run("INSERT INTO timelines (id, name, startEpochDay, position, backgroundMode, background) VALUES ('$it', '$it', 1, 1, 'OnePhoto', 'default')")
        }
        updated.run(
            "INSERT INTO cards (timelineId, title, startEpochDay, startPrecision, type, importance, color, tags, images, " +
                "createdAt) VALUES ('t', 'Born', 9691, 'Day', 'Event', 5, 'Pink', 'a', 'x.jpg', 7)",
        )
        updated.run("INSERT INTO people (uid, name, emoji, note) VALUES ('p', 'Priya', NULL, 'Friend')")
        TimelineDatabase.STATEMENTS_5_6.forEach { updated.run(it) }
        assertEquals(database(6).layout(), updated.layout())
        assertEquals(listOf(listOf<Any?>("india", "Place", ""), listOf<Any?>("t", "Person", "")), updated.rows("SELECT id, kind, profileId FROM timelines ORDER BY id"))
        assertEquals(listOf(listOf<Any?>("Born", 0, null, "")), updated.rows("SELECT title, isPrivate, origin, sides FROM cards"))
        assertEquals(listOf(listOf<Any?>("Priya", "Friend", null, 0, "Person")), updated.rows("SELECT name, note, profileId, keyVerified, kind FROM people"))
    }
}
