package dev.gemdoctor.a

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CaptureLogicTest {
    @Test
    fun keepsOnlyTheLatestSamples() {
        val window = RollingWindow(4)
        window.add(floatArrayOf(1f, 2f, 3f), 3)
        assertArrayEquals(floatArrayOf(1f, 2f, 3f), window.snapshot(), 0f)
        window.add(floatArrayOf(4f, 5f, 9f), 2)
        assertArrayEquals(floatArrayOf(2f, 3f, 4f, 5f), window.snapshot(), 0f)
    }

    @Test
    fun measuresRecentLoudness() {
        val window = RollingWindow(4)
        assertEquals(0f, window.loudness(2), 0f)
        window.add(floatArrayOf(1f, 1f, 0f, 0f), 4)
        assertEquals(0f, window.loudness(2), 0f)
    }

    @Test
    fun restoresTheVolumeFromBeforeMuting() {
        val volume = VolumeMemory()
        volume.remember(7)
        volume.remember(0)
        assertEquals(7, volume.take(0))
        assertNull(volume.take(0))
    }

    @Test
    fun respectsAVolumeChangedByTheUser() {
        val volume = VolumeMemory()
        volume.remember(7)
        assertNull(volume.take(3))
    }
}
