package com.mac.mywidgets

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.abs

open class WidgetConfigActivity : Activity() {

    open val widgetType: String get() = "clock"

    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private lateinit var store: WidgetStore

    private var selectedTheme = "dark"
    private var pendingName = ""

    private lateinit var previewHost: FrameLayout
    private lateinit var themeDarkBtn: TextView
    private lateinit var themeLightBtn: TextView
    private var locationSection: LocationSection? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = WidgetStore(this)
        widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            toast("ไม่พบวิดเจ็ตที่ต้องการตั้งค่า")
            finish()
            return
        }
        if (intent.action == AppWidgetManager.ACTION_APPWIDGET_CONFIGURE) {
            setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        }
        selectedTheme = if (widgetType == "clock") store.clockTheme else store.calendarTheme
        pendingName = store.cityName
        buildUi()
    }

    private fun buildUi() {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(AppColors.bg)
            isFillViewport = true
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20f), dp(12f), dp(20f), dp(24f))
        }
        scroll.addView(root, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        setContentView(scroll)
        applySystemBarsPadding(scroll)

        root.addView(textView(
            if (widgetType == "clock") "ตั้งค่านาฬิกา & สภาพอากาศ" else "ตั้งค่าปฏิทิน",
            21f, AppColors.text, "sans-serif-medium", true
        ))
        root.addView(textView(
            if (widgetType == "clock") "เลือกธีมวิดเจ็ตและตำแหน่งสำหรับแสดงสภาพอากาศ"
            else "เลือกธีมของวิดเจ็ตปฏิทิน",
            13.5f, AppColors.textSecondary
        ).apply { setPadding(0, dp(6f), 0, dp(16f)) })

        val card = FrameLayout(this).apply {
            background = roundBg(0xFF121A36.toInt(), 24f, 0xFF243058.toInt(), 1f)
            setPadding(dp(12f), dp(12f), dp(12f), dp(12f))
        }
        previewHost = FrameLayout(this)
        val innerWidth = resources.displayMetrics.widthPixels - dp(40f) - dp(24f)
        val ratio = if (widgetType == "clock") 0.32f else 0.66f
        previewHost.layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, (innerWidth * ratio).toInt()
        )
        card.addView(previewHost)
        root.addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        root.addView(sectionLabel("ธีมวิดเจ็ต", 20))
        val themeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        themeDarkBtn = themeChoice("มืด") {
            selectedTheme = "dark"
            updateThemeButtons()
            refreshPreview()
        }
        themeLightBtn = themeChoice("สว่าง") {
            selectedTheme = "light"
            updateThemeButtons()
            refreshPreview()
        }
        themeRow.addView(themeDarkBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6f) })
        themeRow.addView(themeLightBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(6f) })
        root.addView(themeRow)
        updateThemeButtons()

        if (widgetType == "clock") {
            root.addView(sectionLabel("ตำแหน่งสภาพอากาศ", 20))
            val section = LocationSection(this, store.lat, store.lon, store.cityName) { _, _, name ->
                pendingName = name
                refreshPreview()
            }
            locationSection = section
            root.addView(section.build())
        }

        root.addView(textView(
            if (widgetType == "clock")
                "แตะวิดเจ็ตเพื่อดูพยากรณ์ 7 วัน"
            else "แตะวิดเจ็ตเพื่อเปิดปฏิทินเต็มจอ",
            12f, AppColors.textTertiary
        ).apply { setPadding(0, dp(16f), 0, dp(16f)) })

        root.addView(primaryPill("บันทึก") { save() }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        root.addView(TextView(this).apply {
            text = "ยกเลิก"
            gravity = Gravity.CENTER
            textSize = 14f
            setTextColor(AppColors.textSecondary)
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            isClickable = true
            setPadding(dp(16f), dp(14f), dp(16f), dp(14f))
            setOnClickListener { finish() }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4f) })

        refreshPreview()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        locationSection?.onRequestPermissionsResult(requestCode, grantResults)
    }

    private fun sectionLabel(text: String, topPad: Int): TextView =
        textView(text, 13f, AppColors.textSecondary, "sans-serif-medium").apply {
            setPadding(0, dp(topPad.toFloat()), 0, dp(8f))
        }

    private fun themeChoice(label: String, onClick: () -> Unit): TextView = TextView(this).apply {
        text = label
        gravity = Gravity.CENTER
        textSize = 14f
        typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
        isClickable = true
        includeFontPadding = false
        setPadding(dp(12f), dp(12f), dp(12f), dp(12f))
        setOnClickListener { onClick() }
    }

    private fun updateThemeButtons() {
        styleChip(themeDarkBtn, selectedTheme == "dark")
        styleChip(themeLightBtn, selectedTheme == "light")
    }

    private fun refreshPreview() {
        val theme = if (selectedTheme == "light") Themes.light else Themes.dark
        val rv = if (widgetType == "clock")
            ClockWeatherWidget.buildViews(this, theme, store, cityOverride = pendingName)
        else
            MonthCalendarWidget.buildViews(this, theme)
        previewHost.showRemoteViews(this, rv)
    }

    private fun save() {
        if (widgetType == "clock") {
            val section = locationSection
            val lat = section?.lat ?: store.lat
            val lon = section?.lon ?: store.lon
            val name = section?.name ?: store.cityName
            val moved = abs(lat - store.lat) > 0.0001 || abs(lon - store.lon) > 0.0001
            store.clockTheme = selectedTheme
            store.cityName = name
            store.lat = lat
            store.lon = lon
            if (moved) store.invalidateWeather()
            ClockWeatherWidget.requestUpdate(this, forceWeather = moved)
        } else {
            store.calendarTheme = selectedTheme
            MonthCalendarWidget.requestUpdate(this)
        }
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        finish()
    }
}

class ClockWidgetConfigActivity : WidgetConfigActivity() {
    override val widgetType: String get() = "clock"
}

class CalendarWidgetConfigActivity : WidgetConfigActivity() {
    override val widgetType: String get() = "calendar"
}
