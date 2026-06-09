package com.example.data

import android.content.ContentValues
import android.content.Context
import android.provider.CalendarContract
import android.util.Log
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

object ExternalCalendarSync {

    fun addEventToSystemCalendar(context: Context, event: CalendarEvent): Long {
        try {
            val dbUri = CalendarContract.Events.CONTENT_URI
            
            // Trova l'ID del calendario predefinito
            val projection = arrayOf(CalendarContract.Calendars._ID, CalendarContract.Calendars.IS_PRIMARY)
            var calendarId: Long = 1 // Default
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                "${CalendarContract.Calendars.VISIBLE} = 1",
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idCol = cursor.getColumnIndex(projection[0])
                    val primaryCol = cursor.getColumnIndex(projection[1])
                    if (idCol != -1) {
                        calendarId = cursor.getLong(idCol)
                        // Prova a trovare un calendario primario
                        do {
                            if (primaryCol != -1 && cursor.getInt(primaryCol) == 1) {
                                calendarId = cursor.getLong(idCol)
                                break
                            }
                        } while (cursor.moveToNext())
                    }
                }
            }

            val format = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
            format.timeZone = TimeZone.getDefault()
            val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(event.date)
            
            val startMs = format.parse("$dateStr ${event.startTime}")?.time ?: System.currentTimeMillis()
            val endMs = format.parse("$dateStr ${event.endTime}")?.time ?: (startMs + 3600000)

            val values = ContentValues().apply {
                put(CalendarContract.Events.DTSTART, startMs)
                put(CalendarContract.Events.DTEND, endMs)
                put(CalendarContract.Events.TITLE, event.title)
                put(CalendarContract.Events.DESCRIPTION, "Esportato da Diario Uni: ${event.description}")
                put(CalendarContract.Events.CALENDAR_ID, calendarId)
                put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
            }
            
            val uri = context.contentResolver.insert(dbUri, values)
            return uri?.lastPathSegment?.toLongOrNull() ?: -1L
        } catch (e: SecurityException) {
            Log.e("ExternalCalendarSync", "Permesso negato per il calendario di sistema")
            return -1L
        } catch (e: Exception) {
            Log.e("ExternalCalendarSync", "Errore: ${e.message}")
            return -1L
        }
    }

    fun updateEventInSystemCalendar(context: Context, externalEventId: Long, event: CalendarEvent): Long {
        if (externalEventId <= 0) return -1L
        try {
            val format = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
            format.timeZone = TimeZone.getDefault()
            val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(event.date)
            
            val startMs = format.parse("$dateStr ${event.startTime}")?.time ?: System.currentTimeMillis()
            val endMs = format.parse("$dateStr ${event.endTime}")?.time ?: (startMs + 3600000)

            val values = ContentValues().apply {
                put(CalendarContract.Events.DTSTART, startMs)
                put(CalendarContract.Events.DTEND, endMs)
                put(CalendarContract.Events.TITLE, event.title)
                put(CalendarContract.Events.DESCRIPTION, "Esportato da Diario Uni: ${event.description}")
                put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
            }
            
            val uri = CalendarContract.Events.CONTENT_URI.buildUpon().appendPath(externalEventId.toString()).build()
            val rowsUpdated = context.contentResolver.update(uri, values, null, null)
            
            if (rowsUpdated == 0) {
                // Evento non esiste più nel calendario esterno, lo ricreiamo
                return addEventToSystemCalendar(context, event)
            }
            return externalEventId
        } catch (e: SecurityException) {
            Log.e("ExternalCalendarSync", "Permesso negato: ${e.message}")
            return -1L
        } catch (e: Exception) {
            Log.e("ExternalCalendarSync", "Errore: ${e.message}")
            return -1L
        }
    }

    fun deleteEventFromSystemCalendar(context: Context, externalEventId: Long) {
        if (externalEventId <= 0) return
        try {
            val uri = CalendarContract.Events.CONTENT_URI.buildUpon().appendPath(externalEventId.toString()).build()
            context.contentResolver.delete(uri, null, null)
        } catch (e: SecurityException) {
             Log.e("ExternalCalendarSync", "Permesso negato: ${e.message}")
        } catch (e: Exception) {
             Log.e("ExternalCalendarSync", "Errore del: ${e.message}")
        }
    }
}
