package dev.gemdoctor.ui

import android.animation.AnimatorInflater
import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import dev.gemdoctor.R

private const val EDGE = 4

fun Context.dp(value: Int) = (value * resources.displayMetrics.density).toInt()

fun Context.box(fill: Int, stroke: Int = fill): Drawable = GradientDrawable().apply {
    setColor(getColor(fill))
    setStroke(dp(1), getColor(stroke))
    cornerRadius = dp(2).toFloat()
}

private fun Context.key(fill: Int, edge: Int): Drawable {
    val raised = LayerDrawable(arrayOf(box(edge), box(fill, edge))).apply {
        setLayerInset(0, 0, dp(EDGE), 0, 0)
        setLayerInset(1, 0, 0, 0, dp(EDGE))
    }
    val pressed = LayerDrawable(arrayOf(box(fill, R.color.action))).apply { setLayerInset(0, 0, 0, 0, dp(EDGE)) }
    return StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_pressed), pressed)
        addState(intArrayOf(android.R.attr.state_focused), pressed.constantState?.newDrawable(resources) ?: pressed)
        addState(intArrayOf(), raised)
    }
}

private fun View.sinkOnPress() {
    stateListAnimator = AnimatorInflater.loadStateListAnimator(context, R.animator.key_press)
}

fun Context.title(value: String = "", size: Float = 26f) = TextView(this).apply {
    text = value
    textSize = size
    typeface = resources.getFont(R.font.geist_pixel)
    setTextColor(getColor(R.color.ink))
    letterSpacing = -0.02f
    includeFontPadding = false
}

fun Context.body(value: String = "", size: Float = 14f, color: Int = R.color.text) = TextView(this).apply {
    text = value
    textSize = size
    typeface = resources.getFont(R.font.geist_mono)
    setTextColor(getColor(color))
    setLineSpacing(0f, 1.25f)
}

fun TextView.bold() = apply { fontVariationSettings = "'wght' 650" }

fun Button.filled(on: Boolean) = apply {
    val ink = context.getColor(if (on) R.color.on_action else R.color.ink)
    background = if (on) context.key(R.color.action, R.color.action_edge) else context.key(R.color.surface, R.color.edge)
    setTextColor(ink)
    compoundDrawableTintList = ColorStateList.valueOf(ink)
    setPadding(context.dp(16), context.dp(14), context.dp(16), context.dp(14 + EDGE))
}

fun Context.button(label: String = "", icon: Int = 0, onClick: () -> Unit) = Button(this).apply {
    text = label
    textSize = 15f
    typeface = Typeface.create(resources.getFont(R.font.geist_mono), 600, false)
    isAllCaps = false
    minHeight = dp(56 + EDGE)
    if (icon != 0) {
        gravity = Gravity.START or Gravity.CENTER_VERTICAL
        compoundDrawablePadding = dp(12)
        setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0)
    }
    setOnClickListener { onClick() }
    filled(true)
    sinkOnPress()
}

fun ImageView.lit(on: Boolean) {
    background = if (on) context.box(R.color.action) else context.box(R.color.background, R.color.edge)
    imageTintList = ColorStateList.valueOf(context.getColor(if (on) R.color.on_action else R.color.action))
}

fun Context.tile(icon: Int, size: Int = 48) = ImageView(this).apply {
    setImageResource(icon)
    setPadding(dp(size / 5), dp(size / 5), dp(size / 5), dp(size / 5))
    layoutParams = LinearLayout.LayoutParams(dp(size), dp(size))
    lit(true)
}

fun TextView.showState(on: Boolean) {
    text = if (on) "Ligada" else "Desligada"
    setTextColor(context.getColor(if (on) R.color.action else R.color.secondary))
}

class OptionRow(context: Context, name: String, detail: String, icon: Int, onClick: () -> Unit) : LinearLayout(context) {
    private val tile = context.tile(icon)
    private val state = context.body(size = 13f).bold()

    init {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(context.dp(16), context.dp(16), context.dp(12), context.dp(16 + EDGE))
        background = context.key(R.color.surface, R.color.edge)
        isFocusable = true
        setOnClickListener { onClick() }
        sinkOnPress()
        addView(tile)
        addView(LinearLayout(context).apply {
            orientation = VERTICAL
            add(context.title(name, 20f))
            add(context.body(detail, 13f), 6)
            add(state, 4)
        }, LayoutParams(0, WRAP_CONTENT, 1f).apply {
            marginStart = context.dp(16)
            marginEnd = context.dp(8)
        })
        addView(ImageView(context).apply {
            setImageResource(R.drawable.ic_forward)
            imageTintList = ColorStateList.valueOf(context.getColor(R.color.secondary))
        }, LayoutParams(context.dp(20), context.dp(20)))
    }

    fun show(on: Boolean) {
        tile.lit(on)
        state.showState(on)
    }
}

fun LinearLayout.add(view: View, top: Int = 0) = view.also {
    val size = it.layoutParams
    addView(it, LinearLayout.LayoutParams(size?.width ?: MATCH_PARENT, size?.height ?: WRAP_CONTENT).apply {
        topMargin = context.dp(top)
    })
}

private fun Activity.backButton() = ImageButton(this).apply {
    setImageResource(R.drawable.ic_back)
    imageTintList = ColorStateList.valueOf(getColor(R.color.ink))
    setBackgroundResource(android.R.color.transparent)
    contentDescription = "Voltar"
    layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
    setOnClickListener { finish() }
}

fun Activity.screen(heading: String, icon: Int, back: Boolean = true, content: LinearLayout.() -> Unit) {
    val column = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(20), dp(if (back) 8 else 24), dp(20), dp(32))
        if (back) add(backButton()).apply { translationX = -dp(12).toFloat() }
        add(LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(tile(icon))
            addView(title(heading), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = dp(16) })
        }, if (back) 8 else 0)
        content()
    }
    setContentView(ScrollView(this).apply {
        fitsSystemWindows = true
        setBackgroundColor(getColor(R.color.background))
        addView(column)
    })
}
