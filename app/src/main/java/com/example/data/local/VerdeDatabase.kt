package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ExclusionEntity::class,
        CleanHistoryEntity::class,
        ScheduleConfigEntity::class,
        NotificationStatEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class VerdeDatabase : RoomDatabase() {
    abstract fun verdeDao(): VerdeDao

    companion object {
        @Volatile
        private var INSTANCE: VerdeDatabase? = null

        fun getInstance(context: Context): VerdeDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    VerdeDatabase::class.java,
                    "verdeclean_local.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
