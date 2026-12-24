package dev.gemdoctor.a

import kotlin.math.sqrt

class RollingWindow(private val capacity: Int) {
    private val samples = FloatArray(capacity)
    private var next = 0

    var size = 0
        private set

    fun add(chunk: FloatArray, count: Int) {
        for (i in 0 until count) {
            samples[next] = chunk[i]
            next = (next + 1) % capacity
        }
        size = minOf(capacity, size + count)
    }

    fun snapshot(): FloatArray = latest(size)

    fun loudness(count: Int): Float {
        val recent = latest(minOf(count, size))
        if (recent.isEmpty()) return 0f
        var sum = 0.0
        for (sample in recent) sum += sample * sample
        return sqrt(sum / recent.size).toFloat()
    }

    private fun latest(count: Int): FloatArray {
        val start = (next - count + capacity) % capacity
        return FloatArray(count) { samples[(start + it) % capacity] }
    }
}
