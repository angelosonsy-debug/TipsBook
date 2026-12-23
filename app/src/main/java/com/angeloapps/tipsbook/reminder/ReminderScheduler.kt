package com.angeloapps.tipsbook.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.angeloapps.tipsbook.data.AppSettings
import com.angeloapps.tipsbook.data.HolidayEntity
import com.angeloapps.tipsbook.data.SettingsRepository
import com.angeloapps.tipsbook.data.TipsDatabase
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val CAIRO_ZONE: ZoneId = ZoneId.of("Africa/Cairo")

object ReminderScheduler {
    private const val REQUEST_CODE = 4107

    fun scheduleNext(context: Context) {
        CoroutineScope(Dispatchers.IO).launch {
            val appContext = context.applicationContext
            val settings = SettingsRepository(appContext).settings.first()
            val holidays = TipsDatabase.get(appContext).tipsDao().observeHolidays().first()
            scheduleNextNow(appContext, settings, holidays)
        }
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(pendingIntent(context))
    }

    internal fun scheduleNextNow(
        context: Context,
        settings: AppSettings,
        holidays: List<HolidayEntity>
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (!settings.reminderEnabled || settings.workingDays.isEmpty()) {
            alarmManager.cancel(pendingIntent(context))
            return
        }

        val holidayDates = holidays.mapNotNull { runCatching { LocalDate.parse(it.holidayDate) }.getOrNull() }.toSet()
        val now = ZonedDateTime.now(CAIRO_ZONE)
        val endTime = runCatching { LocalTime.parse(settings.workEndTime) }.getOrDefault(LocalTime.of(17, 0))
        val next = (0L..21L).asSequence()
            .map { now.toLocalDate().plusDays(it) }
            .filter { it.dayOfWeek in settings.workingDays && it !in holidayDates }
            .map { date -> date.atTime(endTime).atZone(CAIRO_ZONE) }
            .firstOrNull { it.isAfter(now.plusMinutes(1)) }

        if (next == null) {
            alarmManager.cancel(pendingIntent(context))
            return
        }
        // Inexact/allow-while-idle alarm: no SCHEDULE_EXACT_ALARM permission is requested.
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            next.toInstant().toEpochMilli(),
            pendingIntent(context)
        )
    }

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
