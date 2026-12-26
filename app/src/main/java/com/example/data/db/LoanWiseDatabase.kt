package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [AssessmentEntity::class],
    version = 1,
    exportSchema = false
)
abstract class LoanWiseDatabase : RoomDatabase() {
    abstract fun assessmentDao(): AssessmentDao

    companion object {
        @Volatile
        private var INSTANCE: LoanWiseDatabase? = null

        fun getInstance(context: Context): LoanWiseDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LoanWiseDatabase::class.java,
                    "loanwise_assessments.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
