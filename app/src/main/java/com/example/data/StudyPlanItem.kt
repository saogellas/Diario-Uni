package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "study_plan_items")
data class StudyPlanItem(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val courseName: String = "",
    val credits: Int = 0,
    val year: Int = 1,
    val semester: Int = 1,
    val type: String = "Obbligatorio", 
    val area: String = "Base",
    val syncId: String = java.util.UUID.randomUUID().toString(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deleted: Boolean = false,
    val restoredAt: Long = 0L
)
