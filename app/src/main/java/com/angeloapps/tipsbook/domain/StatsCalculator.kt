package com.angeloapps.tipsbook.domain

import com.angeloapps.tipsbook.data.AppSettings
import com.angeloapps.tipsbook.data.HolidayEntity
import com.angeloapps.tipsbook.data.SATURDAY_FIRST_ORDER
import com.angeloapps.tipsbook.data.TipEntity
import java.time.DayOfWeek
import java.time.LocalDate

/** Pure date and money calculations; all money values are integer piastres. */
data class PeriodStats(
    val totalMinor: Long,
    val eligibleWorkDays: Int,
    val activeTipDays: Int,
    val averagePerWorkDayMinor: Long,
    val averagePerTipDayMinor: Long
)

object StatsCalculator {
    fun weekStart(date: LocalDate, workingDays: Set<DayOfWeek>): LocalDate {
        require(workingDays.isNotEmpty()) { "At least one working day is required" }
        val firstWorkDay = SATURDAY_FIRST_ORDER.first { it in workingDays }
        val todayIndex = SATURDAY_FIRST_ORDER.indexOf(date.dayOfWeek)
        val firstIndex = SATURDAY_FIRST_ORDER.indexOf(firstWorkDay)
        val daysSinceStart = (todayIndex - firstIndex + 7) % 7
        return date.minusDays(daysSinceStart.toLong())
    }

    fun weekRange(date: LocalDate, workingDays: Set<DayOfWeek>): ClosedRange<LocalDate> {
        val start = weekStart(date, workingDays)
        return start..start.plusDays(6)
    }

    fun monthRange(date: LocalDate): ClosedRange<LocalDate> {
        val start = date.withDayOfMonth(1)
        return start..start.withDayOfMonth(start.lengthOfMonth())
    }

    fun calculate(
        entries: List<TipEntity>,
        periodStart: LocalDate,
        periodEnd: LocalDate,
        today: LocalDate,
        settings: AppSettings,
        holidays: Set<LocalDate>
    ): PeriodStats {
        require(!periodEnd.isBefore(periodStart))
        val total = entries.asSequence()
            .filter { entry ->
                val date = runCatching { LocalDate.parse(entry.tipDate) }.getOrNull()
                date != null && !date.isBefore(periodStart) && !date.isAfter(periodEnd)
            }
            .sumOf { it.amountMinor }

        val trackingStart = runCatching { LocalDate.parse(settings.trackingStartedOn) }
            .getOrElse { periodStart }
        val eligibleStart = maxOf(periodStart, trackingStart)
        val eligibleEnd = minOf(periodEnd, today)
        val eligibleWorkDays = if (eligibleEnd.isBefore(eligibleStart)) 0 else {
            generateSequence(eligibleStart) { current ->
                current.plusDays(1).takeUnless { it.isAfter(eligibleEnd) }
            }.count { date ->
                date.dayOfWeek in settings.workingDays && date !in holidays
            }
        }

        val activeTipDays = if (eligibleEnd.isBefore(eligibleStart)) 0 else entries.asSequence()
            .filter { it.amountMinor > 0 }
            .mapNotNull { runCatching { LocalDate.parse(it.tipDate) }.getOrNull() }
            .filter { !it.isBefore(eligibleStart) && !it.isAfter(eligibleEnd) }
            .distinct()
            .count()

        return PeriodStats(
            totalMinor = total,
            eligibleWorkDays = eligibleWorkDays,
            activeTipDays = activeTipDays,
            averagePerWorkDayMinor = if (eligibleWorkDays == 0) 0 else total / eligibleWorkDays,
            averagePerTipDayMinor = if (activeTipDays == 0) 0 else total / activeTipDays
        )
    }
}
