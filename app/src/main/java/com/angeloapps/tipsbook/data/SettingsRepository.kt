package com.angeloapps.tipsbook.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.tipsDataStore by preferencesDataStore(name = "tips_preferences")

private val CAIRO_ZONE: ZoneId = ZoneId.of("Africa/Cairo")

/** Saturday-to-Friday order is used for choosing the dynamic week start. */
val SATURDAY_FIRST_ORDER = listOf(
    DayOfWeek.SATURDAY,
    DayOfWeek.SUNDAY,
    DayOfWeek.MONDAY,
    DayOfWeek.TUESDAY,
    DayOfWeek.WEDNESDAY,
    DayOfWeek.THURSDAY,
    DayOfWeek.FRIDAY
)

data class AppSettings(
    val workingDays: Set<DayOfWeek> = SATURDAY_FIRST_ORDER.filter { it != DayOfWeek.FRIDAY }.toSet(),
    val trackingStartedOn: String = LocalDate.now(CAIRO_ZONE).toString(),
    val workEndTime: String = "17:00",
    val reminderEnabled: Boolean = false
) {
    companion object {
        fun defaults(): AppSettings = AppSettings()
    }
}

class SettingsRepository(private val context: Context) {
    private object Keys {
        val workingDays = stringPreferencesKey("working_days")
        val trackingStartedOn = stringPreferencesKey("tracking_started_on")
        val workEndTime = stringPreferencesKey("work_end_time")
        val reminderEnabled = booleanPreferencesKey("reminder_enabled")
    }

    val settings: Flow<AppSettings> = context.tipsDataStore.data.map { preferences ->
        val today = LocalDate.now(CAIRO_ZONE).toString()
        val rawDays = preferences[Keys.workingDays]
        val days = rawDays?.split(",")
            ?.mapNotNull { it.toIntOrNull()?.let { value -> DayOfWeek.entries.firstOrNull { day -> day.value == value } } }
            ?.toSet()
            ?.takeIf { it.isNotEmpty() }
            ?: AppSettings.defaults().workingDays
        AppSettings(
            workingDays = days,
            trackingStartedOn = preferences[Keys.trackingStartedOn] ?: today,
            workEndTime = preferences[Keys.workEndTime] ?: "17:00",
            reminderEnabled = preferences[Keys.reminderEnabled] ?: false
        )
    }

    suspend fun save(settings: AppSettings) {
        require(settings.workingDays.isNotEmpty()) { "يجب اختيار يوم عمل واحد على الأقل" }
        context.tipsDataStore.edit { preferences ->
            preferences[Keys.workingDays] = SATURDAY_FIRST_ORDER
                .filter { it in settings.workingDays }
                .joinToString(",") { it.value.toString() }
            preferences[Keys.trackingStartedOn] = settings.trackingStartedOn
            preferences[Keys.workEndTime] = settings.workEndTime
            preferences[Keys.reminderEnabled] = settings.reminderEnabled
        }
    }
}
