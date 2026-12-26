package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AssessmentDao {
    @Query("SELECT * FROM loan_assessments ORDER BY timestampMillis DESC")
    fun observeAll(): Flow<List<AssessmentEntity>>

    @Query("SELECT * FROM loan_assessments WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AssessmentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: AssessmentEntity)

    @Query("DELETE FROM loan_assessments WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM loan_assessments")
    suspend fun clearAll()
}
