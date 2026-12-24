package dev.gemdoctor.c

data class QuietState(val saved: Int? = null, val muting: Boolean = false)

data class QuietInput(
    val volume: Int,
    val enabled: Boolean,
    val screenOn: Boolean,
    val chatInFront: Boolean,
    val headphones: Boolean,
    val released: Boolean,
)

data class QuietStep(val state: QuietState, val setVolume: Int? = null)

fun quietStep(state: QuietState, input: QuietInput): QuietStep {
    val wanted = input.enabled && input.screenOn && input.chatInFront && !input.released
    return when {
        input.headphones -> QuietStep(
            state.copy(muting = false),
            state.saved.takeIf { state.muting && input.volume == 0 },
        )
        wanted -> QuietStep(
            QuietState(state.saved ?: input.volume, muting = true),
            0.takeIf { input.volume != 0 },
        )
        else -> QuietStep(QuietState(), state.saved.takeIf { input.volume == 0 })
    }
}
