package dev.gemdoctor.ui

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.StateListDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import dev.gemdoctor.R

object Palette {
    val background = Color.parseColor("#07130F")
    val surface = Color.parseColor("#0B1C16")
    val border = Color.parseColor("#1F4D3C")
    val text = Color.parseColor("#A9C9BB")
    val muted = Color.parseColor("#5F8575")
    val accent = Color.parseColor("#34D399")
    val accentInk = Color.parseColor("#03130C")
    val highlight = Color.parseColor("#5EEAD4")
    val danger = Color.parseColor("#FF6B81")
    val warning = Color.parseColor("#F4C95D")
}

fun Context.dp(value: Int) = (value * resources.displayMetrics.density).toInt()

fun Context.box(fill: Int, stroke: Int = fill): Drawable = GradientDrawable().apply {
    setColor(fill)
    setStroke(dp(1), stroke)
    cornerRadius = dp(2).toFloat()
}

private fun Context.pressable(content: Drawable): Drawable =
    RippleDrawable(ColorStateList.valueOf(Color.parseColor("#335EEAD4")), content, null)

fun Context.title(value: String, size: Float = 30f) = TextView(this).apply {
    text = value
    textSize = size
    typeface = resources.getFont(R.font.geist_pixel)
    setTextColor(Color.WHITE)
    letterSpacing = -0.02f
    includeFontPadding = false
}

fun Context.body(value: String = "", size: Float = 14f, color: Int = Palette.text) = TextView(this).apply {
    text = value
    textSize = size
    typeface = resources.getFont(R.font.geist_mono)
    setTextColor(color)
    setLineSpacing(0f, 1.25f)
}

fun TextView.bold() = apply { fontVariationSettings = "'wght' 650" }

private fun Context.button(label: String, onClick: () -> Unit) = Button(this).apply {
    text = label
    textSize = 14f
    typeface = Typeface.create(resources.getFont(R.font.geist_mono), 600, false)
    isAllCaps = false
    stateListAnimator = null
    minHeight = dp(52)
    setPadding(dp(16), dp(12), dp(16), dp(12))
    setOnClickListener { onClick() }
}

private fun Context.states(enabled: Drawable, disabled: Drawable) = StateListDrawable().apply {
    addState(intArrayOf(android.R.attr.state_enabled), pressable(enabled))
    addState(intArrayOf(), disabled)
}

private fun colors(enabled: Int, disabled: Int) = ColorStateList(
    arrayOf(intArrayOf(android.R.attr.state_enabled), intArrayOf()),
    intArrayOf(enabled, disabled),
)

fun Context.primaryButton(label: String = "", onClick: () -> Unit) = button(label, onClick).apply {
    background = states(box(Palette.accent), box(Palette.surface, Palette.border))
    setTextColor(colors(Palette.accentInk, Palette.muted))
}

fun Context.outlineButton(label: String = "", onClick: () -> Unit) = button(label, onClick).apply {
    background = states(box(Color.TRANSPARENT, Palette.border), box(Color.TRANSPARENT, Palette.surface))
    setTextColor(colors(Color.WHITE, Palette.muted))
}

fun Context.speakerTile(size: Int = 48, color: Int = Palette.accent) = ImageView(this).apply {
    setImageResource(R.drawable.ic_muted)
    imageTintList = ColorStateList.valueOf(Palette.accentInk)
    setPadding(dp(size / 5), dp(size / 5), dp(size / 5), dp(size / 5))
    background = box(color)
    layoutParams = LinearLayout.LayoutParams(dp(size), dp(size))
}

fun Context.card(onClick: (() -> Unit)? = null, content: LinearLayout.() -> Unit) = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    setPadding(dp(16), dp(16), dp(16), dp(16))
    background = box(Palette.surface, Palette.border)
    if (onClick != null) {
        background = pressable(background)
        isClickable = true
        isFocusable = true
        setOnClickListener { onClick() }
    }
    content()
}

fun LinearLayout.add(view: View, top: Int = 0) = view.also {
    val size = it.layoutParams
    addView(it, LinearLayout.LayoutParams(size?.width ?: MATCH_PARENT, size?.height ?: WRAP_CONTENT).apply {
        topMargin = context.dp(top)
    })
}

fun Activity.screen(heading: String, content: LinearLayout.() -> Unit) {
    val column = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(20), dp(24), dp(20), dp(32))
        add(LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(speakerTile())
            addView(title(heading, 26f), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = dp(16) })
        })
        content()
    }
    setContentView(ScrollView(this).apply {
        fitsSystemWindows = true
        setBackgroundColor(Palette.background)
        addView(column)
    })
}

fun TextView.showState(on: Boolean, label: String) {
    text = label
    val color = if (on) Palette.accent else Palette.muted
    setTextColor(color)
    background = context.box(Palette.surface, if (on) Palette.accent else Palette.border)
    setPadding(context.dp(14), context.dp(12), context.dp(14), context.dp(12))
}
