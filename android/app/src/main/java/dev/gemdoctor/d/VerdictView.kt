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
import dev.gemdoctor.ui.Palette
import dev.gemdoctor.ui.add
import dev.gemdoctor.ui.body
import dev.gemdoctor.ui.box
import dev.gemdoctor.ui.dp
import dev.gemdoctor.ui.primaryButton
import dev.gemdoctor.ui.speakerTile
import dev.gemdoctor.ui.title

class VerdictView(context: Context, onClose: () -> Unit) : FrameLayout(context) {
    private val tile = context.speakerTile(56)
    private val heading = context.title("", 30f).apply {
        accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
    }
    private val message = context.body(size = 15f)
    private val progress = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
        isIndeterminate = true
        indeterminateTintList = ColorStateList.valueOf(Palette.accent)
    }
    private val panel = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(context.dp(20), context.dp(24), context.dp(20), context.dp(20))
        add(tile)
        add(heading, 20)
        add(message, 12)
        add(progress, 16)
        add(context.primaryButton("Fechar", onClose), 20)
    }

    init {
        fitsSystemWindows = true
        setBackgroundColor(Palette.background)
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
        render(Palette.accent, "Analisando…", "Pode ficar tranquilo: nada vai tocar.")
        progress.visibility = View.VISIBLE
    }

    fun show(outcome: Outcome) {
        when (outcome.verdict) {
            Verdict.SCAM -> render(
                Palette.danger,
                "É gemidão!",
                "Esse som bate com o gemidão conhecido. Melhor não dar play.",
            )
            Verdict.NO_MATCH -> render(
                Palette.accent,
                "Não é o gemidão conhecido",
                listOfNotNull(
                    "Só comparei com esse áudio específico, então não dá para garantir o que mais tem aí.",
                    "Conferi apenas os 2 primeiros minutos.".takeIf { outcome.truncated },
                ).joinToString("\n\n"),
            )
            Verdict.UNREADABLE -> render(
                Palette.warning,
                "Não consegui ler o áudio",
                "O arquivo pode estar sem som, corrompido ou em um formato que não abro. Na dúvida, não confie.",
            )
        }
    }

    private fun render(color: Int, headline: String, detail: String) {
        progress.visibility = View.GONE
        tile.background = context.box(color)
        panel.background = context.box(Palette.surface, if (color == Palette.accent) Palette.border else color)
        heading.text = headline
        message.text = detail
    }
}
