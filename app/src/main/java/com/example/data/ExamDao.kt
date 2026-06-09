package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ExamDao {
    @Query("SELECT * FROM exams WHERE deleted = 0 ORDER BY date DESC")
    fun getActiveExams(): Flow<List<Exam>>

    @Query("SELECT * FROM exams")
    fun getAllExamsSync(): Flow<List<Exam>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExam(exam: Exam)

    @Query("DELETE FROM exams WHERE syncId = :syncId")
    suspend fun physicallyDeleteExam(syncId: String)
}
