package com.example.data

import kotlinx.coroutines.flow.Flow

class UniRepository(
    private val courseDao: CourseDao,
    private val examDao: ExamDao,
    private val calendarEventDao: CalendarEventDao,
    private val profileDao: UniversityProfileDao,
    private val studyPlanItemDao: StudyPlanItemDao
) {
    val allCourses: Flow<List<Course>> = courseDao.getActiveCourses()
    val allExams: Flow<List<Exam>> = examDao.getActiveExams()
    val allEvents: Flow<List<CalendarEvent>> = calendarEventDao.getActiveEvents()
    val userProfile: Flow<UniversityProfile?> = profileDao.getProfile()
    val allStudyPlanItems: Flow<List<StudyPlanItem>> = studyPlanItemDao.getActiveItems()

    suspend fun insertStudyPlanItem(item: StudyPlanItem) {
        studyPlanItemDao.insertItem(item.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteStudyPlanItem(item: StudyPlanItem) {
        studyPlanItemDao.insertItem(item.copy(deleted = true, updatedAt = System.currentTimeMillis()))
    }

    suspend fun saveProfile(profile: UniversityProfile) {
        profileDao.saveProfile(profile.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun insertCourse(course: Course) {
        courseDao.insertCourse(course.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun updateCourse(course: Course) {
        courseDao.insertCourse(course.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteCourse(course: Course) {
        courseDao.insertCourse(course.copy(deleted = true, updatedAt = System.currentTimeMillis()))
    }

    suspend fun insertExam(exam: Exam) {
        examDao.insertExam(exam.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun updateExam(exam: Exam) {
        examDao.insertExam(exam.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteExam(exam: Exam) {
        examDao.insertExam(exam.copy(deleted = true, updatedAt = System.currentTimeMillis()))
    }
    
    suspend fun getActiveEventsSync(): List<CalendarEvent> {
        return getActiveEventsList()
    }
    
    suspend fun getActiveEventsList(): List<CalendarEvent> {
        return calendarEventDao.getActiveEventsList()
    }

    suspend fun insertEvent(event: CalendarEvent): Long {
        return calendarEventDao.insertEvent(event.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteEvent(event: CalendarEvent) {
        calendarEventDao.insertEvent(event.copy(deleted = true, updatedAt = System.currentTimeMillis()))
    }
}
