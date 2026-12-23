package com.angeloapps.tipsbook.data

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.time.DayOfWeek
import java.time.LocalDate

object BackupManager {
    data class Payload(
        val entries: List<TipEntity>,
        val holidays: List<HolidayEntity>,
        val settings: AppSettings
    )

    fun exportJson(
        context: Context,
        uri: Uri,
        entries: List<TipEntity>,
        holidays: List<HolidayEntity>,
        settings: AppSettings
    ) {
        val root = JSONObject()
        root.put("formatVersion", 1)
        root.put("app", "TipsBook")
        root.put("entries", JSONArray().apply {
            entries.forEach { entry ->
                put(JSONObject().apply {
                    put("id", entry.id)
                    put("amountMinor", entry.amountMinor)
                    put("tipDate", entry.tipDate)
                    put("tipTime", entry.tipTime)
                    put("note", entry.note)
                })
            }
        })
        root.put("holidays", JSONArray().apply {
            holidays.forEach { holiday ->
                put(JSONObject().apply {
                    put("holidayDate", holiday.holidayDate)
                    put("label", holiday.label)
                })
            }
        })
        root.put("settings", JSONObject().apply {
            put("workingDays", JSONArray(settings.workingDays.map { it.value }))
            put("trackingStartedOn", settings.trackingStartedOn)
            put("workEndTime", settings.workEndTime)
            put("reminderEnabled", settings.reminderEnabled)
        })
        context.contentResolver.openOutputStream(uri)?.use { output ->
            OutputStreamWriter(output, Charsets.UTF_8).use { it.write(root.toString(2)) }
        } ?: error("تعذر فتح الملف للحفظ")
    }

    fun importJson(context: Context, uri: Uri): Payload {
        val source = context.contentResolver.openInputStream(uri) ?: error("تعذر فتح ملف النسخة الاحتياطية")
        val json = source.use { input ->
            BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
        }
        val root = JSONObject(json)
        require(root.optInt("formatVersion", -1) == 1) { "إصدار ملف النسخة الاحتياطية غير مدعوم" }

        val entriesJson = root.getJSONArray("entries")
        val entries = buildList {
            for (index in 0 until entriesJson.length()) {
                val item = entriesJson.getJSONObject(index)
                val date = LocalDate.parse(item.getString("tipDate"))
                val amount = item.getLong("amountMinor")
                require(amount > 0) { "يوجد مبلغ غير صالح في النسخة الاحتياطية" }
                val time = item.getString("tipTime")
                require(runCatching { java.time.LocalTime.parse(time) }.isSuccess) { "يوجد وقت غير صالح في النسخة الاحتياطية" }
                add(
                    TipEntity(
                        amountMinor = amount,
                        tipDate = date.toString(),
                        tipTime = time,
                        note = item.optString("note", "")
                    )
                )
            }
        }

        val holidaysJson = root.optJSONArray("holidays") ?: JSONArray()
        val holidays = buildList {
            for (index in 0 until holidaysJson.length()) {
                val item = holidaysJson.getJSONObject(index)
                add(
                    HolidayEntity(
                        holidayDate = LocalDate.parse(item.getString("holidayDate")).toString(),
                        label = item.optString("label", "")
                    )
                )
            }
        }

        require(holidays.map { it.holidayDate }.distinct().size == holidays.size) {
            "توجد تواريخ إجازات مكررة في النسخة الاحتياطية"
        }

        val settingsJson = root.optJSONObject("settings") ?: JSONObject()
        val daysJson = settingsJson.optJSONArray("workingDays") ?: JSONArray()
        val days = buildSet<DayOfWeek> {
            for (index in 0 until daysJson.length()) {
                val value = daysJson.optInt(index, -1)
                DayOfWeek.entries.firstOrNull { it.value == value }?.let(::add)
            }
        }.ifEmpty { AppSettings.defaults().workingDays }
        val trackingStart = runCatching {
            LocalDate.parse(settingsJson.optString("trackingStartedOn")).toString()
        }.getOrElse { AppSettings.defaults().trackingStartedOn }
        val workEnd = settingsJson.optString("workEndTime", "17:00")
        require(runCatching { java.time.LocalTime.parse(workEnd) }.isSuccess) { "وقت نهاية العمل في الملف غير صالح" }
        val settings = AppSettings(
            workingDays = days,
            trackingStartedOn = trackingStart,
            workEndTime = workEnd,
            reminderEnabled = settingsJson.optBoolean("reminderEnabled", false)
        )
        return Payload(entries, holidays, settings)
    }

    fun exportCsv(context: Context, uri: Uri, entries: List<TipEntity>) {
        context.contentResolver.openOutputStream(uri)?.use { output ->
            OutputStreamWriter(output, Charsets.UTF_8).use { writer ->
                writer.write("amount_egp,date,time,note\n")
                entries.sortedWith(compareBy<TipEntity> { it.tipDate }.thenBy { it.tipTime }).forEach { entry ->
                    val amount = "%.2f".format(java.util.Locale.US, entry.amountMinor / 100.0)
                    val note = entry.note.replace("\"", "\"\"")
                    writer.write("$amount,${entry.tipDate},${entry.tipTime},\"$note\"\n")
                }
            }
        } ?: error("تعذر فتح ملف CSV للحفظ")
    }
}
