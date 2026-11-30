package com.htcsense.blackgold.receiver

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import com.htcsense.blackgold.HTCApp
import com.htcsense.blackgold.MainActivity
import com.htcsense.blackgold.R
import com.htcsense.blackgold.data.CalendarReminder
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

class CalendarReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        CalendarReminders.refresh(context)
    }
}

object CalendarReminders {
    const val ACTION_OPEN = "com.htcsense.blackgold.action.OPEN_CALENDAR_REMINDER"
    private const val CHANNEL = "calendar_reminders"
    private val reminderTime = LocalTime.of(9, 0)

    @Synchronized
    fun refresh(context: Context) {
        val repository = HTCApp.graph(context).eventRepository
        val entries = repository.events.value.filter { it.reminder != null }
        val now = ZonedDateTime.now()
        val today = now.toLocalDate()
        val dueNow = !now.toLocalTime().isBefore(reminderTime)
        if (dueNow) {
            for (event in entries) {
                if (event.nextOccurrence(today) == today && !repository.wasNotified(event.id, today)) {
                    if (post(context, event.id, event.title, event.reminder == CalendarReminder.BIRTHDAY, today)) {
                        repository.markNotified(event.id, today)
                    }
                }
            }
        }

        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        val trigger = PendingIntent.getBroadcast(
            context, 0, Intent(context, CalendarReminderReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val from = if (dueNow) today.plusDays(1) else today
        val next = entries.mapNotNull { it.nextOccurrence(from) }.minOrNull()
        if (next == null) {
            manager.cancel(trigger)
        } else {
            val at = next.atTime(reminderTime).atZone(now.zone).toInstant().toEpochMilli()
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, trigger)
        }
    }

    private fun post(context: Context, id: Long, name: String, birthday: Boolean, date: LocalDate): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        if (!manager.areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.calendar_reminder_channel), NotificationManager.IMPORTANCE_DEFAULT),
        )
        if (manager.getNotificationChannel(CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE) return false
        val open = Intent(context, MainActivity::class.java).setAction(ACTION_OPEN)
            .setData(Uri.parse("htcclock://calendar/${date.toEpochDay()}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val click = PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_nav_calendar)
            .setContentTitle(context.getString(if (birthday) R.string.calendar_birthday_today else R.string.calendar_event_today))
            .setContentText(name)
            .setStyle(NotificationCompat.BigTextStyle().bigText(name))
            .setContentIntent(click)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .build()
        return try {
            manager.notify("calendar-$id", 0, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
