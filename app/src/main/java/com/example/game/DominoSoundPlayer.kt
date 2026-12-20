package com.example.game

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.speech.tts.TextToSpeech
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight procedural parlor sound synthesizer using AudioTrack
 * paired with on-device Indonesian TextToSpeech for spoken cues ("Lewat!", "Gaple!").
 * Fails silently in headless or TTS-less environments.
 */
object DominoSoundPlayer {
    private const val SAMPLE_RATE = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var tts: TextToSpeech? = null

    @Volatile
    private var isTtsReady = false

    fun init(context: Context) {
        if (tts != null) return
        val appContext = context.applicationContext
        runCatching {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts ?: return@TextToSpeech
                    runCatching {
                        val idLocale = Locale.forLanguageTag("id-ID")
                        val legacyLocale = Locale.forLanguageTag("in-ID")
                        var langResult = engine.setLanguage(idLocale)
                        if (langResult == TextToSpeech.LANG_MISSING_DATA ||
                            langResult == TextToSpeech.LANG_NOT_SUPPORTED
                        ) {
                            langResult = engine.setLanguage(legacyLocale)
                        }
                        val indoVoice = runCatching {
                            engine.voices?.firstOrNull { v ->
                                val lang = v.locale.language.lowercase(Locale.ROOT)
                                lang == "id" || lang == "in"
                            }
                        }.getOrNull()
                        if (indoVoice != null) {
                            engine.voice = indoVoice
                            langResult = TextToSpeech.LANG_AVAILABLE
                        }
                        engine.setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_GAME)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build(),
                        )
                        // Aktifkan suara ucapan hanya bila bahasa Indonesia benar-benar tersedia
                        isTtsReady = langResult != TextToSpeech.LANG_MISSING_DATA &&
                            langResult != TextToSpeech.LANG_NOT_SUPPORTED
                    }
                }
            }
        }
    }

    fun shutdown() {
        isTtsReady = false
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }

    fun playClack() {
        scope.launch {
            playBuffer(synthesizeClack(baseFreq = 1280.0, decay = 48.0, durationMs = 70))
        }
    }

    fun playPassKnock(seatId: Int) {
        scope.launch {
            val first = synthesizeClack(baseFreq = 420.0, decay = 36.0, durationMs = 65)
            val gap = ShortArray((SAMPLE_RATE * 0.065f).toInt())
            val second = synthesizeClack(baseFreq = 390.0, decay = 38.0, durationMs = 65)
            val combined = ShortArray(first.size + gap.size + second.size)
            first.copyInto(combined, 0)
            second.copyInto(combined, first.size + gap.size)
            playBuffer(combined)
        }
        speak("Lewat!", seatId = seatId, speechRate = 1.08f)
    }

    fun speakMenang(seatId: Int) {
        speak("Menang!", seatId = seatId, speechRate = 1.02f)
    }

    private fun speak(phrase: String, seatId: Int, speechRate: Float) {
        val engine = tts ?: return
        if (!isTtsReady) return
        runCatching {
            // Subtle per-seat voice character: Anda (0), Siti (1), Raka (2), Budi (3)
            val pitch = when (seatId) {
                1 -> 1.18f // Siti: slightly brighter/higher
                2 -> 0.98f // Raka: neutral
                3 -> 0.84f // Budi: slightly deeper
                else -> 1.02f // Anda
            }
            engine.setPitch(pitch)
            engine.setSpeechRate(speechRate)
            engine.speak(phrase, TextToSpeech.QUEUE_FLUSH, null, "domino_${phrase}_${System.currentTimeMillis()}")
        }
    }

    fun playDealShuffle() {
        scope.launch {
            val unit = synthesizeClack(baseFreq = 980.0, decay = 70.0, durationMs = 42)
            val gap = ShortArray((SAMPLE_RATE * 0.032f).toInt())
            val out = ShortArray(unit.size * 4 + gap.size * 3)
            var offset = 0
            repeat(4) { i ->
                unit.copyInto(out, offset)
                offset += unit.size
                if (i < 3) offset += gap.size
            }
            playBuffer(out)
        }
    }

    fun playWinChime() {
        scope.launch {
            val notes = listOf(523.25, 659.25, 783.99, 1046.5)
            val chunks = notes.mapIndexed { idx, freq ->
                synthesizeTone(freq, durationMs = if (idx == notes.lastIndex) 260 else 110, volume = 0.24)
            }
            val total = chunks.sumOf { it.size }
            val out = ShortArray(total)
            var pos = 0
            for (c in chunks) {
                c.copyInto(out, pos)
                pos += c.size
            }
            playBuffer(out)
        }
    }

    fun playSoftLose() {
        scope.launch {
            val n1 = synthesizeTone(392.0, durationMs = 150, volume = 0.18)
            val n2 = synthesizeTone(329.63, durationMs = 240, volume = 0.16)
            val out = ShortArray(n1.size + n2.size)
            n1.copyInto(out, 0)
            n2.copyInto(out, n1.size)
            playBuffer(out)
        }
    }

    private fun synthesizeClack(baseFreq: Double, decay: Double, durationMs: Int): ShortArray {
        val count = (SAMPLE_RATE * durationMs / 1000.0).toInt()
        val buf = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-t * decay)
            val tone = sin(2.0 * PI * baseFreq * t) * 0.55 +
                sin(2.0 * PI * baseFreq * 1.92 * t) * 0.28 +
                (Random.nextDouble(-1.0, 1.0) * exp(-t * 140.0)) * 0.45
            val sample = (tone * env * 0.42 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            buf[i] = sample.toShort()
        }
        return buf
    }

    private fun synthesizeTone(freq: Double, durationMs: Int, volume: Double): ShortArray {
        val count = (SAMPLE_RATE * durationMs / 1000.0).toInt()
        val buf = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val attack = (i / 120.0).coerceAtMost(1.0)
            val release = exp(-t * 8.5)
            val wave = sin(2.0 * PI * freq * t) + 0.25 * sin(4.0 * PI * freq * t)
            val sample = (wave * attack * release * volume * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            buf[i] = sample.toShort()
        }
        return buf
    }

    private fun playBuffer(samples: ShortArray) {
        if (samples.isEmpty()) return
        runCatching {
            val byteSize = samples.size * 2
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(byteSize)
                .build()

            track.write(samples, 0, samples.size)
            track.play()
            val sleepMs = (samples.size * 1000L / SAMPLE_RATE) + 40L
            Thread.sleep(sleepMs)
            track.stop()
            track.release()
        }
    }
}
