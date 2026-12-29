package com.mac.mywidgets

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class MainActivity : Activity() {

    private lateinit var clockHost: FrameLayout
    private lateinit var calendarHost: FrameLayout
    private lateinit var weatherCard: LinearLayout
    private var built = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
        topBar.addView(textView("วิดเจ็ตของฉัน", 25f, AppColors.text, "sans-serif-black").apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        topBar.addView(secondaryPill("ตั้งค่า", 13f) {
            launchInTask(Intent(this@MainActivity, SettingsActivity::class.java))
        })
        root.addView(topBar)
        root.addView(textView("นาฬิกา · อากาศ · ปฏิทิน", 13.5f, AppColors.textSecondary).apply {
            setPadding(0, dp(8f), 0, dp(18f))
        })

        weatherCard = card(radiusDp = 24f).apply {
            setPadding(dp(16f), dp(14f), dp(16f), dp(14f))
            isClickable = true
            setOnClickListener { launchInTask(Intent(this@MainActivity, WeeklyForecastActivity::class.java)) }
        }
        root.addView(
            weatherCard,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )

        root.addView(sectionLabel("นาฬิกา & อากาศ", 24))
        clockHost = FrameLayout(this)
        root.addView(
            previewCard(clockHost, 0.32f),
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )
        root.addView(
            primaryPill("เพิ่มลงหน้าจอ") { addToHome(ClockWeatherWidget::class.java, "นาฬิกา & สภาพอากาศ") },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = dp(10f) }
        )

        root.addView(sectionLabel("ปฏิทิน", 22))
        calendarHost = FrameLayout(this)
        root.addView(
            previewCard(calendarHost, 0.66f),
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )
        root.addView(
            primaryPill("เพิ่มลงหน้าจอ") { addToHome(MonthCalendarWidget::class.java, "ปฏิทินทั้งเดือน") },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = dp(10f) }
        )

        root.addView(textView("แตะวิดเจ็ตเพื่อเปิด · กดค้างเพื่อปรับขนาด", 12f, AppColors.textTertiary).apply {
            setPadding(0, dp(22f), 0, 0)
        })
        built = true
    }

    override fun onResume() {
        super.onResume()
        if (!built) return
        renderWeather()
        refreshPreviews()
        syncWidgets()
    }

    private fun syncWidgets() {
        MonthCalendarWidget.requestUpdate(this)
        val store = WidgetStore(this)
        val stale = !store.hasWeather || store.weeklyJson == null ||
            System.currentTimeMillis() - store.weatherFetchedAt > WeatherRepository.FRESH_MS
        if (!stale) {
            ClockWeatherWidget.requestUpdate(applicationContext)
            return
        }
        Thread {
            WeatherRepository.refreshIfStale(applicationContext, force = false)
            runOnUiThread {
                if (!isFinishing && built) {
                    renderWeather()
                    refreshPreviews()
                }
                ClockWeatherWidget.requestUpdate(applicationContext)
            }
        }.start()
    }

    // ---------- Weather card ----------

    private fun renderWeather() {
        val store = WidgetStore(this)
        val weekly = WeatherRepository.cachedWeekly(this)
        val theme = Themes.light
        weatherCard.removeAllViews()

        if (weekly == null) {
            weatherCard.addView(textView(store.cityName, 13f, AppColors.textSecondary, "sans-serif-medium"))
            weatherCard.addView(textView(
                if (store.hasWeather) "กำลังโหลด..." else "แตะดูพยากรณ์ 7 วัน",
                16f, AppColors.text, "sans-serif-medium", true
            ).apply { setPadding(0, dp(8f), 0, 0) })
            return
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(textView(store.cityName, 13f, AppColors.textSecondary, "sans-serif-medium").apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        header.addView(textView("ดู 7 วัน ›", 12.5f, AppColors.accent, "sans-serif-medium"))
        weatherCard.addView(header)

        val mainRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(2f), 0, 0)
        }
        mainRow.addView(textView("${weekly.current.temp}°", 42f, AppColors.text, "sans-serif-black"))
        val iconPx = dp(54f)
        mainRow.addView(ImageView(this).apply {
            setImageBitmap(WeatherIcon.render(iconPx, weekly.current.code, weekly.current.isDay, theme))
        }, LinearLayout.LayoutParams(iconPx, iconPx).apply { marginStart = dp(6f) })

        val descCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        descCol.addView(textView(Wmo.desc(weekly.current.code), 15f, AppColors.text, "sans-serif-medium", true))
        descCol.addView(textView("สูง ${weekly.current.hi}°  ·  ต่ำ ${weekly.current.lo}°", 12f, AppColors.textSecondary).apply {
            setPadding(0, dp(5f), 0, 0)
        })
        mainRow.addView(
            descCol,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(10f) }
        )
        weatherCard.addView(mainRow)

        val miniRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(12f), 0, 0)
        }
        for ((idx, d) in weekly.days.withIndex()) {
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
            }
            val label = if (idx == 0) "วันนี้" else CalendarMath.thaiDaysShort[CalendarMath.colOf(d.date.dayOfWeek)]
            col.addView(textView(label, 10.5f, if (idx == 0) AppColors.accent else AppColors.textTertiary, "sans-serif-medium"))
            val size = dp(28f)
            col.addView(ImageView(this).apply {
                setImageBitmap(WeatherIcon.render(size, d.code, true, theme))
            }, LinearLayout.LayoutParams(size, size).apply { topMargin = dp(2f) })
            col.addView(textView("${d.hi}°", 12f, AppColors.text, "sans-serif-medium", true).apply {
                setPadding(0, dp(2f), 0, 0)
            })
            col.addView(textView("${d.lo}°", 10.5f, AppColors.textTertiary).apply {
                setPadding(0, dp(3f), 0, 0)
            })
            miniRow.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        weatherCard.addView(miniRow)

        val time = DateTimeFormatter.ofPattern("HH:mm")
            .format(Instant.ofEpochMilli(weekly.fetchedAt).atZone(ZoneId.systemDefault()))
        weatherCard.addView(textView("อัปเดต $time น.", 10.5f, AppColors.textTertiary).apply {
            setPadding(0, dp(8f), 0, 0)
        })
    }

    // ---------- Widget previews ----------

    private fun refreshPreviews() {
        val store = WidgetStore(this)
        clockHost.showRemoteViews(this, ClockWeatherWidget.buildViews(this, store.themeFor("clock"), store))
        calendarHost.showRemoteViews(this, MonthCalendarWidget.buildViews(this, store.themeFor("calendar")))
    }

    private fun sectionLabel(text: String, topPad: Int): TextView =
        textView(text, 13f, AppColors.textSecondary, "sans-serif-medium").apply {
            setPadding(0, dp(topPad.toFloat()), 0, dp(8f))
        }

    private fun previewCard(host: FrameLayout, ratio: Float): FrameLayout {
        val card = FrameLayout(this).apply {
            background = roundBg(0xFF121A36.toInt(), 26f, 0xFF243058.toInt(), 1f)
            setPadding(dp(12f), dp(12f), dp(12f), dp(12f))
        }
        val innerWidth = resources.displayMetrics.widthPixels - dp(40f) - dp(24f)
        host.layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, (innerWidth * ratio).toInt()
        )
        card.addView(host)
        return card
    }

    private fun addToHome(provider: Class<*>, label: String) {
        val mgr = AppWidgetManager.getInstance(this)
        if (mgr.isRequestPinAppWidgetSupported) {
            val ok = mgr.requestPinAppWidget(ComponentName(this, provider), null, null)
            if (ok) toast("เลือกวาง \"$label\" บนหน้าจอหลักได้เลย")
            else toast("เพิ่มไม่สำเร็จ: กดค้างที่หน้าจอหลัก → วิดเจ็ต → วิดเจ็ตของฉัน")
        } else {
            toast("กดค้างที่หน้าจอหลัก → วิดเจ็ต → วิดเจ็ตของฉัน")
        }
    }
}
