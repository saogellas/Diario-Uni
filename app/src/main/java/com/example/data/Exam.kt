package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "exams")
data class Exam(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String = "",
    val courseName: String = "",
    val university: String = "",
    val date: Long = 0L,
    val grade: Int = 0,
    val credits: Int = 0,
    val isLaude: Boolean = false,
    val status: String = "",
    val notes: String = "",
    val syncId: String = java.util.UUID.randomUUID().toString(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deleted: Boolean = false,
    val restoredAt: Long = 0L
)
