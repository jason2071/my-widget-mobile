package com.mac.mywidgets

import android.app.Dialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h914dp-xxhdpi")
class RenderPreviewTest {

    private val outDir: File = File(System.getProperty("user.dir")!!, "../preview").canonicalFile

    @Test
    fun renderWidgets() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val store = WidgetStore(ctx)
        seed(ctx, store)
        outDir.mkdirs()

        render(ctx, ClockWeatherWidget.buildViews(ctx, Themes.dark, store), 380, 118, File(outDir, "clock_dark.png"))
        render(ctx, ClockWeatherWidget.buildViews(ctx, Themes.light, store), 380, 118, File(outDir, "clock_light.png"))
        render(ctx, MonthCalendarWidget.buildViews(ctx, Themes.dark), 380, 250, File(outDir, "calendar_dark.png"))
        render(ctx, MonthCalendarWidget.buildViews(ctx, Themes.light), 380, 250, File(outDir, "calendar_light.png"))

        // Weather icon contact sheet
        val iconSize = 160
        val codes = intArrayOf(0, 1, 2, 3, 45, 53, 65, 73, 95)
        val sheet = Bitmap.createBitmap(iconSize * codes.size, iconSize * 2, Bitmap.Config.ARGB_8888)
        val sc = Canvas(sheet)
        sc.drawColor(0xFF121A36.toInt())
        for (dayNight in 0..1) {
            for ((i, code) in codes.withIndex()) {
                val bmp = WeatherIcon.render(iconSize, code, dayNight == 0, Themes.dark)
                sc.drawBitmap(bmp, (i * iconSize).toFloat(), (dayNight * iconSize).toFloat(), null)
            }
        }
        FileOutputStream(File(outDir, "weather_icons.png")).use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun renderAppScreens() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val store = WidgetStore(ctx)
        store.clockTheme = "dark"
        store.calendarTheme = "dark"
        seed(ctx, store)
        outDir.mkdirs()

        val main = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        shadowOf(Looper.getMainLooper()).idle()
        shotActivity(main.window.decorView, File(outDir, "screen_main.png"))

        val forecast = Robolectric.buildActivity(WeeklyForecastActivity::class.java).setup().get()
        shadowOf(Looper.getMainLooper()).idle()
        shotActivity(forecast.window.decorView, File(outDir, "screen_forecast.png"))

        val calendar = Robolectric.buildActivity(CalendarActivity::class.java, CalendarActivity.monthIntent(ctx)).setup().get()
        shadowOf(Looper.getMainLooper()).idle()
        shotActivity(calendar.window.decorView, File(outDir, "screen_calendar.png"), fixedHeightDp = 914)

        // Day sheet (open the day with an existing mark)
        val target = LocalDate.now().plusDays(2)
        val cell = findViewByTag(calendar.window.decorView, target)
        if (cell != null) {
            cell.performClick()
            shadowOf(Looper.getMainLooper()).idle()
            val dialog: Dialog? = ShadowDialog.getLatestDialog()
            if (dialog != null) {
                shotDialog(dialog, File(outDir, "screen_calendar_sheet.png"))
                val editBtn = dialog.window?.decorView?.let { findClickableText(it, "แก้ไข") }
                if (editBtn != null) {
                    editBtn.performClick()
                    shadowOf(Looper.getMainLooper()).idle()
                    shotDialog(dialog, File(outDir, "screen_calendar_edit.png"))
                }
            }
        }

        val settings = Robolectric.buildActivity(SettingsActivity::class.java).setup().get()
        shadowOf(Looper.getMainLooper()).idle()
        shotActivity(settings.window.decorView, File(outDir, "screen_settings.png"))
    }

    private fun seed(ctx: Context, store: WidgetStore) {
        val today = LocalDate.now()
        val days = (0 until 7).map { i ->
            DayForecast(
                date = today.plusDays(i.toLong()),
                code = intArrayOf(0, 2, 3, 61, 80, 95, 45)[i],
                hi = 32 - i / 2,
                lo = 21 + i % 2,
                rainProb = intArrayOf(0, 10, 20, 60, 70, 80, 30)[i]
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
        store.cityName = "บางรัก"
        val notes = NoteStore(ctx)
        for (n in notes.all()) notes.delete(n.id)
        notes.add("ค่าไฟ", RepeatType.MONTHLY, today.withDayOfMonth(5))
        notes.add("ไปหาหมอ", RepeatType.ONCE, today.plusDays(2))
        notes.add("ประชุมทีม", RepeatType.WEEKLY, today)
    }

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

    private fun findClickableText(root: View, label: String): View? {
        if (root is android.widget.TextView && root.isClickable && root.text?.toString() == label) return root
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                val found = findClickableText(root.getChildAt(i), label)
                if (found != null) return found
            }
        }
        return null
    }

    private fun shotActivity(view: View, file: File, fixedHeightDp: Int? = null) {
        val dm = view.resources.displayMetrics
        val w = (411 * dm.density).toInt()
        val h: Int
        if (fixedHeightDp != null) {
            h = (fixedHeightDp * dm.density).toInt()
            view.measure(
                View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
            )
            view.layout(0, 0, w, h)
        } else {
            val maxH = (1700 * dm.density).toInt()
            view.measure(
                View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(maxH, View.MeasureSpec.AT_MOST)
            )
            h = view.measuredHeight.coerceAtLeast((760 * dm.density).toInt())
            view.layout(0, 0, w, h)
        }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(0xFFF3F6FB.toInt())
        view.draw(c)
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun shotDialog(dialog: Dialog, file: File) {
        val decor = dialog.window?.decorView ?: return
        val dm = decor.resources.displayMetrics
        val w = (411 * dm.density).toInt()
        decor.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val dh = decor.measuredHeight
        if (dh <= 0) return
        decor.layout(0, 0, w, dh)
        val padTop = (60 * dm.density).toInt()
        val bmp = Bitmap.createBitmap(w, dh + padTop, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(0xFFB9C0CE.toInt())
        c.translate(0f, padTop.toFloat())
        decor.draw(c)
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun render(ctx: Context, rv: android.widget.RemoteViews, wDp: Int, hDp: Int, file: File) {
        val dm = ctx.resources.displayMetrics
        val w = (wDp * dm.density).toInt()
        val h = (hDp * dm.density).toInt()
        val host = FrameLayout(ctx)
        val view = rv.apply(ctx, host)
        if (view.parent == null) host.addView(view)
        view.layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        )
        // TextClock only starts ticking once attached to a window, so show a fixed time for the preview
        val clock = view.findViewById<android.widget.TextClock?>(R.id.tv_time)
        if (clock != null) clock.text = "00:29"
        host.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        )
        host.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(0xFF3B4458.toInt())
        host.draw(c)
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
