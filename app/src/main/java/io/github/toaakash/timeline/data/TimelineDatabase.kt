package io.github.toaakash.timeline.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [TimelineEntity::class, CardEntity::class],
    version = 2,
    exportSchema = true,
)
abstract class TimelineDatabase : RoomDatabase() {
    abstract fun timelineDao(): TimelineDao

    companion object {
        /** Version 2 adds the per-card list of image file names. */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cards ADD COLUMN images TEXT NOT NULL DEFAULT ''")
            }
        }

        @Volatile
        private var instance: TimelineDatabase? = null

        fun get(context: Context): TimelineDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    TimelineDatabase::class.java,
                    "timeline.db",
                ).addMigrations(MIGRATION_1_2).build().also { instance = it }
            }
    }
}
