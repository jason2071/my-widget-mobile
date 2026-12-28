package com.mac.mywidgets

import android.content.Context
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth

data class Holiday(
    val date: LocalDate,
    val name: String,
    val type: String
) {
    val isReligious: Boolean get() = type == "religious"
}

data class HolidayGroup(
    val start: LocalDate,
    val end: LocalDate,
    val name: String,
    val type: String
) {
    val isReligious: Boolean get() = type == "religious"
    val dayCount: Int get() = (end.toEpochDay() - start.toEpochDay()).toInt() + 1
}

object HolidayRepository {
    @Volatile
    private var cache: Map<LocalDate, Holiday>? = null

    fun all(context: Context): Map<LocalDate, Holiday> {
        cache?.let { return it }
        synchronized(this) {
            cache?.let { return it }
            val map = HashMap<LocalDate, Holiday>()
            try {
                val text = context.applicationContext.assets.open("holidays.json")
                    .bufferedReader(Charsets.UTF_8).use { it.readText() }
                val arr = JSONObject(text).getJSONArray("holidays")
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val date = LocalDate.parse(o.getString("d"))
                    map[date] = Holiday(date, o.getString("n"), o.optString("t", "public"))
                }
            } catch (e: Exception) {
            }
            cache = map
            return map
        }
    }

    fun on(context: Context, date: LocalDate): Holiday? = all(context)[date]

    fun inMonth(context: Context, ym: YearMonth): List<Holiday> {
        val map = all(context)
        val out = ArrayList<Holiday>()
        for (d in 1..ym.lengthOfMonth()) {
            map[ym.atDay(d)]?.let { out.add(it) }
        }
        return out
    }

    /** Consecutive days with the same name are merged into one group (e.g. Songkran 13-15). */
    fun groupsInMonth(context: Context, ym: YearMonth): List<HolidayGroup> {
        val days = inMonth(context, ym)
        val out = ArrayList<HolidayGroup>()
        var i = 0
        while (i < days.size) {
            val first = days[i]
            var end = first.date
            var j = i + 1
            while (j < days.size &&
                days[j].name == first.name &&
                days[j].date.toEpochDay() == end.toEpochDay() + 1
            ) {
                end = days[j].date
                j++
            }
            out.add(HolidayGroup(first.date, end, first.name, first.type))
            i = j
        }
        return out
    }
}
