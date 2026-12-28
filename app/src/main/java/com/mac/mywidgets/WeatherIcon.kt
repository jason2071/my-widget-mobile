package com.mac.mywidgets

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader

object WeatherIcon {

    fun render(sizePx: Int, code: Int, isDay: Boolean, theme: WidgetTheme): Bitmap {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val s = sizePx.toFloat()
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        when (Wmo.kind(code)) {
            WeatherKind.CLEAR ->
                if (isDay) drawSun(c, s * 0.5f, s * 0.5f, s * 0.72f, theme, p)
                else drawMoon(c, s * 0.5f, s * 0.5f, s * 0.80f, theme, p)

            WeatherKind.PARTLY -> {
                if (isDay) drawSun(c, s * 0.64f, s * 0.33f, s * 0.54f, theme, p)
                else drawMoon(c, s * 0.67f, s * 0.35f, s * 0.58f, theme, p)
                drawCloud(c, s * 0.40f, s * 0.61f, s * 0.78f, theme, p)
            }

            WeatherKind.CLOUDY -> {
                drawShadeCloud(c, s * 0.58f, s * 0.42f, s * 0.64f, theme, p)
                drawCloud(c, s * 0.42f, s * 0.60f, s * 0.82f, theme, p)
            }

            WeatherKind.FOG -> {
                drawCloud(c, s * 0.5f, s * 0.40f, s * 0.80f, theme, p)
                drawFog(c, s, theme, p)
            }

            WeatherKind.DRIZZLE -> {
                drawCloud(c, s * 0.5f, s * 0.40f, s * 0.80f, theme, p)
                drawRain(c, s, theme, p, len = 0.095f, width = 0.060f)
            }

            WeatherKind.RAIN -> {
                drawCloud(c, s * 0.5f, s * 0.38f, s * 0.80f, theme, p)
                drawRain(c, s, theme, p, len = 0.19f, width = 0.075f)
            }

            WeatherKind.SNOW -> {
                drawCloud(c, s * 0.5f, s * 0.38f, s * 0.80f, theme, p)
                drawSnow(c, s, theme, p)
            }

            WeatherKind.STORM -> {
                drawBolt(c, s, theme, p)
                drawCloud(c, s * 0.5f, s * 0.36f, s * 0.80f, theme, p)
            }
        }
        return bmp
    }

    private fun drawSun(c: Canvas, cx: Float, cy: Float, d: Float, theme: WidgetTheme, p: Paint) {
        p.style = Paint.Style.FILL
        p.shader = RadialGradient(
            cx, cy, d * 0.58f,
            theme.sunGlow, fade(theme.sunGlow), Shader.TileMode.CLAMP
        )
        p.color = Color.WHITE
        c.drawCircle(cx, cy, d * 0.58f, p)
        p.shader = null

        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = d * 0.075f
        p.color = theme.faded(theme.sunBright, 0xE6)
        val r1 = d * 0.30f
        val r2 = d * 0.44f
        for (i in 0 until 8) {
            val a = Math.toRadians(i * 45.0)
            val cos = Math.cos(a).toFloat()
            val sin = Math.sin(a).toFloat()
            c.drawLine(cx + cos * r1, cy + sin * r1, cx + cos * r2, cy + sin * r2, p)
        }

        val coreR = d * 0.225f
        p.style = Paint.Style.FILL
        p.shader = RadialGradient(
            cx - coreR * 0.35f, cy - coreR * 0.35f, coreR * 1.8f,
            theme.sunCore, theme.sunBright, Shader.TileMode.CLAMP
        )
        p.color = Color.WHITE
        c.drawCircle(cx, cy, coreR, p)
        p.shader = null
    }

    private fun drawMoon(c: Canvas, cx: Float, cy: Float, d: Float, theme: WidgetTheme, p: Paint) {
        p.style = Paint.Style.FILL
        p.shader = RadialGradient(
            cx, cy, d * 0.60f,
            theme.moonGlow, fade(theme.moonGlow), Shader.TileMode.CLAMP
        )
        p.color = Color.WHITE
        c.drawCircle(cx, cy, d * 0.60f, p)
        p.shader = null

        val save = c.saveLayer(cx - d * 0.55f, cy - d * 0.55f, cx + d * 0.55f, cy + d * 0.55f, null)
        val r = d * 0.36f
        p.shader = RadialGradient(
            cx - r * 0.35f, cy - r * 0.35f, r * 1.9f,
            theme.moonBright, theme.moonEdge, Shader.TileMode.CLAMP
        )
        p.color = Color.WHITE
        c.drawCircle(cx - d * 0.02f, cy, r, p)
        p.shader = null
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        c.drawCircle(cx + d * 0.17f, cy - d * 0.10f, d * 0.31f, p)
        p.xfermode = null
        c.restoreToCount(save)

        p.color = theme.star
        drawSparkle(c, cx + d * 0.27f, cy - d * 0.25f, d * 0.105f, p)
        p.color = theme.faded(theme.star, 0xCC)
        c.drawCircle(cx + d * 0.37f, cy + d * 0.10f, d * 0.026f, p)
        p.color = theme.faded(theme.star, 0x99)
        c.drawCircle(cx + d * 0.10f, cy + d * 0.30f, d * 0.020f, p)
    }

    private fun drawSparkle(c: Canvas, cx: Float, cy: Float, r: Float, p: Paint) {
        val k = r * 0.16f
        val path = Path()
        path.moveTo(cx, cy - r)
        path.quadTo(cx + k, cy - k, cx + r, cy)
        path.quadTo(cx + k, cy + k, cx, cy + r)
        path.quadTo(cx - k, cy + k, cx - r, cy)
        path.quadTo(cx - k, cy - k, cx, cy - r)
        path.close()
        p.style = Paint.Style.FILL
        p.shader = null
        c.drawPath(path, p)
    }

    private fun cloudPath(cx: Float, cy: Float, w: Float): Path {
        val path = Path()
        path.addRoundRect(
            RectF(cx - w * 0.42f, cy - w * 0.03f, cx + w * 0.42f, cy + w * 0.28f),
            w * 0.155f, w * 0.155f, Path.Direction.CW
        )
        path.addCircle(cx - w * 0.24f, cy - w * 0.01f, w * 0.18f, Path.Direction.CW)
        path.addCircle(cx - w * 0.02f, cy - w * 0.11f, w * 0.245f, Path.Direction.CW)
        path.addCircle(cx + w * 0.23f, cy + w * 0.005f, w * 0.165f, Path.Direction.CW)
        return path
    }

    private fun drawCloud(c: Canvas, cx: Float, cy: Float, w: Float, theme: WidgetTheme, p: Paint) {
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(
            cx, cy - w * 0.36f, cx, cy + w * 0.28f,
            theme.cloudTop, theme.cloudBottom, Shader.TileMode.CLAMP
        )
        p.color = Color.WHITE
        c.drawPath(cloudPath(cx, cy, w), p)
        p.shader = null
    }

    private fun drawShadeCloud(c: Canvas, cx: Float, cy: Float, w: Float, theme: WidgetTheme, p: Paint) {
        p.style = Paint.Style.FILL
        p.shader = null
        p.color = theme.cloudShade
        c.drawPath(cloudPath(cx, cy, w), p)
    }

    private fun drawRain(c: Canvas, s: Float, theme: WidgetTheme, p: Paint, len: Float, width: Float) {
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = s * width
        p.color = theme.rain
        p.shader = null
        val xs = floatArrayOf(0.34f, 0.50f, 0.66f)
        val ys = floatArrayOf(0.72f, 0.76f, 0.72f)
        val dx = s * len * 0.38f
        for (i in 0..2) {
            val x = xs[i] * s
            val y = ys[i] * s
            c.drawLine(x + dx, y, x - dx * 0.42f, y + s * len, p)
        }
    }

    private fun drawSnow(c: Canvas, s: Float, theme: WidgetTheme, p: Paint) {
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = s * 0.034f
        p.color = theme.snow
        p.shader = null
        val centers = arrayOf(floatArrayOf(0.32f, 0.78f), floatArrayOf(0.50f, 0.84f), floatArrayOf(0.68f, 0.78f))
        val r = s * 0.060f
        for (ct in centers) {
            val cx = ct[0] * s
            val cy = ct[1] * s
            for (k in 0 until 3) {
                val a = Math.toRadians(k * 60.0)
                val dx = Math.cos(a).toFloat() * r
                val dy = Math.sin(a).toFloat() * r
                c.drawLine(cx - dx, cy - dy, cx + dx, cy + dy, p)
            }
        }
    }

    private fun drawFog(c: Canvas, s: Float, theme: WidgetTheme, p: Paint) {
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = s * 0.062f
        p.color = theme.fog
        p.shader = null
        c.drawLine(s * 0.20f, s * 0.71f, s * 0.80f, s * 0.71f, p)
        c.drawLine(s * 0.29f, s * 0.81f, s * 0.72f, s * 0.81f, p)
        c.drawLine(s * 0.22f, s * 0.91f, s * 0.68f, s * 0.91f, p)
    }

    private fun drawBolt(c: Canvas, s: Float, theme: WidgetTheme, p: Paint) {
        val path = Path()
        path.moveTo(s * 0.56f, s * 0.56f)
        path.lineTo(s * 0.37f, s * 0.80f)
        path.lineTo(s * 0.48f, s * 0.80f)
        path.lineTo(s * 0.42f, s * 0.97f)
        path.lineTo(s * 0.64f, s * 0.72f)
        path.lineTo(s * 0.52f, s * 0.72f)
        path.lineTo(s * 0.61f, s * 0.56f)
        path.close()
        p.style = Paint.Style.FILL
        p.shader = null
        p.color = theme.bolt
        c.drawPath(path, p)
    }

    private fun fade(color: Int): Int = Color.argb(0, Color.red(color), Color.green(color), Color.blue(color))
}
