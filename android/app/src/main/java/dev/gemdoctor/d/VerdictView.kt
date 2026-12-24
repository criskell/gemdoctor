package dev.gemdoctor.d

import android.content.Context
import android.content.res.ColorStateList
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import dev.gemdoctor.ui.Palette
import dev.gemdoctor.ui.add
import dev.gemdoctor.ui.body
import dev.gemdoctor.ui.dp
import dev.gemdoctor.ui.primaryButton
import dev.gemdoctor.ui.title

class VerdictView(context: Context, onClose: () -> Unit) : FrameLayout(context) {
    private val heading = context.title("", 44f).apply {
        accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
    }
    private val message = context.body(size = 18f)
    private val progress = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
        isIndeterminate = true
        indeterminateTintList = ColorStateList.valueOf(Palette.ink)
    }

    init {
        fitsSystemWindows = true
        val text = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            add(heading)
            add(message, 16)
            add(progress, 24)
        }
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(context.dp(24), context.dp(24), context.dp(24), context.dp(24))
            addView(text, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            add(context.primaryButton("Fechar", onClose), 24)
        }
        addView(ScrollView(context).apply {
            isFillViewport = true
            addView(column)
        })
    }

    fun showAnalysing() {
        render(Palette.background, "Analisando…", "Pode ficar tranquilo: nada vai tocar.")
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
                Palette.background,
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
        setBackgroundColor(color)
        heading.text = headline
        message.text = detail
    }
}
