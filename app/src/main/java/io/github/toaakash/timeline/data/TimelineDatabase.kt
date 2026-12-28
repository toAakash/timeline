package io.github.toaakash.timeline.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [TimelineEntity::class, CardEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class TimelineDatabase : RoomDatabase() {
    abstract fun timelineDao(): TimelineDao

    companion object {
        @Volatile
        private var instance: TimelineDatabase? = null

        fun get(context: Context): TimelineDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    TimelineDatabase::class.java,
                    "timeline.db",
                ).build().also { instance = it }
            }
    }
}
