package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.data.CalendarEvent
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object ReminderManager {

    // Programma un promemoria esattamente all'ora di inizio specificata o 15 minuti prima
    fun scheduleReminder(context: Context, event: CalendarEvent) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra("event_id", event.id)
            putExtra("event_title", event.title)
            val courseInfo = if (event.courseName.isNotBlank()) " per ${event.courseName}" else ""
            putExtra("event_desc", "${event.eventType}$courseInfo inizia alle ${event.startTime}.")
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            event.id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            // Uniamo la data e l'ora per ottenere il trigger time
            val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
            
            // event.date è un timestamp ma senza ore. Recuperiamo la parte "yyyy-MM-dd" usandp UTC per evitare slittamenti di giorno
            val dateOnlyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            dateOnlyFormat.timeZone = java.util.TimeZone.getTimeZone("UTC")
            val dateString = dateOnlyFormat.format(event.date)
            val dateTimeString = "$dateString ${event.startTime}"
            
            val date = dateFormat.parse(dateTimeString)
            if (date != null) {
                // Sottraiamo 15 minuti dal tempo programmato
                val triggerTime = date.time - (15 * 60 * 1000)

                // Solo se il tempo è nel futuro
                if (triggerTime > System.currentTimeMillis()) {
                    // Impostiamo l'allarme
                    try {
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                            if (alarmManager.canScheduleExactAlarms()) {
                                alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
                                Log.d("ReminderManager", "Scheduled exact reminder for event ${event.id} at $triggerTime")
                            } else {
                                // Fallback for when exact alarm is denied
                                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
                                Log.d("ReminderManager", "Scheduled inexact reminder for event ${event.id} at $triggerTime")
                            }
                        } else {
                            alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
                            Log.d("ReminderManager", "Scheduled exact reminder for event ${event.id} at $triggerTime")
                        }
                    } catch (e: SecurityException) {
                        Log.e("ReminderManager", "SecurityException scheduling alarm: ${e.message}")
                    }
                } else {
                    Log.d("ReminderManager", "Trigger time is in the past, skipping reminder.")
                }
            }
        } catch (e: Exception) {
            Log.e("ReminderManager", "Errore nel parsing della data per il promemoria: ${e.message}")
        }
    }

    fun cancelReminder(context: Context, event: CalendarEvent) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java)
        
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            event.id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
        Log.d("ReminderManager", "Cancelled reminder for event ${event.id}")
    }
}
