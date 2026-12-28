package com.mac.mywidgets

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class CalendarMathTest {

    @Test
    fun december2026LayoutMatchesCalendar() {
        val ym = YearMonth.of(2026, 12)
        val today = LocalDate.of(2026, 12, 28)
        val month = CalendarMath.build(ym, today)

        assertEquals("ธันวาคม 2569", month.title)
        assertEquals("จ. 28 ธ.ค.", month.todayChip)
        assertEquals(5, month.rowCount)
        assertEquals(35, month.cells.size)

        // Dec 1, 2026 is a Tuesday -> column 2 (Sun = 0)
        val first = month.cells[2]
        assertEquals(1, first.day)
        assertEquals(2, first.col)
        assertEquals(LocalDate.of(2026, 12, 1), first.date)
        assertTrue(first.inMonth)

        // Leading days from November
        assertEquals(29, month.cells[0].day)
        assertEquals(LocalDate.of(2026, 11, 29), month.cells[0].date)
        assertFalse(month.cells[0].inMonth)
        assertEquals(30, month.cells[1].day)
        assertFalse(month.cells[1].inMonth)

        // Today cell
        val todayCell = month.cells[29]
        assertEquals(28, todayCell.day)
        assertEquals(LocalDate.of(2026, 12, 28), todayCell.date)
        assertTrue(todayCell.isToday)
        assertEquals(1, todayCell.col)
        assertFalse(todayCell.isWeekend)

        // 28th is a Monday, so 27th (column 0) is a weekend
        assertTrue(month.cells[28].isWeekend)

        // Trailing days from January 2027 (Jan 1 is a Friday, Jan 2 a Saturday)
        assertEquals(1, month.cells[33].day)
        assertEquals(LocalDate.of(2027, 1, 1), month.cells[33].date)
        assertFalse(month.cells[33].inMonth)
        assertFalse(month.cells[33].isWeekend)
        assertEquals(2, month.cells[34].day)
        assertTrue(month.cells[34].isWeekend)
    }

    @Test
    fun monthGridIsConsistentForManyYears() {
        for (year in 2024..2035) {
            for (m in 1..12) {
                val ym = YearMonth.of(year, m)
                val today = LocalDate.of(year, m, 15)
                val month = CalendarMath.build(ym, today)

                assertTrue(month.rowCount in 4..6)
                assertEquals(month.rowCount * 7, month.cells.size)
                for (i in month.cells.indices) {
                    assertEquals(i % 7, month.cells[i].col)
                }
                val inMonth = month.cells.filter { it.inMonth }
                assertEquals(ym.lengthOfMonth(), inMonth.size)
                assertEquals((1..ym.lengthOfMonth()).toList(), inMonth.map { it.day })
                assertEquals(1, month.cells.count { it.isToday })
                assertEquals(15, month.cells.first { it.isToday }.day)
                // dates are strictly sequential across the whole grid
                for (i in 1 until month.cells.size) {
                    assertEquals(
                        month.cells[i - 1].date.plusDays(1),
                        month.cells[i].date
                    )
                }
            }
        }
    }

    @Test
    fun sixWeekMonthNeedsSixRows() {
        // August 2026 starts on Saturday with 31 days -> 6 + 31 = 37 cells -> 6 rows
        val month = CalendarMath.build(YearMonth.of(2026, 8), LocalDate.of(2026, 8, 1))
        assertEquals(6, month.rowCount)
        assertEquals(42, month.cells.size)
        val first = month.cells[6]
        assertEquals(1, first.day)
        assertEquals(6, first.col)
    }

    @Test
    fun cellDatesCarryAcrossMonthAndYearBoundaries() {
        // January 2027 starts on a Friday (col 5) -> 6 leading cells from Dec 2026, then 6 trailing from Feb 2027
        val month = CalendarMath.build(YearMonth.of(2027, 1), LocalDate.of(2026, 12, 28))
        assertEquals(6, month.rowCount)
        assertEquals(42, month.cells.size)
        assertEquals(LocalDate.of(2026, 12, 27), month.cells[0].date)
        assertEquals(LocalDate.of(2027, 1, 1), month.cells[5].date)
        assertEquals(LocalDate.of(2027, 1, 31), month.cells[35].date)
        assertEquals(LocalDate.of(2027, 2, 1), month.cells[36].date)
        assertEquals(LocalDate.of(2027, 2, 6), month.cells[41].date)
        // A "today" in another month is never highlighted
        assertFalse(month.cells.any { it.isToday })
    }

    @Test
    fun fullDateAndFriendlyDateUseBuddhistYear() {
        val today = LocalDate.of(2026, 12, 28)
        assertEquals("จ. 28 ธ.ค. 2569", CalendarMath.fullDate(today))
        assertEquals("ธันวาคม 2569", CalendarMath.title(YearMonth.of(2026, 12)))
        assertEquals("มกราคม 2570", CalendarMath.title(YearMonth.of(2027, 1)))
        assertEquals("วันนี้", CalendarMath.friendlyDate(today, today))
        assertEquals("พรุ่งนี้", CalendarMath.friendlyDate(today.plusDays(1), today))
        assertEquals("เมื่อวาน", CalendarMath.friendlyDate(today.minusDays(1), today))
        assertEquals("อ. 29 ธ.ค.", CalendarMath.friendlyDate(LocalDate.of(2026, 12, 29), today.minusDays(10)))
    }

    @Test
    fun wmoMapping() {
        assertEquals(WeatherKind.CLEAR, Wmo.kind(0))
        assertEquals(WeatherKind.PARTLY, Wmo.kind(2))
        assertEquals(WeatherKind.CLOUDY, Wmo.kind(3))
        assertEquals(WeatherKind.FOG, Wmo.kind(45))
        assertEquals(WeatherKind.DRIZZLE, Wmo.kind(53))
        assertEquals(WeatherKind.RAIN, Wmo.kind(65))
        assertEquals(WeatherKind.RAIN, Wmo.kind(81))
        assertEquals(WeatherKind.SNOW, Wmo.kind(75))
        assertEquals(WeatherKind.STORM, Wmo.kind(95))
        assertEquals(WeatherKind.CLOUDY, Wmo.kind(123))

        assertEquals("แจ่มใส", Wmo.desc(0))
        assertEquals("ฝนตกหนัก", Wmo.desc(65))
        assertEquals("พายุฟ้าคะนอง", Wmo.desc(95))
    }
}
