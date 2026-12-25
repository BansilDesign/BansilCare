package `in`.bansil.care.core.design.animation

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

object CleaningSoundEngine {

    suspend fun playSweepCue(enabled: Boolean, volume: Float) {
        if (!enabled || volume <= 0.01f) return
        playSynthesizedSweep(
            startFreqHz = 320.0,
            endFreqHz = 680.0,
            durationMs = 180,
            volume = volume.coerceIn(0f, 1f)
        )
    }

    suspend fun playCompletionChime(enabled: Boolean, volume: Float) {
        if (!enabled || volume <= 0.01f) return
        val clamped = volume.coerceIn(0f, 1f)
        playSynthesizedSweep(startFreqHz = 523.25, endFreqHz = 523.25, durationMs = 110, volume = clamped)
        playSynthesizedSweep(startFreqHz = 659.25, endFreqHz = 783.99, durationMs = 190, volume = clamped)
    }

    private suspend fun playSynthesizedSweep(
        startFreqHz: Double,
        endFreqHz: Double,
        durationMs: Int,
        volume: Float
    ) = withContext(Dispatchers.IO) {
        runCatching {
            val sampleRate = 22050
            val numSamples = (sampleRate * durationMs) / 1000
            val buffer = ShortArray(numSamples)

            var phase = 0.0
            for (i in 0 until numSamples) {
                val progress = i.toDouble() / numSamples
                val freq = startFreqHz + (endFreqHz - startFreqHz) * progress
                val envelope = sin(PI * progress) * exp(-1.5 * progress)
                val sample = sin(phase) * envelope * volume * Short.MAX_VALUE * 0.45
                buffer[i] = sample.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                phase += 2.0 * PI * freq / sampleRate
            }

            val track = AudioTrack.Builder()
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
                .setBufferSizeInBytes(buffer.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(buffer, 0, buffer.size)
            track.play()
            Thread.sleep(durationMs.toLong() + 25L)
            track.stop()
            track.release()
        }
    }
}
