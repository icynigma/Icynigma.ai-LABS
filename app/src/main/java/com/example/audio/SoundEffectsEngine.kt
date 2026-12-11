package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.sin

/**
 * Low-latency synthesized PCM audio feedback engine for route transitions,
 * shell operations, and UI confirmations. Fails silently on headless JVM/Robolectric
 * environments so unit tests remain deterministic.
 */
object SoundEffectsEngine {
    private const val SAMPLE_RATE = 22050
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "icynigma-sfx").apply { isDaemon = true }
    }

    @Volatile
    var isEnabled: Boolean = true

    fun playRouteSwitch(enabledOverride: Boolean = isEnabled) {
        if (!enabledOverride) return
        playSequenceAsync(
            listOf(
                ToneNote(freqHz = 587.33, durationMs = 42, gain = 0.22),
                ToneNote(freqHz = 880.00, durationMs = 58, gain = 0.25)
            )
        )
    }

    fun playUiConfirm(enabledOverride: Boolean = isEnabled) {
        if (!enabledOverride) return
        playSequenceAsync(
            listOf(
                ToneNote(freqHz = 659.25, durationMs = 45, gain = 0.24),
                ToneNote(freqHz = 987.77, durationMs = 70, gain = 0.26)
            )
        )
    }

    fun playUiSuccess(enabledOverride: Boolean = isEnabled) {
        if (!enabledOverride) return
        playSequenceAsync(
            listOf(
                ToneNote(freqHz = 523.25, durationMs = 50, gain = 0.24),
                ToneNote(freqHz = 659.25, durationMs = 55, gain = 0.26),
                ToneNote(freqHz = 783.99, durationMs = 95, gain = 0.28)
            )
        )
    }

    fun playUiError(enabledOverride: Boolean = isEnabled) {
        if (!enabledOverride) return
        playSequenceAsync(
            listOf(
                ToneNote(freqHz = 329.63, durationMs = 70, gain = 0.24),
                ToneNote(freqHz = 246.94, durationMs = 110, gain = 0.22)
            )
        )
    }

    private data class ToneNote(
        val freqHz: Double,
        val durationMs: Int,
        val gain: Double
    )

    private fun playSequenceAsync(notes: List<ToneNote>) {
        runCatching {
            executor.execute {
                playPcmNotes(notes)
            }
        }
    }

    private fun playPcmNotes(notes: List<ToneNote>) {
        var track: AudioTrack? = null
        try {
            val totalSamples = notes.sumOf { (SAMPLE_RATE * it.durationMs) / 1000 }
            if (totalSamples <= 0) return

            val pcm = ShortArray(totalSamples)
            var offset = 0
            for (note in notes) {
                val count = (SAMPLE_RATE * note.durationMs) / 1000
                val fadeSamples = (count * 0.18).toInt().coerceAtLeast(1)
                for (i in 0 until count) {
                    val env = when {
                        i < fadeSamples -> i.toDouble() / fadeSamples
                        i > count - fadeSamples -> (count - i).toDouble() / fadeSamples
                        else -> 1.0
                    }
                    val angle = 2.0 * PI * i * note.freqHz / SAMPLE_RATE
                    val sample = (sin(angle) * env * note.gain * Short.MAX_VALUE).toInt()
                    pcm[offset + i] = sample.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                offset += count
            }

            val minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) return

            val bufferBytes = maxOf(minBuf, pcm.size * 2)
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(bufferBytes)
                .build()

            if (track.state != AudioTrack.STATE_INITIALIZED) return
            track.write(pcm, 0, pcm.size)
            track.play()
            val totalDurationMs = notes.sumOf { it.durationMs }.toLong()
            Thread.sleep(totalDurationMs + 35L)
        } catch (_: Throwable) {
            // Safe no-op on Robolectric/headless audio environments
        } finally {
            runCatching {
                track?.stop()
                track?.release()
            }
        }
    }
}
