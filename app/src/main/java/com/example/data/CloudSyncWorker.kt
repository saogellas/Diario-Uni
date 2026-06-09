package com.example.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class CloudSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val database = AppDatabase.getDatabase(applicationContext)
        val repository = UniRepository(
            database.courseDao(),
            database.examDao(),
            database.calendarEventDao(),
            database.universityProfileDao(),
            database.studyPlanItemDao()
        )
        val cloudSyncManager = CloudSyncManager.getInstance(database, repository)
        val prefs = applicationContext.getSharedPreferences("diario_uni_prefs", Context.MODE_PRIVATE)
        if (com.google.firebase.auth.FirebaseAuth.getInstance().currentUser == null) {
            prefs.edit().putString("sync_status_message", "Auto Sync ignorato: nessun utente").apply()
            return Result.success()
        }

        prefs.edit().putString("sync_status_message", "Sincronizzazione automatica in corso...").apply()
        
        return try {
            val result = cloudSyncManager.syncNow()
            if (result.exceptionOrNull()?.message == "Sync_In_Progress") {
                return Result.success()
            }
            if (result.isSuccess) {
                val dateFormat = java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.getDefault())
                val dateStr = dateFormat.format(java.util.Date())
                prefs.edit().putString("sync_status_message", "Ultima Sync (Auto): $dateStr").apply()
                Result.success()
            } else {
                prefs.edit().putString("sync_status_message", "Errore Auto Sync: Riprovo...").apply()
                Result.retry()
            }
        } catch (e: Exception) {
            prefs.edit().putString("sync_status_message", "Fallita Auto Sync: ${e.localizedMessage}").apply()
            Result.retry()
        }
    }
}
