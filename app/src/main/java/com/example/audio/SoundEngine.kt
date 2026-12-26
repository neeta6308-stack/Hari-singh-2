package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.data.SoundTheme
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Multi-theme real-time polyphonic streaming synthesizer supporting 5 distinct sound packs:
 * HEROIC (orchestral brass), CRYSTAL (celesta harp), ARCADE (chiptune),
 * KALIMBA (wooden thumb-piano), and SYNTH (analog retrowave).
 */
class SoundEngine {
    private val sampleRate = 22050
    private val bufferSamples = 512 // ~23ms low-latency buffer
    private val maxVoices = 22

    @Volatile
    var enabled: Boolean = true
        set(value) {
            field = value
            if (!value) {
                clearVoices()
            }
        }

    @Volatile
    var theme: SoundTheme = SoundTheme.HEROIC
        set(value) {
            if (field != value) {
                field = value
                noteStep = 0
            }
        }

    private val running = AtomicBoolean(false)
    private var audioThread: Thread? = null
    private val lock = Any()

    // Active polyphonic voices
    private val voiceFreq = DoubleArray(maxVoices)
    private val voicePhase = DoubleArray(maxVoices)
    private val voiceAge = DoubleArray(maxVoices)
    private val voiceDuration = DoubleArray(maxVoices)
    private val voiceDecay = DoubleArray(maxVoices)
    private val voiceGain = DoubleArray(maxVoices)
    // Voice timbres:
    // 0 = Heroic horn/brass, 1 = Lush strings, 2 = Timpani boom, 3 = Metallic ping,
    // 4 = Celesta/crystal harp, 5 = Sparkling bell, 6 = Chiptune square/pulse,
    // 7 = Soft kalimba tine, 8 = Warm analog synth saw, 9 = Crisp tap
    private val voiceKind = IntArray(maxVoices)
    private val voiceActive = BooleanArray(maxVoices)

    private class PendingNote(
        var delaySec: Double,
        val freq: Double,
        val duration: Double,
        val decay: Double,
        val gain: Double,
        val kind: Int
    )
    private val pendingNotes = ArrayList<PendingNote>(48)

    private val delaySize = (sampleRate * 0.56).toInt()
    private val delayBuf = FloatArray(delaySize)
    private var delayIdx = 0
    private var lpState = 0f
    private val rng = Random(1337)

    private var noteStep = 0
    private var lastHitMs = 0L
    private var lastWallMs = 0L

    // Chord palettes per theme
    private val heroicChords = arrayOf(
        doubleArrayOf(146.83, 220.00, 293.66, 349.23, 440.00, 587.33, 659.25, 880.00), // Dm
        doubleArrayOf(116.54, 174.61, 233.08, 293.66, 349.23, 466.16, 587.33, 698.46), // Bb
        doubleArrayOf(87.31, 130.81, 174.61, 220.00, 261.63, 349.23, 440.00, 523.25),  // F
        doubleArrayOf(130.81, 196.00, 261.63, 329.63, 392.00, 523.25, 587.33, 783.99)  // C
    )
    private val crystalChords = arrayOf(
        doubleArrayOf(261.63, 329.63, 392.00, 493.88, 587.33, 659.25, 783.99, 987.77), // Cmaj9
        doubleArrayOf(220.00, 329.63, 392.00, 493.88, 523.25, 659.25, 783.99, 880.00), // Am9
        doubleArrayOf(174.61, 261.63, 329.63, 392.00, 440.00, 523.25, 659.25, 783.99), // Fmaj9
        doubleArrayOf(196.00, 293.66, 329.63, 440.00, 493.88, 587.33, 659.25, 783.99)  // G6add9
    )
    private val arcadeChords = arrayOf(
        doubleArrayOf(261.63, 329.63, 392.00, 523.25, 659.25, 783.99, 1046.50, 1318.51), // C
        doubleArrayOf(220.00, 261.63, 329.63, 440.00, 523.25, 659.25, 880.00, 1046.50),  // Am
        doubleArrayOf(174.61, 220.00, 261.63, 349.23, 440.00, 523.25, 698.46, 880.00),   // F
        doubleArrayOf(196.00, 246.94, 293.66, 392.00, 493.88, 587.33, 783.99, 987.77)    // G
    )
    private val kalimbaChords = arrayOf(
        doubleArrayOf(196.00, 246.94, 293.66, 329.63, 392.00, 493.88, 587.33, 659.25), // G pent
        doubleArrayOf(164.81, 246.94, 293.66, 329.63, 392.00, 493.88, 587.33, 783.99), // Em7
        doubleArrayOf(130.81, 196.00, 246.94, 293.66, 329.63, 392.00, 493.88, 587.33), // Cmaj9
        doubleArrayOf(146.83, 220.00, 246.94, 293.66, 392.00, 440.00, 587.33, 659.25)  // D6sus
    )
    private val synthChords = arrayOf(
        doubleArrayOf(110.00, 164.81, 220.00, 261.63, 329.63, 392.00, 440.00, 659.25), // Am7
        doubleArrayOf(87.31, 130.81, 174.61, 220.00, 261.63, 329.63, 349.23, 523.25),  // Fmaj7
        doubleArrayOf(130.81, 196.00, 261.63, 329.63, 392.00, 493.88, 523.25, 783.99), // Cmaj7
        doubleArrayOf(98.00, 146.83, 196.00, 246.94, 293.66, 392.00, 493.88, 587.33)   // G6
    )

    private val contourHeroic = intArrayOf(2, 4, 5, 4, 5, 6, 7, 5, 4, 5, 6, 7, 6, 5, 4, 2)
    private val contourFlow = intArrayOf(0, 2, 4, 3, 5, 4, 6, 7, 5, 6, 4, 2, 3, 5, 7, 6)

    init {
        startMixer()
    }

    private fun activeChords(): Array<DoubleArray> = when (theme) {
        SoundTheme.HEROIC -> heroicChords
        SoundTheme.CRYSTAL -> crystalChords
        SoundTheme.ARCADE -> arcadeChords
        SoundTheme.KALIMBA -> kalimbaChords
        SoundTheme.SYNTH -> synthChords
    }

    private fun chordsFor(target: SoundTheme): Array<DoubleArray> = when (target) {
        SoundTheme.HEROIC -> heroicChords
        SoundTheme.CRYSTAL -> crystalChords
        SoundTheme.ARCADE -> arcadeChords
        SoundTheme.KALIMBA -> kalimbaChords
        SoundTheme.SYNTH -> synthChords
    }

    /** Plays a short, signature musical preview phrase for any sound pack. */
    fun playPreview(previewTheme: SoundTheme) {
        val chord = chordsFor(previewTheme)[0]
        synchronized(lock) {
            for (v in 0 until maxVoices) voiceActive[v] = false
            pendingNotes.clear()
        }
        when (previewTheme) {
            SoundTheme.HEROIC -> {
                triggerVoice(chord[0] * 0.5, 0.55, 4.6, 0.30, kind = 2)
                triggerVoice(chord[2], 0.90, 2.8, 0.28, kind = 0)
                scheduleNote(0.14, chord[4], 0.85, 2.8, 0.26, kind = 0)
                scheduleNote(0.28, chord[5], 1.15, 2.2, 0.28, kind = 0)
                scheduleNote(0.28, chord[1], 1.15, 2.0, 0.20, kind = 1)
                scheduleNote(0.28, chord[7], 0.65, 5.5, 0.12, kind = 3)
            }
            SoundTheme.CRYSTAL -> {
                triggerVoice(chord[0], 1.10, 3.4, 0.26, kind = 4)
                scheduleNote(0.11, chord[2], 1.00, 3.6, 0.24, kind = 4)
                scheduleNote(0.22, chord[4], 1.05, 3.6, 0.25, kind = 5)
                scheduleNote(0.34, chord[6], 1.20, 3.0, 0.24, kind = 4)
            }
            SoundTheme.ARCADE -> {
                triggerVoice(chord[0], 0.14, 10.0, 0.20, kind = 6)
                scheduleNote(0.08, chord[1], 0.14, 10.0, 0.20, kind = 6)
                scheduleNote(0.16, chord[2], 0.14, 10.0, 0.20, kind = 6)
                scheduleNote(0.24, chord[3], 0.34, 5.0, 0.24, kind = 6)
            }
            SoundTheme.KALIMBA -> {
                triggerVoice(chord[1], 0.80, 4.8, 0.28, kind = 7)
                scheduleNote(0.13, chord[3], 0.78, 4.8, 0.26, kind = 7)
                scheduleNote(0.26, chord[4], 0.85, 4.4, 0.26, kind = 7)
                scheduleNote(0.40, chord[6], 1.00, 3.8, 0.26, kind = 7)
            }
            SoundTheme.SYNTH -> {
                triggerVoice(chord[0], 1.20, 2.2, 0.24, kind = 8)
                scheduleNote(0.09, chord[2], 1.05, 2.4, 0.22, kind = 8)
                scheduleNote(0.18, chord[4], 1.10, 2.4, 0.22, kind = 8)
                scheduleNote(0.28, chord[5], 1.20, 2.2, 0.20, kind = 5)
            }
        }
    }

    fun playPrismHit(combo: Int, col: Int = -1) {
        if (!enabled) return
        val now = System.currentTimeMillis()
        if (now - lastHitMs < 46L) return
        lastHitMs = now

        val chords = activeChords()
        val chord = chords[(noteStep / 6) % chords.size]
        val contour = if (theme == SoundTheme.HEROIC) contourHeroic else contourFlow
        val baseIdx = contour[noteStep % contour.size]
        val colShift = if (col in 0..6) (col - 3) / 2 else 0
        val idx = (baseIdx + colShift).coerceIn(1, chord.lastIndex)
        val freq = chord[idx]

        when (theme) {
            SoundTheme.HEROIC -> {
                triggerVoice(freq, 0.68, 3.6, 0.28, kind = 0)
                triggerVoice(freq * 2.0, 0.28, 10.5, 0.08, kind = 3)
                if (noteStep % 3 == 0) {
                    triggerVoice(chord[0], 1.25, 2.0, 0.22, kind = 1)
                    triggerVoice(chord[0] * 0.5, 0.42, 6.5, 0.24, kind = 2)
                }
                if (combo >= 5 && noteStep % 2 == 0) {
                    triggerVoice(chord[1], 0.85, 2.8, 0.16, kind = 0)
                }
            }
            SoundTheme.CRYSTAL -> {
                triggerVoice(freq, 0.78, 4.4, 0.29, kind = 4)
                if (noteStep % 4 == 0) {
                    triggerVoice(chord[0] * 0.5, 1.30, 2.5, 0.16, kind = 1)
                }
                if (combo >= 6 && noteStep % 2 == 0) {
                    triggerVoice(freq * 1.5, 0.55, 6.2, 0.09, kind = 5)
                }
            }
            SoundTheme.ARCADE -> {
                triggerVoice(freq, 0.16, 11.5, 0.20, kind = 6)
                if (combo >= 4 && noteStep % 2 == 0) {
                    triggerVoice(freq * 0.5, 0.12, 13.0, 0.12, kind = 6)
                }
            }
            SoundTheme.KALIMBA -> {
                triggerVoice(freq, 0.66, 5.2, 0.30, kind = 7)
                if (noteStep % 4 == 0) {
                    triggerVoice(chord[0], 0.90, 3.8, 0.18, kind = 7)
                }
            }
            SoundTheme.SYNTH -> {
                triggerVoice(freq, 0.58, 4.0, 0.24, kind = 8)
                if (noteStep % 3 == 0) {
                    triggerVoice(chord[0] * 0.5, 0.95, 2.6, 0.20, kind = 8)
                }
                if (combo >= 5 && noteStep % 2 == 0) {
                    triggerVoice(freq * 2.0, 0.38, 7.0, 0.09, kind = 5)
                }
            }
        }
        noteStep++
    }

    fun playWallTap() {
        if (!enabled) return
        val now = System.currentTimeMillis()
        if (now - lastWallMs < 82L) return
        lastWallMs = now
        val chord = activeChords()[(noteStep / 6) % activeChords().size]
        val kind = if (theme == SoundTheme.ARCADE) 6 else 9
        triggerVoice(chord[1], 0.075, 36.0, 0.08, kind = kind)
    }

    fun playShatter(col: Int = -1) {
        if (!enabled) return
        val chords = activeChords()
        val chord = chords[(noteStep / 6) % chords.size]
        val baseIdx = if (col in 0..6) (col % 3) + 2 else 2
        val lead = chord[baseIdx.coerceIn(2, chord.lastIndex)]
        val high = chord[(baseIdx + 2).coerceIn(2, chord.lastIndex)]

        when (theme) {
            SoundTheme.HEROIC -> {
                triggerVoice(73.42, 0.52, 5.0, 0.34, kind = 2)
                triggerVoice(chord[0], 1.05, 2.6, 0.24, kind = 0)
                triggerVoice(chord[1], 1.00, 2.8, 0.20, kind = 1)
                scheduleNote(0.04, lead, 0.90, 3.0, 0.22, kind = 0)
                scheduleNote(0.10, high, 0.95, 2.8, 0.17, kind = 3)
            }
            SoundTheme.CRYSTAL -> {
                triggerVoice(chord[0], 0.90, 4.0, 0.22, kind = 4)
                scheduleNote(0.04, lead, 0.85, 4.4, 0.22, kind = 5)
                scheduleNote(0.09, high, 0.95, 3.8, 0.20, kind = 4)
            }
            SoundTheme.ARCADE -> {
                triggerVoice(chord[2], 0.10, 12.0, 0.22, kind = 6)
                scheduleNote(0.045, chord[4], 0.10, 12.0, 0.22, kind = 6)
                scheduleNote(0.09, chord[6], 0.22, 8.0, 0.24, kind = 6)
            }
            SoundTheme.KALIMBA -> {
                triggerVoice(chord[0], 0.82, 4.4, 0.24, kind = 7)
                scheduleNote(0.05, lead, 0.80, 4.6, 0.24, kind = 7)
                scheduleNote(0.10, high, 0.85, 4.4, 0.20, kind = 7)
            }
            SoundTheme.SYNTH -> {
                triggerVoice(chord[0] * 0.5, 0.60, 4.0, 0.28, kind = 2)
                triggerVoice(lead, 0.78, 3.2, 0.24, kind = 8)
                scheduleNote(0.055, high, 0.82, 3.2, 0.22, kind = 8)
            }
        }
        noteStep++
    }

    fun playPickup() {
        if (!enabled) return
        val chord = activeChords()[(noteStep / 6) % activeChords().size]
        val kind = when (theme) {
            SoundTheme.HEROIC -> 0
            SoundTheme.CRYSTAL -> 5
            SoundTheme.ARCADE -> 6
            SoundTheme.KALIMBA -> 7
            SoundTheme.SYNTH -> 8
        }
        triggerVoice(chord[2], 0.35, 5.5, 0.20, kind = kind)
        scheduleNote(0.06, chord[4], 0.38, 5.0, 0.22, kind = kind)
        scheduleNote(0.12, chord[6], 0.65, 3.8, 0.24, kind = kind)
    }

    fun playNova() {
        if (!enabled) return
        val chord = activeChords()[(noteStep / 6) % activeChords().size]
        triggerVoice(65.41, 1.45, 2.0, 0.38, kind = 2)
        val leadKind = when (theme) {
            SoundTheme.HEROIC -> 0
            SoundTheme.CRYSTAL -> 4
            SoundTheme.ARCADE -> 6
            SoundTheme.KALIMBA -> 7
            SoundTheme.SYNTH -> 8
        }
        for (i in 0..3) {
            scheduleNote(i * 0.055, chord[(i + 2).coerceAtMost(chord.lastIndex)], 1.05, 2.8, 0.22, leadKind)
        }
    }

    fun playLaunch() {
        if (!enabled) return
        val chord = activeChords()[(noteStep / 6) % activeChords().size]
        val kind = when (theme) {
            SoundTheme.HEROIC -> 0
            SoundTheme.CRYSTAL -> 4
            SoundTheme.ARCADE -> 6
            SoundTheme.KALIMBA -> 7
            SoundTheme.SYNTH -> 8
        }
        triggerVoice(chord[1], 0.28, 7.5, 0.16, kind = kind)
        scheduleNote(0.045, chord[3], 0.32, 7.0, 0.15, kind = kind)
    }

    fun playGameOver() {
        if (!enabled) return
        val chord = activeChords()[0]
        val kind = when (theme) {
            SoundTheme.HEROIC -> 0
            SoundTheme.CRYSTAL -> 4
            SoundTheme.ARCADE -> 6
            SoundTheme.KALIMBA -> 7
            SoundTheme.SYNTH -> 8
        }
        triggerVoice(chord[4], 0.72, 3.4, 0.22, kind = kind)
        scheduleNote(0.18, chord[3], 0.72, 3.4, 0.21, kind = kind)
        scheduleNote(0.36, chord[2], 0.90, 2.8, 0.22, kind = kind)
        scheduleNote(0.56, chord[0], 1.35, 2.0, 0.25, kind = kind)
    }

    fun release() {
        running.set(false)
        audioThread?.interrupt()
        audioThread = null
    }

    private fun startMixer() {
        if (!running.compareAndSet(false, true)) return
        audioThread = Thread {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(bufferSamples * 4)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return@Thread

            runCatching { track.play() }
            val pcm = ShortArray(bufferSamples)
            val dt = 1.0 / sampleRate
            val tap1 = (sampleRate * 0.23).toInt()
            val tap2 = (sampleRate * 0.41).toInt()

            try {
                while (running.get()) {
                    val isMuted = !enabled
                    synchronized(lock) {
                        for (i in 0 until bufferSamples) {
                            if (pendingNotes.isNotEmpty()) {
                                var p = pendingNotes.lastIndex
                                while (p >= 0) {
                                    val pn = pendingNotes[p]
                                    pn.delaySec -= dt
                                    if (pn.delaySec <= 0.0) {
                                        if (!isMuted) {
                                            allocateVoiceLocked(pn.freq, pn.duration, pn.decay, pn.gain, pn.kind)
                                        }
                                        pendingNotes.removeAt(p)
                                    }
                                    p--
                                }
                            }

                            var dry = 0.0
                            for (v in 0 until maxVoices) {
                                if (!voiceActive[v]) continue
                                val age = voiceAge[v]
                                val dur = voiceDuration[v]
                                if (age >= dur) {
                                    voiceActive[v] = false
                                    continue
                                }
                                val phase = voicePhase[v]
                                val baseFreq = voiceFreq[v]

                                val sample = when (voiceKind[v]) {
                                    0 -> { // Warm heroic French horn / brass
                                        val attack = if (age < 0.022) age / 0.022 else 1.0
                                        val env = attack * exp(-age * voiceDecay[v])
                                        val br = exp(-age * 2.8)
                                        (sin(phase) +
                                            0.55 * sin(phase * 2.0) * (0.45 + 0.55 * br) +
                                            0.30 * sin(phase * 3.0) * br +
                                            0.14 * sin(phase * 4.0) * br * br) * 0.62 * env
                                    }
                                    1 -> { // Wide lush orchestral string swell
                                        val attack = if (age < 0.065) age / 0.065 else 1.0
                                        val env = attack * exp(-age * voiceDecay[v])
                                        val vib = sin(2.0 * PI * 5.4 * age) * 0.008
                                        (0.58 * sin(phase) +
                                            0.42 * sin(phase * 1.004 + vib * 2.0) +
                                            0.26 * sin(phase * 2.0) * exp(-age * 1.8)) * 0.64 * env
                                    }
                                    2 -> { // Deep dramatic timpani boom
                                        val attack = if (age < 0.005) age / 0.005 else 1.0
                                        val env = attack * exp(-age * voiceDecay[v])
                                        val thump = sin(phase) + 0.35 * sin(phase * 1.5) * exp(-age * 8.0)
                                        val noise = (rng.nextDouble() * 2.0 - 1.0) * 0.14 * exp(-age * 26.0)
                                        (thump * 0.86 + noise) * env
                                    }
                                    3 -> { // Heroic metallic harmonic ping
                                        val attack = if (age < 0.002) age / 0.002 else 1.0
                                        val env = attack * exp(-age * voiceDecay[v])
                                        (sin(phase) +
                                            0.42 * sin(phase * 2.756) * exp(-age * 8.0) +
                                            0.20 * sin(phase * 4.07) * exp(-age * 14.0)) * 0.58 * env
                                    }
                                    4 -> { // Crystal harp / celesta
                                        val attack = if (age < 0.004) age / 0.004 else 1.0
                                        val env = attack * exp(-age * voiceDecay[v])
                                        (sin(phase) +
                                            0.32 * sin(phase * 2.0) * exp(-age * 7.5) +
                                            0.11 * sin(phase * 3.0) * exp(-age * 11.0)) * env
                                    }
                                    5 -> { // Sparkling bell shimmer
                                        val attack = if (age < 0.003) age / 0.003 else 1.0
                                        val env = attack * exp(-age * voiceDecay[v])
                                        (sin(phase) +
                                            0.42 * sin(phase * 2.0) * exp(-age * 5.0) +
                                            0.18 * sin(phase * 4.0) * exp(-age * 12.0)) * env
                                    }
                                    6 -> { // Retro 8-bit chiptune pulse wave
                                        val env = exp(-age * voiceDecay[v])
                                        val sq = if (sin(phase) > 0.12) 0.72 else -0.72
                                        val tri = (2.0 / PI) * kotlin.math.asin(sin(phase))
                                        (sq * 0.65 + tri * 0.35) * 0.72 * env
                                    }
                                    7 -> { // Soft organic wooden kalimba tine
                                        val attack = if (age < 0.003) age / 0.003 else 1.0
                                        val env = attack * exp(-age * voiceDecay[v])
                                        (sin(phase) +
                                            0.22 * sin(phase * 2.98) * exp(-age * 14.0) +
                                            0.08 * sin(phase * 5.4) * exp(-age * 28.0)) * env
                                    }
                                    8 -> { // Glowing analog synthwave detuned saw
                                        val attack = if (age < 0.012) age / 0.012 else 1.0
                                        val env = attack * exp(-age * voiceDecay[v])
                                        val s1 = (phase % (2.0 * PI)) / PI - 1.0
                                        val s2 = ((phase * 1.007) % (2.0 * PI)) / PI - 1.0
                                        val warm = sin(phase) * 0.55 + (s1 + s2) * 0.18 * exp(-age * 2.5)
                                        warm * env
                                    }
                                    else -> { // Subtle tap
                                        val env = exp(-age * voiceDecay[v])
                                        sin(phase) * env
                                    }
                                }

                                dry += sample * voiceGain[v]
                                val instFreq = if (voiceKind[v] == 2) {
                                    baseFreq * (1.0 + 0.65 * exp(-age * 18.0))
                                } else {
                                    baseFreq
                                }
                                voicePhase[v] = phase + 2.0 * PI * instFreq * dt
                                voiceAge[v] = age + dt
                            }

                            // Reverb/echo wetness tailored lightly to active theme
                            val wetAmt = when (theme) {
                                SoundTheme.ARCADE -> 0.16f
                                SoundTheme.KALIMBA -> 0.36f
                                else -> 0.45f
                            }
                            val r1 = (delayIdx - tap1 + delaySize) % delaySize
                            val r2 = (delayIdx - tap2 + delaySize) % delaySize
                            val wetRaw = delayBuf[r1] * 0.42f + delayBuf[r2] * 0.28f
                            lpState += 0.25f * (wetRaw - lpState)
                            delayBuf[delayIdx] = ((dry * 0.55) + lpState * 0.42).toFloat()
                            delayIdx = (delayIdx + 1) % delaySize

                            val mixed = if (isMuted) 0.0 else tanh((dry + lpState * wetAmt) * 1.22)
                            pcm[i] = (mixed * 26000.0).toInt()
                                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                        }
                    }
                    track.write(pcm, 0, bufferSamples)
                }
            } finally {
                runCatching {
                    track.stop()
                    track.release()
                }
            }
        }.apply {
            name = "PrismBreakSoundMixer"
            priority = Thread.MAX_PRIORITY - 1
            isDaemon = true
            start()
        }
    }

    private fun triggerVoice(freq: Double, duration: Double, decay: Double, gain: Double, kind: Int) {
        synchronized(lock) {
            allocateVoiceLocked(freq, duration, decay, gain, kind)
        }
    }

    private fun scheduleNote(
        delaySec: Double,
        freq: Double,
        duration: Double,
        decay: Double,
        gain: Double,
        kind: Int
    ) {
        synchronized(lock) {
            if (pendingNotes.size < 48) {
                pendingNotes.add(PendingNote(delaySec, freq, duration, decay, gain, kind))
            }
        }
    }

    private fun allocateVoiceLocked(freq: Double, duration: Double, decay: Double, gain: Double, kind: Int) {
        var slot = -1
        var oldestAge = -1.0
        for (v in 0 until maxVoices) {
            if (!voiceActive[v]) {
                slot = v
                break
            }
            if (voiceAge[v] > oldestAge) {
                oldestAge = voiceAge[v]
                slot = v
            }
        }
        voiceFreq[slot] = freq
        voicePhase[slot] = 0.0
        voiceAge[slot] = 0.0
        voiceDuration[slot] = duration
        voiceDecay[slot] = decay
        voiceGain[slot] = gain
        voiceKind[slot] = kind
        voiceActive[slot] = true
    }

    private fun clearVoices() {
        synchronized(lock) {
            for (v in 0 until maxVoices) {
                voiceActive[v] = false
            }
            pendingNotes.clear()
            delayBuf.fill(0f)
            lpState = 0f
        }
    }
}
