package com.mac.mywidgets

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class SettingsActivity : Activity() {

    private lateinit var store: WidgetStore
    private var clockThemeName = "dark"
    private var calThemeName = "dark"

    private var clockPreviewHost: FrameLayout? = null
    private var calendarPreviewHost: FrameLayout? = null
    private lateinit var clockDarkChip: TextView
    private lateinit var clockLightChip: TextView
    private lateinit var calDarkChip: TextView
    private lateinit var calLightChip: TextView
    private var locationSection: LocationSection? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = WidgetStore(this)
        clockThemeName = store.clockTheme
        calThemeName = store.calendarTheme
        buildUi()
    }

    override fun onResume() {
        super.onResume()
        MonthCalendarWidget.requestUpdate(this)
        ClockWeatherWidget.requestUpdate(this)
    }

    private fun buildUi() {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(AppColors.bg)
            isFillViewport = true
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20f), dp(10f), dp(20f), dp(28f))
        }
        scroll.addView(root, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        setContentView(scroll)
        applySystemBarsPadding(scroll)

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        topBar.addView(TextView(this).apply {
            text = "‹"
            textSize = 28f
            setTextColor(AppColors.text)
            includeFontPadding = false
            isClickable = true
            contentDescription = "กลับ"
            setPadding(dp(4f), dp(2f), dp(16f), dp(6f))
            setOnClickListener { finish() }
        })
        topBar.addView(textView("ตั้งค่า", 20f, AppColors.text, "sans-serif-medium", true))
        root.addView(topBar)

        val innerWidth = resources.displayMetrics.widthPixels - dp(40f) - dp(24f)

        // --- Clock & weather theme ---
        root.addView(sectionLabel("ธีมนาฬิกา & อากาศ", 18))
        clockPreviewHost = FrameLayout(this)
        root.addView(previewCard(clockPreviewHost!!, innerWidth, 0.32f))
        clockDarkChip = chip("มืด", clockThemeName == "dark") { setClockTheme("dark") }
        clockLightChip = chip("สว่าง", clockThemeName == "light") { setClockTheme("light") }
        root.addView(chipRow(clockDarkChip, clockLightChip))

        // --- Calendar theme ---
        root.addView(sectionLabel("ธีมปฏิทิน", 22))
        calendarPreviewHost = FrameLayout(this)
        root.addView(previewCard(calendarPreviewHost!!, innerWidth, 0.66f))
        calDarkChip = chip("มืด", calThemeName == "dark") { setCalTheme("dark") }
        calLightChip = chip("สว่าง", calThemeName == "light") { setCalTheme("light") }
        root.addView(chipRow(calDarkChip, calLightChip))

        // --- Location ---
        root.addView(sectionLabel("ตำแหน่งอากาศ", 22))
        val section = LocationSection(this, store.lat, store.lon, store.cityName) { lat, lon, name ->
            store.cityName = name
            store.lat = lat
            store.lon = lon
            store.invalidateWeather()
            refreshClockPreview()
            ClockWeatherWidget.requestUpdate(this, forceWeather = true)
        }
        locationSection = section
        root.addView(section.build())

        refreshClockPreview()
        refreshCalendarPreview()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        locationSection?.onRequestPermissionsResult(requestCode, grantResults)
    }

    private fun setClockTheme(name: String) {
        clockThemeName = name
        store.clockTheme = name
        styleChip(clockDarkChip, name == "dark")
        styleChip(clockLightChip, name == "light")
        refreshClockPreview()
        ClockWeatherWidget.requestUpdate(this)
    }

    private fun setCalTheme(name: String) {
        calThemeName = name
        store.calendarTheme = name
        styleChip(calDarkChip, name == "dark")
        styleChip(calLightChip, name == "light")
        refreshCalendarPreview()
        MonthCalendarWidget.requestUpdate(this)
    }

    private fun themeFor(name: String): WidgetTheme = if (name == "light") Themes.light else Themes.dark

    private fun refreshClockPreview() {
        clockPreviewHost?.showRemoteViews(this, ClockWeatherWidget.buildViews(this, themeFor(clockThemeName), store))
    }

    private fun refreshCalendarPreview() {
        calendarPreviewHost?.showRemoteViews(this, MonthCalendarWidget.buildViews(this, themeFor(calThemeName)))
    }

    private fun sectionLabel(text: String, topPad: Int): TextView =
        textView(text, 13.5f, AppColors.textSecondary, "sans-serif-medium").apply {
            setPadding(0, dp(topPad.toFloat()), 0, dp(10f))
        }

    private fun chipRow(a: TextView, b: TextView): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(a, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(5f) })
            addView(b, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(5f) })
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = dp(10f) }
        }

    private fun previewCard(host: FrameLayout, innerWidth: Int, ratio: Float): FrameLayout {
        val card = FrameLayout(this).apply {
            background = roundBg(0xFF121A36.toInt(), 26f, 0xFF243058.toInt(), 1f)
            setPadding(dp(12f), dp(12f), dp(12f), dp(12f))
        }
        host.layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (innerWidth * ratio).toInt())
        card.addView(host)
        card.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        return card
    }
}
