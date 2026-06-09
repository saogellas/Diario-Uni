package com.example.data

import kotlinx.serialization.Serializable

@Serializable
data class BackupData(
    val version: Int = 1,
    val exportDate: Long,
    val profile: UniversityProfile? = null,
    val studyPlanItems: List<StudyPlanItem> = emptyList(),
    val courses: List<Course> = emptyList(),
    val exams: List<Exam> = emptyList(),
    val events: List<CalendarEvent> = emptyList()
)
