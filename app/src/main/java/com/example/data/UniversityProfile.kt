package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "university_profile")
data class UniversityProfile(
    @PrimaryKey
    val id: Int = 1, // Only one profile ever
    val universityName: String = "La Mia Università",
    val degreeName: String = "Il Mio Corso",
    val degreeLevel: String = "Triennale",
    val totalCredits: Int = 180,
    val academicYear: String = "2023/2024",
    val studyPlanName: String = "Piano di Studi",
    val targetGraduationGrade: Int = 110,
    val gradingFormula: String = "Ponderata",
    val syncId: String = java.util.UUID.randomUUID().toString(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deleted: Boolean = false,
    val restoredAt: Long = 0L
)
