package dev.gemdoctor.d

import android.content.Context
import android.content.res.ColorStateList
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import dev.gemdoctor.R
import dev.gemdoctor.ui.add
import dev.gemdoctor.ui.body
import dev.gemdoctor.ui.box
import dev.gemdoctor.ui.button
import dev.gemdoctor.ui.dp
import dev.gemdoctor.ui.tile
import dev.gemdoctor.ui.title

class VerdictView(context: Context, onClose: () -> Unit) : FrameLayout(context) {
    private val tile = context.tile(R.drawable.ic_search, 64)
    private val heading = context.title(size = 30f).apply {
        accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
    }
    private val message = context.body(size = 15f)
    private val progress = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
        isIndeterminate = true
        indeterminateTintList = ColorStateList.valueOf(context.getColor(R.color.action))
    }
    private val panel = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(context.dp(20), context.dp(24), context.dp(20), context.dp(20))
        add(tile)
        add(heading, 20)
        add(message, 12)
        add(progress, 16)
        add(context.button("Fechar", onClick = onClose), 24)
    }

    init {
        fitsSystemWindows = true
        setBackgroundColor(context.getColor(R.color.background))
        val holder = LinearLayout(context).apply {
            gravity = Gravity.CENTER
            setPadding(context.dp(20), context.dp(20), context.dp(20), context.dp(20))
            addView(panel, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        addView(ScrollView(context).apply {
            isFillViewport = true
            addView(holder)
        })
    }

    fun showAnalysing() {
        render(R.color.action, R.drawable.ic_search, "Analisando…", "Pode ficar tranquilo: nada vai tocar.")
        progress.visibility = View.VISIBLE
    }

    fun show(outcome: Outcome) {
        when (outcome.verdict) {
            Verdict.SCAM -> render(
                R.color.danger,
                R.drawable.ic_muted,
                "É gemidão!",
                "Esse som bate com o gemidão conhecido. Melhor não dar play.",
            )
            Verdict.NO_MATCH -> render(
                R.color.action,
                R.drawable.ic_check,
                "Não é o gemidão conhecido",
                listOfNotNull(
                    "Só comparei com esse áudio específico, então não dá para garantir o que mais tem aí.",
                    "Conferi apenas os 2 primeiros minutos.".takeIf { outcome.truncated },
                ).joinToString("\n\n"),
            )
            Verdict.UNREADABLE -> render(
                R.color.warning,
                R.drawable.ic_alert,
                "Não consegui ler o áudio",
                "O arquivo pode estar sem som, corrompido ou em um formato que não abro. Na dúvida, não confie.",
            )
        }
    }

    private fun render(color: Int, icon: Int, headline: String, detail: String) {
        progress.visibility = View.GONE
        tile.setImageResource(icon)
        tile.background = context.box(color)
        panel.background = context.box(R.color.surface, if (color == R.color.action) R.color.edge else color)
        heading.text = headline
        message.text = detail
    }
}
