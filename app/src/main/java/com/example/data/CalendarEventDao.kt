package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CalendarEventDao {
    @Query("SELECT * FROM calendar_events WHERE deleted = 0 ORDER BY date ASC, startTime ASC")
    fun getActiveEvents(): Flow<List<CalendarEvent>>

    @Query("SELECT * FROM calendar_events WHERE deleted = 0 ORDER BY date ASC, startTime ASC")
    suspend fun getActiveEventsList(): List<CalendarEvent>

    @Query("SELECT * FROM calendar_events")
    fun getAllEventsSync(): Flow<List<CalendarEvent>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: CalendarEvent): Long

    @Query("DELETE FROM calendar_events WHERE syncId = :syncId")
    suspend fun physicallyDeleteEvent(syncId: String)
}
