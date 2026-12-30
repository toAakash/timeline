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
        JournalEntryEntity::class,
        PersonEntity::class,
        SavedFilterEntity::class,
        RelationEntity::class,
        SharedCardEntity::class,
        ShareHistoryEntity::class,
    ],
    version = 6,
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

        /**
         * Version 4 adds the journal, people, saved filters, and the new card fields. Existing cards
         * each get a uid of their own, which links and exports go by.
         */
        internal val STATEMENTS_3_4 = listOf(
            "ALTER TABLE cards ADD COLUMN uid TEXT NOT NULL DEFAULT ''",
            "UPDATE cards SET uid = lower(hex(randomblob(16)))",
            "ALTER TABLE cards ADD COLUMN repeatsYearly INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE cards ADD COLUMN reminderDaysBefore INTEGER",
            "ALTER TABLE cards ADD COLUMN reminderMinuteOfDay INTEGER",
            "ALTER TABLE cards ADD COLUMN links TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE cards ADD COLUMN people TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE cards ADD COLUMN voiceNotes TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE cards ADD COLUMN deletedAt INTEGER",
            "CREATE TABLE IF NOT EXISTS `journal_entries` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`uid` TEXT NOT NULL, `epochDay` INTEGER NOT NULL, `text` TEXT NOT NULL, `mood` TEXT, " +
                "`prompt` TEXT, `images` TEXT NOT NULL, `voiceNotes` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
                "`updatedAt` INTEGER NOT NULL, `deletedAt` INTEGER)",
            "CREATE INDEX IF NOT EXISTS `index_journal_entries_epochDay` ON `journal_entries` (`epochDay`)",
            "CREATE TABLE IF NOT EXISTS `people` (`uid` TEXT NOT NULL, `name` TEXT NOT NULL, `emoji` TEXT, " +
                "`note` TEXT, PRIMARY KEY(`uid`))",
            "CREATE TABLE IF NOT EXISTS `saved_filters` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `filter` TEXT NOT NULL)",
        )

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) = STATEMENTS_3_4.forEach(db::execSQL)
        }

        /** Version 5 lets a card be a favourite (F131). */
        internal val STATEMENTS_4_5 = listOf("ALTER TABLE cards ADD COLUMN favourite INTEGER NOT NULL DEFAULT 0")

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) = STATEMENTS_4_5.forEach(db::execSQL)
        }

        /**
         * Version 6 adds IDs, profiles and sharing (F139-F157). A timeline gets its ID when the app starts, because
         * that takes the phone's model.
         */
        internal val STATEMENTS_5_6 = listOf(
            "ALTER TABLE timelines ADD COLUMN kind TEXT NOT NULL DEFAULT 'Person'",
            "ALTER TABLE timelines ADD COLUMN profileId TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE timelines ADD COLUMN about TEXT",
            "ALTER TABLE timelines ADD COLUMN photo TEXT",
            "UPDATE timelines SET kind = 'Place' WHERE id = 'india'",
            "ALTER TABLE cards ADD COLUMN isPrivate INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE cards ADD COLUMN origin TEXT",
            "ALTER TABLE cards ADD COLUMN place TEXT",
            "ALTER TABLE cards ADD COLUMN sides TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE people ADD COLUMN profileId TEXT",
            "ALTER TABLE people ADD COLUMN publicKey TEXT",
            "ALTER TABLE people ADD COLUMN keyVerified INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE people ADD COLUMN kind TEXT NOT NULL DEFAULT 'Person'",
            "ALTER TABLE people ADD COLUMN birthdayEpochDay INTEGER",
            "ALTER TABLE people ADD COLUMN photo TEXT",
            "CREATE TABLE IF NOT EXISTS `relations` (`timelineId` TEXT NOT NULL, `personUid` TEXT NOT NULL, " +
                "`relation` TEXT NOT NULL, PRIMARY KEY(`timelineId`, `personUid`), " +
                "FOREIGN KEY(`timelineId`) REFERENCES `timelines`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE TABLE IF NOT EXISTS `shared_cards` (`personUid` TEXT NOT NULL, `cardUid` TEXT NOT NULL, " +
                "`localHash` TEXT NOT NULL, `wireHash` TEXT NOT NULL, `omitted` TEXT NOT NULL, `at` INTEGER NOT NULL, " +
                "PRIMARY KEY(`personUid`, `cardUid`))",
            "CREATE TABLE IF NOT EXISTS `share_history` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`personUid` TEXT NOT NULL, `sent` INTEGER NOT NULL, `cards` INTEGER NOT NULL, `at` INTEGER NOT NULL)",
            "CREATE INDEX IF NOT EXISTS `index_share_history_personUid` ON `share_history` (`personUid`)",
        )

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) = STATEMENTS_5_6.forEach(db::execSQL)
        }

        @Volatile
        private var instance: TimelineDatabase? = null

        fun get(context: Context): TimelineDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    TimelineDatabase::class.java,
                    "timeline.db",
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6).build().also { instance = it }
            }
    }
}
