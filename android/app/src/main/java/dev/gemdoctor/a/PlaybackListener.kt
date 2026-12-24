package dev.gemdoctor.a

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.projection.MediaProjection
import dev.gemdoctor.core.Detector
import kotlin.concurrent.thread

class PlaybackListener(
    projection: MediaProjection,
    private val onDetected: () -> Unit,
    private val onFailure: () -> Unit,
) {
    private val record = createRecord(projection)

    @Volatile
    private var running = true

    private var worker: Thread? = null

    fun start() {
        record.startRecording()
        check(record.recordingState == AudioRecord.RECORDSTATE_RECORDING)
        worker = thread(name = "playback-listener") { listen() }
    }

    fun stop() {
        running = false
        runCatching { record.stop() }
        worker?.join(STOP_TIMEOUT_MILLIS)
        record.release()
    }

    private fun listen() {
        val window = RollingWindow(WINDOW)
        val chunk = FloatArray(CHUNK)
        var pending = 0
        while (running) {
            val count = record.read(chunk, 0, chunk.size, AudioRecord.READ_BLOCKING)
            if (count <= 0) {
                if (running) onFailure()
                return
            }
            window.add(chunk, count)
            pending += count
            if (pending < HOP || window.size < MINIMUM) continue
            pending = 0
            if (window.loudness(RECENT) < SILENCE) continue
            if (Detector.isGemidao(window.snapshot()) && running) onDetected()
        }
    }

    @SuppressLint("MissingPermission")
    private fun createRecord(projection: MediaProjection): AudioRecord {
        val capture = AudioPlaybackCaptureConfiguration.Builder(projection)
            .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
            .addMatchingUsage(AudioAttributes.USAGE_GAME)
            .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
            .build()
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
            .setSampleRate(Detector.RATE)
            .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
            .build()
        val record = AudioRecord.Builder()
            .setAudioFormat(format)
            .setBufferSizeInBytes(Detector.RATE * Float.SIZE_BYTES)
            .setAudioPlaybackCaptureConfig(capture)
            .build()
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            error("AudioRecord not initialized")
        }
        return record
    }

    private companion object {
        const val WINDOW = Detector.RATE * 4
        const val MINIMUM = Detector.RATE * 3 / 2
        const val HOP = Detector.RATE * 2 / 5
        const val CHUNK = Detector.RATE / 10
        const val RECENT = Detector.RATE / 2
        const val SILENCE = 0.003f
        const val STOP_TIMEOUT_MILLIS = 1000L
    }
}
