package com.engapp.lexiflow.ui.feedback

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.staticCompositionLocalOf
import java.util.EnumMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class FeedbackCue {
    CLICK,
    TOGGLE,
    FLIP,
    TICK,
    SUCCESS,
    ERROR,
    LEVEL_UP
}

class FeedbackEngine(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    @Volatile
    var hapticsEnabled: Boolean = true

    @Volatile
    var soundEffectsEnabled: Boolean = true

    @Volatile
    private var released = false

    private val playSeq = AtomicLong(0L)

    private val pcmCache: Map<FeedbackCue, ShortArray> by lazy {
        EnumMap<FeedbackCue, ShortArray>(FeedbackCue::class.java).apply {
            put(FeedbackCue.CLICK, synthNotes(listOf(620.0 to 36), gain = 0.16))
            put(FeedbackCue.TICK, synthNotes(listOf(780.0 to 24), gain = 0.12))
            put(FeedbackCue.TOGGLE, synthNotes(listOf(520.0 to 32, 680.0 to 36), gain = 0.16))
            put(FeedbackCue.FLIP, synthNotes(listOf(420.0 to 34, 620.0 to 42), gain = 0.16))
            put(FeedbackCue.SUCCESS, synthNotes(listOf(523.25 to 60, 659.25 to 70, 783.99 to 110), gain = 0.22))
            put(FeedbackCue.ERROR, synthNotes(listOf(310.0 to 75, 235.0 to 115), gain = 0.20))
            put(FeedbackCue.LEVEL_UP, synthNotes(listOf(523.25 to 65, 659.25 to 65, 783.99 to 75, 1046.5 to 170), gain = 0.24))
        }
    }

    private val soundExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "LexiFlow-SFX").apply { isDaemon = true }
    }

    fun play(cue: FeedbackCue) {
        if (released) return
        if (hapticsEnabled) vibrate(cue)
        if (soundEffectsEnabled) playToneAsync(cue)
    }

    fun click() = play(FeedbackCue.CLICK)
    fun toggle() = play(FeedbackCue.TOGGLE)
    fun flip() = play(FeedbackCue.FLIP)
    fun tick() = play(FeedbackCue.TICK)
    fun success() = play(FeedbackCue.SUCCESS)
    fun error() = play(FeedbackCue.ERROR)
    fun levelUp() = play(FeedbackCue.LEVEL_UP)

    private fun vibrate(cue: FeedbackCue) {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        runCatching {
            val effect = when (cue) {
                FeedbackCue.CLICK -> VibrationEffect.createOneShot(14L, 70)
                FeedbackCue.TICK -> VibrationEffect.createOneShot(10L, 55)
                FeedbackCue.TOGGLE -> VibrationEffect.createOneShot(18L, 90)
                FeedbackCue.FLIP -> VibrationEffect.createOneShot(16L, 85)
                FeedbackCue.SUCCESS -> VibrationEffect.createWaveform(
                    longArrayOf(0L, 22L, 38L, 32L),
                    intArrayOf(0, 120, 0, 180),
                    -1
                )
                FeedbackCue.ERROR -> VibrationEffect.createWaveform(
                    longArrayOf(0L, 34L, 42L, 42L),
                    intArrayOf(0, 160, 0, 140),
                    -1
                )
                FeedbackCue.LEVEL_UP -> VibrationEffect.createWaveform(
                    longArrayOf(0L, 20L, 30L, 25L, 35L, 45L),
                    intArrayOf(0, 110, 0, 160, 0, 220),
                    -1
                )
            }
            vib.vibrate(effect)
        }
    }

    private fun playToneAsync(cue: FeedbackCue) {
        if (released) return
        val seq = playSeq.incrementAndGet()
        runCatching {
            soundExecutor.execute {
                if (released || seq != playSeq.get()) return@execute
                if (audioManager?.ringerMode != AudioManager.RINGER_MODE_NORMAL) return@execute
                val pcm = pcmCache[cue] ?: return@execute
                playPcm(pcm)
            }
        }
    }

    private fun synthNotes(notes: List<Pair<Double, Int>>, gain: Double): ShortArray {
        val sampleRate = 24_000
        val totalSamples = notes.sumOf { (sampleRate * it.second) / 1000 }
        val buffer = ShortArray(totalSamples)
        var offset = 0
        for ((freq, ms) in notes) {
            val count = (sampleRate * ms) / 1000
            for (i in 0 until count) {
                val t = i.toDouble() / sampleRate
                val norm = i.toDouble() / count.coerceAtLeast(1)
                val attack = (norm / 0.08).coerceAtMost(1.0)
                val decay = exp(-3.4 * norm)
                val env = attack * decay
                val sample = (sin(2.0 * PI * freq * t) + 0.18 * sin(4.0 * PI * freq * t)) * env * gain
                buffer[offset + i] = (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
            }
            offset += count
        }
        return buffer
    }

    private fun playPcm(pcm: ShortArray) {
        if (pcm.isEmpty()) return
        var track: AudioTrack? = null
        try {
            val sampleRate = 24_000
            val byteCount = pcm.size * 2
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(byteCount)
                .build()
            if (track.state != AudioTrack.STATE_INITIALIZED) return
            track.write(pcm, 0, pcm.size)
            track.play()
            val durationMs = (pcm.size * 1000L) / sampleRate
            Thread.sleep((durationMs + 25L).coerceAtMost(450L))
        } catch (_: Throwable) {
            // Gracefully ignore audio errors on headless/muted devices
        } finally {
            runCatching { track?.stop() }
            runCatching { track?.release() }
        }
    }

    fun release() {
        released = true
        runCatching { soundExecutor.shutdownNow() }
    }
}

val LocalFeedbackEngine = staticCompositionLocalOf<FeedbackEngine?> { null }
