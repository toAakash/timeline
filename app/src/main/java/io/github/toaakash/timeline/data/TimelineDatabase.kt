package io.github.toaakash.timeline.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TimelineEntity::class,
        CardEntity::class,
        HomeEntity::class,
        BackgroundRangeEntity::class,
        BackgroundPhotoEntity::class,
    ],
    version = 3,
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

        /**
         * Version 3 adds homes, photos by date and card weather. It only adds columns and tables,
         * so existing timelines and cards are untouched (N3, N23).
         */
        internal val STATEMENTS_2_3 = listOf(
            "ALTER TABLE timelines ADD COLUMN backgroundMode TEXT NOT NULL DEFAULT 'OnePhoto'",
            "ALTER TABLE timelines ADD COLUMN background TEXT NOT NULL DEFAULT 'default'",
            "ALTER TABLE cards ADD COLUMN weather TEXT",
            "CREATE TABLE IF NOT EXISTS `homes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`timelineId` TEXT NOT NULL, `country` TEXT NOT NULL, `startEpochDay` INTEGER NOT NULL, " +
                "FOREIGN KEY(`timelineId`) REFERENCES `timelines`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_homes_timelineId` ON `homes` (`timelineId`)",
            "CREATE TABLE IF NOT EXISTS `background_ranges` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`timelineId` TEXT NOT NULL, `startEpochDay` INTEGER NOT NULL, `endEpochDay` INTEGER NOT NULL, " +
                "`background` TEXT NOT NULL, `rank` INTEGER NOT NULL, " +
                "FOREIGN KEY(`timelineId`) REFERENCES `timelines`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_background_ranges_timelineId` ON `background_ranges` (`timelineId`)",
            "CREATE TABLE IF NOT EXISTS `background_photos` (`file` TEXT NOT NULL, `addedAt` INTEGER NOT NULL, " +
                "`light` INTEGER NOT NULL, `panel` INTEGER NOT NULL, `accent` INTEGER NOT NULL, PRIMARY KEY(`file`))",
        )

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) = STATEMENTS_2_3.forEach(db::execSQL)
        }

        @Volatile
        private var instance: TimelineDatabase? = null

        fun get(context: Context): TimelineDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    TimelineDatabase::class.java,
                    "timeline.db",
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { instance = it }
            }
    }
}
