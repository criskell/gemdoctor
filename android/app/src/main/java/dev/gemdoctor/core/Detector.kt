package dev.gemdoctor.core

object Detector {
    const val RATE = 16000
    const val THRESHOLD = 0.14f

    private val reference: List<Peak> by lazy {
        val stream = checkNotNull(Detector::class.java.classLoader?.getResourceAsStream("reference.txt"))
        stream.bufferedReader().useLines { lines ->
            lines.map { line ->
                val (frame, bin) = line.split(' ')
                Peak(frame.toInt(), bin.toInt())
            }.toList()
        }
    }

    fun score(pcm: FloatArray): Float = similarity(findPeaks(pcm), reference)

    fun isGemidao(pcm: FloatArray): Boolean = score(pcm) >= THRESHOLD
}
