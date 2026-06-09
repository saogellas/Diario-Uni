package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface UniversityProfileDao {
    @Query("SELECT * FROM university_profile WHERE id = 1 AND deleted = 0 LIMIT 1")
    fun getProfile(): Flow<UniversityProfile?>

    @Query("SELECT * FROM university_profile WHERE id = 1 LIMIT 1")
    fun getProfileSync(): Flow<UniversityProfile?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveProfile(profile: UniversityProfile)
}
