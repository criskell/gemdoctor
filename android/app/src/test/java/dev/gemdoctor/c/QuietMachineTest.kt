package dev.gemdoctor.c

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuietMachineTest {
    private val inChat = QuietInput(
        volume = 7,
        enabled = true,
        screenOn = true,
        chatInFront = true,
        headphones = false,
        released = false,
    )
    private val muted = QuietState(saved = 7, muting = true)

    @Test
    fun mutesAndRemembersVolume() {
        assertEquals(QuietStep(muted, 0), quietStep(QuietState(), inChat))
    }

    @Test
    fun keepsOriginalVolumeWhenUserRaisesIt() {
        assertEquals(QuietStep(muted, 0), quietStep(muted, inChat.copy(volume = 3)))
    }

    @Test
    fun restoresWhenNoLongerWanted() {
        val away = inChat.copy(volume = 0, chatInFront = false)
        val off = inChat.copy(volume = 0, screenOn = false)
        val disabled = inChat.copy(volume = 0, enabled = false)
        val released = inChat.copy(volume = 0, released = true)
        for (input in listOf(away, off, disabled, released)) {
            assertEquals(QuietStep(QuietState(), 7), quietStep(muted, input))
        }
    }

    @Test
    fun respectsVolumeChosenAfterLeaving() {
        val step = quietStep(muted, inChat.copy(volume = 4, chatInFront = false))
        assertEquals(QuietStep(QuietState()), step)
    }

    @Test
    fun keepsSpeakerVolumePendingWhileOnHeadphones() {
        val plugged = quietStep(muted, inChat.copy(volume = 5, headphones = true))
        assertEquals(QuietStep(QuietState(saved = 7)), plugged)
        val left = quietStep(plugged.state, inChat.copy(volume = 5, headphones = true, chatInFront = false))
        assertEquals(QuietStep(QuietState(saved = 7)), left)
        val unplugged = quietStep(left.state, inChat.copy(volume = 0, chatInFront = false))
        assertEquals(QuietStep(QuietState(), 7), unplugged)
    }

    @Test
    fun liftsSharedZeroOnlyWhenHeadphonesArrive() {
        val plugged = quietStep(muted, inChat.copy(volume = 0, headphones = true))
        assertEquals(7, plugged.setVolume)
        assertNull(quietStep(plugged.state, inChat.copy(volume = 0, headphones = true)).setVolume)
    }

    @Test
    fun doesNothingOutsideChat() {
        val step = quietStep(QuietState(), inChat.copy(volume = 0, chatInFront = false))
        assertEquals(QuietStep(QuietState()), step)
    }
}
