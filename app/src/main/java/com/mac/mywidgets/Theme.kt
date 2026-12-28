package com.mac.mywidgets

import android.graphics.Color

data class WidgetTheme(
    val dark: Boolean,
    val textPrimary: Int,
    val textSecondary: Int,
    val textTertiary: Int,
    val weekend: Int,
    val holiday: Int,
    val accent: Int,
    val todayText: Int,
    val cloudTop: Int,
    val cloudBottom: Int,
    val cloudShade: Int,
    val sunCore: Int,
    val sunBright: Int,
    val sunGlow: Int,
    val moonBright: Int,
    val moonEdge: Int,
    val moonGlow: Int,
    val star: Int,
    val rain: Int,
    val snow: Int,
    val fog: Int,
    val bolt: Int
) {
    fun faded(color: Int, alpha: Int): Int = Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
}

object Themes {
    val dark = WidgetTheme(
        dark = true,
        textPrimary = 0xFFFFFFFF.toInt(),
        textSecondary = 0xD9FFFFFF.toInt(),
        textTertiary = 0x99FFFFFF.toInt(),
        weekend = 0xFFFF9E8A.toInt(),
        holiday = 0xFF5CC0FF.toInt(),
        accent = 0xFFFFC46B.toInt(),
        todayText = 0xFF20140A.toInt(),
        cloudTop = 0xFFF4F8FF.toInt(),
        cloudBottom = 0xFFB9C8E8.toInt(),
        cloudShade = 0xFF8FA3CC.toInt(),
        sunCore = 0xFFFFE08A.toInt(),
        sunBright = 0xFFFFAE33.toInt(),
        sunGlow = 0x55FFB454,
        moonBright = 0xFFFFE596.toInt(),
        moonEdge = 0xFFFFB43F.toInt(),
        moonGlow = 0x4DFFB454,
        star = 0xFFFFE9A8.toInt(),
        rain = 0xFF7FB6FF.toInt(),
        snow = 0xFFEAF3FF.toInt(),
        fog = 0xFFB7C3DD.toInt(),
        bolt = 0xFFFFD257.toInt()
    )

    val light = WidgetTheme(
        dark = false,
        textPrimary = 0xFF16203A.toInt(),
        textSecondary = 0xB016203A.toInt(),
        textTertiary = 0x8016203A.toInt(),
        weekend = 0xFFE05948.toInt(),
        holiday = 0xFF1B7FE0.toInt(),
        accent = 0xFFD97A1E.toInt(),
        todayText = 0xFF20140A.toInt(),
        cloudTop = 0xFFFFFFFF.toInt(),
        cloudBottom = 0xFFC5D3EC.toInt(),
        cloudShade = 0xFFA4B7DC.toInt(),
        sunCore = 0xFFFFD66E.toInt(),
        sunBright = 0xFFF59A26.toInt(),
        sunGlow = 0x4DFFB454,
        moonBright = 0xFFFFDD7A.toInt(),
        moonEdge = 0xFFF0A030.toInt(),
        moonGlow = 0x3DFFB454,
        star = 0xFFE9A93A.toInt(),
        rain = 0xFF3F86F0.toInt(),
        snow = 0xFF5C8FE0.toInt(),
        fog = 0xFF8FA3C8.toInt(),
        bolt = 0xFFF2A21F.toInt()
    )
}

object AppColors {
    val bg = 0xFFF3F6FB.toInt()
    val card = 0xFFFFFFFF.toInt()
    val cardStroke = 0xFFE3EAF4.toInt()
    val text = 0xFF16203A.toInt()
    val textSecondary = 0xFF55617C.toInt()
    val textTertiary = 0xFF8B96AD.toInt()
    val accent = 0xFFD97A1E.toInt()
    val accentText = 0xFF20140A.toInt()
    val field = 0xFFF7F9FD.toInt()
    val fieldStroke = 0xFFDDE5F1.toInt()
    val selected = 0xFF1B2648.toInt()
    val purple = 0xFF6C63E8.toInt()
    val purpleSoft = 0xFFF0EDFF.toInt()
    val purpleStroke = 0xFFC9C2F7.toInt()
    val danger = 0xFFD9534A.toInt()
    val dangerBg = 0xFFFDECEA.toInt()
    val dangerStroke = 0xFFF4C7C1.toInt()
    val divider = 0xFFEDF1F7.toInt()
    val weekend = 0xFFE05948.toInt()
    val handle = 0xFFDCE2EC.toInt()
    val holidayText = 0xFF1B7FE0.toInt()
    val holidayBg = 0xFFEEF7FF.toInt()
    val holidayStroke = 0xFFC4E1FA.toInt()
}
