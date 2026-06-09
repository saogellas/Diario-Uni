package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CourseDao {
    @Query("SELECT * FROM courses WHERE deleted = 0 ORDER BY date DESC")
    fun getActiveCourses(): Flow<List<Course>>

    @Query("SELECT * FROM courses")
    fun getAllCoursesSync(): Flow<List<Course>>

    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun insertCourse(course: Course)

    @Query("DELETE FROM courses WHERE syncId = :syncId")
    suspend fun physicallyDeleteCourse(syncId: String)
}
