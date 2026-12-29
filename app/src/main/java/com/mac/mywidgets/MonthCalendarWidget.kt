package com.mac.mywidgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import java.time.LocalDate
import java.time.YearMonth

class MonthCalendarWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetRefresh.scheduleNextMidnight(context)
        for (id in appWidgetIds) updateWidget(context, appWidgetManager, id)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_PREV, ACTION_NEXT, ACTION_TODAY -> {
                val widgetId = intent.getIntExtra(EXTRA_WIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
                if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
                when (intent.action) {
                    ACTION_PREV -> shiftMonth(context, widgetId, -1)
                    ACTION_NEXT -> shiftMonth(context, widgetId, 1)
                    ACTION_TODAY -> resetMonth(context, widgetId)
                }
            }
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_LOCALE_CHANGED -> requestUpdate(context)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle?
    ) {
        updateWidget(context, appWidgetManager, appWidgetId)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val store = WidgetStore(context)
        for (id in appWidgetIds) store.clearCalendarState(id)
    }

    companion object {
        const val ACTION_PREV = "com.mac.mywidgets.action.CAL_PREV"
        const val ACTION_NEXT = "com.mac.mywidgets.action.CAL_NEXT"
        const val ACTION_TODAY = "com.mac.mywidgets.action.CAL_TODAY"
        const val EXTRA_WIDGET_ID = "widget_id"

        private val WEEKDAY_IDS = intArrayOf(
            R.id.wd_0, R.id.wd_1, R.id.wd_2, R.id.wd_3, R.id.wd_4, R.id.wd_5, R.id.wd_6
        )
        private val ROW_IDS = intArrayOf(
            R.id.week_row_0, R.id.week_row_1, R.id.week_row_2,
            R.id.week_row_3, R.id.week_row_4, R.id.week_row_5
        )
        private val DAY_IDS = intArrayOf(
            R.id.day_0, R.id.day_1, R.id.day_2, R.id.day_3, R.id.day_4, R.id.day_5, R.id.day_6,
            R.id.day_7, R.id.day_8, R.id.day_9, R.id.day_10, R.id.day_11, R.id.day_12, R.id.day_13,
            R.id.day_14, R.id.day_15, R.id.day_16, R.id.day_17, R.id.day_18, R.id.day_19, R.id.day_20,
            R.id.day_21, R.id.day_22, R.id.day_23, R.id.day_24, R.id.day_25, R.id.day_26, R.id.day_27,
            R.id.day_28, R.id.day_29, R.id.day_30, R.id.day_31, R.id.day_32, R.id.day_33, R.id.day_34,
            R.id.day_35, R.id.day_36, R.id.day_37, R.id.day_38, R.id.day_39, R.id.day_40, R.id.day_41
        )

        fun requestUpdate(context: Context) {
            val ctx = context.applicationContext
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, MonthCalendarWidget::class.java))
            for (id in ids) updateWidget(ctx, mgr, id)
            if (ids.isNotEmpty()) WidgetRefresh.scheduleNextMidnight(ctx)
        }

        fun updateWidget(context: Context, mgr: AppWidgetManager, widgetId: Int) {
            val store = WidgetStore(context)
            val theme = store.themeFor("calendar")
            val current = YearMonth.now()
            val shown = store.displayedMonth(widgetId, current)
            val rv = buildViews(context, theme, widgetId, shown, current)
            mgr.updateAppWidget(widgetId, rv)
        }

        fun buildViews(
            context: Context,
            theme: WidgetTheme,
            widgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID,
            shownMonth: YearMonth = YearMonth.now(),
            currentMonth: YearMonth = YearMonth.now()
        ): RemoteViews {
            val rv = RemoteViews(context.packageName, R.layout.widget_calendar)
            val dark = theme.dark
            rv.setInt(
                R.id.cal_root, "setBackgroundResource",
                if (dark) R.drawable.bg_card_dark else R.drawable.bg_card_light
            )
            val today = LocalDate.now()
            val month = CalendarMath.build(shownMonth, today)
            val viewingCurrent = shownMonth == YearMonth.from(today)
            val hasWidget = widgetId != AppWidgetManager.INVALID_APPWIDGET_ID
            val navBg = if (dark) R.drawable.bg_nav_dark else R.drawable.bg_nav_light
            val noteBg = if (dark) R.drawable.bg_note_dark else R.drawable.bg_note_light

            rv.setTextViewText(R.id.tv_month, month.title)
            rv.setTextColor(R.id.tv_month, theme.textPrimary)
            rv.setTextColor(R.id.btn_prev, theme.textSecondary)
            rv.setTextColor(R.id.btn_next, theme.textSecondary)
            rv.setInt(R.id.btn_prev, "setBackgroundResource", navBg)
            rv.setInt(R.id.btn_next, "setBackgroundResource", navBg)

            if (viewingCurrent) {
                rv.setTextViewText(R.id.tv_today, month.todayChip)
                rv.setTextColor(R.id.tv_today, theme.textSecondary)
            } else {
                rv.setTextViewText(R.id.tv_today, "วันนี้")
                rv.setTextColor(R.id.tv_today, theme.accent)
            }

            for (c in WEEKDAY_IDS.indices) {
                rv.setTextColor(WEEKDAY_IDS[c], if (c == 0 || c == 6) theme.weekend else theme.textTertiary)
            }

            val notes = NoteStore(context).all()
            val noteDates: Set<LocalDate> = if (notes.isEmpty()) emptySet()
            else month.cells.filter { NoteMath.occursOnAny(notes, it.date) }.map { it.date }.toSet()
            val holidays = HolidayRepository.all(context)

            for (r in ROW_IDS.indices) {
                rv.setViewVisibility(ROW_IDS[r], if (r < month.rowCount) View.VISIBLE else View.GONE)
            }
            for (i in DAY_IDS.indices) {
                if (i / 7 >= month.rowCount) continue
                val id = DAY_IDS[i]
                val cell = month.cells[i]
                rv.setTextViewText(id, cell.day.toString())
                val isHoliday = cell.inMonth && holidays.containsKey(cell.date)
                val base = when {
                    isHoliday -> theme.holiday
                    cell.isWeekend -> theme.weekend
                    else -> theme.textPrimary
                }
                val color = if (cell.inMonth) base else theme.faded(base, 0x52)
                when {
                    cell.isToday -> {
                        rv.setTextColor(id, theme.todayText)
                        rv.setInt(id, "setBackgroundResource", R.drawable.bg_today)
                    }
                    cell.date in noteDates -> {
                        rv.setTextColor(id, color)
                        rv.setInt(id, "setBackgroundResource", noteBg)
                    }
                    else -> {
                        rv.setTextColor(id, color)
                        rv.setInt(id, "setBackgroundResource", 0)
                    }
                }
                if (hasWidget) rv.setOnClickPendingIntent(id, calendarDateIntent(context, widgetId, cell.date))
            }

            if (hasWidget) {
                rv.setOnClickPendingIntent(R.id.btn_prev, broadcastIntent(context, widgetId, ACTION_PREV))
                rv.setOnClickPendingIntent(R.id.btn_next, broadcastIntent(context, widgetId, ACTION_NEXT))
                rv.setOnClickPendingIntent(R.id.tv_month, calendarMonthIntent(context, widgetId))
                if (viewingCurrent) {
                    rv.setOnClickPendingIntent(R.id.tv_today, calendarDateIntent(context, widgetId, today))
                } else {
                    rv.setOnClickPendingIntent(R.id.tv_today, broadcastIntent(context, widgetId, ACTION_TODAY))
                }
            }
            return rv
        }

        private fun shiftMonth(context: Context, widgetId: Int, delta: Int) {
            val store = WidgetStore(context)
            val current = YearMonth.now()
            val shown = store.displayedMonth(widgetId, current)
            val next = shown.plusMonths(delta.toLong())
            store.setDisplayedMonth(widgetId, if (next == current) null else next, current)
            updateWidget(context, AppWidgetManager.getInstance(context), widgetId)
        }

        private fun resetMonth(context: Context, widgetId: Int) {
            val store = WidgetStore(context)
            store.setDisplayedMonth(widgetId, null, YearMonth.now())
            updateWidget(context, AppWidgetManager.getInstance(context), widgetId)
        }

        private fun broadcastIntent(context: Context, widgetId: Int, action: String): PendingIntent {
            val intent = Intent(context, MonthCalendarWidget::class.java).apply {
                setAction(action)
                putExtra(EXTRA_WIDGET_ID, widgetId)
            }
            return PendingIntent.getBroadcast(
                context, widgetId, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun calendarDateIntent(context: Context, widgetId: Int, date: LocalDate): PendingIntent {
            val intent = Intent(context, CalendarActivity::class.java).apply {
                action = CalendarActivity.ACTION_OPEN
                data = Uri.parse("mywidgets://calendar/date/$date")
                putExtra(CalendarActivity.EXTRA_DATE, date.toString())
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return PendingIntent.getActivity(
                context, widgetId, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun calendarMonthIntent(context: Context, widgetId: Int): PendingIntent {
            val intent = Intent(context, CalendarActivity::class.java).apply {
                action = CalendarActivity.ACTION_OPEN
                data = Uri.parse("mywidgets://calendar/month")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return PendingIntent.getActivity(
                context, widgetId, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
