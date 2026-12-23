package com.angeloapps.tipsbook.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [TipEntity::class, HolidayEntity::class],
    version = 1,
    exportSchema = false
)
abstract class TipsDatabase : RoomDatabase() {
    abstract fun tipsDao(): TipsDao

    companion object {
        @Volatile private var instance: TipsDatabase? = null

        fun get(context: Context): TipsDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                TipsDatabase::class.java,
                "tips-book.db"
            ).build().also { instance = it }
        }
    }
}
