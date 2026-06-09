package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val pendingResult = goAsync()
            val db = AppDatabase.getDatabase(context)
            val eventDao = db.calendarEventDao()
            
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val events = eventDao.getActiveEvents().firstOrNull()
                    events?.forEach { event ->
                        if (event.reminderActive) {
                            ReminderManager.scheduleReminder(context, event)
                        }
                    }
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
