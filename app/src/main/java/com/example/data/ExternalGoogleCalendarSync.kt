package com.example.data

import android.content.Context
import android.util.Log
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.signin.GoogleSignIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

object ExternalGoogleCalendarSync {
    private const val TAG = "ExtGoogleCalendarSync"
    private const val CALENDAR_SCOPE = "oauth2:https://www.googleapis.com/auth/calendar"

    suspend fun getAccessToken(context: Context): String? = withContext(Dispatchers.IO) {
        try {
            val account = GoogleSignIn.getLastSignedInAccount(context)?.account
            if (account != null) {
                return@withContext GoogleAuthUtil.getToken(context, account, CALENDAR_SCOPE)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Errore getAccessToken: ${e.message}")
        }
        return@withContext null
    }

    private fun formatDateTime(dateMs: Long, timeStr: String): String {
        val format = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        format.timeZone = TimeZone.getDefault()
        val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(dateMs)
        val ms = format.parse("$dateStr $timeStr")?.time ?: System.currentTimeMillis()
        
        val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.getDefault())
        isoFormat.timeZone = TimeZone.getDefault()
        return isoFormat.format(ms)
    }

    private fun eventToJson(event: CalendarEvent): String {
        val json = JSONObject()
        json.put("summary", event.title)
        json.put("description", "Esportato da Diario Uni: ${event.description}")
        
        val start = JSONObject()
        start.put("dateTime", formatDateTime(event.date, event.startTime))
        json.put("start", start)
        
        val end = JSONObject()
        end.put("dateTime", formatDateTime(event.date, event.endTime))
        json.put("end", end)

        return json.toString()
    }

    suspend fun addEventToGoogleCalendar(context: Context, event: CalendarEvent): String? = withContext(Dispatchers.IO) {
        val token = getAccessToken(context) ?: return@withContext null
        try {
            val url = URL("https://www.googleapis.com/calendar/v3/calendars/primary/events")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.setRequestProperty("Authorization", "Bearer $token")
            conn.setRequestProperty("Content-Type", "application/json")
            conn.doOutput = true

            val jsonBody = eventToJson(event)
            OutputStreamWriter(conn.outputStream).use { it.write(jsonBody) }

            if (conn.responseCode in 200..299) {
                val response = conn.inputStream.bufferedReader().readText()
                val jsonResponse = JSONObject(response)
                return@withContext jsonResponse.optString("id")
            } else {
                val error = conn.errorStream?.bufferedReader()?.readText()
                Log.e(TAG, "Error posting to Google Calendar: ${conn.responseCode} $error")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception: ${e.message}")
        }
        return@withContext null
    }

    suspend fun updateEventInGoogleCalendar(context: Context, googleEventId: String, event: CalendarEvent): String? = withContext(Dispatchers.IO) {
        val token = getAccessToken(context) ?: return@withContext null
        try {
            val url = URL("https://www.googleapis.com/calendar/v3/calendars/primary/events/$googleEventId")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "PUT"
            conn.setRequestProperty("Authorization", "Bearer $token")
            conn.setRequestProperty("Content-Type", "application/json")
            conn.doOutput = true

            val jsonBody = eventToJson(event)
            OutputStreamWriter(conn.outputStream).use { it.write(jsonBody) }

            if (conn.responseCode in 200..299) {
                return@withContext googleEventId
            } else if (conn.responseCode == 404 || conn.responseCode == 410) {
                // Not found or deleted, recreate
                return@withContext addEventToGoogleCalendar(context, event)
            } else {
                val error = conn.errorStream?.bufferedReader()?.readText()
                Log.e(TAG, "Error updating Google Calendar: ${conn.responseCode} $error")
            }
        } catch (e: Exception) {
             Log.e(TAG, "Exception: ${e.message}")
        }
        return@withContext null
    }

    suspend fun deleteEventFromGoogleCalendar(context: Context, googleEventId: String) = withContext(Dispatchers.IO) {
        val token = getAccessToken(context) ?: return@withContext
        try {
            val url = URL("https://www.googleapis.com/calendar/v3/calendars/primary/events/$googleEventId")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "DELETE"
            conn.setRequestProperty("Authorization", "Bearer $token")

            if (conn.responseCode !in 200..299 && conn.responseCode != 404 && conn.responseCode != 410) {
                val error = conn.errorStream?.bufferedReader()?.readText()
                Log.e(TAG, "Error deleting from Google Calendar: ${conn.responseCode} $error")
            }
        } catch (e: Exception) {
             Log.e(TAG, "Exception: ${e.message}")
        }
    }
}
