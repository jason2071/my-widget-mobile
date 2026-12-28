package com.mac.mywidgets

import android.content.Context
import java.time.YearMonth

data class WeatherNow(
    val temp: Int,
    val hi: Int,
    val lo: Int,
    val code: Int,
    val isDay: Boolean
)

class WidgetStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("widget_prefs", Context.MODE_PRIVATE)

    var clockTheme: String
        get() = prefs.getString(KEY_CLOCK_THEME, "dark") ?: "dark"
        set(v) = prefs.edit().putString(KEY_CLOCK_THEME, v).apply()

    var calendarTheme: String
        get() = prefs.getString(KEY_CAL_THEME, "dark") ?: "dark"
        set(v) = prefs.edit().putString(KEY_CAL_THEME, v).apply()

    var cityName: String
        get() = prefs.getString(KEY_CITY_NAME, "บางรัก") ?: "บางรัก"
        set(v) = prefs.edit().putString(KEY_CITY_NAME, v).apply()

    var lat: Double
        get() = prefs.getString(KEY_LAT, null)?.toDoubleOrNull() ?: 13.7434
        set(v) = prefs.edit().putString(KEY_LAT, v.toString()).apply()

    var lon: Double
        get() = prefs.getString(KEY_LON, null)?.toDoubleOrNull() ?: 100.4959
        set(v) = prefs.edit().putString(KEY_LON, v.toString()).apply()

    val hasWeather: Boolean
        get() = prefs.contains(KEY_W_CODE)

    val weatherFetchedAt: Long
        get() = prefs.getLong(KEY_W_AT, 0L)

    var weeklyJson: String?
        get() = prefs.getString(KEY_WEEKLY, null)
        set(v) {
            prefs.edit().putString(KEY_WEEKLY, v).apply()
        }

    fun putWeather(w: WeatherNow) {
        prefs.edit()
            .putInt(KEY_W_TEMP, w.temp)
            .putInt(KEY_W_HI, w.hi)
            .putInt(KEY_W_LO, w.lo)
            .putInt(KEY_W_CODE, w.code)
            .putBoolean(KEY_W_IS_DAY, w.isDay)
            .putLong(KEY_W_AT, System.currentTimeMillis())
            .apply()
    }

    fun weather(): WeatherNow = WeatherNow(
        temp = prefs.getInt(KEY_W_TEMP, 0),
        hi = prefs.getInt(KEY_W_HI, 0),
        lo = prefs.getInt(KEY_W_LO, 0),
        code = prefs.getInt(KEY_W_CODE, 0),
        isDay = prefs.getBoolean(KEY_W_IS_DAY, true)
    )

    fun invalidateWeather() {
        prefs.edit().putLong(KEY_W_AT, 0L).remove(KEY_WEEKLY).apply()
    }

    fun themeFor(type: String): WidgetTheme {
        val name = if (type == "clock") clockTheme else calendarTheme
        return if (name == "light") Themes.light else Themes.dark
    }

    // --- Calendar widget: which month each widget is browsing ---

    fun displayedMonth(widgetId: Int, current: YearMonth): YearMonth {
        val target = prefs.getString(KEY_CAL_TARGET + widgetId, null) ?: return current
        val base = prefs.getString(KEY_CAL_BASE + widgetId, null) ?: return current
        if (base != current.toString()) return current
        return try {
            YearMonth.parse(target)
        } catch (e: Exception) {
            current
        }
    }

    fun setDisplayedMonth(widgetId: Int, target: YearMonth?, current: YearMonth) {
        val editor = prefs.edit()
        if (target == null || target == current) {
            editor.remove(KEY_CAL_TARGET + widgetId).remove(KEY_CAL_BASE + widgetId)
        } else {
            editor.putString(KEY_CAL_TARGET + widgetId, target.toString())
                .putString(KEY_CAL_BASE + widgetId, current.toString())
        }
        editor.apply()
    }

    fun clearCalendarState(widgetId: Int) {
        prefs.edit()
            .remove(KEY_CAL_TARGET + widgetId)
            .remove(KEY_CAL_BASE + widgetId)
            .apply()
    }

    private companion object {
        const val KEY_CLOCK_THEME = "clock_theme"
        const val KEY_CAL_THEME = "calendar_theme"
        const val KEY_CITY_NAME = "city_name"
        const val KEY_LAT = "lat"
        const val KEY_LON = "lon"
        const val KEY_W_TEMP = "w_temp"
        const val KEY_W_HI = "w_hi"
        const val KEY_W_LO = "w_lo"
        const val KEY_W_CODE = "w_code"
        const val KEY_W_IS_DAY = "w_is_day"
        const val KEY_W_AT = "w_fetched_at"
        const val KEY_WEEKLY = "weekly_json"
        const val KEY_CAL_TARGET = "cal_target_"
        const val KEY_CAL_BASE = "cal_base_"
    }
}
