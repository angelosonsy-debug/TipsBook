package com.angeloapps.tipsbook.reminder

import com.angeloapps.tipsbook.data.AppSettings
import com.angeloapps.tipsbook.data.HolidayEntity
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReminderSchedulerTest {
    private val cairo = ZoneId.of("Africa/Cairo")
    private val workingSettings = AppSettings(
        workingDays = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY, DayOfWeek.MONDAY),
        trackingStartedOn = "2026-12-01",
        workEndTime = "17:00",
        reminderEnabled = true
    )

    @Test
    fun schedulesTodayWhenTheEndOfWorkTimeHasNotPassed() {
        val now = ZonedDateTime.of(2026, 12, 26, 16, 30, 0, 0, cairo)

        val next = nextReminderTime(now, workingSettings, emptyList())

        assertEquals(ZonedDateTime.of(2026, 12, 26, 17, 0, 0, 0, cairo), next)
    }

    @Test
    fun skipsRestDaysAndMovesToNextSelectedWorkday() {
        val now = ZonedDateTime.of(2026, 12, 27, 18, 0, 0, 0, cairo)

        val next = nextReminderTime(now, workingSettings, emptyList())

        assertEquals(ZonedDateTime.of(2026, 12, 28, 17, 0, 0, 0, cairo), next)
    }

    @Test
    fun skipsExceptionalHoliday() {
        val now = ZonedDateTime.of(2026, 12, 26, 18, 0, 0, 0, cairo)
        val holidays = listOf(HolidayEntity(holidayDate = "2026-12-27", label = "راحة"))

        val next = nextReminderTime(now, workingSettings, holidays)

        assertEquals(ZonedDateTime.of(2026, 12, 28, 17, 0, 0, 0, cairo), next)
    }

    @Test
    fun returnsNullWhenReminderIsDisabled() {
        val now = ZonedDateTime.of(2026, 12, 26, 16, 0, 0, 0, cairo)

        val next = nextReminderTime(now, workingSettings.copy(reminderEnabled = false), emptyList())

        assertNull(next)
    }

    @Test
    fun usesConfiguredTimeAndCairoZone() {
        val now = ZonedDateTime.of(2026, 12, 26, 16, 0, 0, 0, cairo)
        val settings = workingSettings.copy(workEndTime = "18:25")

        val next = nextReminderTime(now, settings, emptyList())

        assertEquals(ZonedDateTime.of(2026, 12, 26, 18, 25, 0, 0, cairo), next)
        assertEquals(cairo, next?.zone)
    }
}
