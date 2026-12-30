package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [SeriesEntity::class, ChapterEntity::class, BookmarkEntity::class],
    version = 1,
    exportSchema = false
)
abstract class InkFlowDatabase : RoomDatabase() {
    abstract fun dao(): InkFlowDao

    companion object {
        @Volatile
        private var INSTANCE: InkFlowDatabase? = null

        fun getInstance(context: Context): InkFlowDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    InkFlowDatabase::class.java,
                    "inkflow_library.db"
                ).fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
