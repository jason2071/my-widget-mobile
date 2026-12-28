package com.mac.mywidgets

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.RemoteViews
import android.widget.TextView
import android.widget.Toast

fun Context.dp(v: Float): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

fun Context.dpf(v: Float): Float = v * resources.displayMetrics.density

fun Context.roundBg(fill: Int, radiusDp: Float, stroke: Int = 0, strokeDp: Float = 0f): GradientDrawable =
    GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dpf(radiusDp)
        setColor(fill)
        if (stroke != 0 && strokeDp > 0f) setStroke(dp(strokeDp).coerceAtLeast(1), stroke)
    }

fun Context.accentBg(radiusDp: Float): GradientDrawable =
    GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(0xFFFFD07A.toInt(), 0xFFF2A03F.toInt())).apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dpf(radiusDp)
    }

fun Context.pillButton(text: String, fill: Int, textColor: Int, stroke: Int = 0, textSize: Float = 15f): TextView =
    TextView(this).apply {
        this.text = text
        gravity = Gravity.CENTER
        setTextColor(textColor)
        this.textSize = textSize
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        background = roundBg(fill, 16f, stroke, if (stroke != 0) 1.2f else 0f)
        isClickable = true
        isFocusable = true
        setPadding(dp(16f), dp(12f), dp(16f), dp(12f))
        includeFontPadding = false
    }

fun Context.secondaryPill(text: String, sizeSp: Float = 14f, onClick: () -> Unit): TextView =
    pillButton(text, AppColors.card, AppColors.text, AppColors.fieldStroke, sizeSp).apply {
        setOnClickListener { onClick() }
    }

fun Context.primaryPill(text: String, sizeSp: Float = 15f, onClick: () -> Unit): TextView =
    TextView(this).apply {
        this.text = text
        gravity = Gravity.CENTER
        textSize = sizeSp
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        setTextColor(AppColors.accentText)
        background = accentBg(15f)
        isClickable = true
        isFocusable = true
        includeFontPadding = false
        setPadding(dp(16f), dp(13f), dp(16f), dp(13f))
        setOnClickListener { onClick() }
    }

fun Context.smallTextButton(text: String, color: Int, sizeSp: Float = 12.5f, onClick: () -> Unit): TextView =
    TextView(this).apply {
        this.text = text
        gravity = Gravity.CENTER
        setTextColor(color)
        textSize = sizeSp
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        isClickable = true
        isFocusable = true
        includeFontPadding = false
        setPadding(dp(10f), dp(8f), dp(10f), dp(8f))
        setOnClickListener { onClick() }
    }

fun Context.toast(message: String) {
    Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}

fun Context.textView(
    text: String,
    sizeSp: Float,
    color: Int,
    font: String = "sans-serif",
    bold: Boolean = false
): TextView = TextView(this).apply {
    this.text = text
    textSize = sizeSp
    setTextColor(color)
    typeface = Typeface.create(font, if (bold) Typeface.BOLD else Typeface.NORMAL)
    includeFontPadding = false
}

fun Context.card(
    fill: Int = AppColors.card,
    radiusDp: Float = 24f,
    stroke: Int = AppColors.cardStroke
): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    background = roundBg(fill, radiusDp, stroke, 1f)
    elevation = dpf(2f)
}

fun Context.styleChip(view: TextView, selected: Boolean) {
    if (selected) {
        view.background = roundBg(AppColors.selected, 14f, AppColors.selected, 1.2f)
        view.setTextColor(0xFFFFFFFF.toInt())
    } else {
        view.background = roundBg(AppColors.card, 14f, AppColors.fieldStroke, 1f)
        view.setTextColor(AppColors.textSecondary)
    }
}

fun Context.chip(text: String, selected: Boolean, onClick: () -> Unit): TextView =
    TextView(this).apply {
        this.text = text
        gravity = Gravity.CENTER
        textSize = 13.5f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        includeFontPadding = false
        isClickable = true
        isFocusable = true
        setPadding(dp(10f), dp(10f), dp(10f), dp(10f))
        styleChip(this, selected)
        setOnClickListener { onClick() }
    }

fun Context.launchInTask(intent: Intent) {
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    startActivity(intent)
}

fun FrameLayout.showRemoteViews(context: Context, rv: RemoteViews) {
    removeAllViews()
    val view = rv.apply(context, this)
    if (view.parent == null) addView(view)
    val lp = view.layoutParams as? FrameLayout.LayoutParams
        ?: FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    lp.width = ViewGroup.LayoutParams.MATCH_PARENT
    lp.height = ViewGroup.LayoutParams.MATCH_PARENT
    view.layoutParams = lp
}

fun Activity.applySystemBarsPadding(root: View) {
    root.setOnApplyWindowInsetsListener { v, insets ->
        val top: Int
        val bottom: Int
        if (Build.VERSION.SDK_INT >= 30) {
            val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime())
            top = bars.top
            bottom = bars.bottom
        } else {
            @Suppress("DEPRECATION")
            top = insets.systemWindowInsetTop
            @Suppress("DEPRECATION")
            bottom = insets.systemWindowInsetBottom
        }
        v.setPadding(0, top, 0, bottom)
        insets
    }
    root.requestApplyInsets()
}
