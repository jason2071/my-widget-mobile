package com.mac.mywidgets

import java.time.LocalDate

enum class RepeatType(val key: String) {
    ONCE("once"),
    WEEKLY("weekly"),
    MONTHLY("monthly"),
    YEARLY("yearly");

    companion object {
        fun fromKey(key: String): RepeatType = entries.firstOrNull { it.key == key } ?: ONCE
    }
}

data class Note(
    val id: Long,
    val text: String,
    val repeat: RepeatType,
    val anchor: LocalDate,
    val createdAt: Long = 0L
)

data class AgendaItem(val date: LocalDate, val note: Note)

object NoteMath {

    // Recurring marks repeat indefinitely in both directions (every month/week/year),
    // so a "ทุกเดือน วันที่ 5" mark created in February still shows on 5 January.
    fun occursOn(note: Note, date: LocalDate): Boolean {
        val anchor = note.anchor
        return when (note.repeat) {
            RepeatType.ONCE -> date == anchor
            RepeatType.WEEKLY -> date.dayOfWeek == anchor.dayOfWeek
            RepeatType.MONTHLY -> date.dayOfMonth == anchor.dayOfMonth.coerceAtMost(date.lengthOfMonth())
            RepeatType.YEARLY -> date.monthValue == anchor.monthValue &&
                date.dayOfMonth == anchor.dayOfMonth.coerceAtMost(date.lengthOfMonth())
        }
    }

    fun occursOnAny(notes: List<Note>, date: LocalDate): Boolean = notes.any { occursOn(it, date) }

    fun agenda(notes: List<Note>, from: LocalDate, days: Int): List<AgendaItem> {
        val out = ArrayList<AgendaItem>()
        for (i in 0 until days) {
            val date = from.plusDays(i.toLong())
            for (n in notes) {
                if (occursOn(n, date)) out.add(AgendaItem(date, n))
            }
        }
        return out
    }

    fun notesOn(notes: List<Note>, date: LocalDate): List<Note> =
        notes.filter { occursOn(it, date) }

    fun repeatLabel(note: Note): String = repeatLabel(note.repeat, note.anchor)

    fun repeatLabel(type: RepeatType, anchor: LocalDate): String = when (type) {
        RepeatType.ONCE -> "ครั้งเดียว"
        RepeatType.WEEKLY -> "ทุกสัปดาห์ · ${CalendarMath.thaiDaysShort[CalendarMath.colOf(anchor.dayOfWeek)]}"
        RepeatType.MONTHLY -> "ทุกเดือน · วันที่ ${anchor.dayOfMonth}"
        RepeatType.YEARLY -> "ทุกปี · ${anchor.dayOfMonth} ${CalendarMath.thaiMonthsShort[anchor.monthValue - 1]}"
    }
}
