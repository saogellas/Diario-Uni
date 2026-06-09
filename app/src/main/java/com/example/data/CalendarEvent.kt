package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "calendar_events")
data class CalendarEvent(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String = "",
    val description: String = "",
    val date: Long = 0L, // timestamp limit for the day
    val startTime: String = "", // format HH:mm or timestamp
    val endTime: String = "",
    val university: String = "",
    val courseName: String = "",
    val eventType: String = "", // Lezione, Esame, Deadline, Studio, Altro
    val priority: Int = 0, // 0 = low, 1 = med, 2 = high
    val reminderActive: Boolean = false,
    val syncId: String = java.util.UUID.randomUUID().toString(),
    val exportToExternal: Boolean = false,
    val externalCalendarId: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val deleted: Boolean = false,
    val restoredAt: Long = 0L
)
