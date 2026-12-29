package com.mac.mywidgets

import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView
import android.widget.TextView
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs

class CalendarActivity : Activity() {

    private enum class SheetMode { DETAIL, ADD, EDIT }

    private data class Occurrence(val date: LocalDate, val note: Note)

    private class CellBinding(
        val view: LinearLayout,
        val number: TextView,
        val dot: View,
        val cell: CalendarCell,
        var hasMark: Boolean,
        val hasHoliday: Boolean
    )

    private var shownMonth: YearMonth = YearMonth.now()
    private var selectedDate: LocalDate = LocalDate.now()
    private var openSheetOnResume = false
    private var allNotes: List<Note> = emptyList()
    private val cellBindings = HashMap<LocalDate, CellBinding>()

    private lateinit var calendarCard: SwipeCardLayout
    private lateinit var monthTitle: TextView
    private lateinit var gridContainer: LinearLayout
    private lateinit var monthList: ListView
    private lateinit var monthAdapter: MonthListAdapter

    private var bgToday: GradientDrawable? = null
    private var bgTodaySelected: GradientDrawable? = null
    private var bgSelected: GradientDrawable? = null
    private var bgMarked: GradientDrawable? = null

    private var sheetDialog: SheetDialog? = null
    private var sheetDate: LocalDate = LocalDate.now()
    private var sheetMode: SheetMode = SheetMode.ADD
    private var sheetEditing: Note? = null
    private var sheetRepeat: RepeatType = RepeatType.ONCE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyIntent(intent)
        buildUi()
        refreshAll()
        if (openSheetOnResume) {
            openSheetOnResume = false
            window.decorView.post { openSheetForDate(selectedDate) }
        }
    }

    override fun onResume() {
        super.onResume()
        MonthCalendarWidget.requestUpdate(this)
        ClockWeatherWidget.requestUpdate(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        dismissSheet()
        applyIntent(intent)
        refreshAll()
        if (openSheetOnResume) {
            openSheetOnResume = false
            window.decorView.post { openSheetForDate(selectedDate) }
        }
    }

    private fun applyIntent(intent: Intent?) {
        if (intent == null) return
        val data = intent.data
        val dateStr = intent.getStringExtra(EXTRA_DATE)
            ?: data?.lastPathSegment?.takeIf { data.path?.contains("date") == true }
        val date = dateStr?.let {
            try {
                LocalDate.parse(it)
            } catch (e: Exception) {
                null
            }
        }
        if (date != null) {
            selectedDate = date
            shownMonth = YearMonth.from(date)
            openSheetOnResume = intent.getBooleanExtra(EXTRA_OPEN_SHEET, false)
        } else {
            val ym = intent.getStringExtra(EXTRA_MONTH)?.let {
                try {
                    YearMonth.parse(it)
                } catch (e: Exception) {
                    null
                }
            }
            if (ym != null) {
                shownMonth = ym
                val today = LocalDate.now()
                selectedDate = if (YearMonth.from(today) == ym) today else ym.atDay(1)
            } else {
                selectedDate = LocalDate.now()
                shownMonth = YearMonth.now()
            }
            openSheetOnResume = false
        }
    }

    // ---------- Layout: big calendar on top + recycled notes list below ----------

    private fun buildUi() {
        bgToday = ovalBg(intArrayOf(0xFFFFD07A.toInt(), 0xFFF2A03F.toInt()))
        bgTodaySelected = ovalBg(intArrayOf(0xFFFFD07A.toInt(), 0xFFF2A03F.toInt()), AppColors.purple, 2.2f)
        bgSelected = ovalBg(intArrayOf(AppColors.purpleSoft), AppColors.purple, 2f)
        bgMarked = ovalBg(intArrayOf(AppColors.purpleSoft), AppColors.purpleStroke, 1f)

        val wrapper = FrameLayout(this).apply { setBackgroundColor(AppColors.bg) }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(AppColors.bg)
            setPadding(dp(12f), dp(6f), dp(12f), dp(10f))
        }
        wrapper.addView(
            root,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )
        setContentView(wrapper)
        applySystemBarsPadding(wrapper)

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        topBar.addView(TextView(this).apply {
            text = "‹"
            textSize = 28f
            setTextColor(AppColors.text)
            gravity = Gravity.CENTER
            includeFontPadding = false
            isClickable = true
            contentDescription = "กลับ"
            layoutParams = LinearLayout.LayoutParams(dp(40f), dp(40f))
            setOnClickListener { finish() }
        })
        topBar.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        topBar.addView(secondaryPill("วันนี้", 13f) { goToday() })
        root.addView(topBar)

        calendarCard = SwipeCardLayout(this) { direction -> shiftMonth(direction.toLong()) }.apply {
            id = R.id.calendar_card
            orientation = LinearLayout.VERTICAL
            background = roundBg(AppColors.card, 26f, AppColors.cardStroke, 1f)
            elevation = dpf(2f)
            setPadding(dp(8f), dp(8f), dp(8f), dp(8f))
        }
        root.addView(
            calendarCard,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = dp(8f) }
        )

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(navButton("‹") { shiftMonth(-1) })
        monthTitle = textView("", 21f, AppColors.text, "sans-serif-medium", true).apply {
            gravity = Gravity.CENTER
        }
        header.addView(monthTitle, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(navButton("›") { shiftMonth(1) })
        calendarCard.addView(header)

        val weekdays = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(6f), 0, dp(2f))
        }
        for (c in 0 until 7) {
            val color = if (c == 0 || c == 6) AppColors.weekend else AppColors.textTertiary
            weekdays.addView(
                textView(CalendarMath.weekdayHeaders[c], 11f, color, "sans-serif-medium").apply { gravity = Gravity.CENTER },
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            )
        }
        calendarCard.addView(weekdays)

        gridContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        calendarCard.addView(gridContainer)

        // Recycled list below the calendar: holidays section + notes section
        monthAdapter = MonthListAdapter(this)
        monthList = ListView(this).apply {
            id = R.id.month_notes_list
            adapter = monthAdapter
            divider = null
            clipToPadding = false
            setPadding(0, 0, 0, dp(6f))
            itemsCanFocus = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        }
        monthList.setOnItemClickListener { _, _, position, _ ->
            when (val row = monthAdapter.getItem(position)) {
                is MonthRow.HolidayRow -> openSheetForDate(row.group.start)
                is MonthRow.NoteRow -> showDaySheet(row.item.date, SheetMode.DETAIL)
                else -> {}
            }
        }
        root.addView(
            monthList,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0).apply { weight = 1f }
        )
    }

    private fun navButton(label: String, onClick: () -> Unit): TextView = TextView(this).apply {
        text = label
        textSize = 22f
        setTextColor(AppColors.text)
        gravity = Gravity.CENTER
        includeFontPadding = false
        isClickable = true
        isFocusable = true
        background = roundBg(AppColors.field, 14f, AppColors.fieldStroke, 1f)
        layoutParams = LinearLayout.LayoutParams(dp(40f), dp(40f))
        setOnClickListener { onClick() }
    }

    // ---------- State / rendering ----------

    private fun goToday() {
        val today = LocalDate.now()
        shownMonth = YearMonth.now()
        selectedDate = today
        refreshAll()
    }

    private fun shiftMonth(delta: Long) {
        shownMonth = shownMonth.plusMonths(delta)
        refreshAll()
        playMonthEnterAnimation(delta)
    }

    private fun playMonthEnterAnimation(delta: Long) {
        val w = calendarCard.width
        if (w <= 0) return
        calendarCard.animate().cancel()
        calendarCard.translationX = delta * w * 0.28f
        calendarCard.alpha = 0.35f
        calendarCard.animate()
            .translationX(0f)
            .alpha(1f)
            .setDuration(170)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    /** Full rebuild: month changed (or first load). */
    private fun refreshAll() {
        monthTitle.text = CalendarMath.title(shownMonth)
        allNotes = NoteStore(this).all()
        buildGrid(allNotes)
        refreshMonthList(allNotes)
    }

    /** Notes changed inside the same month: update only what changed, keep all views. */
    private fun refreshData() {
        allNotes = NoteStore(this).all()
        val notes = allNotes
        for (binding in cellBindings.values) {
            val has = NoteMath.occursOnAny(notes, binding.cell.date)
            if (has != binding.hasMark) {
                binding.hasMark = has
                styleCell(binding)
            }
        }
        refreshMonthList(notes)
    }

    private fun buildGrid(notes: List<Note>) {
        gridContainer.removeAllViews()
        cellBindings.clear()
        val month = CalendarMath.build(shownMonth, LocalDate.now())
        val holidays = HolidayRepository.all(this)
        for (r in 0 until month.rowCount) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (c in 0 until 7) {
                row.addView(buildDayCell(month.cells[r * 7 + c], notes, holidays))
            }
            gridContainer.addView(
                row,
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(68f))
            )
        }
    }

    private fun buildDayCell(
        cell: CalendarCell,
        notes: List<Note>,
        holidays: Map<LocalDate, Holiday>
    ): View {
        val cellView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            isClickable = true
            tag = cell.date
            contentDescription = "วันที่ ${cell.day}"
            setOnClickListener { onDayTapped(cell.date) }
        }
        val circle = dp(40f)
        val number = TextView(this).apply {
            text = cell.day.toString()
            textSize = 17.5f
            gravity = Gravity.CENTER
            includeFontPadding = false
            layoutParams = LinearLayout.LayoutParams(circle, circle)
        }
        val dot = View(this).apply {
            background = ovalBg(intArrayOf(AppColors.purple))
            layoutParams = LinearLayout.LayoutParams(dp(6f), dp(6f)).apply { topMargin = dp(2f) }
        }
        cellView.addView(number)
        cellView.addView(dot)
        val binding = CellBinding(
            cellView, number, dot, cell,
            hasMark = NoteMath.occursOnAny(notes, cell.date),
            hasHoliday = cell.inMonth && holidays.containsKey(cell.date)
        )
        cellBindings[cell.date] = binding
        styleCell(binding)
        return cellView
    }

    private fun styleCell(binding: CellBinding) {
        val cell = binding.cell
        val isToday = cell.isToday
        val isSelected = cell.date == selectedDate
        val hasMark = binding.hasMark
        binding.number.setTextColor(
            when {
                isToday -> AppColors.accentText
                !cell.inMonth -> Color.argb(0x55, 0x16, 0x20, 0x3A)
                binding.hasHoliday -> AppColors.holidayText
                cell.isWeekend -> AppColors.weekend
                else -> AppColors.text
            }
        )
        binding.number.typeface = Typeface.create(
            "sans-serif-medium",
            if (isToday || isSelected || hasMark || binding.hasHoliday) Typeface.BOLD else Typeface.NORMAL
        )
        binding.number.background = when {
            isToday && isSelected -> bgTodaySelected
            isToday -> bgToday
            isSelected -> bgSelected
            hasMark -> bgMarked
            else -> null
        }
        binding.dot.visibility = if (hasMark) View.VISIBLE else View.INVISIBLE
    }

    private fun styleCellFor(date: LocalDate) {
        cellBindings[date]?.let { styleCell(it) }
    }

    private fun refreshMonthList(notes: List<Note>) {
        val month = CalendarMath.build(shownMonth, LocalDate.now())
        val occurrences = ArrayList<Occurrence>()
        for (cell in month.cells) {
            if (!cell.inMonth) continue
            for (n in notes) {
                if (NoteMath.occursOn(n, cell.date)) occurrences.add(Occurrence(cell.date, n))
            }
        }
        val holidays = HolidayRepository.groupsInMonth(this, shownMonth)
        val rows = ArrayList<MonthRow>()
        // Notes first (hidden entirely when the month has none), then important days
        if (occurrences.isNotEmpty()) {
            rows.add(MonthRow.Header("บันทึกในเดือนนี้ (${occurrences.size})"))
            for (o in occurrences) rows.add(MonthRow.NoteRow(o))
        }
        if (holidays.isNotEmpty()) {
            rows.add(MonthRow.Header("วันสำคัญในเดือนนี้ (${holidays.size})"))
            for (g in holidays) rows.add(MonthRow.HolidayRow(g))
        }
        monthAdapter.setRows(rows)
    }

    private fun onDayTapped(date: LocalDate) {
        openSheetForDate(date)
    }

    private fun openSheetForDate(date: LocalDate) {
        val hasNotes = NoteMath.notesOn(allNotes, date).isNotEmpty()
        val isHoliday = HolidayRepository.on(this, date) != null
        showDaySheet(date, if (hasNotes || isHoliday) SheetMode.DETAIL else SheetMode.ADD)
    }

    // ---------- Day sheet: DETAIL (read-only) / ADD / EDIT ----------

    private fun sheetDayNotes(): List<Note> = NoteMath.notesOn(allNotes, sheetDate)

    private fun sheetUsesList(): Boolean =
        sheetMode == SheetMode.DETAIL && sheetDayNotes().size > DETAIL_CARD_LIMIT

    private fun showDaySheet(date: LocalDate, mode: SheetMode) {
        sheetDate = date
        sheetMode = mode
        sheetEditing = null
        sheetRepeat = RepeatType.ONCE

        val oldSelected = selectedDate
        if (YearMonth.from(date) != shownMonth) {
            shownMonth = YearMonth.from(date)
            selectedDate = date
            refreshAll()
        } else if (oldSelected != date) {
            selectedDate = date
            styleCellFor(oldSelected)
            styleCellFor(date)
        }

        sheetDialog?.dismiss()
        val dialog = SheetDialog(this)
        dialog.onBack = { handleSheetBack() }
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(buildSheetContent())
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            attributes = attributes.apply { dimAmount = 0.35f }
        }
        dialog.setOnDismissListener { if (sheetDialog === dialog) sheetDialog = null }
        dialog.show()
        applySheetWindowSize(dialog)
        sheetDialog = dialog
    }

    private fun applySheetWindowSize(dialog: SheetDialog) {
        val height = if (sheetUsesList()) {
            (resources.displayMetrics.heightPixels * 0.78f).toInt()
        } else {
            WindowManager.LayoutParams.WRAP_CONTENT
        }
        dialog.window?.setLayout(WindowManager.LayoutParams.MATCH_PARENT, height)
    }

    private fun rebuildSheet() {
        val dialog = sheetDialog ?: return
        dialog.setContentView(buildSheetContent())
        applySheetWindowSize(dialog)
    }

    private fun dismissSheet() {
        sheetDialog?.dismiss()
        sheetDialog = null
    }

    private fun handleSheetBack() {
        if (sheetMode == SheetMode.DETAIL) {
            dismissSheet()
            return
        }
        sheetEditing = null
        sheetRepeat = RepeatType.ONCE
        if (sheetDayNotes().isNotEmpty() || HolidayRepository.on(this, sheetDate) != null) {
            sheetMode = SheetMode.DETAIL
            rebuildSheet()
        } else {
            dismissSheet()
        }
    }

    private fun buildSheetContent(): View {
        val notes = if (sheetMode == SheetMode.DETAIL) sheetDayNotes() else emptyList()
        val listMode = sheetMode == SheetMode.DETAIL && notes.size > DETAIL_CARD_LIMIT

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadii = floatArrayOf(
                    dp(26f).toFloat(), dp(26f).toFloat(), dp(26f).toFloat(), dp(26f).toFloat(),
                    0f, 0f, 0f, 0f
                )
                setColor(AppColors.card)
                setStroke(dp(1f).coerceAtLeast(1), AppColors.cardStroke)
            }
            setPadding(dp(20f), dp(10f), dp(20f), dp(20f))
            isClickable = true
        }
        root.addView(View(this).apply {
            background = roundBg(AppColors.handle, 2f)
            layoutParams = LinearLayout.LayoutParams(dp(40f), dp(4f)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(12f)
            }
        })

        if (listMode) {
            // Many notes on this day: recycled list with a bounded height
            addDetailHeader(root)
            addHolidayDetailCard(root)
            val list = ListView(this).apply {
                id = R.id.detail_notes_list
                divider = null
                clipToPadding = false
                setPadding(0, dp(8f), 0, 0)
                itemsCanFocus = false
                overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
                adapter = DetailNotesAdapter(
                    this@CalendarActivity,
                    { editFromDetail(it) },
                    { confirmDeleteInDetail(it) }
                ).also { it.setItems(notes) }
            }
            root.addView(list, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0).apply { weight = 1f })
            root.addView(primaryPill("เพิ่มบันทึก") {
                sheetEditing = null
                sheetRepeat = RepeatType.ONCE
                sheetMode = SheetMode.ADD
                rebuildSheet()
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = dp(12f) })
            root.layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
            return root
        }

        when (sheetMode) {
            SheetMode.DETAIL -> buildDetailCardsInto(root, notes)
            SheetMode.ADD, SheetMode.EDIT -> buildFormInto(root)
        }
        return ScrollView(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
            addView(
                root,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
        }
    }

    private fun closeButton(): TextView = TextView(this).apply {
        text = "✕"
        textSize = 15f
        setTextColor(AppColors.textSecondary)
        gravity = Gravity.CENTER
        includeFontPadding = false
        isClickable = true
        contentDescription = "ปิด"
        background = roundBg(AppColors.field, 12f, AppColors.fieldStroke, 1f)
        setPadding(dp(13f), dp(9f), dp(13f), dp(9f))
        setOnClickListener { dismissSheet() }
    }

    private fun addDetailHeader(root: LinearLayout) {
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(textView(CalendarMath.fullDate(sheetDate), 17f, AppColors.text, "sans-serif-medium", true).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        header.addView(closeButton())
        root.addView(header)
    }

    /** Read-only holiday card shown in the day detail (holiday theme colours, no edit/delete buttons). */
    private fun addHolidayDetailCard(root: LinearLayout) {
        val holiday = HolidayRepository.on(this, sheetDate) ?: return
        val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
        val match = ViewGroup.LayoutParams.MATCH_PARENT
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundBg(AppColors.holidayBg, 16f, AppColors.holidayStroke, 1f)
            setPadding(dp(14f), dp(12f), dp(12f), dp(10f))
            layoutParams = LinearLayout.LayoutParams(match, wrap).apply { topMargin = dp(10f) }
        }
        card.addView(textView(holiday.name, 15.5f, AppColors.text).apply {
            setLineSpacing(dp(2f).toFloat(), 1f)
        })
        val label = if (holiday.isReligious) "วันสำคัญทางศาสนา" else "วันหยุด"
        card.addView(
            textView(label, 11.5f, AppColors.holidayText, "sans-serif-medium").apply {
                setPadding(0, dp(6f), 0, 0)
            }
        )
        root.addView(card)
    }

    private fun addHolidayBanner(root: LinearLayout) {
        val holiday = HolidayRepository.on(this, sheetDate) ?: return
        val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
        val banner = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundBg(AppColors.holidayBg, 12f, AppColors.holidayStroke, 1f)
            setPadding(dp(12f), dp(8f), dp(10f), dp(8f))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, wrap).apply {
                topMargin = dp(10f)
            }
        }
        banner.addView(
            textView(holiday.name, 13.5f, AppColors.holidayText, "sans-serif-medium", true).apply {
                layoutParams = LinearLayout.LayoutParams(0, wrap, 1f)
            }
        )
        banner.addView(
            textView(
                if (holiday.isReligious) "ศาสนา" else "วันหยุด",
                10.5f, AppColors.holidayText, "sans-serif-medium"
            ).apply {
                background = roundBg(0xFFFFFFFF.toInt(), 8f, AppColors.holidayStroke, 1f)
                setPadding(dp(7f), dp(3f), dp(7f), dp(3f))
                gravity = Gravity.CENTER
                includeFontPadding = false
            }
        )
        root.addView(banner)
    }

    private fun buildDetailCardsInto(root: LinearLayout, notes: List<Note>) {
        val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
        val match = ViewGroup.LayoutParams.MATCH_PARENT
        addDetailHeader(root)
        addHolidayDetailCard(root)

        // Few notes: simple read-only cards (only this day's notes)
        for (note in notes) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = roundBg(AppColors.field, 16f, AppColors.fieldStroke, 1f)
                setPadding(dp(14f), dp(12f), dp(12f), dp(6f))
                layoutParams = LinearLayout.LayoutParams(match, wrap).apply { topMargin = dp(10f) }
            }
            card.addView(textView(note.text, 15.5f, AppColors.text).apply {
                setLineSpacing(dp(2f).toFloat(), 1f)
            })
            val actions = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(4f), 0, 0)
            }
            actions.addView(textView(NoteMath.repeatLabel(note), 11.5f, AppColors.purple, "sans-serif-medium").apply {
                layoutParams = LinearLayout.LayoutParams(0, wrap, 1f)
            })
            actions.addView(smallTextButton("แก้ไข", AppColors.purple, 12.5f) { editFromDetail(note) })
            actions.addView(smallTextButton("ลบ", AppColors.danger, 12.5f) { confirmDeleteInDetail(note) })
            card.addView(actions)
            root.addView(card)
        }

        root.addView(primaryPill("เพิ่มบันทึก") {
            sheetEditing = null
            sheetRepeat = RepeatType.ONCE
            sheetMode = SheetMode.ADD
            rebuildSheet()
        }, LinearLayout.LayoutParams(match, wrap).apply { topMargin = dp(14f) })
    }

    private fun buildFormInto(root: LinearLayout) {
        val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
        val match = ViewGroup.LayoutParams.MATCH_PARENT
        val editing = sheetMode == SheetMode.EDIT
        val anchor = sheetEditing?.anchor ?: sheetDate

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(TextView(this).apply {
            text = "‹"
            textSize = 22f
            setTextColor(AppColors.text)
            gravity = Gravity.CENTER
            includeFontPadding = false
            isClickable = true
            contentDescription = "กลับ"
            setPadding(dp(2f), dp(4f), dp(10f), dp(4f))
            setOnClickListener { handleSheetBack() }
        })
        header.addView(
            textView(if (editing) "แก้ไขบันทึก" else "เพิ่มบันทึก", 17f, AppColors.text, "sans-serif-medium", true).apply {
                layoutParams = LinearLayout.LayoutParams(0, wrap, 1f)
            }
        )
        header.addView(closeButton())
        root.addView(header)
        root.addView(textView(CalendarMath.fullDate(sheetDate), 12f, AppColors.textTertiary).apply {
            setPadding(dp(2f), dp(6f), 0, 0)
        })
        addHolidayBanner(root)

        val input = EditText(this).apply {
            hint = "เพิ่มบันทึก..."
            setHintTextColor(AppColors.textTertiary)
            setTextColor(AppColors.text)
            textSize = 14.5f
            minLines = 2
            maxLines = 5
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            gravity = Gravity.TOP or Gravity.START
            background = roundBg(AppColors.field, 14f, AppColors.fieldStroke, 1f)
            setPadding(dp(14f), dp(12f), dp(14f), dp(12f))
            includeFontPadding = false
        }
        sheetEditing?.let {
            input.setText(it.text)
            input.setSelection(it.text.length)
        }
        root.addView(input, LinearLayout.LayoutParams(match, wrap).apply { topMargin = dp(12f) })

        val repeatTypes = listOf(
            RepeatType.ONCE to "ครั้งเดียว",
            RepeatType.WEEKLY to "ทุกสัปดาห์",
            RepeatType.MONTHLY to "ทุกเดือน",
            RepeatType.YEARLY to "ทุกปี"
        )
        val chipViews = LinkedHashMap<RepeatType, TextView>()
        val hintView = textView(repeatHint(sheetRepeat, anchor), 12f, AppColors.purple, "sans-serif-medium").apply {
            setPadding(dp(2f), dp(8f), 0, 0)
        }
        val chipsRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for ((i, pair) in repeatTypes.withIndex()) {
            val type = pair.first
            val chipView = chip(pair.second, sheetRepeat == type) {
                sheetRepeat = type
                for ((t, v) in chipViews) styleChip(v, t == sheetRepeat)
                hintView.text = repeatHint(sheetRepeat, anchor)
            }
            chipView.textSize = 12.5f
            chipView.setPadding(dp(4f), dp(10f), dp(4f), dp(10f))
            chipViews[type] = chipView
            chipsRow.addView(
                chipView,
                LinearLayout.LayoutParams(0, wrap, 1f).apply { if (i > 0) marginStart = dp(5f) }
            )
        }
        root.addView(chipsRow, LinearLayout.LayoutParams(match, wrap).apply { topMargin = dp(12f) })
        root.addView(hintView)

        root.addView(primaryPill(if (editing) "อัปเดต" else "บันทึก") {
            saveSheetNote(input.text.toString(), anchor)
        }, LinearLayout.LayoutParams(match, wrap).apply { topMargin = dp(12f) })
    }

    private fun repeatHint(type: RepeatType, anchor: LocalDate): String = when (type) {
        RepeatType.ONCE -> "เฉพาะวันนี้"
        else -> NoteMath.repeatLabel(type, anchor)
    }

    private fun editFromDetail(note: Note) {
        sheetEditing = note
        sheetRepeat = note.repeat
        sheetMode = SheetMode.EDIT
        rebuildSheet()
    }

    private fun saveSheetNote(rawText: String, anchor: LocalDate) {
        val text = rawText.trim()
        if (text.isEmpty()) {
            toast("พิมพ์ข้อความก่อน")
            return
        }
        val store = NoteStore(this)
        val editing = sheetEditing
        if (editing == null) {
            store.add(text, sheetRepeat, anchor)
        } else {
            store.update(editing.copy(text = text, repeat = sheetRepeat))
        }
        MonthCalendarWidget.requestUpdate(this)
        sheetEditing = null
        sheetRepeat = RepeatType.ONCE
        sheetMode = SheetMode.DETAIL
        refreshData()
        rebuildSheet()
        toast("บันทึกแล้ว")
    }

    private fun confirmDeleteInDetail(note: Note) {
        AlertDialog.Builder(this)
            .setTitle("ลบมาร์คนี้?")
            .setMessage(note.text)
            .setPositiveButton("ลบ") { _, _ ->
                NoteStore(this).delete(note.id)
                MonthCalendarWidget.requestUpdate(this)
                refreshData()
                if (sheetDayNotes().isEmpty()) {
                    dismissSheet()
                } else {
                    if (sheetEditing?.id == note.id) sheetEditing = null
                    rebuildSheet()
                }
                toast("ลบแล้ว")
            }
            .setNegativeButton("ยกเลิก", null)
            .show()
    }

    private fun ovalBg(colors: IntArray, strokeColor: Int = 0, strokeDp: Float = 0f): GradientDrawable =
        GradientDrawable(GradientDrawable.Orientation.TL_BR, if (colors.size == 1) intArrayOf(colors[0], colors[0]) else colors).apply {
            shape = GradientDrawable.OVAL
            if (strokeColor != 0 && strokeDp > 0f) setStroke(dp(strokeDp).coerceAtLeast(1), strokeColor)
        }

    /**
     * Calendar card that turns horizontal swipes into month changes without stealing taps:
     * finger left -> right = previous month, finger right -> left = next month.
     */
    private class SwipeCardLayout(
        context: Context,
        private val onSwipe: (Int) -> Unit
    ) : LinearLayout(context) {
        private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
        private val minSwipe = 56f * context.resources.displayMetrics.density
        private var downX = 0f
        private var downY = 0f
        private var dragging = false

        override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.x
                    downY = ev.y
                    dragging = false
                    return false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.x - downX
                    val dy = ev.y - downY
                    if (!dragging && abs(dx) > touchSlop && abs(dx) > abs(dy) * 1.5f) {
                        dragging = true
                        return true
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> dragging = false
            }
            return false
        }

        override fun onTouchEvent(ev: MotionEvent): Boolean {
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.x
                    downY = ev.y
                    return true
                }
                MotionEvent.ACTION_MOVE -> return true
                MotionEvent.ACTION_UP -> {
                    val dx = ev.x - downX
                    val dy = ev.y - downY
                    if (abs(dx) >= minSwipe && abs(dx) > abs(dy) * 1.4f) {
                        onSwipe(if (dx > 0) -1 else 1)
                    }
                    dragging = false
                    return true
                }
                MotionEvent.ACTION_CANCEL -> {
                    dragging = false
                    return true
                }
            }
            return super.onTouchEvent(ev)
        }
    }

    private class SheetDialog(context: Context) : Dialog(context) {
        var onBack: (() -> Unit)? = null

        @Deprecated("Deprecated in Java")
        override fun onBackPressed() {
            val handler = onBack
            if (handler != null) handler.invoke() else super.onBackPressed()
        }
    }

    // ---------- Recycled list adapters ----------

    private sealed class MonthRow {
        data class Header(val text: String) : MonthRow()
        data class HolidayRow(val group: HolidayGroup) : MonthRow()
        data class NoteRow(val item: Occurrence) : MonthRow()
        data class Hint(val text: String) : MonthRow()
    }

    private class MonthListAdapter(private val ctx: Context) : BaseAdapter() {
        private var rows: List<MonthRow> = emptyList()

        fun setRows(newRows: List<MonthRow>) {
            rows = newRows
            notifyDataSetChanged()
        }

        override fun getCount(): Int = rows.size
        override fun getItem(position: Int): MonthRow = rows[position]
        override fun getItemId(position: Int): Long = position.toLong()
        override fun getViewTypeCount(): Int = 4
        override fun getItemViewType(position: Int): Int = when (rows[position]) {
            is MonthRow.Header -> 0
            is MonthRow.HolidayRow -> 1
            is MonthRow.NoteRow -> 2
            is MonthRow.Hint -> 3
        }

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            return when (val row = rows[position]) {
                is MonthRow.Header -> headerView(convertView, row.text)
                is MonthRow.Hint -> hintView(convertView, row.text)
                is MonthRow.HolidayRow -> holidayView(convertView, row.group)
                is MonthRow.NoteRow -> noteView(convertView, row.item)
            }
        }

        private fun headerView(convertView: View?, text: String): View {
            val tv = (convertView as? TextView) ?: ctx.textView(
                "", 13.5f, AppColors.textSecondary, "sans-serif-medium"
            ).apply {
                setPadding(ctx.dp(4f), ctx.dp(12f), 0, ctx.dp(8f))
                layoutParams = AbsListView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
            tv.text = text
            return tv
        }

        private fun hintView(convertView: View?, text: String): View {
            val tv = (convertView as? TextView) ?: ctx.textView("", 13f, AppColors.textSecondary).apply {
                setPadding(ctx.dp(4f), ctx.dp(2f), ctx.dp(4f), ctx.dp(6f))
                layoutParams = AbsListView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
            tv.text = text
            return tv
        }

        private fun noteView(convertView: View?, item: Occurrence): View {
            val wrapper: FrameLayout
            val holder: MonthVH
            if (convertView == null) {
                wrapper = FrameLayout(ctx).apply {
                    setPadding(0, 0, 0, ctx.dp(8f))
                    layoutParams = AbsListView.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                }
                val card = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = ctx.roundBg(AppColors.card, 18f, AppColors.cardStroke, 1f)
                    setPadding(ctx.dp(12f), ctx.dp(10f), ctx.dp(12f), ctx.dp(10f))
                }
                val dayCol = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                }
                val dayNum = ctx.textView("", 17f, AppColors.text, "sans-serif-medium", true)
                val dayMon = ctx.textView("", 10.5f, AppColors.textTertiary, "sans-serif-medium").apply {
                    setPadding(0, ctx.dp(2f), 0, 0)
                }
                dayCol.addView(dayNum)
                dayCol.addView(dayMon)
                card.addView(dayCol, LinearLayout.LayoutParams(ctx.dp(46f), ViewGroup.LayoutParams.WRAP_CONTENT))
                val textCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
                val text = ctx.textView("", 15f, AppColors.text)
                val repeat = ctx.textView("", 11.5f, AppColors.purple, "sans-serif-medium").apply {
                    setPadding(0, ctx.dp(4f), 0, 0)
                }
                textCol.addView(text)
                textCol.addView(repeat)
                card.addView(
                    textCol,
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginStart = ctx.dp(8f)
                    }
                )
                card.addView(ctx.textView("›", 18f, AppColors.textTertiary).apply {
                    setPadding(ctx.dp(6f), 0, ctx.dp(2f), 0)
                })
                wrapper.addView(
                    card,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                )
                holder = MonthVH(dayNum, dayMon, text, repeat)
                wrapper.tag = holder
            } else {
                wrapper = convertView as FrameLayout
                holder = wrapper.tag as MonthVH
            }
            holder.dayNum.text = item.date.dayOfMonth.toString()
            holder.dayMon.text = CalendarMath.thaiMonthsShort[item.date.monthValue - 1]
            holder.text.text = item.note.text
            holder.repeat.text = NoteMath.repeatLabel(item.note)
            return wrapper
        }

        private fun holidayView(convertView: View?, group: HolidayGroup): View {
            val wrapper: FrameLayout
            val holder: HolidayVH
            if (convertView == null) {
                wrapper = FrameLayout(ctx).apply {
                    setPadding(0, 0, 0, ctx.dp(8f))
                    layoutParams = AbsListView.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                }
                val card = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    // white card with the holiday-colour outline
                    background = ctx.roundBg(AppColors.card, 18f, AppColors.holidayStroke, 1f)
                    setPadding(ctx.dp(12f), ctx.dp(10f), ctx.dp(10f), ctx.dp(10f))
                }
                val dayCol = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                }
                val range = ctx.textView("", 16f, AppColors.holidayText, "sans-serif-medium", true)
                val month = ctx.textView("", 10.5f, AppColors.textTertiary, "sans-serif-medium").apply {
                    setPadding(0, ctx.dp(2f), 0, 0)
                }
                dayCol.addView(range)
                dayCol.addView(month)
                card.addView(dayCol, LinearLayout.LayoutParams(ctx.dp(52f), ViewGroup.LayoutParams.WRAP_CONTENT))
                val name = ctx.textView("", 15f, AppColors.text)
                card.addView(
                    name,
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginStart = ctx.dp(4f)
                    }
                )
                val tag = TextView(ctx).apply {
                    textSize = 10.5f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(AppColors.holidayText)
                    background = ctx.roundBg(AppColors.holidayBg, 9f, AppColors.holidayStroke, 1f)
                    setPadding(ctx.dp(8f), ctx.dp(4f), ctx.dp(8f), ctx.dp(4f))
                    includeFontPadding = false
                    gravity = Gravity.CENTER
                }
                card.addView(
                    tag,
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                        .apply { marginStart = ctx.dp(6f) }
                )
                wrapper.addView(
                    card,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                )
                holder = HolidayVH(range, month, name, tag)
                wrapper.tag = holder
            } else {
                wrapper = convertView as FrameLayout
                holder = wrapper.tag as HolidayVH
            }
            holder.range.text = if (group.dayCount == 1) {
                group.start.dayOfMonth.toString()
            } else {
                "${group.start.dayOfMonth}–${group.end.dayOfMonth}"
            }
            holder.month.text = CalendarMath.thaiMonthsShort[group.start.monthValue - 1]
            holder.name.text = group.name
            holder.tag.text = if (group.isReligious) "ศาสนา" else "วันหยุด"
            return wrapper
        }
    }

    private class MonthVH(
        val dayNum: TextView,
        val dayMon: TextView,
        val text: TextView,
        val repeat: TextView
    )

    private class HolidayVH(
        val range: TextView,
        val month: TextView,
        val name: TextView,
        val tag: TextView
    )

    private class DetailNotesAdapter(
        private val ctx: Context,
        private val onEdit: (Note) -> Unit,
        private val onDelete: (Note) -> Unit
    ) : BaseAdapter() {
        private var items: List<Note> = emptyList()

        fun setItems(newItems: List<Note>) {
            items = newItems
            notifyDataSetChanged()
        }

        override fun getCount(): Int = items.size
        override fun getItem(position: Int): Note = items[position]
        override fun getItemId(position: Int): Long = items[position].id

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val wrapper: FrameLayout
            val holder: DetailVH
            if (convertView == null) {
                wrapper = FrameLayout(ctx).apply {
                    setPadding(0, 0, 0, ctx.dp(8f))
                    layoutParams = AbsListView.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                }
                val card = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    background = ctx.roundBg(AppColors.field, 16f, AppColors.fieldStroke, 1f)
                    setPadding(ctx.dp(14f), ctx.dp(12f), ctx.dp(12f), ctx.dp(6f))
                }
                val text = ctx.textView("", 15.5f, AppColors.text).apply {
                    setLineSpacing(ctx.dpf(2f), 1f)
                }
                card.addView(text)
                val actions = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, ctx.dp(4f), 0, 0)
                }
                val repeat = ctx.textView("", 11.5f, AppColors.purple, "sans-serif-medium").apply {
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                val edit = ctx.smallTextButton("แก้ไข", AppColors.purple, 12.5f) {}
                val del = ctx.smallTextButton("ลบ", AppColors.danger, 12.5f) {}
                actions.addView(repeat)
                actions.addView(edit)
                actions.addView(del)
                card.addView(actions)
                wrapper.addView(
                    card,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                )
                holder = DetailVH(text, repeat, edit, del)
                wrapper.tag = holder
            } else {
                wrapper = convertView as FrameLayout
                holder = wrapper.tag as DetailVH
            }
            val note = items[position]
            holder.text.text = note.text
            holder.repeat.text = NoteMath.repeatLabel(note)
            holder.edit.setOnClickListener { onEdit(note) }
            holder.del.setOnClickListener { onDelete(note) }
            return wrapper
        }
    }

    private class DetailVH(
        val text: TextView,
        val repeat: TextView,
        val edit: TextView,
        val del: TextView
    )

    companion object {
        const val ACTION_OPEN = "com.mac.mywidgets.action.OPEN_CALENDAR"
        const val EXTRA_DATE = "calendar_date"
        const val EXTRA_MONTH = "calendar_month"
        const val EXTRA_OPEN_SHEET = "open_sheet"
        private const val DETAIL_CARD_LIMIT = 6

        fun dateIntent(context: Context, date: LocalDate, openSheet: Boolean = false): Intent =
            Intent(context, CalendarActivity::class.java).apply {
                action = ACTION_OPEN
                data = Uri.parse("mywidgets://calendar/date/$date")
                putExtra(EXTRA_DATE, date.toString())
                putExtra(EXTRA_OPEN_SHEET, openSheet)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

        fun monthIntent(context: Context, month: YearMonth? = null): Intent =
            Intent(context, CalendarActivity::class.java).apply {
                action = ACTION_OPEN
                data = Uri.parse("mywidgets://calendar/month")
                if (month != null) putExtra(EXTRA_MONTH, month.toString())
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
    }
}
