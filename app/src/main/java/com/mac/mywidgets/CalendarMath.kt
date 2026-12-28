package com.mac.mywidgets

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

data class CalendarCell(
    val date: LocalDate,
    val day: Int,
    val col: Int,
    val inMonth: Boolean,
    val isToday: Boolean,
    val isWeekend: Boolean
)

data class CalendarMonth(
    val title: String,
    val todayChip: String,
    val rowCount: Int,
    val cells: List<CalendarCell>
)

object CalendarMath {
    val thaiMonths = arrayOf(
        "มกราคม", "กุมภาพันธ์", "มีนาคม", "เมษายน", "พฤษภาคม", "มิถุนายน",
        "กรกฎาคม", "สิงหาคม", "กันยายน", "ตุลาคม", "พฤศจิกายน", "ธันวาคม"
    )
    val thaiMonthsShort = arrayOf(
        "ม.ค.", "ก.พ.", "มี.ค.", "เม.ย.", "พ.ค.", "มิ.ย.",
        "ก.ค.", "ส.ค.", "ก.ย.", "ต.ค.", "พ.ย.", "ธ.ค."
    )
    val thaiDaysShort = arrayOf("อา.", "จ.", "อ.", "พ.", "พฤ.", "ศ.", "ส.")
    val weekdayHeaders = arrayOf("อา", "จ", "อ", "พ", "พฤ", "ศ", "ส")

    fun colOf(day: DayOfWeek): Int = day.value % 7

    fun title(ym: YearMonth): String = "${thaiMonths[ym.monthValue - 1]} ${ym.year + 543}"

    fun todayChip(today: LocalDate): String =
        "${thaiDaysShort[colOf(today.dayOfWeek)]} ${today.dayOfMonth} ${thaiMonthsShort[today.monthValue - 1]}"

    fun fullDate(date: LocalDate): String =
        "${thaiDaysShort[colOf(date.dayOfWeek)]} ${date.dayOfMonth} ${thaiMonthsShort[date.monthValue - 1]} ${date.year + 543}"

    fun friendlyDate(date: LocalDate, today: LocalDate): String {
        val diff = ChronoUnit.DAYS.between(today, date)
        return when (diff) {
            0L -> "วันนี้"
            1L -> "พรุ่งนี้"
            -1L -> "เมื่อวาน"
            else -> "${thaiDaysShort[colOf(date.dayOfWeek)]} ${date.dayOfMonth} ${thaiMonthsShort[date.monthValue - 1]}"
        }
    }

    fun build(ym: YearMonth, today: LocalDate): CalendarMonth {
        val offset = colOf(ym.atDay(1).dayOfWeek)
        val daysInMonth = ym.lengthOfMonth()
        val rowCount = (offset + daysInMonth + 6) / 7
        val prev = ym.minusMonths(1)
        val next = ym.plusMonths(1)
        val prevLen = prev.lengthOfMonth()
        val cells = ArrayList<CalendarCell>(rowCount * 7)
        for (i in 0 until rowCount * 7) {
            val col = i % 7
            val inMonth = i in offset until offset + daysInMonth
            val date: LocalDate = when {
                i < offset -> prev.atDay(prevLen - offset + 1 + i)
                inMonth -> ym.atDay(i - offset + 1)
                else -> next.atDay(i - offset - daysInMonth + 1)
            }
            cells.add(
                CalendarCell(
                    date = date,
                    day = date.dayOfMonth,
                    col = col,
                    inMonth = inMonth,
                    isToday = inMonth && date == today,
                    isWeekend = col == 0 || col == 6
                )
            )
        }
        return CalendarMonth(
            title = title(ym),
            todayChip = todayChip(today),
            rowCount = rowCount,
            cells = cells
        )
    }
}
