package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [PlayerProfileEntity::class, LevelProgressEntity::class],
    version = 1,
    exportSchema = false
)
abstract class ZumaDatabase : RoomDatabase() {
    abstract fun zumaDao(): ZumaDao

    companion object {
        @Volatile
        private var instance: ZumaDatabase? = null

        fun getInstance(context: Context): ZumaDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ZumaDatabase::class.java,
                    "zuma_jade_temple.db"
                ).build().also { instance = it }
            }
        }
    }
}
