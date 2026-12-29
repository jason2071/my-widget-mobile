package com.mac.mywidgets

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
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
import java.util.Locale

class WeeklyForecastActivity : Activity() {

    private lateinit var heroCard: LinearLayout
    private lateinit var daysCard: LinearLayout
    private lateinit var footerNote: TextView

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
        topBar.addView(textView("พยากรณ์อากาศ", 20f, AppColors.text, "sans-serif-medium", true).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        topBar.addView(secondaryPill("ตั้งค่า", 13f) {
            launchInTask(Intent(this@WeeklyForecastActivity, SettingsActivity::class.java))
        })
        root.addView(topBar)

        heroCard = card().apply { setPadding(dp(18f), dp(16f), dp(18f), dp(16f)) }
        root.addView(
            heroCard,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = dp(16f) }
        )

        daysCard = card().apply { setPadding(dp(18f), dp(14f), dp(18f), dp(10f)) }
        root.addView(
            daysCard,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = dp(14f) }
        )

        footerNote = textView("", 11.5f, AppColors.textTertiary).apply {
            setPadding(0, dp(12f), 0, 0)
            setLineSpacing(dp(2f).toFloat(), 1f)
        }
        root.addView(footerNote)
    }

    override fun onResume() {
        super.onResume()
        render()
        MonthCalendarWidget.requestUpdate(this)
        Thread {
            val ok = WeatherRepository.refreshIfStale(applicationContext, force = false)
            runOnUiThread {
                ClockWeatherWidget.requestUpdate(applicationContext)
                if (isFinishing) return@runOnUiThread
                if (ok || WeatherRepository.cachedWeekly(applicationContext) != null) render()
            }
        }.start()
    }

    private fun render() {
        val store = WidgetStore(this)
        val cached = WeatherRepository.cachedWeekly(this)
        val theme = Themes.light
        heroCard.removeAllViews()
        daysCard.removeAllViews()

        if (cached == null) {
            if (store.hasWeather) {
                heroCard.addView(textView("กำลังโหลดพยากรณ์...", 15f, AppColors.textSecondary, "sans-serif-medium"))
            } else {
                heroCard.addView(textView("ยังไม่มีข้อมูลสภาพอากาศ", 16f, AppColors.text, "sans-serif-medium", true))
                heroCard.addView(textView("เชื่อมต่ออินเทอร์เน็ตแล้วลองใหม่อีกครั้ง", 13f, AppColors.textSecondary).apply {
                    setPadding(0, dp(6f), 0, 0)
                })
                heroCard.addView(
                    secondaryPill("ลองใหม่", 14f) { refreshNow() },
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                        .apply { topMargin = dp(12f) }
                )
            }
            footerNote.text = ""
            return
        }

        // Hero
        heroCard.addView(textView(store.cityName, 14f, AppColors.textSecondary, "sans-serif-medium"))
        val mainRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val left = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        left.addView(textView("${cached.current.temp}°", 62f, AppColors.text, "sans-serif-black"))
        left.addView(textView(Wmo.desc(cached.current.code), 15f, AppColors.text, "sans-serif-medium", true).apply {
            setPadding(0, dp(2f), 0, 0)
        })
        left.addView(textView("สูง ${cached.current.hi}°  ·  ต่ำ ${cached.current.lo}°", 12.5f, AppColors.textSecondary).apply {
            setPadding(0, dp(6f), 0, 0)
        })
        mainRow.addView(left, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val iconSize = dp(88f)
        mainRow.addView(ImageView(this).apply {
            setImageBitmap(WeatherIcon.render(iconSize, cached.current.code, cached.current.isDay, theme))
        }, LinearLayout.LayoutParams(iconSize, iconSize))
        heroCard.addView(
            mainRow,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = dp(4f) }
        )

        val metrics = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(14f), 0, 0)
        }
        metrics.addView(metric("รู้สึกเหมือน", "${cached.feelsLike}°"), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        metrics.addView(metric("ความชื้น", "${cached.humidity}%"), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        metrics.addView(
            metric("ลม กม./ชม.", String.format(Locale.US, "%.1f", cached.windKmh)),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        heroCard.addView(metrics)

        // 7 days
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(textView("พยากรณ์ 7 วัน", 15f, AppColors.text, "sans-serif-medium", true).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        header.addView(textView("รีเฟรช", 12.5f, AppColors.accent, "sans-serif-medium").apply {
            isClickable = true
            setPadding(dp(10f), dp(4f), dp(2f), dp(4f))
            setOnClickListener { refreshNow() }
        })
        daysCard.addView(header)

        val today = LocalDate.now()
        for ((idx, d) in cached.days.withIndex()) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(9f), 0, dp(9f))
            }
            val dayLabel = when (idx) {
                0 -> "วันนี้"
                else -> CalendarMath.friendlyDate(d.date, today)
            }
            row.addView(
                textView(
                    dayLabel, 13.5f,
                    if (idx == 0) AppColors.text else AppColors.textSecondary,
                    "sans-serif-medium", idx == 0
                ),
                LinearLayout.LayoutParams(dp(88f), ViewGroup.LayoutParams.WRAP_CONTENT)
            )
            val iconSize = dp(34f)
            row.addView(ImageView(this).apply {
                setImageBitmap(WeatherIcon.render(iconSize, d.code, true, theme))
            }, LinearLayout.LayoutParams(iconSize, iconSize).apply { marginStart = dp(2f) })

            val descCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            descCol.addView(textView(Wmo.desc(d.code), 12.5f, AppColors.textSecondary))
            if (d.rainProb > 0) {
                descCol.addView(textView("ฝน ${d.rainProb}%", 11f, theme.rain, "sans-serif-medium").apply {
                    setPadding(0, dp(3f), 0, 0)
                })
            }
            row.addView(
                descCol,
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(10f) }
            )

            val temps = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            temps.addView(textView("${d.hi}°", 13.5f, AppColors.text, "sans-serif-medium", true))
            temps.addView(textView(" / ${d.lo}°", 13.5f, AppColors.textTertiary, "sans-serif-medium"))
            row.addView(temps)
            daysCard.addView(row)
            if (idx < cached.days.size - 1) {
                daysCard.addView(View(this).apply {
                    setBackgroundColor(AppColors.divider)
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1f))
                })
            }
        }

        footerNote.text = "อัปเดต ${timeText(cached.fetchedAt)} น."
    }

    private fun metric(label: String, value: String): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(textView(value, 15.5f, AppColors.text, "sans-serif-medium", true))
            addView(textView(label, 11f, AppColors.textTertiary).apply { setPadding(0, dp(3f), 0, 0) })
        }

    private fun refreshNow() {
        toast("กำลังอัปเดต...")
        Thread {
            val ok = WeatherRepository.refreshIfStale(applicationContext, force = true)
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                render()
                if (!ok) toast("อัปเดตไม่ได้ ตรวจสอบอินเทอร์เน็ต")
            }
        }.start()
    }

    private fun timeText(millis: Long): String =
        DateTimeFormatter.ofPattern("HH:mm").format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))
}
