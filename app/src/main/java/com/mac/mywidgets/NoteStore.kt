package com.mac.mywidgets

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.time.LocalDate

class NoteStore(context: Context) {
    private val appContext = context.applicationContext

    fun all(): List<Note> {
        val helper = Helper(appContext)
        try {
            val out = ArrayList<Note>()
            helper.readableDatabase.query(
                TABLE, arrayOf(COL_ID, COL_TEXT, COL_REPEAT, COL_ANCHOR, COL_CREATED),
                null, null, null, null, "$COL_CREATED ASC, $COL_ID ASC"
            ).use { c ->
                while (c.moveToNext()) {
                    out.add(
                        Note(
                            id = c.getLong(0),
                            text = c.getString(1),
                            repeat = RepeatType.fromKey(c.getString(2)),
                            anchor = LocalDate.parse(c.getString(3)),
                            createdAt = c.getLong(4)
                        )
                    )
                }
            }
            return out
        } finally {
            helper.close()
        }
    }

    fun forDate(date: LocalDate): List<Note> = NoteMath.notesOn(all(), date)

    fun add(text: String, repeat: RepeatType, anchor: LocalDate): Long {
        val helper = Helper(appContext)
        try {
            val values = ContentValues().apply {
                put(COL_TEXT, text)
                put(COL_REPEAT, repeat.key)
                put(COL_ANCHOR, anchor.toString())
                put(COL_CREATED, System.currentTimeMillis())
            }
            return helper.writableDatabase.insert(TABLE, null, values)
        } finally {
            helper.close()
        }
    }

    fun update(note: Note) {
        val helper = Helper(appContext)
        try {
            val values = ContentValues().apply {
                put(COL_TEXT, note.text)
                put(COL_REPEAT, note.repeat.key)
                put(COL_ANCHOR, note.anchor.toString())
            }
            helper.writableDatabase.update(TABLE, values, "$COL_ID = ?", arrayOf(note.id.toString()))
        } finally {
            helper.close()
        }
    }

    fun delete(id: Long) {
        val helper = Helper(appContext)
        try {
            helper.writableDatabase.delete(TABLE, "$COL_ID = ?", arrayOf(id.toString()))
        } finally {
            helper.close()
        }
    }

    private class Helper(context: Context) : SQLiteOpenHelper(context, "notes.db", null, 1) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE $TABLE (" +
                    "$COL_ID INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "$COL_TEXT TEXT NOT NULL, " +
                    "$COL_REPEAT TEXT NOT NULL, " +
                    "$COL_ANCHOR TEXT NOT NULL, " +
                    "$COL_CREATED INTEGER NOT NULL)"
            )
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        }
    }

    companion object {
        private const val TABLE = "notes"
        private const val COL_ID = "_id"
        private const val COL_TEXT = "text"
        private const val COL_REPEAT = "repeat"
        private const val COL_ANCHOR = "anchor"
        private const val COL_CREATED = "created_at"
    }
}
