package com.mac.mywidgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.TypedValue
import android.widget.RemoteViews
import java.time.LocalDate

class ClockWeatherWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetRefresh.scheduleNextMidnight(context)
        val pending = goAsync()
        val ctx = context.applicationContext
        Thread {
            try {
                WeatherRepository.refreshIfStale(ctx)
                for (id in appWidgetIds) updateWidget(ctx, appWidgetManager, id)
            } finally {
                pending?.finish()
            }
        }.start()
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_LOCALE_CHANGED -> requestUpdate(context, false)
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

    companion object {
        fun requestUpdate(context: Context, forceWeather: Boolean = false) {
            val ctx = context.applicationContext
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, ClockWeatherWidget::class.java))
            if (ids.isEmpty()) {
                if (forceWeather) {
                    Thread { WeatherRepository.refreshIfStale(ctx, true) }.start()
                }
                return
            }
            WidgetRefresh.scheduleNextMidnight(ctx)
            Thread {
                WeatherRepository.refreshIfStale(ctx, forceWeather)
                for (id in ids) updateWidget(ctx, mgr, id)
            }.start()
        }

        fun updateWidget(context: Context, mgr: AppWidgetManager, widgetId: Int) {
            val store = WidgetStore(context)
            val heightDp = mgr.getAppWidgetOptions(widgetId)
                .getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
            val compact = heightDp in 1..96
            val rv = buildViews(context, store.themeFor("clock"), store, compact = compact)
            val intent = Intent(context, WeeklyForecastActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val pi = PendingIntent.getActivity(
                context, widgetId, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            rv.setOnClickPendingIntent(R.id.root, pi)
            mgr.updateAppWidget(widgetId, rv)
        }

        fun buildViews(
            context: Context,
            theme: WidgetTheme,
            store: WidgetStore = WidgetStore(context),
            cityOverride: String? = null,
            compact: Boolean = false
        ): RemoteViews {
            val rv = RemoteViews(context.packageName, R.layout.widget_clock_weather)
            rv.setInt(
                R.id.root, "setBackgroundResource",
                if (theme.dark) R.drawable.bg_card_dark else R.drawable.bg_card_light
            )
            rv.setTextColor(R.id.tv_time, theme.textPrimary)
            rv.setTextColor(R.id.tv_date, theme.textSecondary)
            rv.setTextColor(R.id.tv_weather_temp, theme.textPrimary)
            rv.setTextColor(R.id.tv_weather_desc, theme.textSecondary)
            rv.setTextColor(R.id.tv_weather_place, theme.textTertiary)
            if (compact) {
                rv.setTextViewTextSize(R.id.tv_time, TypedValue.COMPLEX_UNIT_DIP, 38f)
                rv.setTextViewTextSize(R.id.tv_date, TypedValue.COMPLEX_UNIT_DIP, 11.5f)
                rv.setTextViewTextSize(R.id.tv_weather_temp, TypedValue.COMPLEX_UNIT_DIP, 25f)
                rv.setTextViewTextSize(R.id.tv_weather_desc, TypedValue.COMPLEX_UNIT_DIP, 11f)
                rv.setTextViewTextSize(R.id.tv_weather_place, TypedValue.COMPLEX_UNIT_DIP, 10.5f)
            }
            rv.setTextViewText(R.id.tv_date, CalendarMath.fullDate(LocalDate.now()))
            if (store.hasWeather) {
                val w = store.weather()
                val px = context.dp(if (compact) 36f else 48f)
                rv.setImageViewBitmap(R.id.iv_weather_icon, WeatherIcon.render(px, w.code, w.isDay, theme))
                rv.setTextViewText(R.id.tv_weather_temp, "${w.temp}°")
                rv.setTextViewText(R.id.tv_weather_desc, Wmo.desc(w.code))
            } else {
                rv.setTextViewText(R.id.tv_weather_temp, "--°")
                rv.setTextViewText(R.id.tv_weather_desc, "กำลังอัปเดต")
            }
            rv.setTextViewText(R.id.tv_weather_place, cityOverride ?: store.cityName)
            return rv
        }
    }
}
