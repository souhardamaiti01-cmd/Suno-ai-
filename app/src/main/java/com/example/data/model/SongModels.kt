package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class VocalMode(val label: String) {
    AUTO("Auto"),
    FEMALE("Female"),
    MALE("Male"),
    DUET("Duet"),
    INSTRUMENTAL("Instrumental");

    companion object {
        fun fromRaw(raw: String?): VocalMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: AUTO
    }
}

enum class SongVisibility {
    PRIVATE,
    PUBLIC;

    companion object {
        fun fromRaw(raw: String?): SongVisibility =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PRIVATE
    }
}

enum class ModelTier(val label: String, val badge: String, val subtitle: String) {
    PRO("Sonora v4.5 Pro", "v4.5", "Richer structure, full lyrics & expressive melody"),
    FAST("Sonora v4 Fast", "v4", "Quick song drafts & instant beat sketches"),
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String? = null,
    val displayName: String = "",
    val handle: String = "",
    val bio: String = "",
    val avatarColor: String = "#FF6B35",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CreatorProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val handle: String = "",
    val bio: String = "",
    val avatarColor: String = "#FF6B35",
    val songCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SongSection(
    val name: String = "Verse 1",
    val bars: Long = 8L,
    val energy: Long = 65L,
    val lyricsExcerpt: String = "",
)

@Keep
@IgnoreExtraProperties
data class Song(
    @DocumentId val id: String = "",
    val userId: String = "",
    val creatorName: String = "",
    val title: String = "",
    val prompt: String = "",
    val lyrics: String = "",
    val style: String = "",
    val excludeStyles: String = "",
    val genre: String = "Pop",
    val mood: String = "Upbeat",
    val vocalMode: String = VocalMode.AUTO.name,
    val instrumental: Boolean = false,
    val modelVersion: String = ModelTier.PRO.label,
    val bpm: Long = 120L,
    val musicalKey: String = "C Major",
    val transpose: Long = 0L,
    val weirdness: Long = 45L,
    val styleInfluence: Long = 70L,
    val durationSeconds: Long = 150L,
    val coverKey: String = "synthwave",
    val visibility: String = SongVisibility.PRIVATE.name,
    val playCount: Long = 0L,
    val likeCount: Long = 0L,
    val chordProgression: List<String> = emptyList(),
    val sections: List<SongSection> = emptyList(),
    val melodyNotes: List<Long> = emptyList(),
    val bassLine: List<Long> = emptyList(),
    val drumPattern: List<String> = emptyList(),
    val sourceAudioName: String? = null,
    val remixedFromId: String? = null,
    val stemVocals: Long = 85L,
    val stemDrums: Long = 80L,
    val stemBass: Long = 75L,
    val stemChords: Long = 72L,
    val stemLead: Long = 75L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val vocalModeEnum: VocalMode get() = VocalMode.fromRaw(vocalMode)
    val visibilityEnum: SongVisibility get() = SongVisibility.fromRaw(visibility)
}

@Keep
@IgnoreExtraProperties
data class LikedSongRef(
    @DocumentId val id: String = "",
    val songId: String = "",
    val title: String = "",
    val creatorName: String = "",
    val genre: String = "",
    val coverKey: String = "synthwave",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FollowedCreator(
    @DocumentId val id: String = "",
    val creatorId: String = "",
    val displayName: String = "",
    val handle: String = "",
    val avatarColor: String = "#FF6B35",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Playlist(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val songIds: List<String> = emptyList(),
    val coverKey: String = "lofi",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class AudioSeedAnalysis(
    val label: String,
    val filePath: String? = null,
    val estimatedBpm: Int = 115,
    val estimatedRootNote: String = "C Major",
    val averageEnergy: Int = 60,
    val durationMs: Long = 0L,
    val waveformPeaks: List<Float> = emptyList(),
    val isUploadedFile: Boolean = false,
)

data class StudioMixerState(
    val vocalsVol: Float = 0.85f,
    val drumsVol: Float = 0.80f,
    val bassVol: Float = 0.75f,
    val chordsVol: Float = 0.72f,
    val leadVol: Float = 0.75f,
    val mutedStems: Set<String> = emptySet(),
    val soloedStems: Set<String> = emptySet(),
    val vocalGuideEnabled: Boolean = true,
) {
    fun effectiveGain(stem: String): Float {
        val base = when (stem) {
            "vocals" -> vocalsVol
            "drums" -> drumsVol
            "bass" -> bassVol
            "chords" -> chordsVol
            "lead" -> leadVol
            else -> 0.75f
        }
        if (mutedStems.contains(stem)) return 0f
        if (soloedStems.isNotEmpty() && !soloedStems.contains(stem)) return 0f
        return base.coerceIn(0f, 1f)
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiGenerationState {
    data object Idle : AiGenerationState
    data class Generating(val stageLabel: String, val streamingPreview: String = "") : AiGenerationState
    data class Error(val message: String) : AiGenerationState
}

val GENRE_PRESETS = listOf(
    "All", "Pop", "Lo-Fi", "Hip Hop", "Synthwave", "Rock",
    "Indie", "Jazz", "R&B", "EDM", "Acoustic", "Cinematic", "Country", "Bengali Pop"
)

val STYLE_TAG_PRESETS = listOf(
    "warm vocals", "airy synth", "punchy 808s", "reverb guitar",
    "lush strings", "euphoric chorus", "crisp hi-hats", "analog bass",
    "rainy vinyl", "fingerpicked acoustic", "dreamy falsetto", " anthemic drop",
    "retro brass", "soft piano", "driving drums", "late-night groove"
).map { it.trim() }

val MUSICAL_KEYS = listOf(
    "C Major", "A Minor", "G Major", "E Minor", "D Major", "B Minor",
    "F Major", "D Minor", "Bb Major", "G Minor", "Eb Major", "C Minor",
    "A Major", "F# Minor", "E Major", "C# Minor"
)

val INSPIRE_PROMPTS = listOf(
    "A nostalgic synthwave anthem about driving across a neon bridge at 2 AM",
    "Cozy rainy rooftop lo-fi beat with soft Rhodes chords and vinyl crackle",
    "A slow heartfelt acoustic country song about an old pickup truck finally retiring",
    "Upbeat indie-pop summer song about chasing golden hour waves with friends",
    "High-energy cinematic trap track blending orchestral brass and booming 808s",
    "Smooth R&B ballad about missing someone across different time zones",
    "Warm Bengali monsoon melody with gentle acoustic guitar and expressive vocals",
    "Funky disco-house groove made for a rooftop sunset party with brass stabs",
)
