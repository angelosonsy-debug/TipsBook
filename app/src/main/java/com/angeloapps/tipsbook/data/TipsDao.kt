package com.angeloapps.tipsbook.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TipsDao {
    @Query("SELECT * FROM tip_entries ORDER BY tipDate DESC, tipTime DESC, id DESC")
    fun observeEntries(): Flow<List<TipEntity>>

    @Query("SELECT * FROM tip_holidays ORDER BY holidayDate ASC")
    fun observeHolidays(): Flow<List<HolidayEntity>>

    @Insert
    suspend fun insertEntry(entry: TipEntity): Long

    @Update
    suspend fun updateEntry(entry: TipEntity)

    @Delete
    suspend fun deleteEntry(entry: TipEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHoliday(holiday: HolidayEntity)

    @Update
    suspend fun updateHoliday(holiday: HolidayEntity)

    @Query("DELETE FROM tip_holidays WHERE id = :id")
    suspend fun deleteHoliday(id: Long)

    @Query("DELETE FROM tip_entries")
    suspend fun clearEntries()

    @Query("DELETE FROM tip_holidays")
    suspend fun clearHolidays()

    @Insert
    suspend fun insertEntries(entries: List<TipEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHolidays(holidays: List<HolidayEntity>)

    @Transaction
    suspend fun replaceAll(entries: List<TipEntity>, holidays: List<HolidayEntity>) {
        clearEntries()
        clearHolidays()
        if (entries.isNotEmpty()) insertEntries(entries)
        if (holidays.isNotEmpty()) insertHolidays(holidays)
    }
}
