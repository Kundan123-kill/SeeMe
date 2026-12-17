package com.example.media

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin

object SpeakerTester {
    suspend fun playTestChime(): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val sampleRate = 44_100
            val notes = listOf(523.25, 659.25, 783.99) // C5, E5, G5
            val noteDurationMs = 190
            val gapMs = 45
            val totalSamples = notes.size * ((sampleRate * (noteDurationMs + gapMs)) / 1000)
            val pcm = ShortArray(totalSamples)
            var offset = 0

            for (freq in notes) {
                val noteSamples = (sampleRate * noteDurationMs) / 1000
                val fadeSamples = (sampleRate * 18) / 1000
                for (i in 0 until noteSamples) {
                    val env = when {
                        i < fadeSamples -> i.toDouble() / fadeSamples
                        i > noteSamples - fadeSamples -> (noteSamples - i).toDouble() / fadeSamples
                        else -> 1.0
                    }
                    val sample = sin(2.0 * PI * freq * i / sampleRate) * env * 0.28
                    if (offset + i < pcm.size) {
                        pcm[offset + i] = (sample * Short.MAX_VALUE).toInt().toShort()
                    }
                }
                offset += noteSamples + (sampleRate * gapMs) / 1000
            }

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            try {
                track.write(pcm, 0, pcm.size)
                track.play()
                delay((notes.size * (noteDurationMs + gapMs) + 120).toLong())
            } finally {
                runCatching { track.stop() }
                runCatching { track.release() }
            }
            true
        }.getOrDefault(false)
    }
}
