package com.angeloapps.tipsbook.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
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
        val pending = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = SettingsRepository(appContext).settings.first()
                val dao = TipsDatabase.get(appContext).tipsDao()
                val holidays = dao.observeHolidays().first()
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
                }
                ReminderScheduler.scheduleNextNow(appContext, settings, holidays)
            } finally {
                pending.finish()
            }
        }
    }

    private fun hasNotificationPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
            context, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED

    private fun showNotification(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "tips_end_of_day"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    channelId,
                    "تذكير نهاية يوم العمل",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply { description = "تذكير بتسجيل إجمالي التيبس اليومي" }
            )
        }
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("موعد حساب التيبس")
            .setContentText("قبل ما تنهي يومك، سجّل إجمالي التيبس اللي جمعته النهارده.")
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        manager.notify(4108, notification)
    }
}
