package dev.gemdoctor.ui

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.StateListDrawable
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import dev.gemdoctor.R

object Palette {
    val background = Color.parseColor("#34D399")
    val ink = Color.parseColor("#03130C")
    val disabled = Color.parseColor("#8003130C")
    val danger = Color.parseColor("#FF6B81")
    val warning = Color.parseColor("#F4C95D")
}

fun Context.dp(value: Int) = (value * resources.displayMetrics.density).toInt()

fun Context.box(fill: Int, stroke: Int = fill): Drawable = GradientDrawable().apply {
    setColor(fill)
    setStroke(dp(1), stroke)
    cornerRadius = dp(2).toFloat()
}

private fun pressable(content: Drawable?, ripple: String): Drawable =
    RippleDrawable(ColorStateList.valueOf(Color.parseColor(ripple)), content, ColorDrawable(Color.WHITE))

fun Context.title(value: String, size: Float = 40f) = TextView(this).apply {
    text = value
    textSize = size
    typeface = resources.getFont(R.font.geist_pixel)
    setTextColor(Palette.ink)
    letterSpacing = -0.02f
    includeFontPadding = false
}

fun Context.body(value: String = "", size: Float = 16f) = TextView(this).apply {
    text = value
    textSize = size
    setTextColor(Palette.ink)
    setLineSpacing(0f, 1.2f)
}

fun TextView.bold() = apply { typeface = Typeface.DEFAULT_BOLD }

private fun Context.button(label: String, onClick: () -> Unit) = Button(this).apply {
    text = label
    textSize = 16f
    typeface = Typeface.DEFAULT_BOLD
    isAllCaps = false
    stateListAnimator = null
    minHeight = dp(56)
    setPadding(dp(16), dp(12), dp(16), dp(12))
    setOnClickListener { onClick() }
}

private fun states(enabled: Drawable, disabled: Drawable, ripple: String) = StateListDrawable().apply {
    addState(intArrayOf(android.R.attr.state_enabled), pressable(enabled, ripple))
    addState(intArrayOf(), disabled)
}

private fun colors(enabled: Int) = ColorStateList(
    arrayOf(intArrayOf(android.R.attr.state_enabled), intArrayOf()),
    intArrayOf(enabled, Palette.disabled),
)

fun Context.primaryButton(label: String = "", onClick: () -> Unit) = button(label, onClick).apply {
    background = states(box(Palette.ink), box(Color.TRANSPARENT, Palette.disabled), "#40FFFFFF")
    setTextColor(colors(Color.WHITE))
}

fun Context.outlineButton(label: String = "", onClick: () -> Unit) = button(label, onClick).apply {
    background = states(box(Color.TRANSPARENT, Palette.ink), box(Color.TRANSPARENT, Palette.disabled), "#3003130C")
    setTextColor(colors(Palette.ink))
}

fun Context.divider() = View(this).apply {
    setBackgroundColor(Palette.ink)
    layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, dp(1))
}

fun Context.row(name: String, detail: String, onClick: () -> Unit) = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    setPadding(dp(24), dp(22), dp(24), dp(22))
    background = pressable(null, "#3003130C")
    isFocusable = true
    setOnClickListener { onClick() }
    add(title(name, 24f))
    add(body(detail), 8)
}

fun LinearLayout.add(view: View, top: Int = 0) = view.also {
    val size = it.layoutParams
    addView(it, LinearLayout.LayoutParams(size?.width ?: MATCH_PARENT, size?.height ?: WRAP_CONTENT).apply {
        topMargin = context.dp(top)
    })
}

fun Activity.screen(heading: String, margin: Int = 24, content: LinearLayout.() -> Unit) {
    val column = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(margin), dp(40), dp(margin), dp(32))
        add(title(heading).apply { setPadding(dp(24 - margin), 0, dp(24 - margin), 0) })
        content()
    }
    setContentView(ScrollView(this).apply {
        fitsSystemWindows = true
        setBackgroundColor(Palette.background)
        addView(column)
    })
}
