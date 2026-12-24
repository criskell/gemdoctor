package dev.gemdoctor.core

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class Peak(val frame: Int, val bin: Int)

private const val FRAME_SIZE = 1024
private const val HOP = 256
private const val BINS = 132
private const val BINS_PER_OCTAVE = 24f
private const val LOWEST_HZ = 150f
private const val PEAK_FRAMES = 6
private const val PEAK_BINS = 5
private const val PEAKS_PER_SECOND = 40
private const val FLOOR_DB = 55f
private const val MIN_GAP = 3
private const val MAX_GAP = 110
private const val MAX_JUMP = 48
private const val FAN_OUT = 7
private const val MAX_SHIFT = 8

private val twiddleCos = FloatArray(FRAME_SIZE / 2) { cos(-2.0 * Math.PI * it / FRAME_SIZE).toFloat() }
private val twiddleSin = FloatArray(FRAME_SIZE / 2) { sin(-2.0 * Math.PI * it / FRAME_SIZE).toFloat() }
private val hann = FloatArray(FRAME_SIZE) { (0.5 - 0.5 * cos(2.0 * Math.PI * it / (FRAME_SIZE - 1))).toFloat() }
private val positions = FloatArray(BINS) {
    LOWEST_HZ * 2f.pow(it / BINS_PER_OCTAVE) * FRAME_SIZE / Detector.RATE
}

private fun fft(re: FloatArray, im: FloatArray) {
    var j = 0
    for (i in 1 until FRAME_SIZE) {
        var bit = FRAME_SIZE shr 1
        while (j and bit != 0) {
            j = j xor bit
            bit = bit shr 1
        }
        j = j xor bit
        if (i < j) {
            re[i] = re[j].also { re[j] = re[i] }
            im[i] = im[j].also { im[j] = im[i] }
        }
    }
    var size = 2
    while (size <= FRAME_SIZE) {
        val half = size / 2
        val stride = FRAME_SIZE / size
        for (start in 0 until FRAME_SIZE step size) {
            for (k in 0 until half) {
                val low = start + k
                val high = low + half
                val w = k * stride
                val tr = re[high] * twiddleCos[w] - im[high] * twiddleSin[w]
                val ti = re[high] * twiddleSin[w] + im[high] * twiddleCos[w]
                re[high] = re[low] - tr
                im[high] = im[low] - ti
                re[low] += tr
                im[low] += ti
            }
        }
        size *= 2
    }
}

private fun logSpectrogram(pcm: FloatArray): FloatArray {
    val frames = if (pcm.size < FRAME_SIZE) 0 else (pcm.size - FRAME_SIZE) / HOP + 1
    val grid = FloatArray(frames * BINS)
    val re = FloatArray(FRAME_SIZE)
    val im = FloatArray(FRAME_SIZE)
    for (frame in 0 until frames) {
        for (i in 0 until FRAME_SIZE) re[i] = pcm[frame * HOP + i] * hann[i]
        im.fill(0f)
        fft(re, im)
        for (bin in 0 until BINS) {
            val low = positions[bin].toInt()
            val part = positions[bin] - low
            val first = sqrt(re[low] * re[low] + im[low] * im[low])
            val second = sqrt(re[low + 1] * re[low + 1] + im[low + 1] * im[low + 1])
            grid[frame * BINS + bin] = 20f * log10(first * (1f - part) + second * part + 1e-6f)
        }
    }
    return grid
}

private fun isLocalMaximum(grid: FloatArray, frames: Int, frame: Int, bin: Int): Boolean {
    val value = grid[frame * BINS + bin]
    for (t in maxOf(0, frame - PEAK_FRAMES) until minOf(frames, frame + PEAK_FRAMES + 1)) {
        for (b in maxOf(0, bin - PEAK_BINS) until minOf(BINS, bin + PEAK_BINS + 1)) {
            if (grid[t * BINS + b] > value) return false
        }
    }
    return true
}

fun findPeaks(pcm: FloatArray): List<Peak> {
    val grid = logSpectrogram(pcm)
    val frames = grid.size / BINS
    var loudest = Float.NEGATIVE_INFINITY
    for (value in grid) if (value > loudest) loudest = value
    val found = ArrayList<Pair<Float, Peak>>()
    for (frame in 0 until frames) {
        for (bin in 0 until BINS) {
            val value = grid[frame * BINS + bin]
            if (value >= loudest - FLOOR_DB && isLocalMaximum(grid, frames, frame, bin)) {
                found.add(value to Peak(frame, bin))
            }
        }
    }
    val perSecond = Detector.RATE / HOP
    return found.groupBy { it.second.frame / perSecond }
        .values
        .flatMap { second -> second.sortedByDescending { it.first }.take(PEAKS_PER_SECOND) }
        .map { it.second }
        .sortedWith(compareBy<Peak> { it.frame }.thenBy { it.bin })
}

private class Triplet(val ids: IntArray, val frame: Float, val bin: Int, val span: Float)

private data class Shape(val second: Int, val third: Int, val ratio: Int)

private data class Vote(val shift: Int, val scale: Int, val offset: Int)

private inline fun forEachTriplet(peaks: List<Peak>, use: (Shape, Triplet) -> Unit) {
    val near = IntArray(FAN_OUT)
    for (i in peaks.indices) {
        val first = peaks[i]
        var count = 0
        var j = i + 1
        while (j < peaks.size && count < FAN_OUT && peaks[j].frame - first.frame <= MAX_GAP) {
            if (peaks[j].frame - first.frame >= MIN_GAP && abs(peaks[j].bin - first.bin) <= MAX_JUMP) near[count++] = j
            j++
        }
        for (n in 0 until count) {
            for (m in n + 1 until count) {
                val second = peaks[near[n]]
                val third = peaks[near[m]]
                if (third.frame <= second.frame) continue
                val span = (third.frame - first.frame).toFloat()
                val ratio = ((second.frame - first.frame) / span * 12f).toInt()
                use(
                    Shape(second.bin - first.bin, third.bin - first.bin, ratio),
                    Triplet(intArrayOf(i, near[n], near[m]), first.frame.toFloat(), first.bin, span),
                )
            }
        }
    }
}

fun similarity(query: List<Peak>, reference: List<Peak>): Float {
    val index = HashMap<Shape, MutableList<Triplet>>()
    forEachTriplet(reference) { shape, triplet -> index.getOrPut(shape) { mutableListOf() }.add(triplet) }
    val votes = HashMap<Vote, HashSet<Int>>()
    forEachTriplet(query) { shape, found ->
        for (jitter in 0 until 27) {
            val near = Shape(shape.second + jitter % 3 - 1, shape.third + jitter / 3 % 3 - 1, shape.ratio + jitter / 9 - 1)
            for (known in index[near].orEmpty()) {
                val scale = found.span / known.span
                val shift = found.bin - known.bin
                if (scale < 0.84f || scale > 1.19f || abs(shift) > MAX_SHIFT) continue
                val offset = found.frame - scale * known.frame
                val key = Vote(Math.floorDiv(shift, 2), (scale * 20f).roundToInt(), floor(offset / 12f).toInt())
                val ids = votes.getOrPut(key) { HashSet() }
                for (id in known.ids) ids.add(id)
            }
        }
    }
    val best = votes.values.maxOfOrNull { it.size } ?: 0
    return best.toFloat() / maxOf(1, reference.size)
}
