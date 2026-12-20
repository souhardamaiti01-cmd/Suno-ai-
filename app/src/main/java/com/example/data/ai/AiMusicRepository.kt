package com.example.data.ai

import android.util.Log
import com.example.data.model.AudioSeedAnalysis
import com.example.data.model.ModelTier
import com.example.data.model.Song
import com.example.data.model.SongSection
import com.example.data.model.VocalMode
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiMusicRepo"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

class AiMusicRepository {

    private val songBlueprintSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Catchy original song title"),
            "genre" to Schema.string(description = "Primary musical genre"),
            "mood" to Schema.string(description = "Emotional mood in 1-2 words"),
            "styleDescription" to Schema.string(description = "Concise production style tags"),
            "bpm" to Schema.integer(description = "Tempo in BPM between 60 and 180"),
            "musicalKey" to Schema.string(description = "Key signature like A Minor or C Major"),
            "durationSeconds" to Schema.integer(description = "Duration in seconds between 90 and 240"),
            "coverKey" to Schema.enumeration(
                values = listOf("synthwave", "lofi", "indie", "neon", "crimson", "emerald"),
                description = "Visual artwork preset matching the mood"
            ),
            "lyrics" to Schema.string(description = "Full structured lyrics with [Verse 1], [Chorus], [Verse 2], [Bridge], [Outro] tags. Empty string if instrumental."),
            "chordProgression" to Schema.array(
                items = Schema.string(),
                description = "4 to 8 chord symbols like Am, F, C, G"
            ),
            "sections" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "Section name like Intro, Verse 1, Chorus, Bridge, Outro"),
                        "bars" to Schema.integer(description = "Number of bars between 4 and 16"),
                        "energy" to Schema.integer(description = "Energy intensity from 20 to 100"),
                        "lyricsExcerpt" to Schema.string(description = "Short 1-line lyric snippet or instrumental cue")
                    )
                ),
                description = "5 to 7 ordered song sections"
            ),
            "melodyNotes" to Schema.array(
                items = Schema.integer(),
                description = "16 to 32 MIDI note integers (55 to 84) forming a memorable musical melody"
            ),
            "bassLine" to Schema.array(
                items = Schema.integer(),
                description = "8 to 16 MIDI note integers (33 to 55) matching the chords"
            ),
            "drumPattern" to Schema.array(
                items = Schema.string(),
                description = "Exactly 16 step tokens using letters K (kick), S (snare), H (hi-hat), or - (rest), e.g. ['K','H','S','H',...]"
            ),
        )
    )

    private val sectionRewriteSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(),
            "bars" to Schema.integer(),
            "energy" to Schema.integer(),
            "lyricsExcerpt" to Schema.string(),
            "fullLyricsBlock" to Schema.string(description = "New rewritten lyrics for this section including tag header"),
            "chords" to Schema.array(items = Schema.string()),
        )
    )

    private fun songConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = songBlueprintSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private fun rewriteConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = sectionRewriteSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private fun textConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primarySongModel by lazy {
        Firebase.ai.generativeModel(PRIMARY_MODEL, generationConfig = songConfig(ThinkingLevel.LOW))
    }

    private val fallbackSongModel by lazy {
        Firebase.ai.generativeModel(FALLBACK_MODEL, generationConfig = songConfig(ThinkingLevel.MINIMAL))
    }

    private val primaryTextModel by lazy {
        Firebase.ai.generativeModel(PRIMARY_MODEL, generationConfig = textConfig(ThinkingLevel.LOW))
    }

    private val fallbackTextModel by lazy {
        Firebase.ai.generativeModel(FALLBACK_MODEL, generationConfig = textConfig(ThinkingLevel.MINIMAL))
    }

    private val primaryRewriteModel by lazy {
        Firebase.ai.generativeModel(PRIMARY_MODEL, generationConfig = rewriteConfig(ThinkingLevel.LOW))
    }

    private val fallbackRewriteModel by lazy {
        Firebase.ai.generativeModel(FALLBACK_MODEL, generationConfig = rewriteConfig(ThinkingLevel.MINIMAL))
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun inspirePrompt(currentGenre: String): Result<Pair<String, String>> = try {
        val prompt = """
            Generate ONE vivid, original AI song idea (1 sentence, under 24 words) and a matching 5-word style tag string.
            Genre focus: ${currentGenre.ifBlank { "any creative genre" }}.
            Respond strictly as two lines:
            PROMPT: <song idea>
            STYLE: <comma-separated style descriptors>
        """.trimIndent()
        val text = runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }
        val idea = text.lineSequence().firstOrNull { it.startsWith("PROMPT:", ignoreCase = true) }
            ?.substringAfter(":")?.trim().orEmpty().ifBlank { text.trim().take(140) }
        val style = text.lineSequence().firstOrNull { it.startsWith("STYLE:", ignoreCase = true) }
            ?.substringAfter(":")?.trim().orEmpty().ifBlank { "warm vocals, lush synth, tight groove" }
        Result.success(idea to style)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "inspirePrompt failed", e)
        Result.failure(e)
    }

    suspend fun generateLyricsStream(
        topic: String,
        style: String,
        mood: String,
        onChunk: (String) -> Unit,
    ): Result<String> = try {
        val prompt = """
            You are an award-winning songwriter. Write original, singable song lyrics based on this concept/source text (it may be a poem, notes, study guide, or story, in English, Bengali, or mixed language — match the language requested):
            "$topic"
            Style: ${style.ifBlank { "Modern Pop" }}
            Mood: ${mood.ifBlank { "Emotional & Memorable" }}
            Format strictly with section headers like [Verse 1], [Pre-Chorus], [Chorus], [Verse 2], [Bridge], [Outro]. Keep lines rhythmic and concise. Output ONLY the lyrics.
        """.trimIndent()
        val full = runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buf.append(delta)
                    onChunk(buf.toString())
                }
            }
            buf.toString().trim()
        }
        if (full.isBlank()) Result.failure(IllegalStateException("AI returned empty lyrics."))
        else Result.success(full)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "generateLyricsStream failed", e)
        Result.failure(e)
    }

    suspend fun composeSong(
        creatorUid: String,
        creatorName: String,
        prompt: String,
        customTitle: String,
        customLyrics: String,
        style: String,
        excludeStyles: String,
        genre: String,
        vocalMode: VocalMode,
        instrumental: Boolean,
        modelTier: ModelTier,
        bpmOverride: Int?,
        keyOverride: String?,
        weirdness: Int,
        styleInfluence: Int,
        audioSeed: AudioSeedAnalysis?,
        remixedFromId: String? = null,
        onStreaming: (String) -> Unit = {},
    ): Result<Song> = try {
        val primary = if (modelTier == ModelTier.FAST) fallbackSongModel else primarySongModel
        val audioSeedClause = audioSeed?.let {
            "Audio seed reference: '${it.label}', detected tempo ~${it.estimatedBpm} BPM, key center ${it.estimatedRootNote}, energy ${it.averageEnergy}/100. Align the composition groove with this seed!"
        }.orEmpty()
        val aiPrompt = """
            You are Sonora's flagship AI music composer. Compose a complete, playable original song blueprint.
            User idea / prompt: "${prompt.ifBlank { customTitle.ifBlank { "A captivating modern track" } }}"
            Preferred title (keep if provided): "${customTitle.ifBlank { "Create a memorable title" }}"
            Genre: ${genre.ifBlank { "Pop" }}
            Style tags: ${style.ifBlank { "modern, rich harmonies, crisp mix" }}
            Exclude styles: ${excludeStyles.ifBlank { "none" }}
            Vocal mode: ${if (instrumental) "INSTRUMENTAL" else vocalMode.name}
            Instrumental only: $instrumental
            Preferred BPM: ${bpmOverride ?: audioSeed?.estimatedBpm ?: "choose naturally for genre"}
            Preferred Key: ${keyOverride ?: audioSeed?.estimatedRootNote ?: "choose naturally for genre"}
            Weirdness (creativity 0-100): $weirdness
            Style Influence (0-100): $styleInfluence
            $audioSeedClause
            ${if (customLyrics.isNotBlank() && !instrumental) "USE THESE EXACT USER LYRICS (preserve them faithfully):\n$customLyrics" else if (instrumental) "Set lyrics to empty string ''." else "Write compelling, rhythmic, singable lyrics with [Verse 1], [Chorus], [Verse 2], [Bridge], [Outro]. Match the language of the prompt (supports English, Bengali, Hindi, etc.)."}
            Make sure melodyNotes are genuinely musical MIDI notes (55..84) following the musicalKey, bassLine contains 8..16 root MIDI notes (33..55), and drumPattern has EXACTLY 16 strings using K/S/H/- (e.g. KH, H, SH, H).
        """.trimIndent()

        val jsonStr = runWithFallback(primary, fallbackSongModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(aiPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buf.append(delta)
                    if (buf.length < 400) onStreaming("Arranging melody & lyrics...")
                    else if (buf.length < 1100) onStreaming("Synthesizing chords, bass & drums...")
                    else onStreaming("Mastering studio stems...")
                }
            }
            buf.toString()
        }

        if (jsonStr.isBlank()) {
            return Result.failure(IllegalStateException("AI composer returned an empty blueprint."))
        }

        val song = parseSongBlueprint(
            jsonString = jsonStr,
            creatorUid = creatorUid,
            creatorName = creatorName,
            prompt = prompt,
            customTitle = customTitle,
            customLyrics = customLyrics,
            style = style,
            excludeStyles = excludeStyles,
            instrumental = instrumental,
            vocalMode = vocalMode,
            modelTier = modelTier,
            weirdness = weirdness,
            styleInfluence = styleInfluence,
            audioSeed = audioSeed,
            remixedFromId = remixedFromId,
        )
        Result.success(song)
    } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "composeSong timed out", e)
        Result.failure(IllegalStateException("Generation timed out. Please try again."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "composeSong failed", e)
        Result.failure(e)
    }

    suspend fun extendSong(song: Song, direction: String): Result<Song> = try {
        val prompt = """
            Extend this existing song with a compelling new section (e.g., Bridge, Final Chorus, Guitar Solo, or Outro).
            Title: ${song.title} | Genre: ${song.genre} | BPM: ${song.bpm} | Key: ${song.musicalKey}
            Existing lyrics:
            ${song.lyrics.take(1500)}
            Extension direction: ${direction.ifBlank { "Add an emotional bridge and soaring final chorus" }}
            Return strictly JSON matching the schema with:
            - name: section name
            - bars: 8 or 12
            - energy: 40..100
            - lyricsExcerpt: 1 short hook line
            - fullLyricsBlock: section tag + new lyrics lines
            - chords: 4 chord symbols continuing the harmony
        """.trimIndent()

        val jsonStr = runWithFallback(primaryRewriteModel, fallbackRewriteModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { buf.append(it.text.orEmpty()) }
            buf.toString()
        }
        val obj = JSONObject(jsonStr)
        val newSec = SongSection(
            name = obj.optString("name", "Extended Chorus").take(40),
            bars = obj.optLong("bars", 8L).coerceIn(4L, 16L),
            energy = obj.optLong("energy", 85L).coerceIn(20L, 100L),
            lyricsExcerpt = obj.optString("lyricsExcerpt", "").take(240),
        )
        val lyricsBlock = obj.optString("fullLyricsBlock", "").trim()
        val updatedLyrics = if (song.instrumental || lyricsBlock.isBlank()) {
            song.lyrics
        } else {
            "${song.lyrics.trim()}\n\n$lyricsBlock".take(8000)
        }
        val newChords = mutableListOf<String>()
        obj.optJSONArray("chords")?.let { arr ->
            for (i in 0 until arr.length()) newChords.add(arr.getString(i))
        }
        val updatedChords = (song.chordProgression + newChords).take(32)
        val updated = song.copy(
            sections = (song.sections + newSec).take(16),
            lyrics = updatedLyrics,
            chordProgression = updatedChords.ifEmpty { song.chordProgression },
            durationSeconds = (song.durationSeconds + 28L).coerceAtMost(600L),
        )
        Result.success(updated)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "extendSong failed", e)
        Result.failure(e)
    }

    suspend fun rewriteSection(
        song: Song,
        sectionIndex: Int,
        instruction: String,
    ): Result<Song> = try {
        val target = song.sections.getOrNull(sectionIndex)
            ?: return Result.failure(IllegalArgumentException("Section not found"))
        val prompt = """
            Rewrite the "${target.name}" section of "${song.title}" (${song.genre}, ${song.mood}).
            Current excerpt: "${target.lyricsExcerpt}"
            User direction: ${instruction.ifBlank { "Make it catchier and more emotional" }}
            Return strictly JSON with name, bars, energy, lyricsExcerpt, fullLyricsBlock, and chords (4 chords).
        """.trimIndent()
        val jsonStr = runWithFallback(primaryRewriteModel, fallbackRewriteModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { buf.append(it.text.orEmpty()) }
            buf.toString()
        }
        val obj = JSONObject(jsonStr)
        val updatedSection = SongSection(
            name = obj.optString("name", target.name).take(40),
            bars = obj.optLong("bars", target.bars).coerceIn(4L, 16L),
            energy = obj.optLong("energy", target.energy).coerceIn(20L, 100L),
            lyricsExcerpt = obj.optString("lyricsExcerpt", target.lyricsExcerpt).take(240),
        )
        val updatedSections = song.sections.toMutableList().apply { set(sectionIndex, updatedSection) }
        val newBlock = obj.optString("fullLyricsBlock", "").trim()
        val updatedLyrics = if (newBlock.isNotBlank() && !song.instrumental) {
            "${song.lyrics.trim()}\n\n$newBlock".take(8000)
        } else song.lyrics
        Result.success(song.copy(sections = updatedSections, lyrics = updatedLyrics))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "rewriteSection failed", e)
        Result.failure(e)
    }

    private fun parseSongBlueprint(
        jsonString: String,
        creatorUid: String,
        creatorName: String,
        prompt: String,
        customTitle: String,
        customLyrics: String,
        style: String,
        excludeStyles: String,
        instrumental: Boolean,
        vocalMode: VocalMode,
        modelTier: ModelTier,
        weirdness: Int,
        styleInfluence: Int,
        audioSeed: AudioSeedAnalysis?,
        remixedFromId: String?,
    ): Song {
        val obj = JSONObject(jsonString)
        val title = customTitle.ifBlank { obj.optString("title", "Neon Echoes") }.take(120)
        val genre = obj.optString("genre", "Pop").ifBlank { "Pop" }.take(50)
        val mood = obj.optString("mood", "Dreamy").ifBlank { "Dreamy" }.take(60)
        val aiStyle = obj.optString("styleDescription", style).ifBlank { style }.take(500)
        val bpm = obj.optLong("bpm", 118L).coerceIn(60L, 180L)
        val musicalKey = obj.optString("musicalKey", "A Minor").ifBlank { "A Minor" }.take(24)
        val duration = obj.optLong("durationSeconds", 156L).coerceIn(60L, 360L)
        val coverKey = obj.optString("coverKey", "synthwave").ifBlank { "synthwave" }
        val lyrics = if (instrumental) "" else customLyrics.ifBlank { obj.optString("lyrics", "") }.take(8000)

        val chords = buildList {
            obj.optJSONArray("chordProgression")?.let { arr ->
                for (i in 0 until arr.length()) add(arr.getString(i))
            }
        }.ifEmpty { listOf("Am", "F", "C", "G") }.take(32)

        val sections = buildList {
            obj.optJSONArray("sections")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val s = arr.getJSONObject(i)
                    add(
                        SongSection(
                            name = s.optString("name", "Section ${i + 1}").take(40),
                            bars = s.optLong("bars", 8L).coerceIn(4L, 16L),
                            energy = s.optLong("energy", 65L).coerceIn(20L, 100L),
                            lyricsExcerpt = s.optString("lyricsExcerpt", "").take(240),
                        )
                    )
                }
            }
        }.ifEmpty {
            listOf(
                SongSection("Intro", 4, 40, "Atmospheric synth rise"),
                SongSection("Verse 1", 8, 60, lyrics.lines().firstOrNull { it.isNotBlank() && !it.startsWith("[") }.orEmpty()),
                SongSection("Chorus", 8, 90, "Full hook drops in"),
                SongSection("Verse 2", 8, 65, "Groove deepens"),
                SongSection("Bridge", 4, 55, "Stripped emotional moment"),
                SongSection("Outro", 4, 35, "Warm fading echo"),
            )
        }.take(16)

        val melody = buildList {
            obj.optJSONArray("melodyNotes")?.let { arr ->
                for (i in 0 until arr.length()) add(arr.getLong(i).coerceIn(48L, 88L))
            }
        }.ifEmpty { listOf(69L, 72L, 76L, 74L, 72L, 71L, 69L, 67L, 69L, 72L, 74L, 76L, 79L, 76L, 74L, 72L) }

        val bass = buildList {
            obj.optJSONArray("bassLine")?.let { arr ->
                for (i in 0 until arr.length()) add(arr.getLong(i).coerceIn(28L, 60L))
            }
        }.ifEmpty { listOf(45L, 45L, 41L, 41L, 48L, 48L, 43L, 43L) }

        val drums = buildList {
            obj.optJSONArray("drumPattern")?.let { arr ->
                for (i in 0 until arr.length()) add(arr.getString(i).take(6))
            }
        }.ifEmpty {
            listOf("KH", "H", "SH", "H", "KH", "H", "SH", "H", "KH", "H", "SH", "K", "KH", "H", "SH", "H")
        }.take(16)

        return Song(
            userId = creatorUid,
            creatorName = creatorName,
            title = title,
            prompt = prompt.take(1000),
            lyrics = lyrics,
            style = aiStyle,
            excludeStyles = excludeStyles.take(300),
            genre = genre,
            mood = mood,
            vocalMode = if (instrumental) VocalMode.INSTRUMENTAL.name else vocalMode.name,
            instrumental = instrumental,
            modelVersion = modelTier.label,
            bpm = bpm,
            musicalKey = musicalKey,
            transpose = 0L,
            weirdness = weirdness.toLong(),
            styleInfluence = styleInfluence.toLong(),
            durationSeconds = duration,
            coverKey = coverKey,
            visibility = "PRIVATE",
            playCount = 0L,
            likeCount = 0L,
            chordProgression = chords,
            sections = sections,
            melodyNotes = melody,
            bassLine = bass,
            drumPattern = drums,
            sourceAudioName = audioSeed?.label,
            remixedFromId = remixedFromId,
            stemVocals = if (instrumental) 0L else 85L,
            stemDrums = 82L,
            stemBass = 78L,
            stemChords = 74L,
            stemLead = 76L,
        )
    }
}
