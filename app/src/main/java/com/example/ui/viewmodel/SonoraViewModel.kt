package com.example.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioExportManager
import com.example.audio.ExportDuration
import com.example.audio.ExportFormat
import com.example.audio.ExportUiState
import com.example.audio.PlaybackState
import com.example.audio.SonoraSynthEngine
import com.example.audio.VoiceRecorderManager
import com.example.data.ai.AiMusicRepository
import com.example.data.model.AiGenerationState
import com.example.data.model.AudioSeedAnalysis
import com.example.data.model.CreatorProfile
import com.example.data.model.FollowedCreator
import com.example.data.model.INSPIRE_PROMPTS
import com.example.data.model.LikedSongRef
import com.example.data.model.ModelTier
import com.example.data.model.Playlist
import com.example.data.model.Song
import com.example.data.model.SongVisibility
import com.example.data.model.StudioMixerState
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.VocalMode
import com.example.data.repository.SonoraRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "SonoraVM"
private const val STOP_TIMEOUT_MS = 5_000L

data class CreateDraftState(
    val customMode: Boolean = false,
    val prompt: String = "",
    val title: String = "",
    val lyrics: String = "",
    val style: String = "",
    val excludeStyles: String = "",
    val genre: String = "Pop",
    val vocalMode: VocalMode = VocalMode.AUTO,
    val instrumental: Boolean = false,
    val modelTier: ModelTier = ModelTier.PRO,
    val bpmOverride: Int? = null,
    val keyOverride: String? = null,
    val weirdness: Float = 45f,
    val styleInfluence: Float = 70f,
    val publishImmediately: Boolean = true,
    val audioSeed: AudioSeedAnalysis? = null,
    val remixedFromId: String? = null,
    val isWritingLyrics: Boolean = false,
)

data class PlayHistoryEntry(
    val song: Song,
    val playedAtMs: Long,
)

class SonoraViewModel(
    private val repository: SonoraRepository,
    private val aiRepository: AiMusicRepository,
    val synthEngine: SonoraSynthEngine,
    val recorderManager: VoiceRecorderManager,
    val currentUserId: String,
    private val initialDisplayName: String,
    private val initialEmail: String?,
) : ViewModel() {

    private fun <T> unwrapFirestoreErrors(fallbackMsg: String): kotlinx.coroutines.flow.Flow<T>.() -> kotlinx.coroutines.flow.Flow<UiState<T>> = {
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                val root = fsErr ?: error
                Log.w(TAG, fallbackMsg, root)
                emit(UiState.Error(root.message ?: fallbackMsg))
            }
    }

    val userProfile: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing profile", fsErr ?: error)
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val mySongsState: StateFlow<UiState<List<Song>>> = repository.observeMySongs(currentUserId)
        .map<List<Song>, UiState<List<Song>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(UiState.Error((fsErr ?: error).message ?: "Failed to load your songs"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val publicSongsState: StateFlow<UiState<List<Song>>> = repository.observePublicSongs(currentUserId)
        .map<List<Song>, UiState<List<Song>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(UiState.Error((fsErr ?: error).message ?: "Failed to load community feed"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val creatorsState: StateFlow<List<CreatorProfile>> = repository.observeCreators(currentUserId)
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val likedSongs: StateFlow<List<LikedSongRef>> = repository.observeLikedSongs(currentUserId)
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val following: StateFlow<List<FollowedCreator>> = repository.observeFollowing(currentUserId)
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val playlists: StateFlow<List<Playlist>> = repository.observePlaylists(currentUserId)
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val playbackState: StateFlow<PlaybackState> = synthEngine.state

    private val _createDraft = MutableStateFlow(CreateDraftState())
    val createDraft: StateFlow<CreateDraftState> = _createDraft.asStateFlow()

    private val _generationState = MutableStateFlow<AiGenerationState>(AiGenerationState.Idle)
    val generationState: StateFlow<AiGenerationState> = _generationState.asStateFlow()

    private val _studioSong = MutableStateFlow<Song?>(null)
    val studioSong: StateFlow<Song?> = _studioSong.asStateFlow()

    private val _studioBusy = MutableStateFlow(false)
    val studioBusy: StateFlow<Boolean> = _studioBusy.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _navigateTab = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val navigateTab: SharedFlow<String> = _navigateTab.asSharedFlow()

    private val _playHistory = MutableStateFlow<List<PlayHistoryEntry>>(emptyList())
    val playHistory: StateFlow<List<PlayHistoryEntry>> = _playHistory.asStateFlow()

    private val _exportState = MutableStateFlow<ExportUiState>(ExportUiState.Idle)
    val exportState: StateFlow<ExportUiState> = _exportState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfiles(
                uid = currentUserId,
                displayName = initialDisplayName,
                email = initialEmail,
            )
        }
    }

    fun updateDraft(transform: (CreateDraftState) -> CreateDraftState) {
        _createDraft.value = transform(_createDraft.value)
    }

    fun clearGenerationError() {
        _generationState.value = AiGenerationState.Idle
    }

    fun inspireMe() {
        val currentGenre = _createDraft.value.genre
        viewModelScope.launch {
            _messages.emit("Thinking of a fresh song idea...")
            val result = aiRepository.inspirePrompt(currentGenre)
            result.onSuccess { (prompt, style) ->
                _createDraft.value = _createDraft.value.copy(prompt = prompt, style = style)
            }.onFailure {
                val random = INSPIRE_PROMPTS.random()
                _createDraft.value = _createDraft.value.copy(prompt = random)
                _messages.emit("Loaded a curated starter prompt.")
            }
        }
    }

    fun generateAiLyrics(topicInput: String) {
        val draft = _createDraft.value
        val topic = topicInput.trim().ifBlank { draft.prompt }.ifBlank { draft.title }
        if (topic.isBlank()) {
            viewModelScope.launch { _messages.emit("Enter a topic, poem, or note for AI lyrics first.") }
            return
        }
        viewModelScope.launch {
            _createDraft.value = _createDraft.value.copy(isWritingLyrics = true)
            val result = aiRepository.generateLyricsStream(
                topic = topic,
                style = draft.style.ifBlank { draft.genre },
                mood = "Expressive",
                onChunk = { partial ->
                    _createDraft.value = _createDraft.value.copy(lyrics = partial)
                }
            )
            result.onSuccess { lyrics ->
                _createDraft.value = _createDraft.value.copy(lyrics = lyrics, isWritingLyrics = false)
                _messages.emit("AI lyrics ready! Edit or add section tags anytime.")
            }.onFailure { err ->
                _createDraft.value = _createDraft.value.copy(isWritingLyrics = false)
                _messages.emit(err.localizedMessage ?: "Couldn't generate lyrics right now.")
            }
        }
    }

    fun createSong() {
        val draft = _createDraft.value
        val hasInput = draft.prompt.isNotBlank() || draft.title.isNotBlank() ||
            draft.lyrics.isNotBlank() || draft.audioSeed != null
        if (!hasInput) {
            viewModelScope.launch { _messages.emit("Describe your song, paste lyrics, or record a hum first.") }
            return
        }

        viewModelScope.launch {
            _generationState.value = AiGenerationState.Generating("Writing song structure & melody...")
            val creatorName = userProfile.value?.displayName?.ifBlank { initialDisplayName } ?: initialDisplayName
            val composeResult = aiRepository.composeSong(
                creatorUid = currentUserId,
                creatorName = creatorName.ifBlank { "Sonora Creator" },
                prompt = draft.prompt,
                customTitle = draft.title,
                customLyrics = draft.lyrics,
                style = draft.style,
                excludeStyles = draft.excludeStyles,
                genre = draft.genre,
                vocalMode = draft.vocalMode,
                instrumental = draft.instrumental,
                modelTier = draft.modelTier,
                bpmOverride = draft.bpmOverride,
                keyOverride = draft.keyOverride,
                weirdness = draft.weirdness.toInt(),
                styleInfluence = draft.styleInfluence.toInt(),
                audioSeed = draft.audioSeed,
                remixedFromId = draft.remixedFromId,
                onStreaming = { stage ->
                    _generationState.value = AiGenerationState.Generating(stage)
                }
            )

            composeResult.onSuccess { generated ->
                val toSave = generated.copy(
                    visibility = if (draft.publishImmediately) SongVisibility.PUBLIC.name else SongVisibility.PRIVATE.name
                )
                _generationState.value = AiGenerationState.Generating("Saving to your cloud library...")
                val saveRes = repository.createSong(toSave)
                saveRes.onSuccess { newId ->
                    val savedSong = toSave.copy(id = newId)
                    _generationState.value = AiGenerationState.Idle
                    _createDraft.value = _createDraft.value.copy(
                        remixedFromId = null,
                        audioSeed = null,
                    )
                    playSong(savedSong)
                    _studioSong.value = savedSong
                    _messages.emit("\"${savedSong.title}\" is ready! Playing now.")
                }.onFailure { err ->
                    _generationState.value = AiGenerationState.Error(err.localizedMessage ?: "Failed to save song.")
                }
            }.onFailure { err ->
                _generationState.value = AiGenerationState.Error(err.localizedMessage ?: "AI song generation failed.")
            }
        }
    }

    fun startRemix(song: Song) {
        _createDraft.value = CreateDraftState(
            customMode = true,
            prompt = "Remix of \"${song.title}\" in a fresh bold arrangement",
            title = "${song.title} (Remix)",
            lyrics = song.lyrics,
            style = song.style,
            genre = song.genre,
            vocalMode = song.vocalModeEnum,
            instrumental = song.instrumental,
            bpmOverride = song.bpm.toInt(),
            keyOverride = song.musicalKey,
            remixedFromId = song.id,
        )
        viewModelScope.launch {
            _navigateTab.emit("create")
            _messages.emit("Loaded \"${song.title}\" into Create for Remixing.")
        }
    }

    fun openInStudio(song: Song) {
        _studioSong.value = song
        synthEngine.updateLiveSongParams(song)
        viewModelScope.launch {
            _navigateTab.emit("studio")
        }
    }

    fun updateStudioSongLocal(transform: (Song) -> Song) {
        val cur = _studioSong.value ?: return
        val updated = transform(cur)
        _studioSong.value = updated
        synthEngine.updateLiveSongParams(updated)
    }

    fun saveStudioChanges() {
        val song = _studioSong.value ?: return
        if (song.userId != currentUserId) {
            viewModelScope.launch { _messages.emit("Remix this track to save your own Studio version.") }
            return
        }
        viewModelScope.launch {
            _studioBusy.value = true
            val mixer = playbackState.value.mixer
            val merged = song.copy(
                stemVocals = (mixer.vocalsVol * 100).toLong().coerceIn(0L, 100L),
                stemDrums = (mixer.drumsVol * 100).toLong().coerceIn(0L, 100L),
                stemBass = (mixer.bassVol * 100).toLong().coerceIn(0L, 100L),
                stemChords = (mixer.chordsVol * 100).toLong().coerceIn(0L, 100L),
                stemLead = (mixer.leadVol * 100).toLong().coerceIn(0L, 100L),
            )
            repository.updateSong(merged)
                .onSuccess {
                    _studioSong.value = merged
                    _messages.emit("Studio changes saved to cloud.")
                }
                .onFailure { err ->
                    _messages.emit(err.localizedMessage ?: "Couldn't save changes.")
                }
            _studioBusy.value = false
        }
    }

    fun extendStudioSong(direction: String) {
        val song = _studioSong.value ?: return
        viewModelScope.launch {
            _studioBusy.value = true
            _messages.emit("AI is composing an extension section...")
            aiRepository.extendSong(song, direction)
                .onSuccess { extended ->
                    _studioSong.value = extended
                    synthEngine.updateLiveSongParams(extended)
                    if (extended.userId == currentUserId && extended.id.isNotBlank()) {
                        repository.updateSong(extended)
                    }
                    _messages.emit("Extended with \"${extended.sections.lastOrNull()?.name ?: "New Section"}\"!")
                }
                .onFailure { err ->
                    _messages.emit(err.localizedMessage ?: "Extension failed.")
                }
            _studioBusy.value = false
        }
    }

    fun rewriteStudioSection(sectionIndex: Int, instruction: String) {
        val song = _studioSong.value ?: return
        viewModelScope.launch {
            _studioBusy.value = true
            aiRepository.rewriteSection(song, sectionIndex, instruction)
                .onSuccess { updated ->
                    _studioSong.value = updated
                    if (updated.userId == currentUserId && updated.id.isNotBlank()) {
                        repository.updateSong(updated)
                    }
                    _messages.emit("Section updated with AI!")
                }
                .onFailure { err ->
                    _messages.emit(err.localizedMessage ?: "Couldn't rewrite section.")
                }
            _studioBusy.value = false
        }
    }

    fun updateMixer(transform: (StudioMixerState) -> StudioMixerState) {
        synthEngine.updateMixer(transform)
    }

    fun playSong(song: Song, startMs: Long = 0L) {
        synthEngine.playSong(song, startMs)
        recordPlayHistory(song)
        if (_studioSong.value == null) _studioSong.value = song
        if (song.id.isNotBlank() && (song.visibilityEnum == SongVisibility.PUBLIC || song.userId == currentUserId)) {
            viewModelScope.launch { repository.incrementPlayCount(song) }
        }
    }

    private fun recordPlayHistory(song: Song) {
        val key = song.id.ifBlank { song.title }
        val updated = buildList {
            add(PlayHistoryEntry(song = song, playedAtMs = System.currentTimeMillis()))
            _playHistory.value.forEach { existing ->
                val existingKey = existing.song.id.ifBlank { existing.song.title }
                if (existingKey != key) add(existing)
            }
        }.take(50)
        _playHistory.value = updated
    }

    fun clearPlayHistory() {
        _playHistory.value = emptyList()
        viewModelScope.launch { _messages.emit("Listening history cleared.") }
    }

    fun jumpToSection(song: Song, sectionIndex: Int) {
        val sections = song.sections
        if (sections.isEmpty()) return
        val totalBars = sections.sumOf { it.bars }.coerceAtLeast(1L)
        val barsBefore = sections.take(sectionIndex).sumOf { it.bars }
        val targetMs = ((barsBefore.toFloat() / totalBars.toFloat()) * song.durationSeconds * 1000L).toLong()
        if (playbackState.value.song?.id != song.id) {
            playSong(song, targetMs)
        } else {
            synthEngine.seekTo(targetMs)
        }
    }

    fun playNext(queue: List<Song>) {
        if (queue.isEmpty()) return
        val curId = playbackState.value.song?.id
        val idx = queue.indexOfFirst { it.id == curId }
        val next = if (idx >= 0) queue[(idx + 1) % queue.size] else queue.first()
        playSong(next)
    }

    fun playPrevious(queue: List<Song>) {
        if (queue.isEmpty()) return
        val curId = playbackState.value.song?.id
        val idx = queue.indexOfFirst { it.id == curId }
        val prev = if (idx > 0) queue[idx - 1] else queue.last()
        playSong(prev)
    }

    fun toggleLike(song: Song) {
        val liked = likedSongs.value.any { it.songId == song.id }
        viewModelScope.launch {
            repository.toggleLike(song, liked)
                .onFailure { err ->
                    _messages.emit(err.localizedMessage ?: "Couldn't update like.")
                }
        }
    }

    fun toggleVisibility(song: Song) {
        viewModelScope.launch {
            repository.toggleVisibility(song)
                .onSuccess { next ->
                    if (_studioSong.value?.id == song.id) {
                        _studioSong.value = _studioSong.value?.copy(visibility = next.name)
                    }
                    _messages.emit(
                        if (next == SongVisibility.PUBLIC) "Published to Explore community!"
                        else "Moved back to Private drafts."
                    )
                }
                .onFailure { err ->
                    _messages.emit(err.localizedMessage ?: "Couldn't update visibility.")
                }
        }
    }

    fun deleteSong(song: Song) {
        viewModelScope.launch {
            repository.deleteSong(song)
                .onSuccess {
                    if (playbackState.value.song?.id == song.id) synthEngine.pause()
                    if (_studioSong.value?.id == song.id) _studioSong.value = null
                    _messages.emit("Deleted \"${song.title}\".")
                }
                .onFailure { err ->
                    _messages.emit(err.localizedMessage ?: "Couldn't delete song.")
                }
        }
    }

    fun toggleFollow(creator: CreatorProfile) {
        val isFollowing = following.value.any { it.creatorId == creator.userId }
        viewModelScope.launch {
            repository.toggleFollow(creator, isFollowing)
                .onSuccess { nowFollowing ->
                    _messages.emit(
                        if (nowFollowing) "Following ${creator.displayName}"
                        else "Unfollowed ${creator.displayName}"
                    )
                }
                .onFailure { err ->
                    _messages.emit(err.localizedMessage ?: "Couldn't update follow state.")
                }
        }
    }

    fun createPlaylist(name: String, description: String, coverKey: String = "lofi") {
        viewModelScope.launch {
            repository.createPlaylist(name, description, coverKey)
                .onSuccess { _messages.emit("Created playlist \"$name\".") }
                .onFailure { err -> _messages.emit(err.localizedMessage ?: "Couldn't create playlist.") }
        }
    }

    fun addSongToPlaylist(playlist: Playlist, songId: String) {
        if (playlist.songIds.contains(songId)) {
            viewModelScope.launch { _messages.emit("Already in ${playlist.name}.") }
            return
        }
        viewModelScope.launch {
            repository.updatePlaylistSongs(playlist, playlist.songIds + songId)
                .onSuccess { _messages.emit("Added to ${playlist.name}!") }
                .onFailure { err -> _messages.emit(err.localizedMessage ?: "Couldn't update playlist.") }
        }
    }

    fun removeSongFromPlaylist(playlist: Playlist, songId: String) {
        viewModelScope.launch {
            repository.updatePlaylistSongs(playlist, playlist.songIds - songId)
                .onFailure { err -> _messages.emit(err.localizedMessage ?: "Couldn't remove track.") }
        }
    }

    fun deletePlaylist(playlistId: String) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
                .onSuccess { _messages.emit("Playlist deleted.") }
                .onFailure { err -> _messages.emit(err.localizedMessage ?: "Couldn't delete playlist.") }
        }
    }

    fun updateProfile(displayName: String, handle: String, bio: String) {
        viewModelScope.launch {
            repository.updateProfile(currentUserId, displayName, handle, bio)
                .onSuccess { _messages.emit("Profile saved!") }
                .onFailure { err -> _messages.emit(err.localizedMessage ?: "Couldn't save profile.") }
        }
    }

    fun inspectAudioUpload(uri: Uri) {
        val analysis = recorderManager.inspectUploadedAudio(uri)
        _createDraft.value = _createDraft.value.copy(
            audioSeed = analysis,
            bpmOverride = analysis.estimatedBpm,
            keyOverride = analysis.estimatedRootNote,
        )
        viewModelScope.launch {
            _messages.emit("Analyzed ${analysis.label} • ~${analysis.estimatedBpm} BPM (${analysis.estimatedRootNote})")
        }
    }

    fun finishMicRecording(label: String = "Hum / Voice Seed") {
        val analysis = recorderManager.stopAndAnalyze(label)
        _createDraft.value = _createDraft.value.copy(
            audioSeed = analysis,
            bpmOverride = analysis.estimatedBpm,
            keyOverride = analysis.estimatedRootNote,
        )
        viewModelScope.launch {
            _messages.emit("Captured ${analysis.label} • ~${analysis.estimatedBpm} BPM (${analysis.estimatedRootNote})")
        }
    }

    fun shareSongSheet(context: Context, song: Song) {
        val text = buildString {
            appendLine("🎵 ${song.title} — by ${song.creatorName}")
            appendLine("Genre: ${song.genre} • ${song.bpm} BPM • ${song.musicalKey}")
            if (song.chordProgression.isNotEmpty()) {
                appendLine("Chords: ${song.chordProgression.joinToString(" - ")}")
            }
            if (song.lyrics.isNotBlank()) {
                appendLine()
                appendLine(song.lyrics)
            }
            appendLine()
            appendLine("Created with Sonora AI Music Studio")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, song.title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Share ${song.title}"))
    }

    fun resetExportState() {
        _exportState.value = ExportUiState.Idle
    }

    fun prepareExport(context: Context, song: Song, format: ExportFormat, duration: ExportDuration) {
        viewModelScope.launch {
            _exportState.value = ExportUiState.Exporting(0.05f, "Preparing audio render...")
            try {
                val file = AudioExportManager.exportSong(
                    context = context,
                    synthEngine = synthEngine,
                    song = song,
                    mixer = playbackState.value.mixer,
                    format = format,
                    duration = duration,
                    onProgress = { progress, status ->
                        _exportState.value = ExportUiState.Exporting(progress, status)
                    },
                )
                val actualFormat = if (file.extension.equals("wav", ignoreCase = true)) ExportFormat.WAV else format
                _exportState.value = ExportUiState.Ready(
                    file = file,
                    format = actualFormat,
                    durationSeconds = duration.seconds,
                )
                val fallbackNote = if (format == ExportFormat.M4A && actualFormat == ExportFormat.WAV) {
                    " (WAV fallback)"
                } else ""
                _messages.emit("Ready to share: ${file.name} (${AudioExportManager.formatBytes(file.length())})$fallbackNote")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Audio export failed."
                _exportState.value = ExportUiState.Error(msg)
                _messages.emit(msg)
            }
        }
    }

    fun downloadExportToMusic(context: Context, song: Song, format: ExportFormat, duration: ExportDuration) {
        viewModelScope.launch {
            try {
                val currentReady = _exportState.value as? ExportUiState.Ready
                val fileToSave = if (currentReady != null &&
                    currentReady.file.exists() &&
                    currentReady.format == format &&
                    currentReady.durationSeconds == duration.seconds
                ) {
                    currentReady.file
                } else {
                    _exportState.value = ExportUiState.Exporting(0.05f, "Rendering ${format.label} for download...")
                    AudioExportManager.exportSong(
                        context = context,
                        synthEngine = synthEngine,
                        song = song,
                        mixer = playbackState.value.mixer,
                        format = format,
                        duration = duration,
                        onProgress = { progress, status ->
                            _exportState.value = ExportUiState.Exporting(progress, status)
                        },
                    )
                }

                val actualFormat = if (fileToSave.extension.equals("wav", ignoreCase = true)) ExportFormat.WAV else format
                val savedPath = AudioExportManager.saveToDeviceMusic(
                    context = context,
                    sourceFile = fileToSave,
                    songTitle = song.title,
                    format = actualFormat,
                )
                _exportState.value = ExportUiState.Ready(
                    file = fileToSave,
                    format = actualFormat,
                    durationSeconds = duration.seconds,
                    savedToDevicePath = savedPath,
                )
                _messages.emit("Downloaded ${actualFormat.extension.uppercase()} to $savedPath")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Couldn't save audio file."
                _exportState.value = ExportUiState.Error(msg)
                _messages.emit(msg)
            }
        }
    }

    fun copyTrackLink(context: Context, song: Song) {
        try {
            AudioExportManager.copyTrackLink(context, song)
            viewModelScope.launch { _messages.emit("Track link copied to clipboard!") }
        } catch (e: Exception) {
            viewModelScope.launch { _messages.emit(e.localizedMessage ?: "Couldn't copy link.") }
        }
    }

    fun shareAudioFile(context: Context, song: Song, targetPackage: String? = null) {
        val ready = _exportState.value as? ExportUiState.Ready
        if (ready == null || !ready.file.exists()) {
            viewModelScope.launch { _messages.emit("Render the audio file first to share it.") }
            return
        }
        try {
            AudioExportManager.shareAudioFile(context, ready.file, song, targetPackage)
        } catch (e: Exception) {
            viewModelScope.launch { _messages.emit(e.localizedMessage ?: "Couldn't share audio file.") }
        }
    }

    fun shareTextToPlatform(context: Context, song: Song, includeLyrics: Boolean, targetPackage: String? = null) {
        try {
            AudioExportManager.shareTextToPlatform(context, song, includeLyrics, targetPackage)
        } catch (e: Exception) {
            viewModelScope.launch { _messages.emit(e.localizedMessage ?: "Couldn't open share sheet.") }
        }
    }

    fun exportSongWav(song: Song) {
        viewModelScope.launch {
            _messages.emit("Rendering WAV audio preview...")
            try {
                val file = withContext(Dispatchers.IO) {
                    synthEngine.exportSongToWav(song, playbackState.value.mixer, seconds = 12)
                }
                _messages.emit("Exported WAV (${file.length() / 1024} KB): ${file.name}")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _messages.emit(e.localizedMessage ?: "Audio export failed.")
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        synthEngine.release()
    }
}
