package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.CreatorProfile
import com.example.data.model.FollowedCreator
import com.example.data.model.LikedSongRef
import com.example.data.model.Playlist
import com.example.data.model.Song
import com.example.data.model.SongVisibility
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class SonoraRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    private fun <T> Flow<T>.logAndRethrow(
        expectedUid: String,
        op: OperationType,
        path: String,
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }

    // --- Profile & Creator Sync ---
    suspend fun ensureUserProfiles(
        uid: String,
        displayName: String,
        email: String?,
    ): Result<Unit> {
        val userPath = "users/$uid"
        val creatorPath = "creators/$uid"
        return try {
            requireUserId()
            val cleanName = displayName.trim().ifBlank { "Sonora Creator" }.take(60)
            val handleBase = cleanName.lowercase().replace(Regex("[^a-z0-9]"), "_").trim('_').ifBlank { "creator" }
            val handle = "${handleBase.take(24)}_${uid.take(4).lowercase()}"
            val colors = listOf("#FF6B35", "#E84393", "#00D2B4", "#8B6BFF", "#FFB067")
            val avatarColor = colors[kotlin.math.abs(uid.hashCode()) % colors.size]

            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()
            if (!userSnap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "email" to email?.take(160),
                    "displayName" to cleanName,
                    "handle" to handle.take(40),
                    "bio" to "Creating AI music with Sonora Studio",
                    "avatarColor" to avatarColor,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                userRef.set(payload).await()
            }

            val creatorRef = db.collection("creators").document(uid)
            val creatorSnap = creatorRef.get().await()
            if (!creatorSnap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "handle" to handle.take(40),
                    "bio" to "Creating AI music with Sonora Studio",
                    "avatarColor" to avatarColor,
                    "songCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                creatorRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$userPath | $creatorPath")
            Result.failure(e)
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logAndRethrow(uid, OperationType.GET, path)
        )
    }

    suspend fun updateProfile(
        uid: String,
        displayName: String,
        handle: String,
        bio: String,
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            check(requireUserId() == uid) { "Cannot update another user's profile." }
            val cleanName = displayName.trim().ifBlank { "Sonora Creator" }.take(60)
            val cleanHandle = handle.trim().lowercase().replace(Regex("[^a-z0-9_]"), "").ifBlank { "creator" }.take(40)
            val cleanBio = bio.trim().take(300)

            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to cleanName,
                    "handle" to cleanHandle,
                    "bio" to cleanBio,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            db.collection("creators").document(uid).update(
                mapOf(
                    "displayName" to cleanName,
                    "handle" to cleanHandle,
                    "bio" to cleanBio,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Real-time Streams (Aligned strictly with firestore.rules) ---
    fun observeMySongs(uid: String): Flow<List<Song>> = flow {
        val path = "songs"
        emitAll(
            db.collection("songs")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Song::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observePublicSongs(uid: String): Flow<List<Song>> = flow {
        val path = "songs"
        emitAll(
            db.collection("songs")
                .whereEqualTo("visibility", SongVisibility.PUBLIC.name)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Song::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.likeCount * 10 + it.playCount }
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observeCreators(uid: String): Flow<List<CreatorProfile>> = flow {
        val path = "creators"
        emitAll(
            db.collection("creators")
                .whereGreaterThanOrEqualTo("songCount", 0L)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CreatorProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.songCount }
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observeLikedSongs(uid: String): Flow<List<LikedSongRef>> = flow {
        val path = "users/$uid/likedSongs"
        emitAll(
            db.collection("users").document(uid).collection("likedSongs")
                .snapshots()
                .map { snap ->
                    snap.toObjects(LikedSongRef::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observeFollowing(uid: String): Flow<List<FollowedCreator>> = flow {
        val path = "users/$uid/following"
        emitAll(
            db.collection("users").document(uid).collection("following")
                .snapshots()
                .map { snap ->
                    snap.toObjects(FollowedCreator::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observePlaylists(uid: String): Flow<List<Playlist>> = flow {
        val path = "users/$uid/playlists"
        emitAll(
            db.collection("users").document(uid).collection("playlists")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Playlist::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    // --- Song CRUD ---
    suspend fun createSong(song: Song): Result<String> {
        var docPath = "songs"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("songs").document()
            docPath = docRef.path

            val safeSections = song.sections.take(16).map { sec ->
                mapOf(
                    "name" to sec.name.trim().ifBlank { "Section" }.take(40),
                    "bars" to sec.bars.coerceIn(2L, 32L),
                    "energy" to sec.energy.coerceIn(10L, 100L),
                    "lyricsExcerpt" to sec.lyricsExcerpt.take(240),
                )
            }

            val payload = mapOf(
                "userId" to uid,
                "creatorName" to song.creatorName.trim().ifBlank { "Sonora Creator" }.take(60),
                "title" to song.title.trim().ifBlank { "Untitled Track" }.take(120),
                "prompt" to song.prompt.take(1000),
                "lyrics" to song.lyrics.take(8000),
                "style" to song.style.take(500),
                "excludeStyles" to song.excludeStyles.take(300),
                "genre" to song.genre.trim().ifBlank { "Pop" }.take(50),
                "mood" to song.mood.trim().ifBlank { "Upbeat" }.take(60),
                "vocalMode" to song.vocalModeEnum.name,
                "instrumental" to song.instrumental,
                "modelVersion" to song.modelVersion.ifBlank { "Sonora v4.5 Pro" }.take(40),
                "bpm" to song.bpm.coerceIn(40L, 240L),
                "musicalKey" to song.musicalKey.ifBlank { "C Major" }.take(24),
                "transpose" to song.transpose.coerceIn(-12L, 12L),
                "weirdness" to song.weirdness.coerceIn(0L, 100L),
                "styleInfluence" to song.styleInfluence.coerceIn(0L, 100L),
                "durationSeconds" to song.durationSeconds.coerceIn(15L, 600L),
                "coverKey" to song.coverKey.ifBlank { "synthwave" }.take(40),
                "visibility" to song.visibilityEnum.name,
                "playCount" to 0L,
                "likeCount" to 0L,
                "chordProgression" to song.chordProgression.take(32).map { it.take(16) },
                "sections" to safeSections,
                "melodyNotes" to song.melodyNotes.take(128).map { it.coerceIn(24L, 108L) },
                "bassLine" to song.bassLine.take(64).map { it.coerceIn(24L, 72L) },
                "drumPattern" to song.drumPattern.take(16).map { it.take(6) },
                "sourceAudioName" to song.sourceAudioName?.take(200),
                "remixedFromId" to song.remixedFromId?.take(128),
                "stemVocals" to song.stemVocals.coerceIn(0L, 100L),
                "stemDrums" to song.stemDrums.coerceIn(0L, 100L),
                "stemBass" to song.stemBass.coerceIn(0L, 100L),
                "stemChords" to song.stemChords.coerceIn(0L, 100L),
                "stemLead" to song.stemLead.coerceIn(0L, 100L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            docRef.set(payload).await()
            // Keep creator public songCount synced safely
            try {
                db.collection("creators").document(uid).update(
                    mapOf(
                        "songCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } catch (_: Exception) {
                // Non-fatal counter sync
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateSong(song: Song): Result<Unit> {
        val docPath = "songs/${song.id}"
        return try {
            val uid = requireUserId()
            require(song.id.isNotBlank()) { "Song ID must not be blank." }
            check(song.userId == uid) { "Only the creator can edit this song." }

            val safeSections = song.sections.take(16).map { sec ->
                mapOf(
                    "name" to sec.name.trim().ifBlank { "Section" }.take(40),
                    "bars" to sec.bars.coerceIn(2L, 32L),
                    "energy" to sec.energy.coerceIn(10L, 100L),
                    "lyricsExcerpt" to sec.lyricsExcerpt.take(240),
                )
            }

            val updates = mapOf(
                "title" to song.title.trim().ifBlank { "Untitled Track" }.take(120),
                "lyrics" to song.lyrics.take(8000),
                "style" to song.style.take(500),
                "genre" to song.genre.trim().ifBlank { "Pop" }.take(50),
                "mood" to song.mood.trim().ifBlank { "Upbeat" }.take(60),
                "bpm" to song.bpm.coerceIn(40L, 240L),
                "musicalKey" to song.musicalKey.ifBlank { "C Major" }.take(24),
                "transpose" to song.transpose.coerceIn(-12L, 12L),
                "durationSeconds" to song.durationSeconds.coerceIn(15L, 600L),
                "visibility" to song.visibilityEnum.name,
                "chordProgression" to song.chordProgression.take(32).map { it.take(16) },
                "sections" to safeSections,
                "melodyNotes" to song.melodyNotes.take(128).map { it.coerceIn(24L, 108L) },
                "bassLine" to song.bassLine.take(64).map { it.coerceIn(24L, 72L) },
                "drumPattern" to song.drumPattern.take(16).map { it.take(6) },
                "stemVocals" to song.stemVocals.coerceIn(0L, 100L),
                "stemDrums" to song.stemDrums.coerceIn(0L, 100L),
                "stemBass" to song.stemBass.coerceIn(0L, 100L),
                "stemChords" to song.stemChords.coerceIn(0L, 100L),
                "stemLead" to song.stemLead.coerceIn(0L, 100L),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("songs").document(song.id).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleVisibility(song: Song): Result<SongVisibility> {
        val next = if (song.visibilityEnum == SongVisibility.PUBLIC) SongVisibility.PRIVATE else SongVisibility.PUBLIC
        val docPath = "songs/${song.id}"
        return try {
            val uid = requireUserId()
            check(song.userId == uid) { "Only the creator can change visibility." }
            db.collection("songs").document(song.id).update(
                mapOf(
                    "visibility" to next.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(next)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSong(song: Song): Result<Unit> {
        val docPath = "songs/${song.id}"
        return try {
            val uid = requireUserId()
            check(song.userId == uid) { "Only the creator can delete this song." }
            db.collection("songs").document(song.id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Likes, Plays & Following ---
    suspend fun toggleLike(song: Song, currentlyLiked: Boolean): Result<Boolean> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val likeRef = db.collection("users").document(uid).collection("likedSongs").document(song.id)
        val songRef = db.collection("songs").document(song.id)
        return try {
            if (currentlyLiked) {
                likeRef.delete().await()
                if (song.likeCount > 0L) {
                    songRef.update(
                        mapOf(
                            "likeCount" to FieldValue.increment(-1L),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
                Result.success(false)
            } else {
                likeRef.set(
                    mapOf(
                        "songId" to song.id,
                        "title" to song.title.take(120),
                        "creatorName" to song.creatorName.take(60),
                        "genre" to song.genre.take(50),
                        "coverKey" to song.coverKey.take(40),
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                songRef.update(
                    mapOf(
                        "likeCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, likeRef.path)
            Result.failure(e)
        }
    }

    suspend fun incrementPlayCount(song: Song): Result<Unit> {
        val docPath = "songs/${song.id}"
        return try {
            requireUserId()
            db.collection("songs").document(song.id).update(
                mapOf(
                    "playCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleFollow(creator: CreatorProfile, currentlyFollowing: Boolean): Result<Boolean> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val ref = db.collection("users").document(uid).collection("following").document(creator.userId)
        return try {
            if (currentlyFollowing) {
                ref.delete().await()
                Result.success(false)
            } else {
                ref.set(
                    mapOf(
                        "creatorId" to creator.userId,
                        "displayName" to creator.displayName.take(60),
                        "handle" to creator.handle.take(40),
                        "avatarColor" to creator.avatarColor.take(16),
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    // --- Playlists ---
    suspend fun createPlaylist(name: String, description: String, coverKey: String): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val docRef = db.collection("users").document(uid).collection("playlists").document()
        return try {
            val cleanName = name.trim().ifBlank { "My Playlist" }.take(80)
            docRef.set(
                mapOf(
                    "name" to cleanName,
                    "description" to description.trim().take(240),
                    "songIds" to emptyList<String>(),
                    "coverKey" to coverKey.ifBlank { "lofi" }.take(40),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updatePlaylistSongs(playlist: Playlist, newSongIds: List<String>): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "users/$uid/playlists/${playlist.id}"
        return try {
            db.collection("users").document(uid).collection("playlists").document(playlist.id).update(
                mapOf(
                    "songIds" to newSongIds.distinct().take(100),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePlaylist(playlistId: String): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "users/$uid/playlists/$playlistId"
        return try {
            db.collection("users").document(uid).collection("playlists").document(playlistId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
