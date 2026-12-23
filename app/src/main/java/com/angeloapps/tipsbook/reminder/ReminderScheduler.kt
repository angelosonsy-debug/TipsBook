package com.angeloapps.tipsbook.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.os.Build
import android.content.Context
import android.content.Intent
import android.util.Log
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

/**
 * Returns the next eligible reminder time. Kept pure so calendar rules can be unit-tested.
 * Only future times are eligible; a late alarm is advanced to the next selected workday.
 */
internal fun nextReminderTime(
    now: ZonedDateTime,
    settings: AppSettings,
    holidays: List<HolidayEntity>
): ZonedDateTime? {
    if (!settings.reminderEnabled || settings.workingDays.isEmpty()) return null

    val holidayDates = holidays.mapNotNull {
        runCatching { LocalDate.parse(it.holidayDate) }.getOrNull()
    }.toSet()
    val endTime = runCatching { LocalTime.parse(settings.workEndTime) }
        .getOrDefault(LocalTime.of(17, 0))

    return (0L..21L).asSequence()
        .map { now.toLocalDate().plusDays(it) }
        .filter { it.dayOfWeek in settings.workingDays && it !in holidayDates }
        .map { date -> date.atTime(endTime).atZone(now.zone) }
        .firstOrNull { it.isAfter(now) }
}

object ReminderScheduler {
    private const val REQUEST_CODE = 4107
    private const val TAG = "TipsBookReminder"

    fun scheduleNext(context: Context) {
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = SettingsRepository(appContext).settings.first()
                val holidays = TipsDatabase.get(appContext).tipsDao().observeHolidays().first()
                scheduleNextNow(appContext, settings, holidays)
            } catch (error: Exception) {
                Log.e(TAG, "Unable to schedule the next reminder", error)
                cancel(appContext)
            }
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
        val next = nextReminderTime(ZonedDateTime.now(CAIRO_ZONE), settings, holidays)

        if (next == null) {
            alarmManager.cancel(pendingIntent(context))
            return
        }

        val triggerAtMillis = next.toInstant().toEpochMilli()
        val operation = pendingIntent(context)
        val exactAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        if (exactAllowed) {
            try {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
                Log.i(TAG, "Exact reminder scheduled for $next")
            } catch (securityError: SecurityException) {
                Log.w(TAG, "Exact alarm permission was revoked; falling back to inexact scheduling", securityError)
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
            }
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
            Log.w(TAG, "Exact alarm access unavailable; using an inexact reminder for $next")
        }
        Log.i(TAG, "Next reminder scheduled for $next")
    }

    private fun pendingIntent(context: Context): PendingIntent {
        // Keep the same PendingIntent identity used by earlier app versions so
        // an app update updates the old alarm instead of creating a duplicate.
        val intent = Intent(context, ReminderReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
