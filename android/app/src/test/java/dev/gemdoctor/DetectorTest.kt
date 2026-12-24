package dev.gemdoctor

import dev.gemdoctor.core.Detector
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertFalse
import org.junit.Assume.assumeTrue
import org.junit.Test

class DetectorTest {
    private fun tone() = FloatArray(Detector.RATE * 5) { kotlin.math.sin(it * 0.17f) }

    @Test
    fun ignoresSilenceAndPureTones() {
        assertFalse(Detector.isGemidao(FloatArray(Detector.RATE * 5)))
        assertFalse(Detector.isGemidao(tone()))
    }

    @Test
    fun scoresLocalSamples() {
        val folder = File(System.getenv("GEMDOCTOR_PCM") ?: "")
        assumeTrue(folder.isDirectory)
        folder.listFiles().orEmpty().filter { it.isFile && it.extension == "pcm" }.sorted().forEach { file ->
            val buffer = ByteBuffer.wrap(file.readBytes()).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
            val pcm = FloatArray(buffer.remaining()).also { buffer.get(it) }
            println("score ${file.name} ${"%.3f".format(Detector.score(pcm))}")
        }
    }
}
