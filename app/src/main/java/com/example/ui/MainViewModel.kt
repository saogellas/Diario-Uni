package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.CalendarEvent
import com.example.data.Course
import com.example.data.Exam
import com.example.data.UniRepository
import com.example.notifications.ReminderManager
import com.example.ui.theme.AppTheme
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.room.withTransaction
import com.example.data.BackupData

import com.example.data.UniversityProfile
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

data class UniStats(
    val weightedAverage: Double,
    val arithmeticAverage: Double,
    val totalCredits: Int,
    val totalExams: Int
)

data class CareerProgress(
    val cfuAcquired: Int,
    val cfuMissing: Int,
    val examsPassed: Int,
    val examsPlanned: Int,
    val weightedAverage: Double,
    val arithmeticAverage: Double,
    val percentageComplete: Float,
    val estimatedGraduationScore: Double,
    val targetGraduationScore: Int
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val repository = UniRepository(db.courseDao(), db.examDao(), db.calendarEventDao(), db.universityProfileDao(), db.studyPlanItemDao())
    private val cloudSyncManager = com.example.data.CloudSyncManager.getInstance(db, repository)

    private val prefs = application.getSharedPreferences("diario_uni_prefs", Context.MODE_PRIVATE)

    private val _syncStatus = MutableStateFlow<String>(
        prefs.getString("sync_status_message", "Sincronizzazione non effettuata") ?: "Sincronizzazione non effettuata"
    )
    val syncStatus: StateFlow<String> = _syncStatus

    private val preferenceChangeListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { sharedPreferences, key ->
        if (key == "sync_status_message") {
            _syncStatus.value = sharedPreferences.getString("sync_status_message", "Sincronizzazione non effettuata") ?: "Sincronizzazione non effettuata"
        }
    }

    // Authentication states
    private val _userEmail = MutableStateFlow<String?>(null)
    val userEmail: StateFlow<String?> = _userEmail.asStateFlow()
    
    private val _currentUsername = MutableStateFlow<String?>(null)
    val currentUsername: StateFlow<String?> = _currentUsername.asStateFlow()
    
    private val _isEmailVerified = MutableStateFlow(false)
    val isEmailVerified: StateFlow<Boolean> = _isEmailVerified.asStateFlow()

    private val _connectedProviders = MutableStateFlow<List<String>>(emptyList())
    val connectedProviders: StateFlow<List<String>> = _connectedProviders.asStateFlow()

    private val _externalCalendarBackend = MutableStateFlow(prefs.getString("external_calendar_backend", "none") ?: "none")
    val externalCalendarBackend: StateFlow<String> = _externalCalendarBackend.asStateFlow()

    fun setExternalCalendarBackend(backend: String) {
        prefs.edit().putString("external_calendar_backend", backend).apply()
        _externalCalendarBackend.value = backend
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(preferenceChangeListener)
        if (FirebaseAuth.getInstance().currentUser == null && prefs.getBoolean("is_local_only", false)) {
            _syncStatus.value = "Cloud Sync disattivato (Modalità Offline)"
            prefs.edit().putString("sync_status_message", "Cloud Sync disattivato (Modalità Offline)").apply()
        }
        if (prefs.getBoolean("auto_sync_enabled", false)) {
            scheduleAutoSync()
        }
        refreshUser()
    }

    override fun onCleared() {
        super.onCleared()
        prefs.unregisterOnSharedPreferenceChangeListener(preferenceChangeListener)
    }

    fun triggerCloudSync() {
        if (FirebaseAuth.getInstance().currentUser == null) {
            _syncStatus.value = "Cloud Sync disattivato (Modalità Offline)"
            return
        }
        viewModelScope.launch {
            val loadingMsg = "Sincronizzazione in corso..."
            _syncStatus.value = loadingMsg
            prefs.edit().putString("sync_status_message", loadingMsg).apply()
            val result = cloudSyncManager.syncNow()
            if (result.exceptionOrNull()?.message == "Sync_In_Progress") {
                return@launch
            }
            if (result.isSuccess) {
                val dateFormat = java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.getDefault())
                val dateStr = dateFormat.format(java.util.Date())
                val successMsg = "Ultima Sync (Manuale): $dateStr"
                _syncStatus.value = successMsg
                prefs.edit().putString("sync_status_message", successMsg).apply()
            } else {
                val errMsg = "Errore sync: ${result.exceptionOrNull()?.localizedMessage ?: "riprova"}"
                _syncStatus.value = errMsg
                prefs.edit().putString("sync_status_message", errMsg).apply()
            }
        }
    }

    val studyPlanItems: StateFlow<List<com.example.data.StudyPlanItem>> = repository.allStudyPlanItems
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun insertStudyPlanItem(item: com.example.data.StudyPlanItem) {
        viewModelScope.launch {
            repository.insertStudyPlanItem(item)
        }
    }

    fun deleteStudyPlanItem(item: com.example.data.StudyPlanItem) {
        viewModelScope.launch {
            repository.deleteStudyPlanItem(item)
        }
    }

    private val backupJsonFormat = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun createBackupString(): String {
        return withContext(Dispatchers.Default) {
            val data = BackupData(
                version = 1,
                exportDate = System.currentTimeMillis(),
                profile = userProfile.value,
                studyPlanItems = studyPlanItems.value,
                courses = allCourses.value,
                exams = allExams.value,
                events = allEvents.value
            )
            backupJsonFormat.encodeToString(data)
        }
    }

    suspend fun parseBackupString(jsonStr: String): BackupData? {
        return try {
            backupJsonFormat.decodeFromString<BackupData>(jsonStr)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    suspend fun restoreFromBackupData(data: BackupData, overwrite: Boolean): Boolean {
        return try {
            withContext(Dispatchers.IO) {
                db.withTransaction {
                    if (overwrite) {
                        db.clearAllTables()
                        data.profile?.let { repository.saveProfile(it) }
                        data.studyPlanItems.forEach { repository.insertStudyPlanItem(it) }
                        data.courses.forEach { repository.insertCourse(it) }
                        data.exams.forEach { repository.insertExam(it) }
                        data.events.forEach { repository.insertEvent(it) }
                    } else {
                        // Unione logica dei dati per evitare duplicati.
                        // Ignoriamo gli ID dal backup per evitare collisioni/sovrascritture di dati scorrelati.
                        val currentProfile = userProfile.value
                        if (currentProfile == null && data.profile != null) {
                            repository.saveProfile(data.profile)
                        }

                        val currentPlan = studyPlanItems.value
                        data.studyPlanItems.forEach { backupItem ->
                            val exists = currentPlan.any { it.courseName.trim().lowercase() == backupItem.courseName.trim().lowercase() }
                            if (!exists) repository.insertStudyPlanItem(backupItem.copy(id = 0))
                        }

                        val currentCourses = allCourses.value
                        data.courses.forEach { backupCourse ->
                            val exists = currentCourses.any { it.name.trim().lowercase() == backupCourse.name.trim().lowercase() }
                            if (!exists) repository.insertCourse(backupCourse.copy(id = 0))
                        }

                        val currentExams = allExams.value
                        data.exams.forEach { backupExam ->
                            val exists = currentExams.any { it.name.trim().lowercase() == backupExam.name.trim().lowercase() && it.date == backupExam.date }
                            if (!exists) repository.insertExam(backupExam.copy(id = 0))
                        }

                        val currentEvents = allEvents.value
                        data.events.forEach { backupEvent ->
                            val exists = currentEvents.any { it.title.trim().lowercase() == backupEvent.title.trim().lowercase() && it.date == backupEvent.date }
                            if (!exists) repository.insertEvent(backupEvent.copy(id = 0))
                        }
                    }
                }
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun importStudyPlanTemplate(template: com.example.data.StudyPlanTemplate) {
        viewModelScope.launch {
            // Aggiorna prima il profilo base (opzionale o richiesto dal test)
            val currentProfile = userProfile.value ?: com.example.data.UniversityProfile()
            repository.saveProfile(currentProfile.copy(
                universityName = template.universityName,
                degreeName = template.degreeName,
                degreeLevel = template.degreeLevel,
                studyPlanName = template.degreeName
            ))
            
            // Inserisci i nuovi elementi
            template.items.forEach { item ->
                repository.insertStudyPlanItem(
                    com.example.data.StudyPlanItem(
                        courseName = item.courseName,
                        credits = item.credits,
                        year = item.year,
                        semester = item.semester,
                        type = item.type,
                        area = item.area
                    )
                )
            }
        }
    }

    val userProfile: StateFlow<UniversityProfile?> = repository.userProfile
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    fun saveProfile(profile: UniversityProfile) {
        viewModelScope.launch {
            repository.saveProfile(profile)
        }
    }

    // Calendar events state flow
    val allEvents: StateFlow<List<CalendarEvent>> = repository.allEvents
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun insertEvent(event: CalendarEvent) {
        viewModelScope.launch {
            var eventToSave = event
            if (eventToSave.exportToExternal) {
                if (eventToSave.externalCalendarId == "phone" || (eventToSave.externalCalendarId == "" && externalCalendarBackend.value == "phone")) {
                    val phoneEventId = com.example.data.ExternalCalendarSync.addEventToSystemCalendar(getApplication(), eventToSave)
                    if (phoneEventId != -1L) {
                        eventToSave = eventToSave.copy(externalCalendarId = "phone:$phoneEventId")
                    } else {
                        eventToSave = eventToSave.copy(exportToExternal = false)
                    }
                } else if (eventToSave.externalCalendarId.startsWith("phone:")) {
                    val phoneEventId = eventToSave.externalCalendarId.removePrefix("phone:").toLongOrNull()
                    if (phoneEventId != null) {
                        val newPhoneId = com.example.data.ExternalCalendarSync.updateEventInSystemCalendar(getApplication(), phoneEventId, eventToSave)
                        if (newPhoneId != -1L) {
                            if (newPhoneId != phoneEventId) {
                                eventToSave = eventToSave.copy(externalCalendarId = "phone:$newPhoneId")
                            }
                        } else {
                            eventToSave = eventToSave.copy(exportToExternal = false)
                        }
                    }
                } else if (eventToSave.externalCalendarId == "google" || (eventToSave.externalCalendarId == "" && externalCalendarBackend.value == "google")) {
                    val googleId = com.example.data.ExternalGoogleCalendarSync.addEventToGoogleCalendar(getApplication(), eventToSave)
                    if (googleId != null) {
                        eventToSave = eventToSave.copy(externalCalendarId = "google:$googleId")
                    } else {
                        eventToSave = eventToSave.copy(exportToExternal = false, externalCalendarId = "")
                    }
                } else if (eventToSave.externalCalendarId.startsWith("google:")) {
                    val googleId = eventToSave.externalCalendarId.removePrefix("google:")
                    val newGoogleId = com.example.data.ExternalGoogleCalendarSync.updateEventInGoogleCalendar(getApplication(), googleId, eventToSave)
                    if (newGoogleId != null) {
                        if (newGoogleId != googleId) {
                            eventToSave = eventToSave.copy(externalCalendarId = "google:$newGoogleId")
                        }
                    } else {
                        eventToSave = eventToSave.copy(exportToExternal = false)
                    }
                }
            } else {
                if (eventToSave.externalCalendarId.startsWith("phone:")) {
                    val phoneEventId = eventToSave.externalCalendarId.removePrefix("phone:").toLongOrNull()
                    if (phoneEventId != null) {
                        com.example.data.ExternalCalendarSync.deleteEventFromSystemCalendar(getApplication(), phoneEventId)
                    }
                    eventToSave = eventToSave.copy(externalCalendarId = "")
                } else if (eventToSave.externalCalendarId.startsWith("google:")) {
                    val googleId = eventToSave.externalCalendarId.removePrefix("google:")
                    com.example.data.ExternalGoogleCalendarSync.deleteEventFromGoogleCalendar(getApplication(), googleId)
                    eventToSave = eventToSave.copy(externalCalendarId = "")
                }
            }

            val id = repository.insertEvent(eventToSave)
            val updatedEvent = eventToSave.copy(id = if (eventToSave.id == 0) id.toInt() else eventToSave.id)
            if (updatedEvent.reminderActive) {
                ReminderManager.scheduleReminder(getApplication(), updatedEvent)
            } else {
                ReminderManager.cancelReminder(getApplication(), updatedEvent)
            }
        }
    }

    fun deleteEvent(event: CalendarEvent) {
        viewModelScope.launch {
            repository.deleteEvent(event)
            ReminderManager.cancelReminder(getApplication(), event)
            
            if (event.exportToExternal) {
                if (event.externalCalendarId.startsWith("phone:")) {
                    val externalId = event.externalCalendarId.removePrefix("phone:").toLongOrNull()
                    if (externalId != null) {
                        com.example.data.ExternalCalendarSync.deleteEventFromSystemCalendar(getApplication(), externalId)
                    }
                } else if (event.externalCalendarId.startsWith("google:")) {
                    val googleId = event.externalCalendarId.removePrefix("google:")
                    com.example.data.ExternalGoogleCalendarSync.deleteEventFromGoogleCalendar(getApplication(), googleId)
                }
            }
        }
    }

    // Grouped exams state flow for the UI
    val allExams: StateFlow<List<Exam>> = repository.allExams
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val examsByCourse: StateFlow<Map<String, List<Exam>>> = repository.allExams
        .map { list -> list.groupBy { it.courseName } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyMap()
        )

    fun insertExam(exam: Exam) {
        viewModelScope.launch {
            repository.insertExam(exam)
            syncExamToCalendar(exam)
        }
    }

    fun updateExam(exam: Exam) {
        viewModelScope.launch {
            repository.updateExam(exam)
            syncExamToCalendar(exam)
        }
    }

    fun deleteExam(exam: Exam) {
        viewModelScope.launch {
            repository.deleteExam(exam)
            removeExamFromCalendar(exam)
        }
    }
    
    private suspend fun syncExamToCalendar(exam: Exam) {
        // Implement logic to sync exam to calendar
        val expectedSyncId = "exam-${exam.syncId}"
        val title = "Esame: ${exam.name}"
        val existingEvents = repository.getActiveEventsSync().filter { it.syncId == expectedSyncId }
        
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getDefault())
        cal.timeInMillis = exam.date
        val hr = cal.get(java.util.Calendar.HOUR_OF_DAY).toString().padStart(2, '0')
        val mn = cal.get(java.util.Calendar.MINUTE).toString().padStart(2, '0')
        val timeStr = "$hr:$mn"
        
        val endCal = cal.clone() as java.util.Calendar
        endCal.add(java.util.Calendar.HOUR_OF_DAY, 2)
        val eHr = endCal.get(java.util.Calendar.HOUR_OF_DAY).toString().padStart(2, '0')
        val eMn = endCal.get(java.util.Calendar.MINUTE).toString().padStart(2, '0')
        val eTimeStr = "$eHr:$eMn"

        if (existingEvents.isNotEmpty()) {
            val event = existingEvents.first()
            val updated = event.copy(
                title = title,
                description = "Esame di ${exam.courseName}",
                date = exam.date,
                startTime = timeStr,
                endTime = eTimeStr,
                university = exam.university,
                courseName = exam.courseName
            )
            insertEvent(updated) // Triggers sync logic
        } else {
            val newEvent = CalendarEvent(
                syncId = expectedSyncId,
                title = title,
                description = "Esame di ${exam.courseName}",
                date = exam.date,
                startTime = timeStr,
                endTime = eTimeStr,
                university = exam.university,
                courseName = exam.courseName,
                eventType = "Esame",
                priority = 2,
                exportToExternal = true, 
                externalCalendarId = externalCalendarBackend.value.takeIf { it != "none" } ?: ""
            )
            insertEvent(newEvent)
        }
    }
    
    private suspend fun removeExamFromCalendar(exam: Exam) {
        val expectedSyncId = "exam-${exam.syncId}"
        val existingEvents = repository.getActiveEventsSync().filter { it.syncId == expectedSyncId }
        existingEvents.forEach { deleteEvent(it) }
    }

    val allCourses: StateFlow<List<Course>> = repository.allCourses
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Grouped courses state flow for the UI
    val coursesByUniversity: StateFlow<Map<String, List<Course>>> = repository.allCourses
        .map { list -> list.groupBy { it.university } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyMap()
        )

    fun insertCourse(course: Course) {
        viewModelScope.launch {
            repository.insertCourse(course)
        }
    }

    fun updateCourse(course: Course) {
        viewModelScope.launch {
            repository.updateCourse(course)
        }
    }

    fun deleteCourse(course: Course) {
        viewModelScope.launch {
            repository.deleteCourse(course)
        }
    }

    private val _autoSyncEnabled = MutableStateFlow(prefs.getBoolean("auto_sync_enabled", false))
    val autoSyncEnabled: StateFlow<Boolean> = _autoSyncEnabled.asStateFlow()

    fun setAutoSyncEnabled(enabled: Boolean) {
        _autoSyncEnabled.value = enabled
        prefs.edit().putBoolean("auto_sync_enabled", enabled).apply()
        if (enabled) {
            scheduleAutoSync()
        } else {
            cancelAutoSync()
        }
    }

    private fun scheduleAutoSync() {
        val workRequest = androidx.work.PeriodicWorkRequestBuilder<com.example.data.CloudSyncWorker>(
            15, java.util.concurrent.TimeUnit.MINUTES
        )
            .setConstraints(
                androidx.work.Constraints.Builder()
                    .setRequiredNetworkType(androidx.work.NetworkType.CONNECTED)
                    .build()
            )
            .build()
            
        androidx.work.WorkManager.getInstance(getApplication())
            .enqueueUniquePeriodicWork(
                "AutoCloudSync",
                androidx.work.ExistingPeriodicWorkPolicy.KEEP,
                workRequest
            )
    }

    private fun cancelAutoSync() {
        androidx.work.WorkManager.getInstance(getApplication())
            .cancelUniqueWork("AutoCloudSync")
    }

    // Dynamic Theme state
    private val _theme = MutableStateFlow(
        try {
            AppTheme.valueOf(prefs.getString("selected_theme", AppTheme.SYSTEM.name) ?: AppTheme.SYSTEM.name)
        } catch (e: IllegalArgumentException) {
            AppTheme.SYSTEM
        }
    )
    val theme: StateFlow<AppTheme> = _theme.asStateFlow()

    // Notification states
    private val _notificationsEnabled = MutableStateFlow(
        prefs.getBoolean("notifications_enabled", false)
    )
    val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled.asStateFlow()

    private val _notificationHour = MutableStateFlow(
        prefs.getInt("notification_hour", 8)
    )
    val notificationHour: StateFlow<Int> = _notificationHour.asStateFlow()

    private val _notificationMinute = MutableStateFlow(
        prefs.getInt("notification_minute", 0)
    )
    val notificationMinute: StateFlow<Int> = _notificationMinute.asStateFlow()

    private val _isLocalOnly = MutableStateFlow(prefs.getBoolean("is_local_only", false))
    val isLocalOnly: StateFlow<Boolean> = _isLocalOnly.asStateFlow()

    fun setLocalOnly(localOnly: Boolean) {
        _isLocalOnly.value = localOnly
        prefs.edit().putBoolean("is_local_only", localOnly).apply()
    }

    // Global Statistics
    val globalStats: StateFlow<UniStats> = repository.allCourses
        .map { list ->
            val totalExams = list.size
            val totalCredits = list.sumOf { it.credits }
            val coursesWithGrades = list.filter { it.grade in 18..30 }
            
            val arithmeticAverage = if (coursesWithGrades.isNotEmpty()) {
                coursesWithGrades.sumOf { it.grade }.toDouble() / coursesWithGrades.size
            } else 0.0
            
            val totalCreditsForWeighted = coursesWithGrades.sumOf { it.credits }
            val weightedAverage = if (totalCreditsForWeighted > 0) {
                coursesWithGrades.sumOf { it.grade * it.credits }.toDouble() / totalCreditsForWeighted
            } else 0.0
            
            UniStats(
                weightedAverage = weightedAverage,
                arithmeticAverage = arithmeticAverage,
                totalCredits = totalCredits,
                totalExams = totalExams
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UniStats(0.0, 0.0, 0, 0)
        )

    // Per-University Statistics
    val statsByUniversity: StateFlow<Map<String, UniStats>> = repository.allCourses
        .map { list ->
            list.groupBy { it.university }.mapValues { (_, uniCourses) ->
                val totalExams = uniCourses.size
                val totalCredits = uniCourses.sumOf { it.credits }
                val coursesWithGrades = uniCourses.filter { it.grade in 18..30 }
                
                val arithmeticAverage = if (coursesWithGrades.isNotEmpty()) {
                    coursesWithGrades.sumOf { it.grade }.toDouble() / coursesWithGrades.size
                } else 0.0
                
                val totalCreditsForWeighted = coursesWithGrades.sumOf { it.credits }
                val weightedAverage = if (totalCreditsForWeighted > 0) {
                    coursesWithGrades.sumOf { it.grade * it.credits }.toDouble() / totalCreditsForWeighted
                } else 0.0
                
                UniStats(
                    weightedAverage = weightedAverage,
                    arithmeticAverage = arithmeticAverage,
                    totalCredits = totalCredits,
                    totalExams = totalExams
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyMap()
        )

    // Refresh user state
    fun refreshUser() {
        try {
            val currentUser = FirebaseAuth.getInstance().currentUser
            _userEmail.value = currentUser?.email ?: (if (currentUser != null) "Utente Autenticato" else null)
            _isEmailVerified.value = currentUser?.isEmailVerified == true
            _connectedProviders.value = currentUser?.providerData?.map { it.providerId } ?: emptyList()
            
            if (currentUser != null) {
                viewModelScope.launch {
                    try {
                        _currentUsername.value = com.example.auth.AuthManager.getUsername(currentUser.uid)
                    } catch (e: Exception) {
                        _currentUsername.value = null
                    }
                }
            } else {
                _currentUsername.value = null
            }
        } catch (e: Exception) {
            e.printStackTrace()
            _userEmail.value = null
            _isEmailVerified.value = false
            _connectedProviders.value = emptyList()
            _currentUsername.value = null
        }
    }

    // Global Career Progress combining Courses, Exams, and Profile
    val careerProgress: StateFlow<CareerProgress> = combine(
        repository.allCourses,
        repository.allExams,
        repository.userProfile
    ) { courses, exams, profile ->
        val cfuAcquired = courses.sumOf { it.credits }
        val examsPassed = courses.size

        val plannedExams = exams.filter { it.status.equals("Pianificato", ignoreCase = true) || it.status.equals("Bocciato", ignoreCase = true) || it.status.isBlank() }
        val examsPlanned = plannedExams.size

        val targetCfu = profile?.totalCredits ?: 180 // Use profile target or default
        val percent = if (targetCfu > 0) (cfuAcquired.toFloat() / targetCfu).coerceAtMost(1f) else 0f

        val coursesWithGrades = courses.filter { it.grade in 18..30 }
        val arithmeticAverage = if (coursesWithGrades.isNotEmpty()) {
            coursesWithGrades.sumOf { it.grade }.toDouble() / coursesWithGrades.size
        } else 0.0

        val totalCreditsForWeighted = coursesWithGrades.sumOf { it.credits }
        val weightedAverage = if (totalCreditsForWeighted > 0) {
            coursesWithGrades.sumOf { it.grade * it.credits }.toDouble() / totalCreditsForWeighted
        } else 0.0

        val baseAvg = if (profile?.gradingFormula?.equals("Aritmetica", ignoreCase = true) == true) {
            arithmeticAverage
        } else {
            weightedAverage
        }

        // In Italy, starting graduation score is generally (baseAvg / 3) * 11
        val estGradScore = if (baseAvg > 0) (baseAvg / 3) * 11 else 0.0

        CareerProgress(
            cfuAcquired = cfuAcquired,
            cfuMissing = maxOf(0, targetCfu - cfuAcquired),
            examsPassed = examsPassed,
            examsPlanned = examsPlanned,
            weightedAverage = weightedAverage,
            arithmeticAverage = arithmeticAverage,
            percentageComplete = percent,
            estimatedGraduationScore = estGradScore,
            targetGraduationScore = profile?.targetGraduationGrade ?: 110
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CareerProgress(0, 180, 0, 0, 0.0, 0.0, 0f, 0.0, 110)
    )

    fun setTheme(newTheme: AppTheme) {
        _theme.value = newTheme
        prefs.edit().putString("selected_theme", newTheme.name).apply()
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        _notificationsEnabled.value = enabled
        prefs.edit().putBoolean("notifications_enabled", enabled).apply()
        // Here we could register local/Alarm notification managers if they exist
    }

    fun setNotificationTime(hour: Int, minute: Int) {
        _notificationHour.value = hour
        _notificationMinute.value = minute
        prefs.edit().putInt("notification_hour", hour).putInt("notification_minute", minute).apply()
    }

    fun logout() {
        try {
            FirebaseAuth.getInstance().signOut()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        _userEmail.value = null
        setLocalOnly(false)
    }

    fun updateAllWidgets() {
        // No-op placeholder since widgets were removed by the user.
        // Avoids compile-time dependencies.
    }
}

class MainViewModelFactory(private val application: Application) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return MainViewModel(application) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
