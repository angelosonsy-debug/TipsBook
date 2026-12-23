package com.angeloapps.tipsbook.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "tip_entries",
    indices = [Index(value = ["tipDate"])]
)
data class TipEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Amount stored as integer piastres to avoid floating-point rounding errors. */
    val amountMinor: Long,
    /** ISO-8601 local date: yyyy-MM-dd. */
    val tipDate: String,
    /** Local time in 24-hour HH:mm format. */
    val tipTime: String,
    val note: String = ""
)

@Entity(tableName = "tip_holidays", indices = [Index(value = ["holidayDate"], unique = true)])
data class HolidayEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val holidayDate: String,
    val label: String = ""
)
