package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.speech.tts.TextToSpeech
import com.example.data.model.Song
import com.example.data.model.StudioMixerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

data class PlaybackState(
    val song: Song? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val activeBeat: Int = 0,
    val activeLyricIndex: Int = 0,
    val activeSectionIndex: Int = 0,
    val isLooping: Boolean = true,
    val mixer: StudioMixerState = StudioMixerState(),
)

/**
 * Real-time multi-track PCM synthesizer engine using Android AudioTrack.
 * Plays Kick/Snare/Hi-Hat drums, warm analog Bass, lush Chord pads, Lead synth melody,
 * and optional synchronized TextToSpeech vocal guide, with live Stem Mute/Solo/Volume & Transpose.
 */
class SonoraSynthEngine(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var playJob: Job? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var lastSpokenLineIndex = -1

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private val sampleRate = 22050

    init {
        try {
            tts = TextToSpeech(appContext) { status ->
                ttsReady = status == TextToSpeech.SUCCESS
                tts?.language = Locale.US
            }
        } catch (_: Exception) {
            ttsReady = false
        }
    }

    fun playSong(song: Song, startPositionMs: Long = 0L) {
        val durMs = (song.durationSeconds.coerceAtLeast(30L) * 1000L)
        val initialMixer = StudioMixerState(
            vocalsVol = song.stemVocals / 100f,
            drumsVol = song.stemDrums / 100f,
            bassVol = song.stemBass / 100f,
            chordsVol = song.stemChords / 100f,
            leadVol = song.stemLead / 100f,
            vocalGuideEnabled = !song.instrumental,
        )
        _state.value = _state.value.copy(
            song = song,
            isPlaying = true,
            positionMs = startPositionMs.coerceIn(0L, durMs),
            durationMs = durMs,
            mixer = initialMixer,
        )
        lastSpokenLineIndex = -1
        startAudioLoop()
    }

    fun togglePlayPause() {
        val cur = _state.value
        val song = cur.song ?: return
        if (cur.isPlaying) {
            pause()
        } else {
            _state.value = cur.copy(isPlaying = true)
            if (playJob == null || playJob?.isActive != true) {
                startAudioLoop()
            }
        }
    }

    fun pause() {
        playJob?.cancel()
        playJob = null
        try {
            tts?.stop()
        } catch (_: Exception) {}
        _state.value = _state.value.copy(isPlaying = false)
    }

    fun seekTo(positionMs: Long) {
        val cur = _state.value
        val clamped = positionMs.coerceIn(0L, cur.durationMs.coerceAtLeast(1L))
        lastSpokenLineIndex = -1
        _state.value = cur.copy(positionMs = clamped)
    }

    fun updateMixer(transform: (StudioMixerState) -> StudioMixerState) {
        _state.value = _state.value.copy(mixer = transform(_state.value.mixer))
    }

    fun updateLiveSongParams(song: Song) {
        val cur = _state.value
        if (cur.song?.id == song.id) {
            _state.value = cur.copy(
                song = song,
                durationMs = song.durationSeconds.coerceAtLeast(30L) * 1000L,
            )
        }
    }

    fun toggleLoop() {
        _state.value = _state.value.copy(isLooping = !_state.value.isLooping)
    }

    private fun startAudioLoop() {
        playJob?.cancel()
        playJob = scope.launch {
            val bufferSize = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(4096)

            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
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
                    .setBufferSizeInBytes(bufferSize)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (_: Exception) {
                null
            }

            try {
                track?.play()
                var sampleCursor = (_state.value.positionMs * sampleRate) / 1000L
                val chunkSamples = 1024
                val pcm = ShortArray(chunkSamples)

                while (isActive && _state.value.isPlaying) {
                    val snapshot = _state.value
                    val song = snapshot.song ?: break
                    val bpm = song.bpm.coerceIn(50L, 200L).toDouble()
                    val stepDurationSec = 60.0 / bpm / 4.0 // 16th note
                    val stepSamples = (stepDurationSec * sampleRate).coerceAtLeast(800.0)
                    val transpose = song.transpose.toInt()
                    val mixer = snapshot.mixer

                    val drumsGain = mixer.effectiveGain("drums")
                    val bassGain = mixer.effectiveGain("bass")
                    val chordsGain = mixer.effectiveGain("chords")
                    val leadGain = mixer.effectiveGain("lead")
                    val vocalsGain = mixer.effectiveGain("vocals")

                    val melody = song.melodyNotes.ifEmpty { listOf(69L, 72L, 76L, 74L) }
                    val bass = song.bassLine.ifEmpty { listOf(45L, 41L, 48L, 43L) }
                    val drums = song.drumPattern.ifEmpty {
                        listOf("KH", "H", "SH", "H", "KH", "H", "SH", "H")
                    }
                    val chords = song.chordProgression.ifEmpty { listOf("Am", "F", "C", "G") }

                    val durMs = snapshot.durationMs.coerceAtLeast(1000L)
                    val currentPosMs = (sampleCursor * 1000L) / sampleRate

                    // Loop or end handling
                    if (currentPosMs >= durMs) {
                        if (snapshot.isLooping) {
                            sampleCursor = 0L
                            lastSpokenLineIndex = -1
                        } else {
                            _state.value = snapshot.copy(isPlaying = false, positionMs = 0L)
                            break
                        }
                    }

                    // Render PCM chunk
                    var seed = (sampleCursor and 0x7FFF).toInt() + 13
                    for (i in 0 until chunkSamples) {
                        val absSample = sampleCursor + i
                        val stepFloat = absSample / stepSamples
                        val stepIndex = stepFloat.toInt()
                        val stepPhase = (stepFloat - stepIndex) * stepDurationSec
                        val barIndex = stepIndex / 16
                        val beatInBar = stepIndex % 16

                        // 1. Drums synthesis
                        var drumSig = 0.0
                        if (drumsGain > 0.01f) {
                            val token = drums[beatInBar % drums.size].uppercase()
                            if (token.contains('K')) {
                                val kickFreq = 52.0 + 115.0 * exp(-stepPhase * 34.0)
                                drumSig += sin(2.0 * PI * kickFreq * stepPhase) * exp(-stepPhase * 12.0) * 0.95
                            }
                            if (token.contains('S')) {
                                seed = (seed * 1103515245 + 12345) and 0x7FFFFFFF
                                val noise = (seed.toDouble() / 0x3FFFFFFF.toDouble()) - 1.0
                                val body = sin(2.0 * PI * 185.0 * stepPhase) * exp(-stepPhase * 22.0)
                                drumSig += (noise * 0.55 + body * 0.45) * exp(-stepPhase * 16.0) * 0.65
                            }
                            if (token.contains('H')) {
                                seed = (seed * 1103515245 + 12345) and 0x7FFFFFFF
                                val noise = (seed.toDouble() / 0x3FFFFFFF.toDouble()) - 1.0
                                drumSig += noise * exp(-stepPhase * 42.0) * 0.25
                            }
                        }

                        // 2. Bass synthesis (warm sub + punchy 2nd harmonic)
                        var bassSig = 0.0
                        if (bassGain > 0.01f) {
                            val bassMidi = bass[(barIndex * 2 + beatInBar / 8) % bass.size].toInt() + transpose
                            val freq = midiToFreq(bassMidi)
                            val bassPhase = (absSample % (stepSamples * 4)) / sampleRate
                            val env = exp(-bassPhase * 2.8)
                            val t = absSample.toDouble() / sampleRate
                            bassSig = (sin(2.0 * PI * freq * t) * 0.75 + sin(2.0 * PI * freq * 2.0 * t) * 0.25) * env * 0.55
                        }

                        // 3. Chord pad synthesis (rich triad)
                        var chordSig = 0.0
                        if (chordsGain > 0.01f) {
                            val chordRootAndOffsets = parseChordMidi(chords[barIndex % chords.size])
                            val t = absSample.toDouble() / sampleRate
                            val barPhase = (absSample % (stepSamples * 16)) / (stepSamples * 16)
                            val padEnv = 0.55 + 0.45 * sin(PI * barPhase)
                            var sum = 0.0
                            for (m in chordRootAndOffsets) {
                                val f = midiToFreq(m + transpose)
                                sum += sin(2.0 * PI * f * t) + 0.2 * sin(2.0 * PI * f * 2.0 * t)
                            }
                            chordSig = (sum / chordRootAndOffsets.size) * padEnv * 0.34
                        }

                        // 4. Lead synth melody
                        var leadSig = 0.0
                        if (leadGain > 0.01f) {
                            val melMidi = melody[(stepIndex / 2) % melody.size].toInt() + transpose
                            val f = midiToFreq(melMidi)
                            val notePhase = (absSample % (stepSamples * 2)) / sampleRate
                            val env = (1.0 - exp(-notePhase * 80.0)) * exp(-notePhase * 5.2)
                            val t = absSample.toDouble() / sampleRate
                            leadSig = (sin(2.0 * PI * f * t) * 0.65 + sin(2.0 * PI * f * 2.0 * t) * 0.22 + sin(2.0 * PI * f * 3.0 * t) * 0.08) * env * 0.38
                        }

                        // Soft clip limiter
                        val mixed = drumSig * drumsGain + bassSig * bassGain + chordSig * chordsGain + leadSig * leadGain
                        val limited = (mixed / (1.0 + kotlin.math.abs(mixed) * 0.45)).coerceIn(-0.98, 0.98)
                        pcm[i] = (limited * Short.MAX_VALUE).toInt().toShort()
                    }

                    track?.write(pcm, 0, chunkSamples)
                    sampleCursor += chunkSamples

                    // Update UI telemetry + Karaoke lyric line + TTS vocal guide
                    val newPosMs = (sampleCursor * 1000L) / sampleRate
                    val activeBeat = ((sampleCursor / stepSamples).toInt()) % 16
                    val lyricLines = rememberLyricLines(song.lyrics)
                    val lyricIdx = if (lyricLines.isNotEmpty()) {
                        ((newPosMs.toFloat() / durMs.toFloat()) * lyricLines.size).toInt()
                            .coerceIn(0, lyricLines.lastIndex)
                    } else 0

                    val secIdx = if (song.sections.isNotEmpty()) {
                        val totalBars = song.sections.sumOf { it.bars }.coerceAtLeast(1L)
                        val progressBar = (newPosMs.toFloat() / durMs.toFloat()) * totalBars
                        var acc = 0L
                        var found = song.sections.lastIndex
                        for ((idx, s) in song.sections.withIndex()) {
                            acc += s.bars
                            if (progressBar <= acc) {
                                found = idx
                                break
                            }
                        }
                        found
                    } else 0

                    if (!song.instrumental && mixer.vocalGuideEnabled && vocalsGain > 0.1f && ttsReady && lyricLines.isNotEmpty()) {
                        if (lyricIdx != lastSpokenLineIndex) {
                            lastSpokenLineIndex = lyricIdx
                            val line = lyricLines[lyricIdx]
                            try {
                                tts?.setPitch(if (song.vocalMode == "MALE") 0.85f else 1.12f)
                                tts?.setSpeechRate((bpm / 125.0).toFloat().coerceIn(0.8f, 1.25f))
                                tts?.speak(line, TextToSpeech.QUEUE_FLUSH, null, "line_$lyricIdx")
                            } catch (_: Exception) {}
                        }
                    }

                    _state.value = snapshot.copy(
                        positionMs = newPosMs.coerceAtMost(durMs),
                        activeBeat = activeBeat,
                        activeLyricIndex = lyricIdx,
                        activeSectionIndex = secIdx,
                    )
                }
            } finally {
                try {
                    track?.stop()
                    track?.release()
                } catch (_: Exception) {}
            }
        }
    }

    /**
     * Synthesizes a multi-track mono 16-bit PCM array from the song's arrangement,
     * chord progression, melody, bass, drums, transpose, and live Studio mixer gains.
     */
    fun renderPcmSamples(
        song: Song,
        mixer: StudioMixerState,
        seconds: Int = 30,
        onProgress: (Float) -> Unit = {},
    ): ShortArray {
        val clampedSec = seconds.coerceIn(4, 90)
        val totalSamples = sampleRate * clampedSec
        val pcm = ShortArray(totalSamples)

        val bpm = song.bpm.coerceIn(50L, 200L).toDouble()
        val stepDurationSec = 60.0 / bpm / 4.0
        val stepSamples = (stepDurationSec * sampleRate).coerceAtLeast(800.0)
        val transpose = song.transpose.toInt()
        val melody = song.melodyNotes.ifEmpty { listOf(69L, 72L, 76L, 74L) }
        val bass = song.bassLine.ifEmpty { listOf(45L, 41L, 48L, 43L) }
        val drums = song.drumPattern.ifEmpty { listOf("KH", "H", "SH", "H", "KH", "H", "SH", "H") }
        val chords = song.chordProgression.ifEmpty { listOf("Am", "F", "C", "G") }

        val drumsGain = mixer.effectiveGain("drums")
        val bassGain = mixer.effectiveGain("bass")
        val chordsGain = mixer.effectiveGain("chords")
        val leadGain = mixer.effectiveGain("lead")

        val fadeInSamples = (sampleRate * 0.15).toInt().coerceAtLeast(1)
        val fadeOutSamples = (sampleRate * 0.8).toInt().coerceAtLeast(1)
        val progressStride = (totalSamples / 20).coerceAtLeast(1024)

        var seed = 42
        for (i in 0 until totalSamples) {
            val stepFloat = i / stepSamples
            val stepIndex = stepFloat.toInt()
            val stepPhase = (stepFloat - stepIndex) * stepDurationSec
            val barIndex = stepIndex / 16
            val beatInBar = stepIndex % 16
            val t = i.toDouble() / sampleRate

            // 1. Drums (Kick / Snare / Hi-Hat)
            var drumSig = 0.0
            if (drumsGain > 0.01f) {
                val token = drums[beatInBar % drums.size].uppercase()
                if (token.contains('K')) {
                    val kickFreq = 52.0 + 115.0 * exp(-stepPhase * 34.0)
                    drumSig += sin(2.0 * PI * kickFreq * stepPhase) * exp(-stepPhase * 12.0) * 0.95
                }
                if (token.contains('S')) {
                    seed = (seed * 1103515245 + 12345) and 0x7FFFFFFF
                    val noise = (seed.toDouble() / 0x3FFFFFFF.toDouble()) - 1.0
                    val body = sin(2.0 * PI * 185.0 * stepPhase) * exp(-stepPhase * 22.0)
                    drumSig += (noise * 0.55 + body * 0.45) * exp(-stepPhase * 16.0) * 0.65
                }
                if (token.contains('H')) {
                    seed = (seed * 1103515245 + 12345) and 0x7FFFFFFF
                    val noise = (seed.toDouble() / 0x3FFFFFFF.toDouble()) - 1.0
                    drumSig += noise * exp(-stepPhase * 42.0) * 0.25
                }
            }

            // 2. Bass (sub + warm 2nd harmonic)
            var bassSig = 0.0
            if (bassGain > 0.01f) {
                val bassMidi = bass[(barIndex * 2 + beatInBar / 8) % bass.size].toInt() + transpose
                val bf = midiToFreq(bassMidi)
                val bassPhase = (i % (stepSamples * 4)) / sampleRate
                val env = exp(-bassPhase * 2.8)
                bassSig = (sin(2.0 * PI * bf * t) * 0.75 + sin(2.0 * PI * bf * 2.0 * t) * 0.25) * env * 0.55
            }

            // 3. Chord pad (triad with gentle swell)
            var chordSig = 0.0
            if (chordsGain > 0.01f) {
                val chordNotes = parseChordMidi(chords[barIndex % chords.size])
                val barPhase = (i % (stepSamples * 16)) / (stepSamples * 16)
                val padEnv = 0.55 + 0.45 * sin(PI * barPhase)
                var sum = 0.0
                for (m in chordNotes) {
                    val f = midiToFreq(m + transpose)
                    sum += sin(2.0 * PI * f * t) + 0.2 * sin(2.0 * PI * f * 2.0 * t)
                }
                chordSig = (sum / chordNotes.size) * padEnv * 0.34
            }

            // 4. Lead synth melody
            var leadSig = 0.0
            if (leadGain > 0.01f) {
                val melMidi = melody[(stepIndex / 2) % melody.size].toInt() + transpose
                val f = midiToFreq(melMidi)
                val notePhase = (i % (stepSamples * 2)) / sampleRate
                val env = (1.0 - exp(-notePhase * 80.0)) * exp(-notePhase * 5.2)
                leadSig = (sin(2.0 * PI * f * t) * 0.65 + sin(2.0 * PI * f * 2.0 * t) * 0.22 + sin(2.0 * PI * f * 3.0 * t) * 0.08) * env * 0.38
            }

            // Smooth fade-in and fade-out
            val fadeIn = if (i < fadeInSamples) (i.toDouble() / fadeInSamples).coerceIn(0.0, 1.0) else 1.0
            val fadeOut = if (i > totalSamples - fadeOutSamples) {
                ((totalSamples - i).toDouble() / fadeOutSamples).coerceIn(0.0, 1.0)
            } else 1.0
            val envMaster = fadeIn * fadeOut

            val mixed = (drumSig * drumsGain + bassSig * bassGain + chordSig * chordsGain + leadSig * leadGain) * envMaster
            val limited = (mixed / (1.0 + kotlin.math.abs(mixed) * 0.45)).coerceIn(-0.98, 0.98)
            pcm[i] = (limited * Short.MAX_VALUE).toInt().toShort()

            if (i % progressStride == 0) {
                onProgress((i.toFloat() / totalSamples.toFloat()).coerceIn(0f, 1f))
            }
        }
        onProgress(1f)
        return pcm
    }

    /**
     * Renders a real high-quality WAV audio preview file from the song's
     * chords, melody, bass, drums, and Studio mixer state for sharing/export!
     */
    fun exportSongToWav(song: Song, mixer: StudioMixerState, seconds: Int = 12): File {
        val outDir = File(appContext.cacheDir, "exports").apply { mkdirs() }
        val safeName = song.title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "sonora_track" }
        val file = File(outDir, "${safeName}.wav")
        val pcm = renderPcmSamples(song, mixer, seconds)
        val pcmBytes = ByteArray(pcm.size * 2)
        val buf = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (s in pcm) buf.putShort(s)

        FileOutputStream(file).use { out ->
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            header.put("RIFF".toByteArray())
            header.putInt(36 + pcmBytes.size)
            header.put("WAVE".toByteArray())
            header.put("fmt ".toByteArray())
            header.putInt(16)
            header.putShort(1) // PCM
            header.putShort(1) // Mono
            header.putInt(sampleRate)
            header.putInt(sampleRate * 2)
            header.putShort(2)
            header.putShort(16)
            header.put("data".toByteArray())
            header.putInt(pcmBytes.size)
            out.write(header.array())
            out.write(pcmBytes)
        }
        return file
    }

    fun release() {
        pause()
        try {
            tts?.shutdown()
        } catch (_: Exception) {}
        scope.cancel()
    }

    private fun midiToFreq(midi: Int): Double = 440.0 * 2.0.pow((midi - 69) / 12.0)

    private fun parseChordMidi(symbol: String): List<Int> {
        val clean = symbol.trim()
        if (clean.isEmpty()) return listOf(57, 60, 64)
        val rootStr = when {
            clean.length >= 2 && (clean[1] == '#' || clean[1] == 'b') -> clean.substring(0, 2)
            else -> clean.substring(0, 1)
        }
        val base = when (rootStr) {
            "C" -> 48; "C#", "Db" -> 49; "D" -> 50; "D#", "Eb" -> 51
            "E" -> 52; "F" -> 53; "F#", "Gb" -> 54; "G" -> 55
            "G#", "Ab" -> 56; "A" -> 57; "A#", "Bb" -> 58; "B" -> 59
            else -> 57
        }
        val isMinor = clean.contains("m") && !clean.contains("maj")
        return if (isMinor) listOf(base, base + 3, base + 7)
        else listOf(base, base + 4, base + 7)
    }

    companion object {
        fun rememberLyricLines(lyrics: String): List<String> =
            lyrics.lines()
                .map { it.trim() }
                .filter { it.isNotBlank() && !it.startsWith("[") }
    }
}
