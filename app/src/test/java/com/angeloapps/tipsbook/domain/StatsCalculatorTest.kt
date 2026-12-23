package com.angeloapps.tipsbook.domain

import com.angeloapps.tipsbook.data.AppSettings
import com.angeloapps.tipsbook.data.TipEntity
import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class StatsCalculatorTest {
    @Test
    fun weekStartsAtFirstSelectedDayInSaturdayOrder() {
        val workDays = setOf(DayOfWeek.SUNDAY, DayOfWeek.MONDAY, DayOfWeek.TUESDAY)
        // Wednesday belongs to the Sunday-through-Saturday accounting week.
        assertEquals(
            LocalDate.parse("2026-12-20"),
            StatsCalculator.weekStart(LocalDate.parse("2026-12-23"), workDays)
        )
    }

    @Test
    fun workingDayAverageIncludesZeroDaysAndExcludesRestAndHolidays() {
        val settings = AppSettings(
            workingDays = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY, DayOfWeek.MONDAY,
                DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY),
            trackingStartedOn = "2026-12-19"
        )
        val entries = listOf(
            TipEntity(amountMinor = 10_000, tipDate = "2026-12-19", tipTime = "10:00"),
            TipEntity(amountMinor = 15_000, tipDate = "2026-12-21", tipTime = "10:00"),
            TipEntity(amountMinor = 5_000, tipDate = "2026-12-23", tipTime = "10:00")
        )
        val result = StatsCalculator.calculate(
            entries = entries,
            periodStart = LocalDate.parse("2026-12-19"),
            periodEnd = LocalDate.parse("2026-12-25"),
            today = LocalDate.parse("2026-12-23"),
            settings = settings,
            holidays = setOf(LocalDate.parse("2026-12-22"))
        )
        // Eligible working dates: Sat, Sun, Mon, Wed = 4, including Sunday with zero.
        assertEquals(4, result.eligibleWorkDays)
        assertEquals(30_000L, result.totalMinor)
        assertEquals(7_500L, result.averagePerWorkDayMinor)
        assertEquals(3, result.activeTipDays)
    }
}
