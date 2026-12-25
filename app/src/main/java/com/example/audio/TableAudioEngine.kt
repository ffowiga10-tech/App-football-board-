package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight zero-asset procedural PCM synthesizer creating warm tactile tabletop sounds:
 * ceramic disc clacks, leather ball thumps, walnut rail bounces, metallic post pings, whistle & goal fanfare.
 */
class TableAudioEngine {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    var enabled: Boolean = true

    @Volatile
    var sfxEnabled: Boolean = true

    @Volatile
    var whistleEnabled: Boolean = true

    @Volatile
    var masterVolume: Float = 0.85f

    @Volatile
    var sfxVolume: Float = 0.90f

    @Volatile
    var whistleVolume: Float = 0.75f

    private fun sfxGain(): Float =
        if (!enabled || !sfxEnabled) 0f else (masterVolume * sfxVolume).coerceIn(0f, 1f)

    private fun whistleGain(): Float =
        if (!enabled || !whistleEnabled) 0f else (masterVolume * whistleVolume).coerceIn(0f, 1f)

    fun playTestSound() {
        val gain = when {
            !enabled -> 0f
            sfxEnabled -> (masterVolume * sfxVolume).coerceIn(0.05f, 1f)
            whistleEnabled -> (masterVolume * whistleVolume).coerceIn(0.05f, 1f)
            else -> 0f
        }
        if (gain <= 0.001f) return
        val dur = 0.16f
        playSynth(dur, gain) { t ->
            val env = exp(-t * 24f)
            val tone = sin(2f * PI.toFloat() * 523.25f * t) * 0.65f +
                sin(2f * PI.toFloat() * 659.25f * t) * 0.35f
            tone * env * 0.6f
        }
    }

    fun playDiscFlick(power: Float) {
        val gain = sfxGain()
        if (gain <= 0.001f) return
        val dur = 0.085f
        playSynth(dur, gain) { t ->
            val env = exp(-t * 48f)
            val freq = 260f + power * 180f - t * 1400f
            val body = sin(2f * PI.toFloat() * freq.coerceAtLeast(110f) * t)
            val snap = (Random.nextFloat() * 2f - 1f) * exp(-t * 140f) * 0.4f
            (body * 0.7f + snap) * env * (0.28f + power * 0.25f)
        }
    }

    fun playBallKick(intensity: Float) {
        val gain = sfxGain()
        if (gain <= 0.001f) return
        val dur = 0.11f
        playSynth(dur, gain) { t ->
            val env = exp(-t * 38f)
            val thumpFreq = 165f - t * 880f
            val leather = sin(2f * PI.toFloat() * thumpFreq.coerceAtLeast(62f) * t)
            val pop = (Random.nextFloat() * 2f - 1f) * exp(-t * 110f) * 0.35f
            (leather * 0.85f + pop) * env * (0.22f + intensity * 0.45f)
        }
    }

    fun playPawnClack(intensity: Float) {
        val gain = sfxGain()
        if (gain <= 0.001f) return
        val dur = 0.065f
        playSynth(dur, gain) { t ->
            val env = exp(-t * 68f)
            val f1 = sin(2f * PI.toFloat() * 1240f * t)
            val f2 = sin(2f * PI.toFloat() * 2180f * t) * 0.45f
            (f1 + f2) * env * (0.14f + intensity * 0.28f)
        }
    }

    fun playWallBounce(intensity: Float) {
        val gain = sfxGain()
        if (gain <= 0.001f) return
        val dur = 0.08f
        playSynth(dur, gain) { t ->
            val env = exp(-t * 50f)
            val wood = sin(2f * PI.toFloat() * 290f * t) + sin(2f * PI.toFloat() * 445f * t) * 0.3f
            wood * env * (0.12f + intensity * 0.28f)
        }
    }

    fun playPostClang(intensity: Float) {
        val gain = sfxGain()
        if (gain <= 0.001f) return
        val dur = 0.28f
        playSynth(dur, gain) { t ->
            val env = exp(-t * 11f)
            val tone = sin(2f * PI.toFloat() * 960f * t) * 0.6f +
                sin(2f * PI.toFloat() * 1580f * t) * 0.4f +
                sin(2f * PI.toFloat() * 2390f * t) * 0.2f
            tone * env * (0.26f + intensity * 0.3f)
        }
    }

    fun playWhistle(shortBlast: Boolean = true) {
        val gain = whistleGain()
        if (gain <= 0.001f) return
        val dur = if (shortBlast) 0.26f else 0.48f
        playSynth(dur, gain) { t ->
            val fadeIn = (t / 0.015f).coerceAtMost(1f)
            val fadeOut = ((dur - t) / 0.05f).coerceAtMost(1f).coerceAtLeast(0f)
            val pea = 1f + 0.22f * sin(2f * PI.toFloat() * 34f * t)
            val w1 = sin(2f * PI.toFloat() * (2840f + pea * 120f) * t)
            val w2 = sin(2f * PI.toFloat() * (3020f + pea * 105f) * t) * 0.45f
            (w1 + w2) * 0.19f * fadeIn * fadeOut
        }
    }

    fun playGoalFanfare() {
        val gain = whistleGain()
        if (gain <= 0.001f) return
        val dur = 0.92f
        val notes = listOf(523.25f, 659.25f, 783.99f, 1046.50f) // C5 E5 G5 C6
        playSynth(dur, gain) { t ->
            val chord = when {
                t < 0.16f -> sin(2f * PI.toFloat() * notes[0] * t)
                t < 0.32f -> sin(2f * PI.toFloat() * notes[1] * t) + 0.3f * sin(2f * PI.toFloat() * notes[0] * t)
                t < 0.48f -> sin(2f * PI.toFloat() * notes[2] * t) + 0.3f * sin(2f * PI.toFloat() * notes[1] * t)
                else -> (
                    sin(2f * PI.toFloat() * notes[3] * t) * 0.6f +
                        sin(2f * PI.toFloat() * notes[2] * t) * 0.35f +
                        sin(2f * PI.toFloat() * notes[1] * t) * 0.25f
                    )
            }
            val env = exp(-t * 2.1f) * (t / 0.02f).coerceAtMost(1f)
            val crowdShimmer = (Random.nextFloat() * 2f - 1f) * exp(-t * 2.4f) * 0.07f
            (chord * 0.28f * env) + crowdShimmer
        }
    }

    private fun playSynth(durationSec: Float, gain: Float, generator: (Float) -> Float) {
        scope.launch {
            runCatching {
                val totalSamples = (sampleRate * durationSec).toInt().coerceAtLeast(1)
                val buffer = ShortArray(totalSamples)
                for (i in 0 until totalSamples) {
                    val t = i.toFloat() / sampleRate
                    val v = (generator(t) * gain).coerceIn(-0.95f, 0.95f)
                    buffer[i] = (v * Short.MAX_VALUE).toInt().toShort()
                }
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val format = AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
                val track = AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(buffer.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(buffer, 0, buffer.size)
                track.play()
                Thread.sleep((durationSec * 1000f).toLong() + 40L)
                track.stop()
                track.release()
            }
        }
    }
}
