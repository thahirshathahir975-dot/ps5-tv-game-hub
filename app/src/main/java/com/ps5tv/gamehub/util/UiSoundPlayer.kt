package com.ps5tv.gamehub.util

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Synthesizes subtle PS5-inspired UI sound effects via AudioTrack PCM buffers so
 * zero external audio assets are required and playback has near-zero latency.
 */
class UiSoundPlayer {

    @Volatile
    var enabled: Boolean = true

    private val sampleRate = 22050
    private val executor = Executors.newSingleThreadExecutor()

    private val hoverPcm: ShortArray by lazy {
        synthesizeTone(
            durationMs = 36,
            startFreq = 880.0,
            endFreq = 1040.0,
            amplitude = 0.09,
            decay = 10.5
        )
    }

    private val selectPcm: ShortArray by lazy {
        val first = synthesizeTone(58, 587.33, 659.25, 0.14, 6.0)
        val second = synthesizeTone(95, 880.0, 987.77, 0.12, 7.5)
        ShortArray(first.size + second.size).also { out ->
            System.arraycopy(first, 0, out, 0, first.size)
            System.arraycopy(second, 0, out, first.size, second.size)
        }
    }

    private val backPcm: ShortArray by lazy {
        synthesizeTone(
            durationMs = 70,
            startFreq = 520.0,
            endFreq = 320.0,
            amplitude = 0.11,
            decay = 7.0
        )
    }

    private val togglePcm: ShortArray by lazy {
        synthesizeTone(
            durationMs = 45,
            startFreq = 720.0,
            endFreq = 920.0,
            amplitude = 0.10,
            decay = 9.0
        )
    }

    fun playHover() {
        if (!enabled) return
        playAsync(hoverPcm)
    }

    fun playSelect() {
        if (!enabled) return
        playAsync(selectPcm)
    }

    fun playBack() {
        if (!enabled) return
        playAsync(backPcm)
    }

    fun playToggle() {
        if (!enabled) return
        playAsync(togglePcm)
    }

    fun release() {
        executor.shutdownNow()
    }

    private fun playAsync(samples: ShortArray) {
        if (executor.isShutdown) return
        executor.execute {
            runCatching {
                val byteSize = samples.size * 2
                val audioTrack = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(byteSize)
                    .build()

                audioTrack.write(samples, 0, samples.size)
                audioTrack.play()
                val waitMs = (samples.size * 1000L / sampleRate) + 25L
                Thread.sleep(waitMs)
                audioTrack.stop()
                audioTrack.release()
            }
        }
    }

    private fun synthesizeTone(
        durationMs: Int,
        startFreq: Double,
        endFreq: Double,
        amplitude: Double,
        decay: Double
    ): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count.coerceAtLeast(1)
            val freq = startFreq + (endFreq - startFreq) * t
            phase += 2.0 * PI * freq / sampleRate
            val attack = (i / (sampleRate * 0.004)).coerceAtMost(1.0)
            val envelope = attack * exp(-decay * t)
            val sample = sin(phase) * amplitude * envelope
            out[i] = (sample * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
        return out
    }
}
