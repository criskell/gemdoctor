package dev.gemdoctor.d

import dev.gemdoctor.core.Detector

enum class Verdict { SCAM, NO_MATCH, UNREADABLE }

data class Outcome(val verdict: Verdict, val truncated: Boolean = false)

private const val MIN_SAMPLES = 1024
private const val CHECKED_SAMPLES = 120 * Detector.RATE - 1

fun judge(pcm: FloatArray?, matches: (FloatArray) -> Boolean = Detector::isGemidao): Outcome = when {
    pcm == null || pcm.size < MIN_SAMPLES -> Outcome(Verdict.UNREADABLE)
    matches(pcm) -> Outcome(Verdict.SCAM)
    else -> Outcome(Verdict.NO_MATCH, pcm.size >= CHECKED_SAMPLES)
}
