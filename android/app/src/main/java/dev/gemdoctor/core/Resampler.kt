package dev.gemdoctor.core

object Resampler {
    fun toMono(samples: ShortArray, channels: Int, from: Int, to: Int): FloatArray {
        val frames = samples.size / channels
        val mono = FloatArray(frames) { frame ->
            var sum = 0f
            for (channel in 0 until channels) sum += samples[frame * channels + channel]
            sum / channels / 32768f
        }
        if (from == to) return mono
        val step = from.toDouble() / to
        return FloatArray((frames / step).toInt()) { i ->
            val start = (i * step).toInt()
            val end = minOf(frames, maxOf(start + 1, ((i + 1) * step).toInt()))
            var sum = 0f
            for (j in start until end) sum += mono[j]
            sum / (end - start)
        }
    }
}
