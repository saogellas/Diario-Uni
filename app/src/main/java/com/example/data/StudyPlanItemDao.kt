package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import androidx.room.Delete

@Dao
interface StudyPlanItemDao {
    @Query("SELECT * FROM study_plan_items WHERE deleted = 0")
    fun getActiveItems(): Flow<List<StudyPlanItem>>

    @Query("SELECT * FROM study_plan_items")
    fun getAllItemsSync(): Flow<List<StudyPlanItem>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: StudyPlanItem)

    @Query("DELETE FROM study_plan_items WHERE syncId = :syncId")
    suspend fun physicallyDeleteItem(syncId: String)
}
