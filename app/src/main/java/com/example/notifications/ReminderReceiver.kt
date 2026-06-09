package com.example.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.R

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val eventId = intent.getIntExtra("event_id", 0)
        val title = intent.getStringExtra("event_title") ?: "Promemoria Evento"
        val desc = intent.getStringExtra("event_desc") ?: "È in arrivo un evento del calendario."

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Creazione canale di notifica (necessario da Android O in poi)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channelId = "uni_calendar_reminders"
            val channelName = "Promemoria Calendario"
            val channel = NotificationChannel(channelId, channelName, NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Canale per i promemoria del calendario universitario"
            }
            notificationManager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(context, "uni_calendar_reminders")
            .setSmallIcon(android.R.drawable.ic_dialog_info) // Fallback to default app icon
            .setContentTitle("Promemoria: $title")
            .setContentText(desc)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setVibrate(longArrayOf(0, 500, 250, 500))
            .build()

        notificationManager.notify(eventId, notification)
    }
}
