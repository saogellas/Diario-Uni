package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "courses")
data class Course(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String = "",
    val grade: Int = 0,
    val isLaude: Boolean = false,
    val credits: Int = 0,
    val date: Long = 0L,
    val university: String = "Università Principale",
    val syncId: String = java.util.UUID.randomUUID().toString(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deleted: Boolean = false,
    val restoredAt: Long = 0L
)
