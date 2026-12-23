package com.angeloapps.tipsbook.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.angeloapps.tipsbook.MainActivity
import com.angeloapps.tipsbook.R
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

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = SettingsRepository(appContext).settings.first()
                val holidays = TipsDatabase.get(appContext).tipsDao().observeHolidays().first()
                val now = ZonedDateTime.now(ZoneId.of("Africa/Cairo"))
                val today = now.toLocalDate()
                val holidayDates = holidays.mapNotNull {
                    runCatching { LocalDate.parse(it.holidayDate) }.getOrNull()
                }.toSet()
                val endTime = runCatching { LocalTime.parse(settings.workEndTime) }
                    .getOrDefault(LocalTime.of(17, 0))

                val shouldNotify = settings.reminderEnabled &&
                    today.dayOfWeek in settings.workingDays &&
                    today !in holidayDates &&
                    !now.toLocalTime().isBefore(endTime)

                if (shouldNotify && hasNotificationPermission(appContext)) {
                    showNotification(appContext)
                } else if (shouldNotify) {
                    Log.w(TAG, "Reminder fired but notification permission is not granted")
                }

                // Re-arm the next eligible workday even if today's notification was suppressed.
                ReminderScheduler.scheduleNextNow(appContext, settings, holidays)
            } catch (error: Exception) {
                Log.e(TAG, "Failed while handling reminder broadcast", error)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) return false

        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun showNotification(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = CHANNEL_ID

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    channelId,
                    "تذكير نهاية يوم العمل",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "تذكير بتسجيل إجمالي التيبس اليومي"
                }
            )
            if (manager.getNotificationChannel(channelId)?.importance == NotificationManager.IMPORTANCE_NONE) {
                Log.w(TAG, "Reminder notification channel is disabled by the user")
                return
            }
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            OPEN_APP_REQUEST_CODE,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_small)
            .setContentTitle("موعد حساب التيبس")
            .setContentText("قبل ما تنهي يومك، سجّل إجمالي التيبس اللي جمعته النهارده.")
            .setContentIntent(contentPendingIntent)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (securityError: SecurityException) {
            Log.e(TAG, "Android denied notification delivery", securityError)
        }
    }

    private companion object {
        const val TAG = "TipsBookReminder"
        const val CHANNEL_ID = "tips_end_of_day"
        const val NOTIFICATION_ID = 4108
        const val OPEN_APP_REQUEST_CODE = 4109
    }
}
