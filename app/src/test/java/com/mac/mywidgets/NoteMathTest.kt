package com.mac.mywidgets

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class NoteMathTest {

    private fun note(text: String, repeat: RepeatType, anchor: String, id: Long = 1L) =
        Note(id, text, repeat, LocalDate.parse(anchor))

    @Test
    fun onceOccursOnlyOnAnchor() {
        val n = note("ไปหาหมอ", RepeatType.ONCE, "2026-12-28")
        assertTrue(NoteMath.occursOn(n, LocalDate.parse("2026-12-28")))
        assertFalse(NoteMath.occursOn(n, LocalDate.parse("2026-12-29")))
        assertFalse(NoteMath.occursOn(n, LocalDate.parse("2026-12-27")))
        assertFalse(NoteMath.occursOn(n, LocalDate.parse("2027-12-28")))
    }

    @Test
    fun weeklyRepeatsSameWeekdayFromAnchorOnward() {
        // 2026-12-30 is a Wednesday
        val n = note("ทิ้งขยะ", RepeatType.WEEKLY, "2026-12-30")
        assertTrue(NoteMath.occursOn(n, LocalDate.parse("2026-12-30")))
        assertTrue(NoteMath.occursOn(n, LocalDate.parse("2027-01-06")))
        assertTrue(NoteMath.occursOn(n, LocalDate.parse("2027-02-03")))
        assertFalse(NoteMath.occursOn(n, LocalDate.parse("2027-01-07")))
        // weekly marks repeat in both directions (also before the anchor date)
        assertTrue(NoteMath.occursOn(n, LocalDate.parse("2026-12-23")))
    }

    @Test
    fun monthlyOnFifthOfEveryMonth() {
        val n = note("จ่ายบิล", RepeatType.MONTHLY, "2026-12-05")
        assertTrue(NoteMath.occursOn(n, LocalDate.parse("2026-12-05")))
        assertTrue(NoteMath.occursOn(n, LocalDate.parse("2027-01-05")))
        assertTrue(NoteMath.occursOn(n, LocalDate.parse("2027-02-05")))
        assertFalse(NoteMath.occursOn(n, LocalDate.parse("2027-01-06")))
        assertTrue(NoteMath.occursOn(n, LocalDate.parse("2026-11-05")))
    }

    @Test
    fun monthlyDay31ClampsToShorterMonths() {
        val n = note("ปิดรอบบัตร", RepeatType.MONTHLY, "2026-01-31")
        assertTrue(NoteMath.occursOn(n, LocalDate.parse("2026-02-28")))
        assertFalse(NoteMath.occursOn(n, LocalDate.parse("2026-02-27")))
        assertTrue(NoteMath.occursOn(n, LocalDate.parse("2026-03-31")))
        assertTrue(NoteMath.occursOn(n, LocalDate.parse("2026-04-30")))
        assertFalse(NoteMath.occursOn(n, LocalDate.parse("2026-04-29")))
        assertTrue(NoteMath.occursOn(n, LocalDate.parse("2028-02-29")))
        assertFalse(NoteMath.occursOn(n, LocalDate.parse("2028-02-28")))
        // earlier months with a 31st are marked too
        assertTrue(NoteMath.occursOn(n, LocalDate.parse("2025-12-31")))
        assertFalse(NoteMath.occursOn(n, LocalDate.parse("2025-12-30")))
    }

    @Test
    fun monthlyDay30InFebruaryUsesLastDay() {
        val n = note("โอนเงิน", RepeatType.MONTHLY, "2026-01-30")
        assertTrue(NoteMath.occursOn(n, LocalDate.parse("2026-02-28")))
        assertFalse(NoteMath.occursOn(n, LocalDate.parse("2026-02-27")))
        assertTrue(NoteMath.occursOn(n, LocalDate.parse("2026-03-30")))
    }

    @Test
    fun yearlyRepeatsSameDayAndMonth() {
        val n = note("วันเกิด", RepeatType.YEARLY, "2026-12-05")
        assertTrue(NoteMath.occursOn(n, LocalDate.parse("2026-12-05")))
        assertTrue(NoteMath.occursOn(n, LocalDate.parse("2027-12-05")))
        assertTrue(NoteMath.occursOn(n, LocalDate.parse("2030-12-05")))
        assertFalse(NoteMath.occursOn(n, LocalDate.parse("2027-06-05")))
        assertFalse(NoteMath.occursOn(n, LocalDate.parse("2027-12-06")))
        // yearly marks repeat in both directions
        assertTrue(NoteMath.occursOn(n, LocalDate.parse("2025-12-05")))
        assertFalse(NoteMath.occursOn(n, LocalDate.parse("2025-12-04")))
    }

    @Test
    fun monthlyAnchoredInFutureStillMarksEarlierMonths() {
        // Regression: a monthly mark created on 5 Feb must also mark 5 Jan (and 5 Dec ...)
        val n = note("ค่าไฟ", RepeatType.MONTHLY, "2027-02-05")
        assertTrue(NoteMath.occursOn(n, LocalDate.parse("2027-01-05")))
        assertTrue(NoteMath.occursOn(n, LocalDate.parse("2026-12-05")))
        assertTrue(NoteMath.occursOn(n, LocalDate.parse("2027-02-05")))
        assertTrue(NoteMath.occursOn(n, LocalDate.parse("2027-03-05")))
        assertFalse(NoteMath.occursOn(n, LocalDate.parse("2027-01-06")))
    }

    @Test
    fun weeklyAnchoredInFutureStillMarksEarlierWeeks() {
        // 2027-01-06 is a Wednesday; the previous Wednesday 2026-12-30 must be marked
        val n = note("ประชุมทีม", RepeatType.WEEKLY, "2027-01-06")
        assertTrue(NoteMath.occursOn(n, LocalDate.parse("2026-12-30")))
        assertTrue(NoteMath.occursOn(n, LocalDate.parse("2027-01-06")))
    }

    @Test
    fun yearlyFeb29FallsOnFeb28InNonLeapYears() {
        val n = note("ครบรอบ", RepeatType.YEARLY, "2024-02-29")
        assertTrue(NoteMath.occursOn(n, LocalDate.parse("2024-02-29")))
        assertTrue(NoteMath.occursOn(n, LocalDate.parse("2025-02-28")))
        assertFalse(NoteMath.occursOn(n, LocalDate.parse("2025-03-01")))
        assertTrue(NoteMath.occursOn(n, LocalDate.parse("2028-02-29")))
        assertFalse(NoteMath.occursOn(n, LocalDate.parse("2028-02-28")))
        // earlier non-leap years also fall on 28 Feb
        assertTrue(NoteMath.occursOn(n, LocalDate.parse("2023-02-28")))
        assertFalse(NoteMath.occursOn(n, LocalDate.parse("2023-03-01")))
    }

    @Test
    fun agendaListsOccurrencesInOrder() {
        val notes = listOf(
            note("จ่ายบิล", RepeatType.MONTHLY, "2026-12-30", id = 1),
            note("ไปหาหมอ", RepeatType.ONCE, "2026-12-31", id = 2),
            note("ประชุมทีม", RepeatType.WEEKLY, "2026-12-28", id = 3)
        )
        val agenda = NoteMath.agenda(notes, LocalDate.parse("2026-12-28"), 8)
        // 28 (weekly), 30 (monthly), 31 (once), then 4 Jan (weekly again)
        assertEquals(
            listOf("2026-12-28", "2026-12-30", "2026-12-31", "2027-01-04"),
            agenda.map { it.date.toString() }
        )
        assertEquals(listOf(3L, 1L, 2L, 3L), agenda.map { it.note.id })
    }

    @Test
    fun notesOnFiltersByDate() {
        val notes = listOf(
            note("ทุกเดือนวันที่ 5", RepeatType.MONTHLY, "2026-12-05", id = 1),
            note("ครั้งเดียว", RepeatType.ONCE, "2027-01-05", id = 2)
        )
        assertEquals(listOf(1L, 2L), NoteMath.notesOn(notes, LocalDate.parse("2027-01-05")).map { it.id })
        assertEquals(listOf(1L), NoteMath.notesOn(notes, LocalDate.parse("2027-02-05")).map { it.id })
    }

    @Test
    fun repeatLabelsInThai() {
        assertEquals("ครั้งเดียว", NoteMath.repeatLabel(RepeatType.ONCE, LocalDate.parse("2026-12-28")))
        // 2026-12-30 is a Wednesday
        assertEquals("ทุกสัปดาห์ · พ.", NoteMath.repeatLabel(RepeatType.WEEKLY, LocalDate.parse("2026-12-30")))
        assertEquals("ทุกเดือน · วันที่ 5", NoteMath.repeatLabel(RepeatType.MONTHLY, LocalDate.parse("2026-12-05")))
        assertEquals("ทุกปี · 5 ธ.ค.", NoteMath.repeatLabel(RepeatType.YEARLY, LocalDate.parse("2026-12-05")))
    }
}
