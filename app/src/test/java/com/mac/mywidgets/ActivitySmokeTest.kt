package com.mac.mywidgets

import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ListView
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowAlertDialog
import org.robolectric.shadows.ShadowDialog
import java.time.LocalDate
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h914dp-xxhdpi")
class ActivitySmokeTest {

    private lateinit var ctx: Context

    @Before
    fun setUp() {
        ctx = ApplicationProvider.getApplicationContext()
        val store = WidgetStore(ctx)
        store.clockTheme = "dark"
        store.calendarTheme = "dark"
        store.cityName = "บางรัก"
        seedWeekly(store)
        val notes = NoteStore(ctx)
        for (n in notes.all()) notes.delete(n.id)
    }

    private fun seedWeekly(store: WidgetStore) {
        val today = LocalDate.now()
        val days = (0 until 7).map { i ->
            DayForecast(
                date = today.plusDays(i.toLong()),
                code = if (i == 0) 0 else i % 5,
                hi = 32 - i,
                lo = 21 + i % 2,
                rainProb = if (i == 2) 40 else 0
            )
        }
        val weekly = WeeklyForecast(
            current = WeatherNow(24, 31, 21, 0, false),
            feelsLike = 25,
            humidity = 68,
            windKmh = 1.5,
            days = days,
            fetchedAt = System.currentTimeMillis()
        )
        store.putWeather(weekly.current)
        store.weeklyJson = WeeklyCodec.encode(weekly)
    }

    private fun monthTitle(ym: YearMonth = YearMonth.now()): String = CalendarMath.title(ym)

    // ---------- Main ----------

    @Test
    fun mainActivityShowsHubSections() {
        // Notes are accessed from the calendar widget now, not from the main page
        NoteStore(ctx).add("จ่ายบิล", RepeatType.MONTHLY, LocalDate.now())
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        shadowOf(Looper.getMainLooper()).idle()

        val texts = collectTexts(activity.window.decorView)
        assertTrue(texts.any { it.contains("วิดเจ็ตของฉัน") })
        assertTrue(texts.contains("ตั้งค่า"))
        assertTrue(texts.contains("บางรัก"))
        assertTrue(texts.contains("24°"))
        assertTrue(texts.contains("ดู 7 วัน ›"))
        assertTrue(texts.contains(monthTitle()))
        assertTrue(texts.contains("นาฬิกา · อากาศ · ปฏิทิน"))
        assertTrue(texts.contains("นาฬิกา & อากาศ"))
        assertTrue(texts.contains("ปฏิทิน"))
        assertTrue(texts.contains("แตะวิดเจ็ตเพื่อเปิด · กดค้างเพื่อปรับขนาด"))
        // notes card is gone
        assertFalse(texts.contains("บันทึก"))
        assertFalse(texts.contains("จ่ายบิล"))
        assertFalse(texts.contains("ปฏิทิน ›"))
        assertFalse(texts.contains("เพิ่มบันทึก"))
        assertFalse(texts.any { it.contains("วิธีใช้") })
        controller.pause().stop().destroy()
    }

    // ---------- Picker config ----------

    @Test
    fun clockConfigFromPickerSavesTheme() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val intent = Intent(app, ClockWidgetConfigActivity::class.java)
            .setAction(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 7)
        val controller = Robolectric.buildActivity(ClockWidgetConfigActivity::class.java, intent).setup()
        val activity = controller.get()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(Activity.RESULT_CANCELED, shadowOf(activity).resultCode)

        val decor = activity.window.decorView
        val texts = collectTexts(decor)
        assertTrue(texts.any { it.contains("ตั้งค่านาฬิกา & สภาพอากาศ") })
        assertTrue(texts.any { it.contains("ตำแหน่ง: บางรัก") })

        findClickableText(decor, "สว่าง")!!.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        findClickableText(decor, "บันทึก")!!.performClick()
        shadowOf(Looper.getMainLooper()).idle()

        assertTrue(activity.isFinishing)
        assertEquals(Activity.RESULT_OK, shadowOf(activity).resultCode)
        assertEquals("light", WidgetStore(activity).clockTheme)
    }

    @Test
    fun calendarConfigFromPickerSavesTheme() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val intent = Intent(app, CalendarWidgetConfigActivity::class.java)
            .setAction(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 8)
        val controller = Robolectric.buildActivity(CalendarWidgetConfigActivity::class.java, intent).setup()
        val activity = controller.get()
        shadowOf(Looper.getMainLooper()).idle()

        val decor = activity.window.decorView
        val texts = collectTexts(decor)
        assertTrue(texts.any { it.contains("ตั้งค่าปฏิทิน") })
        assertTrue(texts.contains(monthTitle()))

        findClickableText(decor, "สว่าง")!!.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        findClickableText(decor, "บันทึก")!!.performClick()
        shadowOf(Looper.getMainLooper()).idle()

        assertTrue(activity.isFinishing)
        assertEquals(Activity.RESULT_OK, shadowOf(activity).resultCode)
        assertEquals("light", WidgetStore(activity).calendarTheme)
    }

    @Test
    fun calendarTapReconfigureKeepsWidget() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val store = WidgetStore(app)
        store.calendarTheme = "light"
        val intent = Intent(app, CalendarWidgetConfigActivity::class.java)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 9)
        val controller = Robolectric.buildActivity(CalendarWidgetConfigActivity::class.java, intent).setup()
        val activity = controller.get()
        shadowOf(Looper.getMainLooper()).idle()
        findClickableText(activity.window.decorView, "ยกเลิก")!!.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(activity.isFinishing)
        assertEquals("light", WidgetStore(activity).calendarTheme)
    }

    // ---------- Widgets ----------

    @Test
    fun widgetProvidersProduceRemoteViews() {
        val clockRv = ClockWeatherWidget.buildViews(ctx, Themes.dark, WidgetStore(ctx))
        val v = clockRv.apply(ctx, FrameLayout(ctx))
        val texts = collectTexts(v)
        assertTrue(texts.any { it.startsWith("24") })
        assertTrue(texts.any { it == "บางรัก" })
        assertTrue(texts.any { it == "แจ่มใส" })

        val calRv = MonthCalendarWidget.buildViews(ctx, Themes.light)
        val v2 = calRv.apply(ctx, FrameLayout(ctx))
        val calTexts = collectTexts(v2)
        assertTrue(calTexts.contains(monthTitle()))
        assertNotNull(AppWidgetManager.getInstance(ctx))
    }

    @Test
    fun calendarWidgetMonthStateNavigation() {
        val store = WidgetStore(ctx)
        val cur = YearMonth.of(2026, 12)
        assertEquals(cur, store.displayedMonth(1, cur))

        val prev = cur.minusMonths(1)
        store.setDisplayedMonth(1, prev, cur)
        assertEquals(prev, store.displayedMonth(1, cur))
        // widget ids are independent
        assertEquals(cur, store.displayedMonth(2, cur))

        // next month rolls across the year
        val jan = cur.plusMonths(1)
        assertEquals(YearMonth.of(2027, 1), jan)
        store.setDisplayedMonth(1, jan, cur)
        assertEquals(YearMonth.of(2027, 1), store.displayedMonth(1, cur))

        // once the real month catches up, browsing state auto-resets to current
        assertEquals(YearMonth.of(2027, 1), store.displayedMonth(1, YearMonth.of(2027, 1)))

        // selecting the current month clears the stored target
        store.setDisplayedMonth(1, cur, cur)
        assertEquals(cur, store.displayedMonth(1, cur))

        store.setDisplayedMonth(1, jan, cur)
        store.clearCalendarState(1)
        assertEquals(cur, store.displayedMonth(1, cur))
    }

    @Test
    fun calendarWidgetHighlightsNoteDaysAndOtherMonths() {
        val today = LocalDate.now()
        val noteDate = today.withDayOfMonth(12)
        NoteStore(ctx).add("นัดหมอ", RepeatType.ONCE, noteDate)

        val shown = YearMonth.from(noteDate)
        val rv = MonthCalendarWidget.buildViews(ctx, Themes.dark, 5, shown, YearMonth.now())
        val view = rv.apply(ctx, FrameLayout(ctx))

        val texts = collectTexts(view)
        assertTrue(texts.contains(CalendarMath.title(shown)))

        val month = CalendarMath.build(shown, today)
        val noteIdx = month.cells.indexOfFirst { it.date == noteDate }
        val noteCell = view.findViewById<TextView>(ctx.resources.getIdentifier("day_$noteIdx", "id", ctx.packageName))
        assertNotNull(noteCell)
        assertNotNull("note day should be highlighted", noteCell.background)

        val emptyIdx = month.cells.indexOfFirst { it.inMonth && !it.isToday && it.date != noteDate }
        val emptyCell = view.findViewById<TextView>(ctx.resources.getIdentifier("day_$emptyIdx", "id", ctx.packageName))
        assertNotNull(emptyCell)
        assertNull("plain day should have no background", emptyCell.background)

        // browsing another month shows its title and offers a "วันนี้" chip
        val next = YearMonth.now().plusMonths(1)
        val rvNext = MonthCalendarWidget.buildViews(ctx, Themes.dark, 5, next, YearMonth.now())
        val textsNext = collectTexts(rvNext.apply(ctx, FrameLayout(ctx)))
        assertTrue(textsNext.contains(CalendarMath.title(next)))
        assertTrue(textsNext.contains("วันนี้"))
    }

    // ---------- Weekly forecast ----------

    @Test
    fun weeklyCodecRoundTrip() {
        val today = LocalDate.of(2026, 12, 28)
        val days = (0 until 7).map { i ->
            DayForecast(today.plusDays(i.toLong()), code = i % 5, hi = 32 - i, lo = 21 + i % 2, rainProb = i * 10)
        }
        val w = WeeklyForecast(
            current = WeatherNow(24, 31, 21, 0, false),
            feelsLike = 25,
            humidity = 68,
            windKmh = 1.5,
            days = days,
            fetchedAt = 123456789L
        )
        val decoded = WeeklyCodec.decode(WeeklyCodec.encode(w))
        assertNotNull(decoded)
        decoded!!
        assertEquals(w.current, decoded.current)
        assertEquals(25, decoded.feelsLike)
        assertEquals(68, decoded.humidity)
        assertEquals(1.5, decoded.windKmh, 0.0001)
        assertEquals(7, decoded.days.size)
        assertEquals(days, decoded.days)
        assertEquals(123456789L, decoded.fetchedAt)
        assertNull(WeeklyCodec.decode("not json"))
        assertNull(WeeklyCodec.decode(null))
    }

    @Test
    fun weeklyForecastActivityShowsSevenDays() {
        val controller = Robolectric.buildActivity(WeeklyForecastActivity::class.java).setup()
        val activity = controller.get()
        shadowOf(Looper.getMainLooper()).idle()

        val texts = collectTexts(activity.window.decorView)
        assertTrue(texts.contains("พยากรณ์อากาศ"))
        assertTrue(texts.contains("บางรัก"))
        assertTrue(texts.contains("24°"))
        assertTrue(texts.contains("แจ่มใส"))
        assertTrue(texts.contains("พยากรณ์ 7 วัน"))
        assertTrue(texts.contains("วันนี้"))
        assertTrue(texts.contains("พรุ่งนี้"))
        assertTrue(texts.contains("32°"))
        assertTrue(texts.contains(" / 21°"))
        assertTrue(texts.any { it == "ฝน 40%" })
        assertTrue(texts.any { it.startsWith("อัปเดต ") })
        assertFalse(texts.any { it.contains("Open-Meteo") })
        controller.pause().stop().destroy()
    }

    // ---------- Full-screen calendar (marks) ----------

    @Test
    fun calendarActivityShowsBigCalendarAndNotesListBelow() {
        val today = LocalDate.now()
        val longNote = "จ่ายค่าไฟฟ้าประจำเดือนพร้อมค่าส่วนกลางให้ครบก่อนวันที่สิบ"
        NoteStore(ctx).add("ค่าไฟ", RepeatType.MONTHLY, today.withDayOfMonth(5))
        NoteStore(ctx).add(longNote, RepeatType.ONCE, today.withDayOfMonth(15))
        // several marks on the same day stay fully readable in the list
        val busyDay = if (today.dayOfMonth == 20) 21 else 20
        NoteStore(ctx).add("ประชุมทีม", RepeatType.ONCE, today.withDayOfMonth(busyDay))
        NoteStore(ctx).add("จ่ายบัตร", RepeatType.ONCE, today.withDayOfMonth(busyDay))
        NoteStore(ctx).add("โอนเงิน", RepeatType.ONCE, today.withDayOfMonth(busyDay))

        val controller = Robolectric.buildActivity(CalendarActivity::class.java, CalendarActivity.monthIntent(ctx)).setup()
        val activity = controller.get()
        shadowOf(Looper.getMainLooper()).idle()

        val decor = activity.window.decorView
        val texts = collectTexts(decor)
        assertTrue(texts.contains(monthTitle()))
        assertTrue(texts.contains("วันนี้"))
        // month list is a recycled ListView with a holidays section + a notes section
        val lv = decor.findViewById<ListView>(R.id.month_notes_list)
        assertNotNull(lv)
        val rowTexts = allRowTexts(lv)
        assertTrue(rowTexts.contains("บันทึกในเดือนนี้ (5)"))
        if (HolidayRepository.groupsInMonth(ctx, YearMonth.now()).isNotEmpty()) {
            assertTrue(rowTexts.any { it.startsWith("วันสำคัญในเดือนนี้ (") })
        }
        assertTrue(rowTexts.contains("ค่าไฟ"))
        assertTrue(rowTexts.contains(longNote))
        assertTrue(rowTexts.contains("ประชุมทีม"))
        assertTrue(rowTexts.contains("จ่ายบัตร"))
        assertTrue(rowTexts.contains("โอนเงิน"))
        assertTrue(rowTexts.contains("ทุกเดือน · วันที่ 5"))
        // calendar dots mark the days
        assertTrue(dotVisible(findViewByTag(decor, today.withDayOfMonth(5))!!))
        assertTrue(dotVisible(findViewByTag(decor, today.withDayOfMonth(busyDay))!!))
        controller.pause().stop().destroy()
    }

    @Test
    fun calendarDateIntentOpensCalendarPageWithoutSheet() {
        val target = LocalDate.now().withDayOfMonth(15)
        val controller = Robolectric.buildActivity(
            CalendarActivity::class.java, CalendarActivity.dateIntent(ctx, target)
        ).setup()
        val activity = controller.get()
        shadowOf(Looper.getMainLooper()).idle()

        val decor = activity.window.decorView
        assertTrue(collectTexts(decor).contains(monthTitle(YearMonth.from(target))))
        // tapping the widget must NOT auto-open the add-mark sheet
        assertNull(ShadowDialog.getLatestDialog())
        controller.pause().stop().destroy()
    }

    @Test
    fun calendarActivityDayDetailsAddEditDeleteFlow() {
        val target = LocalDate.now().withDayOfMonth(15)
        val controller = Robolectric.buildActivity(CalendarActivity::class.java, CalendarActivity.monthIntent(ctx)).setup()
        val activity = controller.get()
        shadowOf(Looper.getMainLooper()).idle()
        val decor = activity.window.decorView

        // empty day -> add form opens directly
        findViewByTag(decor, target)!!.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        val dialog: Dialog? = ShadowDialog.getLatestDialog()
        assertNotNull(dialog)
        val addDecor = dialog!!.window!!.decorView
        val addTexts = collectTexts(addDecor)
        assertTrue(addTexts.contains("เพิ่มบันทึก"))
        assertTrue(addTexts.contains(CalendarMath.fullDate(target)))
        assertNotNull(findEditText(addDecor))
        assertFalse(addTexts.contains("ทำซ้ำ"))
        assertFalse(addTexts.any { it.contains("อ้างอิง") })

        findEditText(addDecor)!!.setText("ค่าไฟ")
        findClickableText(addDecor, "ทุกเดือน")!!.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        findClickableText(addDecor, "บันทึก")!!.performClick()
        shadowOf(Looper.getMainLooper()).idle()

        // saved: sheet stays open and switches to the read-only detail view
        val notes = NoteStore(ctx).all()
        assertEquals(1, notes.size)
        assertEquals("ค่าไฟ", notes[0].text)
        assertEquals(RepeatType.MONTHLY, notes[0].repeat)
        assertEquals(target, notes[0].anchor)
        assertTrue(dialog.isShowing)
        var detailDecor = dialog.window!!.decorView
        var detailTexts = collectTexts(detailDecor)
        assertTrue(detailTexts.contains("ค่าไฟ"))
        assertTrue(detailTexts.contains("ทุกเดือน · วันที่ 15"))
        assertTrue(detailTexts.contains("แก้ไข"))
        assertTrue(detailTexts.contains("ลบ"))
        assertTrue(detailTexts.contains("เพิ่มบันทึก"))
        assertNull("detail view must not contain an input field", findEditText(detailDecor))
        // calendar behind is already updated
        val monthRowsAfterSave = allRowTexts(decor.findViewById(R.id.month_notes_list))
        assertTrue(monthRowsAfterSave.contains("บันทึกในเดือนนี้ (1)"))
        assertTrue(monthRowsAfterSave.contains("ค่าไฟ"))
        assertTrue(dotVisible(findViewByTag(decor, target)!!))

        // edit -> prefilled form -> update -> back to detail
        findClickableText(detailDecor, "แก้ไข")!!.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        val editDecor = dialog.window!!.decorView
        assertTrue(collectTexts(editDecor).contains("แก้ไขบันทึก"))
        val editInput = findEditText(editDecor)
        assertNotNull(editInput)
        assertEquals("ค่าไฟ", editInput!!.text.toString())
        editInput.setText("ค่าไฟบ้าน")
        findClickableText(editDecor, "อัปเดต")!!.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1, NoteStore(ctx).all().size)
        assertEquals("ค่าไฟบ้าน", NoteStore(ctx).all()[0].text)
        detailDecor = dialog.window!!.decorView
        assertTrue(collectTexts(detailDecor).contains("ค่าไฟบ้าน"))
        assertNull(findEditText(detailDecor))

        // add button from detail -> empty add form -> back arrow returns to detail without saving
        findClickableText(detailDecor, "เพิ่มบันทึก")!!.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        val addAgainDecor = dialog.window!!.decorView
        val addAgainInput = findEditText(addAgainDecor)
        assertNotNull(addAgainInput)
        assertEquals("", addAgainInput!!.text.toString())
        findClickableText(addAgainDecor, "‹")!!.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        detailDecor = dialog.window!!.decorView
        assertTrue(collectTexts(detailDecor).contains("ค่าไฟบ้าน"))
        assertNull(findEditText(detailDecor))

        // delete -> confirm -> last note gone -> sheet closes, calendar/list updated
        findClickableText(detailDecor, "ลบ")!!.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        val confirm: AlertDialog? = ShadowAlertDialog.getLatestAlertDialog()
        assertNotNull(confirm)
        confirm!!.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(NoteStore(ctx).all().isEmpty())
        assertFalse(dialog.isShowing)
        val monthLvAfter = decor.findViewById<ListView>(R.id.month_notes_list)
        val afterDeleteRows = allRowTexts(monthLvAfter)
        assertFalse(afterDeleteRows.any { it.contains("บันทึกในเดือนนี้") })
        assertFalse(afterDeleteRows.contains("ค่าไฟบ้าน"))
        assertFalse(afterDeleteRows.any { it.contains("ยังไม่มีบันทึกในเดือนนี้") })
        assertFalse(dotVisible(findViewByTag(decor, target)!!))
        controller.pause().stop().destroy()
    }

    @Test
    fun calendarDayDetailListsOnlyThatDaysNotes() {
        val today = LocalDate.now()
        val multiDay = today.withDayOfMonth(12)
        val singleDay = today.withDayOfMonth(5)
        NoteStore(ctx).add("ประชุมทีม", RepeatType.ONCE, multiDay)
        NoteStore(ctx).add("จ่ายบัตร", RepeatType.ONCE, multiDay)
        NoteStore(ctx).add("ค่าไฟ", RepeatType.MONTHLY, singleDay)

        val controller = Robolectric.buildActivity(CalendarActivity::class.java, CalendarActivity.monthIntent(ctx)).setup()
        val activity = controller.get()
        shadowOf(Looper.getMainLooper()).idle()
        val decor = activity.window.decorView

        // day with 2 notes -> detail list contains only that day's notes
        findViewByTag(decor, multiDay)!!.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        val dialog1 = ShadowDialog.getLatestDialog()
        val texts1 = collectTexts(dialog1.window!!.decorView)
        assertTrue(texts1.contains(CalendarMath.fullDate(multiDay)))
        assertTrue(texts1.contains("ประชุมทีม"))
        assertTrue(texts1.contains("จ่ายบัตร"))
        assertFalse("notes from other days must not appear", texts1.contains("ค่าไฟ"))
        assertTrue(texts1.contains("เพิ่มบันทึก"))
        assertNull(findEditText(dialog1.window!!.decorView))
        dialog1.dismiss()
        shadowOf(Looper.getMainLooper()).idle()

        // tapping a note row in the month list opens the detail view of that note's day
        val monthLv = decor.findViewById<ListView>(R.id.month_notes_list)
        assertNotNull(monthLv)
        val feeRow = rowIndexOf(monthLv!!, "ค่าไฟ")
        assertTrue("row for ค่าไฟ not found", feeRow >= 0)
        monthLv.performItemClick(null, feeRow, monthLv.adapter.getItemId(feeRow))
        shadowOf(Looper.getMainLooper()).idle()
        val dialog2 = ShadowDialog.getLatestDialog()
        val texts2 = collectTexts(dialog2.window!!.decorView)
        assertTrue(texts2.contains(CalendarMath.fullDate(singleDay)))
        assertTrue(texts2.contains("ค่าไฟ"))
        assertTrue(texts2.contains("ทุกเดือน · วันที่ 5"))
        assertFalse(texts2.contains("ประชุมทีม"))
        assertNull(findEditText(dialog2.window!!.decorView))
        controller.pause().stop().destroy()
    }

    @Test
    fun calendarSheetBackReturnsToDetailThenCloses() {
        val target = LocalDate.now().withDayOfMonth(16)
        NoteStore(ctx).add("ค่าไฟ", RepeatType.ONCE, target)
        val controller = Robolectric.buildActivity(CalendarActivity::class.java, CalendarActivity.monthIntent(ctx)).setup()
        val activity = controller.get()
        shadowOf(Looper.getMainLooper()).idle()
        val decor = activity.window.decorView

        // day with a note -> detail view first (no input)
        findViewByTag(decor, target)!!.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        val dialog = ShadowDialog.getLatestDialog()
        assertNull(findEditText(dialog.window!!.decorView))
        assertTrue(collectTexts(dialog.window!!.decorView).contains("แก้ไข"))

        // open edit form, then system back -> returns to detail
        findClickableText(dialog.window!!.decorView, "แก้ไข")!!.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertNotNull(findEditText(dialog.window!!.decorView))
        dialog.onBackPressed()
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(dialog.isShowing)
        assertNull(findEditText(dialog.window!!.decorView))
        assertTrue(collectTexts(dialog.window!!.decorView).contains("ค่าไฟ"))

        // back again from detail -> closes sheet
        dialog.onBackPressed()
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(dialog.isShowing)
        controller.pause().stop().destroy()
    }

    @Test
    fun calendarSwipeLeftRightChangesMonth() {
        val controller = Robolectric.buildActivity(CalendarActivity::class.java, CalendarActivity.monthIntent(ctx)).setup()
        val activity = controller.get()
        shadowOf(Looper.getMainLooper()).idle()
        val decor = activity.window.decorView
        val card = decor.findViewById<ViewGroup>(R.id.calendar_card)
        assertNotNull(card)
        val current = YearMonth.now()
        assertTrue(collectTexts(decor).contains(CalendarMath.title(current)))

        // finger left -> right = previous month
        swipe(card!!, fromX = 100f, toX = 500f)
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(collectTexts(decor).contains(CalendarMath.title(current.minusMonths(1))))

        // finger right -> left = next month (back to current)
        swipe(card, fromX = 500f, toX = 100f)
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(collectTexts(decor).contains(CalendarMath.title(current)))

        // another right -> left swipe = next month
        swipe(card, fromX = 500f, toX = 100f)
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(collectTexts(decor).contains(CalendarMath.title(current.plusMonths(1))))

        // mostly vertical gesture must not change the month
        swipe(card, fromX = 300f, toX = 310f, fromY = 100f, toY = 500f)
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(collectTexts(decor).contains(CalendarMath.title(current.plusMonths(1))))
        controller.pause().stop().destroy()
    }

    @Test
    fun holidayRepositoryLoadsAndGroups() {
        assertEquals("วันขึ้นปีใหม่", HolidayRepository.on(ctx, LocalDate.of(2026, 1, 1))?.name)
        val makha = HolidayRepository.on(ctx, LocalDate.of(2026, 3, 3))
        assertNotNull(makha)
        assertEquals("วันมาฆบูชา", makha!!.name)
        assertTrue(makha.isReligious)
        // general observances like Children's Day are intentionally not bundled
        assertNull(HolidayRepository.on(ctx, LocalDate.of(2026, 1, 10)))

        val apr26 = HolidayRepository.groupsInMonth(ctx, YearMonth.of(2026, 4))
        assertTrue(apr26.any { it.name == "วันจักรี" && it.start == LocalDate.of(2026, 4, 6) })
        val songkran = apr26.first { it.name == "วันสงกรานต์" }
        assertEquals(LocalDate.of(2026, 4, 13), songkran.start)
        assertEquals(LocalDate.of(2026, 4, 15), songkran.end)
        assertEquals(3, songkran.dayCount)

        // an in-lieu day stays its own row
        val apr25 = HolidayRepository.groupsInMonth(ctx, YearMonth.of(2025, 4))
        assertTrue(apr25.any { it.name == "ชดเชยวันสงกรานต์" && it.start == LocalDate.of(2025, 4, 16) })

        for (y in 2025..2030) {
            assertTrue("year $y should have holidays", HolidayRepository.inMonth(ctx, YearMonth.of(y, 1)).isNotEmpty())
        }
    }

    @Test
    fun calendarShowsHolidayNumbersSeparateListAndSheetBanner() {
        val ym = YearMonth.of(2026, 4)
        val controller = Robolectric.buildActivity(CalendarActivity::class.java, CalendarActivity.monthIntent(ctx, ym)).setup()
        val activity = controller.get()
        shadowOf(Looper.getMainLooper()).idle()
        val decor = activity.window.decorView

        assertTrue(collectTexts(decor).contains(CalendarMath.title(ym)))
        // holiday weekday number uses the teal holiday colour (distinct from weekends) and is bold
        val holidayNum = cellNumber(findViewByTag(decor, LocalDate.of(2026, 4, 13))!!)
        assertEquals(AppColors.holidayText, holidayNum.currentTextColor)
        assertTrue(holidayNum.typeface.isBold)
        val normalNum = cellNumber(findViewByTag(decor, LocalDate.of(2026, 4, 1))!!)
        assertEquals(AppColors.text, normalNum.currentTextColor)

        // separate holidays section + notes section in the recycled list
        val lv = decor.findViewById<ListView>(R.id.month_notes_list)
        assertNotNull(lv)
        val rows = allRowTexts(lv)
        assertTrue(rows.contains("วันสำคัญในเดือนนี้ (2)"))
        assertTrue(rows.contains("วันจักรี"))
        assertTrue(rows.contains("วันสงกรานต์"))
        assertTrue(rows.contains("13–15"))
        assertTrue(rows.contains("วันหยุด"))
        // empty notes section is hidden completely (no header "0", no hint)
        assertFalse(rows.any { it.contains("บันทึกในเดือนนี้") })
        assertFalse(rows.any { it.contains("ยังไม่มีบันทึกในเดือนนี้") })
        // holidays section is the first row when there are no notes
        val holidaysHeader = rowIndexOf(lv!!, "วันสำคัญในเดือนนี้ (2)")
        assertEquals(0, holidaysHeader)

        // tapping a holiday row opens the same read-only detail view as a day with notes
        val idx = rowIndexOf(lv!!, "วันสงกรานต์")
        assertTrue(idx >= 0)
        // holiday rows in the list use a white card background
        val holidayRowView = lv.adapter.getView(idx, null, lv)
        val holidayRowCard = (holidayRowView as FrameLayout).getChildAt(0)
        assertEquals(
            AppColors.card,
            (holidayRowCard.background as android.graphics.drawable.GradientDrawable).color?.defaultColor
        )
        lv.performItemClick(null, idx, lv.adapter.getItemId(idx))
        shadowOf(Looper.getMainLooper()).idle()
        val dialog = ShadowDialog.getLatestDialog()
        assertNotNull(dialog)
        val sheetDecor = dialog.window!!.decorView
        val sheetTexts = collectTexts(sheetDecor)
        assertTrue(sheetTexts.contains(CalendarMath.fullDate(LocalDate.of(2026, 4, 13))))
        assertTrue(sheetTexts.contains("วันสงกรานต์"))
        assertTrue(sheetTexts.contains("วันหยุด"))
        assertTrue(sheetTexts.contains("เพิ่มบันทึก"))
        // the holiday card itself has no edit / delete buttons and keeps the (blue) holiday theme colours
        assertFalse(sheetTexts.contains("แก้ไข"))
        assertFalse(sheetTexts.contains("ลบ"))
        assertNull(findEditText(sheetDecor))
        val holidayNameView = findTextView(sheetDecor, "วันสงกรานต์")
        assertNotNull(holidayNameView)
        assertEquals(AppColors.text, holidayNameView!!.currentTextColor)
        val holidayLabel = findTextView(sheetDecor, "วันหยุด")
        assertNotNull(holidayLabel)
        assertEquals(AppColors.holidayText, holidayLabel!!.currentTextColor)
        val cardBg = (holidayNameView.parent as View).background as android.graphics.drawable.GradientDrawable
        assertEquals(AppColors.holidayBg, cardBg.color?.defaultColor)

        // add button still opens the add form (holiday info stays visible) and back returns to detail
        findClickableText(sheetDecor, "เพิ่มบันทึก")!!.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        val addDecor = dialog.window!!.decorView
        assertNotNull(findEditText(addDecor))
        assertTrue(collectTexts(addDecor).contains("วันสงกรานต์"))
        findClickableText(addDecor, "‹")!!.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertNull(findEditText(dialog.window!!.decorView))
        assertTrue(collectTexts(dialog.window!!.decorView).contains("วันสงกรานต์"))
        dialog.dismiss()
        shadowOf(Looper.getMainLooper()).idle()

        // tapping a holiday day in the calendar also opens the detail view first
        findViewByTag(decor, LocalDate.of(2026, 4, 6))!!.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        val dialog2 = ShadowDialog.getLatestDialog()
        val texts2 = collectTexts(dialog2.window!!.decorView)
        assertTrue(texts2.contains("วันจักรี"))
        assertTrue(texts2.contains("วันหยุด"))
        assertTrue(texts2.contains("เพิ่มบันทึก"))
        assertNull(findEditText(dialog2.window!!.decorView))
        controller.pause().stop().destroy()
    }

    @Test
    fun dayDetailShowsHolidayCardAboveNotes() {
        val holidayDate = LocalDate.of(2026, 4, 13)
        NoteStore(ctx).add("ไปทำบุญ", RepeatType.ONCE, holidayDate)
        val controller = Robolectric.buildActivity(
            CalendarActivity::class.java, CalendarActivity.monthIntent(ctx, YearMonth.of(2026, 4))
        ).setup()
        val activity = controller.get()
        shadowOf(Looper.getMainLooper()).idle()
        val decor = activity.window.decorView

        findViewByTag(decor, holidayDate)!!.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        val dialog = ShadowDialog.getLatestDialog()
        val texts = collectTexts(dialog.window!!.decorView)
        assertTrue(texts.contains("วันสงกรานต์"))
        assertTrue(texts.contains("ไปทำบุญ"))
        assertTrue(texts.contains("แก้ไข"))
        assertNull(findEditText(dialog.window!!.decorView))
        controller.pause().stop().destroy()
    }

    @Test
    fun widgetColorsHolidayDatesBlue() {
        val shown = YearMonth.of(2026, 4)
        val rv = MonthCalendarWidget.buildViews(ctx, Themes.dark, 5, shown, YearMonth.now())
        val view = rv.apply(ctx, FrameLayout(ctx))
        val month = CalendarMath.build(shown, LocalDate.now())
        val holidayIdx = month.cells.indexOfFirst { it.date == LocalDate.of(2026, 4, 13) }
        val holidayCell = view.findViewById<TextView>(
            ctx.resources.getIdentifier("day_$holidayIdx", "id", ctx.packageName)
        )
        assertNotNull(holidayCell)
        assertEquals(Themes.dark.holiday, holidayCell.currentTextColor)
        // weekends keep their own coral colour
        val weekendIdx = month.cells.indexOfFirst { it.date == LocalDate.of(2026, 4, 4) }
        val weekendCell = view.findViewById<TextView>(
            ctx.resources.getIdentifier("day_$weekendIdx", "id", ctx.packageName)
        )
        assertNotNull(weekendCell)
        assertEquals(Themes.dark.weekend, weekendCell.currentTextColor)
        val plainIdx = month.cells.indexOfFirst { it.date == LocalDate.of(2026, 4, 1) }
        val plainCell = view.findViewById<TextView>(
            ctx.resources.getIdentifier("day_$plainIdx", "id", ctx.packageName)
        )
        assertNotNull(plainCell)
        assertEquals(Themes.dark.textPrimary, plainCell.currentTextColor)
    }

    @Test
    fun monthlyMarkCreatedInFutureMonthAlsoShowsOnCurrentMonth() {
        // Regression for "ตั้งค่าไฟทุกเดือนวันที่ 5 กุมภา แต่ 5 มกรา ไม่มีมาร์ค"
        val today = LocalDate.now()
        val futureAnchor = today.plusMonths(1).withDayOfMonth(5)
        NoteStore(ctx).add("ค่าไฟ", RepeatType.MONTHLY, futureAnchor)

        val controller = Robolectric.buildActivity(CalendarActivity::class.java, CalendarActivity.monthIntent(ctx)).setup()
        val activity = controller.get()
        shadowOf(Looper.getMainLooper()).idle()

        // day 5 of the current month shows the mark even though it was anchored next month
        val decor = activity.window.decorView
        val lv = decor.findViewById<ListView>(R.id.month_notes_list)
        assertNotNull(lv)
        val rowTexts = allRowTexts(lv)
        assertTrue(rowTexts.contains("บันทึกในเดือนนี้ (1)"))
        assertTrue(rowTexts.contains("ค่าไฟ"))
        assertTrue(rowTexts.contains("ทุกเดือน · วันที่ 5"))
        assertTrue(dotVisible(findViewByTag(decor, today.withDayOfMonth(5))!!))
        controller.pause().stop().destroy()
    }

    @Test
    fun calendarActivityManyNotesUseRecycledLists() {
        val today = LocalDate.now()
        val busyDay = if (today.dayOfMonth == 12) 13 else 12
        repeat(25) { i -> NoteStore(ctx).add("งานที่ ${i + 1}", RepeatType.ONCE, today.withDayOfMonth(busyDay)) }
        NoteStore(ctx).add("ค่าไฟ", RepeatType.MONTHLY, today.withDayOfMonth(5))

        val controller = Robolectric.buildActivity(CalendarActivity::class.java, CalendarActivity.monthIntent(ctx)).setup()
        val activity = controller.get()
        shadowOf(Looper.getMainLooper()).idle()
        val decor = activity.window.decorView

        // month list is data-driven (headers + rows in a recycled adapter), no eager row views in the tree
        val monthLv = decor.findViewById<ListView>(R.id.month_notes_list)
        assertNotNull(monthLv)
        val monthRows = allRowTexts(monthLv!!)
        assertTrue(monthRows.contains("บันทึกในเดือนนี้ (26)"))
        assertTrue(monthRows.contains("งานที่ 25"))
        assertFalse(collectTexts(decor).contains("งานที่ 25"))

        // tapping the busy day only updates the selection; the month list adapter is kept
        val adapterBefore = monthLv.adapter
        findViewByTag(decor, today.withDayOfMonth(busyDay))!!.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertSame("day tap must not rebuild the month list", adapterBefore, monthLv.adapter)

        // day detail with many notes uses a recycled ListView instead of 25 eager cards
        val dialog = ShadowDialog.getLatestDialog()
        assertNotNull(dialog)
        val dialogDecor = dialog.window!!.decorView
        val detailLv = dialogDecor.findViewById<ListView>(R.id.detail_notes_list)
        assertNotNull("many-note day should use the recycled detail list", detailLv)
        assertEquals(25, detailLv!!.adapter.count)
        assertFalse(collectTexts(dialogDecor).contains("งานที่ 25"))
        val rowTexts = allRowTexts(detailLv)
        assertTrue(rowTexts.any { it == "งานที่ 1" })
        assertTrue(rowTexts.any { it == "งานที่ 25" })
        assertTrue(rowTexts.contains("แก้ไข"))
        assertTrue(rowTexts.contains("ลบ"))
        dialog.dismiss()
        shadowOf(Looper.getMainLooper()).idle()

        // a day with few notes still uses the simple card view (no detail ListView)
        findViewByTag(decor, today.withDayOfMonth(5))!!.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        val dialog2 = ShadowDialog.getLatestDialog()
        val cardDecor = dialog2.window!!.decorView
        assertNull(cardDecor.findViewById<ListView>(R.id.detail_notes_list))
        assertTrue(collectTexts(cardDecor).contains("ค่าไฟ"))
        controller.pause().stop().destroy()
    }

    // ---------- Settings ----------

    @Test
    fun settingsActivityTogglesThemes() {
        val controller = Robolectric.buildActivity(SettingsActivity::class.java).setup()
        val activity = controller.get()
        shadowOf(Looper.getMainLooper()).idle()
        val decor = activity.window.decorView

        val texts = collectTexts(decor)
        assertTrue(texts.contains("ตั้งค่า"))
        assertTrue(texts.contains("ธีมนาฬิกา & อากาศ"))
        assertTrue(texts.contains("ธีมปฏิทิน"))
        assertTrue(texts.contains("ตำแหน่งอากาศ"))
        assertTrue(texts.contains("ตำแหน่ง: บางรัก"))
        assertFalse(texts.any { it.contains("ธีมด้านบน") })

        val lightChips = findAllClickableTexts(decor, "สว่าง")
        assertEquals(2, lightChips.size)
        lightChips[0].performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("light", WidgetStore(ctx).clockTheme)
        assertEquals("dark", WidgetStore(ctx).calendarTheme)

        findAllClickableTexts(decor, "สว่าง")[1].performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("light", WidgetStore(ctx).calendarTheme)

        // switching back to dark also persists immediately
        findAllClickableTexts(decor, "มืด")[0].performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("dark", WidgetStore(ctx).clockTheme)
        controller.pause().stop().destroy()
    }

    // ---------- Navigation / back stack fix ----------

    @Test
    fun widgetAndSettingsScreensUseIsolatedTasks() {
        val pm = ctx.packageManager
        val calendarInfo = pm.getActivityInfo(ComponentName(ctx, CalendarActivity::class.java), 0)
        val forecastInfo = pm.getActivityInfo(ComponentName(ctx, WeeklyForecastActivity::class.java), 0)
        val settingsInfo = pm.getActivityInfo(ComponentName(ctx, SettingsActivity::class.java), 0)
        val mainInfo = pm.getActivityInfo(ComponentName(ctx, MainActivity::class.java), 0)

        assertEquals(ActivityInfo.LAUNCH_SINGLE_TASK, calendarInfo.launchMode)
        assertEquals(ActivityInfo.LAUNCH_SINGLE_TASK, forecastInfo.launchMode)
        assertEquals(ActivityInfo.LAUNCH_SINGLE_TASK, settingsInfo.launchMode)
        assertEquals("com.mac.mywidgets.calendar", calendarInfo.taskAffinity)
        assertEquals("com.mac.mywidgets.weather", forecastInfo.taskAffinity)
        assertEquals("com.mac.mywidgets.settings", settingsInfo.taskAffinity)
        // app icon always lands on MainActivity, which has the default app task
        assertEquals(ActivityInfo.LAUNCH_SINGLE_TOP, mainInfo.launchMode)
        assertTrue(mainInfo.taskAffinity != calendarInfo.taskAffinity)
        assertTrue(mainInfo.taskAffinity != forecastInfo.taskAffinity)
        assertTrue(mainInfo.taskAffinity != settingsInfo.taskAffinity)
    }

    // ---------- Helpers ----------

    private fun collectTexts(root: View): List<String> {
        val out = ArrayList<String>()
        fun walk(v: View) {
            if (v is TextView) {
                val t = v.text?.toString()
                if (!t.isNullOrEmpty()) out.add(t)
            }
            if (v is ViewGroup) {
                for (i in 0 until v.childCount) walk(v.getChildAt(i))
            }
        }
        walk(root)
        return out
    }

    private fun findAllClickableTexts(root: View, label: String): List<View> {
        val out = ArrayList<View>()
        fun walk(v: View) {
            if (v is TextView && v.isClickable && v.text?.toString() == label) out.add(v)
            if (v is ViewGroup) {
                for (i in 0 until v.childCount) walk(v.getChildAt(i))
            }
        }
        walk(root)
        return out
    }

    private fun findClickableText(root: View, label: String): View? =
        findAllClickableTexts(root, label).firstOrNull()

    private fun findViewByTag(root: View, tag: Any): View? {
        if (root.tag == tag) return root
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                val found = findViewByTag(root.getChildAt(i), tag)
                if (found != null) return found
            }
        }
        return null
    }

    private fun dotVisible(cell: View): Boolean {
        val dot = (cell as ViewGroup).getChildAt(1)
        return dot.visibility == View.VISIBLE
    }

    private fun swipe(card: ViewGroup, fromX: Float, toX: Float, fromY: Float = 100f, toY: Float = 100f) {
        val t = 1000L
        val down = MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, fromX, fromY, 0)
        card.onInterceptTouchEvent(down)
        val midX = (fromX + toX) / 2f
        val midY = (fromY + toY) / 2f
        val move = MotionEvent.obtain(t, t + 20, MotionEvent.ACTION_MOVE, midX, midY, 0)
        val intercepted = card.onInterceptTouchEvent(move)
        if (intercepted) {
            card.onTouchEvent(move)
            val up = MotionEvent.obtain(t, t + 40, MotionEvent.ACTION_UP, toX, toY, 0)
            card.onTouchEvent(up)
            up.recycle()
        }
        move.recycle()
        down.recycle()
    }

    private fun allRowTexts(lv: ListView): List<String> {
        val out = ArrayList<String>()
        val adapter = lv.adapter ?: return out
        for (i in 0 until adapter.count) {
            out.addAll(collectTexts(adapter.getView(i, null, lv)))
        }
        return out
    }

    private fun rowIndexOf(lv: ListView, text: String): Int {
        val adapter = lv.adapter ?: return -1
        for (i in 0 until adapter.count) {
            if (collectTexts(adapter.getView(i, null, lv)).contains(text)) return i
        }
        return -1
    }

    private fun cellNumber(cell: View): TextView = (cell as ViewGroup).getChildAt(0) as TextView

    private fun findTextView(root: View, text: String): TextView? {
        if (root is TextView && root.text?.toString() == text) return root
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                val found = findTextView(root.getChildAt(i), text)
                if (found != null) return found
            }
        }
        return null
    }

    private fun findEditText(root: View): EditText? {
        if (root is EditText) return root
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                val found = findEditText(root.getChildAt(i))
                if (found != null) return found
            }
        }
        return null
    }
}
