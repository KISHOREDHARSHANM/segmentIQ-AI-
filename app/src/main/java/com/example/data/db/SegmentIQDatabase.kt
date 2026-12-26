package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [AnalysisEntity::class],
    version = 1,
    exportSchema = false
)
abstract class SegmentIQDatabase : RoomDatabase() {
    abstract fun analysisDao(): AnalysisDao

    companion object {
        @Volatile
        private var INSTANCE: SegmentIQDatabase? = null

        fun getInstance(context: Context): SegmentIQDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SegmentIQDatabase::class.java,
                    "segmentiq_analytics.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
