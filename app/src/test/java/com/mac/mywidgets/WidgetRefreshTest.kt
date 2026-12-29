package com.mac.mywidgets

import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Looper
import android.view.View
import android.widget.RemoteViews
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h914dp-xxhdpi")
class WidgetRefreshTest {

    private lateinit var ctx: Context

    @Before
    fun setUp() {
        ctx = ApplicationProvider.getApplicationContext()
        val store = WidgetStore(ctx)
        store.calendarTheme = "dark"
        store.clockTheme = "dark"
        store.cityName = "บางรัก"
        val today = LocalDate.now()
        val days = (0 until 7).map { i ->
            DayForecast(today.plusDays(i.toLong()), code = 0, hi = 32, lo = 21, rainProb = 0)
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
        val notes = NoteStore(ctx)
        for (n in notes.all()) notes.delete(n.id)
    }

    @Test
    fun nextMidnightIsStartOfNextLocalDay() {
        val zone = ZoneId.of("Asia/Bangkok")
        val now = LocalDate.of(2026, 12, 29).atTime(13, 10).atZone(zone).toInstant().toEpochMilli()
        val expected = LocalDate.of(2026, 12, 30).atStartOfDay(zone).toInstant().toEpochMilli()
        assertEquals(expected, WidgetRefresh.nextMidnightMillis(now, zone))

        val realNow = System.currentTimeMillis()
        val next = WidgetRefresh.nextMidnightMillis()
        assertTrue(next > realNow)
        assertTrue(next <= realNow + 26 * 60 * 60 * 1000L)
    }

    @Suppress("DEPRECATION")
    @Test
    fun scheduleNextMidnightRegistersWakeupAlarmToRefreshReceiver() {
        WidgetRefresh.scheduleNextMidnight(ctx)
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val alarm = shadowOf(am).peekNextScheduledAlarm()
        assertNotNull(alarm)
        alarm!!
        assertEquals(AlarmManager.RTC_WAKEUP, alarm.getType())
        assertTrue(Math.abs(WidgetRefresh.nextMidnightMillis() - alarm.getTriggerAtMs()) <= 2_000L)
        val saved = shadowOf(alarm.operation!!).savedIntent
        assertEquals(WidgetRefreshReceiver::class.java.name, saved.component?.className)
    }

    @Test
    fun refreshReceiverUpdatesStaleCalendarWidgetToToday() {
        val mgr = AppWidgetManager.getInstance(ctx)
        val shadowMgr = shadowOf(mgr)
        val id = shadowMgr.createWidget(MonthCalendarWidget::class.java, R.layout.widget_calendar)
        mgr.updateAppWidget(id, staleViews())
        assertEquals("STALE", widgetText(shadowMgr.getViewFor(id), R.id.tv_today))

        WidgetRefreshReceiver().onReceive(
            ctx, Intent(ctx, WidgetRefreshReceiver::class.java).setAction(WidgetRefresh.ACTION_REFRESH)
        )

        val view = shadowMgr.getViewFor(id)
        val now = LocalDate.now()
        val month = CalendarMath.build(YearMonth.now(), now)
        assertEquals(month.todayChip, widgetText(view, R.id.tv_today))
        assertEquals(month.title, widgetText(view, R.id.tv_month))
        val todayIdx = month.cells.indexOfFirst { it.isToday }
        val todayCell = view.findViewById<TextView>(
            ctx.resources.getIdentifier("day_$todayIdx", "id", ctx.packageName)
        )
        assertNotNull(todayCell)
        assertNotNull("today cell should be highlighted", todayCell.background)
        assertNotNull(shadowOf(ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager).peekNextScheduledAlarm())
    }

    @Test
    fun openingCalendarPageRefreshesStaleWidgetToToday() {
        val mgr = AppWidgetManager.getInstance(ctx)
        val shadowMgr = shadowOf(mgr)
        val id = shadowMgr.createWidget(MonthCalendarWidget::class.java, R.layout.widget_calendar)
        mgr.updateAppWidget(id, staleViews())

        val controller = Robolectric.buildActivity(
            CalendarActivity::class.java, CalendarActivity.monthIntent(ctx)
        ).setup()
        shadowOf(Looper.getMainLooper()).idle()
        try {
            assertEquals(
                CalendarMath.todayChip(LocalDate.now()),
                widgetText(shadowMgr.getViewFor(id), R.id.tv_today)
            )
        } finally {
            controller.pause().stop().destroy()
        }
    }

    private fun staleViews(): RemoteViews =
        RemoteViews(ctx.packageName, R.layout.widget_calendar).apply {
            setTextViewText(R.id.tv_today, "STALE")
            setTextViewText(R.id.tv_month, "STALE")
        }

    private fun widgetText(root: View, id: Int): String =
        root.findViewById<TextView>(id).text.toString()
}
