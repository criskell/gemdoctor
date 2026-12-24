package dev.gemdoctor.d

import dev.gemdoctor.core.Detector
import org.junit.Assert.assertEquals
import org.junit.Test

class VerdictTest {
    private val second = FloatArray(Detector.RATE)

    @Test
    fun missingOrTooShortAudioIsUnreadable() {
        assertEquals(Outcome(Verdict.UNREADABLE), judge(null) { true })
        assertEquals(Outcome(Verdict.UNREADABLE), judge(FloatArray(0)) { true })
        assertEquals(Outcome(Verdict.UNREADABLE), judge(FloatArray(100)) { true })
    }

    @Test
    fun followsTheDetector() {
        assertEquals(Outcome(Verdict.SCAM), judge(second) { true })
        assertEquals(Outcome(Verdict.NO_MATCH), judge(second) { false })
    }

    @Test
    fun flagsAudioCutAtTheDecodingLimit() {
        assertEquals(Outcome(Verdict.NO_MATCH, true), judge(FloatArray(Detector.RATE * 120)) { false })
    }

    @Test
    fun silenceDoesNotMatch() {
        assertEquals(Outcome(Verdict.NO_MATCH), judge(second))
    }
}
