package com.angeloapps.tipsbook.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.angeloapps.tipsbook.data.SettingsRepository
import com.angeloapps.tipsbook.data.TipsDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * AlarmManager alarms are cleared by Android after a reboot. Re-create the next
 * eligible reminder after boot, app replacement, or a clock/time-zone change.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = SettingsRepository(appContext).settings.first()
                val holidays = TipsDatabase.get(appContext).tipsDao().observeHolidays().first()
                ReminderScheduler.scheduleNextNow(appContext, settings, holidays)
            } catch (error: Exception) {
                Log.e("TipsBookReminder", "Unable to restore reminder after system event", error)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
