package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.audio.SonoraSynthEngine
import com.example.audio.VoiceRecorderManager
import com.example.data.ai.AiMusicRepository
import com.example.data.firebase.authStateFlow
import com.example.data.firebase.signOutFromSonora
import com.example.data.model.Song
import com.example.data.model.SongVisibility
import com.example.data.model.UiState
import com.example.data.repository.SonoraRepository
import com.example.ui.components.AddToPlaylistDialog
import com.example.ui.components.CreatePlaylistDialog
import com.example.ui.components.ExportShareBottomSheet
import com.example.ui.components.FloatingMiniPlayer
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CreateScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.NowPlayingSheet
import com.example.ui.screens.ProfileDialog
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SunsetCoral
import com.example.ui.viewmodel.SonoraViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val SONORA_TABS = listOf(
    NavTab("explore", "Explore", Icons.Rounded.Explore, Icons.Outlined.Explore),
    NavTab("create", "Create", Icons.Rounded.AddCircle, Icons.Outlined.AddCircleOutline),
    NavTab("studio", "Studio", Icons.Rounded.Tune, Icons.Outlined.Tune),
    NavTab("library", "Library", Icons.Rounded.LibraryMusic, Icons.Outlined.LibraryMusic),
)

@Composable
fun SonoraApp(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedSonoraShell(
                currentUserId = uid,
                displayName = user.displayName ?: "Sonora Creator",
                email = user.email,
            )
        }
    }
}

@Composable
private fun AuthenticatedSonoraShell(
    currentUserId: String,
    displayName: String,
    email: String?,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val vm: SonoraViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                SonoraViewModel(
                    repository = SonoraRepository(db),
                    aiRepository = AiMusicRepository(),
                    synthEngine = SonoraSynthEngine(app),
                    recorderManager = VoiceRecorderManager(app),
                    currentUserId = currentUserId,
                    initialDisplayName = displayName,
                    initialEmail = email,
                )
            }
        }
    )

    val profile by vm.userProfile.collectAsStateWithLifecycle()
    val mySongsState by vm.mySongsState.collectAsStateWithLifecycle()
    val publicSongsState by vm.publicSongsState.collectAsStateWithLifecycle()
    val creators by vm.creatorsState.collectAsStateWithLifecycle()
    val likedSongs by vm.likedSongs.collectAsStateWithLifecycle()
    val following by vm.following.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val playback by vm.playbackState.collectAsStateWithLifecycle()
    val draft by vm.createDraft.collectAsStateWithLifecycle()
    val genState by vm.generationState.collectAsStateWithLifecycle()
    val studioSong by vm.studioSong.collectAsStateWithLifecycle()
    val studioBusy by vm.studioBusy.collectAsStateWithLifecycle()
    val isRecording by vm.recorderManager.isRecording.collectAsStateWithLifecycle()
    val recordingPeaks by vm.recorderManager.waveformPeaks.collectAsStateWithLifecycle()
    val recordingElapsedMs by vm.recorderManager.elapsedMs.collectAsStateWithLifecycle()
    val playHistory by vm.playHistory.collectAsStateWithLifecycle()
    val exportState by vm.exportState.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf("explore") }
    var showNowPlaying by remember { mutableStateOf(false) }
    var showProfile by remember { mutableStateOf(false) }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var playlistTargetSong by remember { mutableStateOf<Song?>(null) }
    var exportTargetSong by remember { mutableStateOf<Song?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(vm) {
        vm.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }
    LaunchedEffect(vm) {
        vm.navigateTab.collect { tab ->
            currentTab = tab
        }
    }

    // Back handling for overlays & secondary tabs
    BackHandler(enabled = showNowPlaying) { showNowPlaying = false }
    BackHandler(enabled = !showNowPlaying && currentTab != "explore") { currentTab = "explore" }

    val mySongs = (mySongsState as? UiState.Success)?.data.orEmpty()
    val publicSongs = (publicSongsState as? UiState.Success)?.data.orEmpty()
    val queue = remember(mySongs, publicSongs) { (mySongs + publicSongs).distinctBy { it.id } }
    val likedIds = remember(likedSongs) { likedSongs.map { it.songId }.toSet() }
    val followingIds = remember(following) { following.map { it.creatorId }.toSet() }
    val progress = if (playback.durationMs > 0L) {
        (playback.positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBackground),
    ) {
        val isWide = maxWidth >= 700.dp

        Scaffold(
            containerColor = ObsidianBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!isWide) {
                    Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
                        val activeSong = playback.song
                        AnimatedVisibility(visible = activeSong != null) {
                            if (activeSong != null) {
                                FloatingMiniPlayer(
                                    song = activeSong,
                                    isPlaying = playback.isPlaying,
                                    progress = progress,
                                    onExpand = { showNowPlaying = true },
                                    onPlayPause = { vm.synthEngine.togglePlayPause() },
                                    onNext = { vm.playNext(queue) },
                                )
                            }
                        }
                        NavigationBar(containerColor = ObsidianSurface) {
                            SONORA_TABS.forEach { tab ->
                                val selected = currentTab == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab.route },
                                    icon = {
                                        Icon(
                                            if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label,
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = SunsetCoral,
                                        selectedTextColor = SunsetCoral,
                                        indicatorColor = SunsetCoral.copy(alpha = 0.16f),
                                    ),
                                    modifier = Modifier.testTag("nav_${tab.route}"),
                                )
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (isWide) {
                    NavigationRail(
                        containerColor = ObsidianSurface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        SONORA_TABS.forEach { tab ->
                            val selected = currentTab == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab.route },
                                icon = {
                                    Icon(
                                        if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = SunsetCoral,
                                    selectedTextColor = SunsetCoral,
                                    indicatorColor = SunsetCoral.copy(alpha = 0.16f),
                                ),
                                modifier = Modifier.testTag("rail_${tab.route}"),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (currentTab) {
                        "explore" -> ExploreScreen(
                            publicSongsState = publicSongsState,
                            mySongs = mySongs,
                            creators = creators,
                            likedSongIds = likedIds,
                            followingIds = followingIds,
                            currentUserId = currentUserId,
                            currentSongId = playback.song?.id,
                            isPlaying = playback.isPlaying,
                            onPlaySong = { vm.playSong(it) },
                            onLikeSong = { vm.toggleLike(it) },
                            onStudioClick = { vm.openInStudio(it) },
                            onRemixClick = { vm.startRemix(it) },
                            onAddToPlaylistClick = { playlistTargetSong = it },
                            onShareClick = { vm.shareSongSheet(context, it) },
                            onExportClick = { song ->
                                vm.resetExportState()
                                exportTargetSong = song
                            },
                            onFollowCreator = { vm.toggleFollow(it) },
                            onNavigateCreate = { currentTab = "create" },
                            onOpenProfile = { showProfile = true },
                            userInitial = (profile?.displayName ?: displayName).take(1),
                        )
                        "create" -> CreateScreen(
                            draft = draft,
                            generationState = genState,
                            recorderManager = vm.recorderManager,
                            isRecording = isRecording,
                            recordingPeaks = recordingPeaks,
                            recordingElapsedMs = recordingElapsedMs,
                            onUpdateDraft = { vm.updateDraft(it) },
                            onInspireMe = { vm.inspireMe() },
                            onGenerateLyrics = { vm.generateAiLyrics(it) },
                            onCreateSong = { vm.createSong() },
                            onClearError = { vm.clearGenerationError() },
                            onStartRecording = {
                                vm.recorderManager.startRecording { _ -> }
                            },
                            onStopRecording = { vm.finishMicRecording() },
                            onUploadAudio = { uri -> vm.inspectAudioUpload(uri) },
                        )
                        "studio" -> StudioScreen(
                            studioSong = studioSong,
                            mySongs = mySongs,
                            currentUserId = currentUserId,
                            playback = playback,
                            studioBusy = studioBusy,
                            isRecordingOverdub = isRecording,
                            onSelectSong = { vm.openInStudio(it) },
                            onPlayPause = { song ->
                                if (playback.song?.id == song.id) vm.synthEngine.togglePlayPause()
                                else vm.playSong(song)
                            },
                            onJumpToSection = { song, idx -> vm.jumpToSection(song, idx) },
                            onUpdateSongLocal = { vm.updateStudioSongLocal(it) },
                            onUpdateMixer = { vm.updateMixer(it) },
                            onSaveChanges = { vm.saveStudioChanges() },
                            onExtendSong = { vm.extendStudioSong(it) },
                            onRewriteSection = { idx, inst -> vm.rewriteStudioSection(idx, inst) },
                            onRemixSong = { vm.startRemix(it) },
                            onExportWav = { song ->
                                vm.resetExportState()
                                exportTargetSong = song
                            },
                            onStartOverdub = { vm.recorderManager.startRecording { _ -> } },
                            onStopOverdub = { vm.finishMicRecording("Studio Vocal Overdub") },
                            onNavigateCreate = { currentTab = "create" },
                        )
                        "library" -> LibraryScreen(
                            mySongsState = mySongsState,
                            publicSongs = publicSongs,
                            playHistory = playHistory,
                            likedSongs = likedSongs,
                            playlists = playlists,
                            following = following,
                            currentUserId = currentUserId,
                            currentSongId = playback.song?.id,
                            isPlaying = playback.isPlaying,
                            onPlaySong = { vm.playSong(it) },
                            onLikeSong = { vm.toggleLike(it) },
                            onStudioClick = { vm.openInStudio(it) },
                            onRemixClick = { vm.startRemix(it) },
                            onAddToPlaylistClick = { playlistTargetSong = it },
                            onShareClick = { vm.shareSongSheet(context, it) },
                            onExportSong = { song ->
                                vm.resetExportState()
                                exportTargetSong = song
                            },
                            onToggleVisibility = { vm.toggleVisibility(it) },
                            onDeleteSong = { vm.deleteSong(it) },
                            onClearHistory = { vm.clearPlayHistory() },
                            onCreatePlaylistClick = { showCreatePlaylist = true },
                            onDeletePlaylist = { vm.deletePlaylist(it) },
                            onNavigateCreate = { currentTab = "create" },
                        )
                    }

                    // Wide-screen mini-player floating bottom right/center
                    if (isWide && playback.song != null) {
                        FloatingMiniPlayer(
                            song = playback.song!!,
                            isPlaying = playback.isPlaying,
                            progress = progress,
                            onExpand = { showNowPlaying = true },
                            onPlayPause = { vm.synthEngine.togglePlayPause() },
                            onNext = { vm.playNext(queue) },
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
            }
        }

        // Full-Screen Now Playing Sheet
        AnimatedVisibility(
            visible = showNowPlaying && playback.song != null,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
        ) {
            NowPlayingSheet(
                playback = playback,
                isLiked = playback.song?.let { likedIds.contains(it.id) } ?: false,
                onDismiss = { showNowPlaying = false },
                onPlayPause = { vm.synthEngine.togglePlayPause() },
                onSeek = { vm.synthEngine.seekTo(it) },
                onNext = { vm.playNext(queue) },
                onPrevious = { vm.playPrevious(queue) },
                onToggleLoop = { vm.synthEngine.toggleLoop() },
                onToggleVocalGuide = {
                    vm.updateMixer { it.copy(vocalGuideEnabled = !it.vocalGuideEnabled) }
                },
                onLike = { vm.toggleLike(it) },
                onOpenStudio = { vm.openInStudio(it) },
                onRemix = { vm.startRemix(it) },
                onAddToPlaylist = { playlistTargetSong = it },
                onShare = { song ->
                    vm.resetExportState()
                    exportTargetSong = song
                },
                onExport = { song ->
                    vm.resetExportState()
                    exportTargetSong = song
                },
            )
        }
    }

    if (showProfile) {
        ProfileDialog(
            profile = profile,
            fallbackName = displayName,
            fallbackEmail = email,
            songCount = mySongs.size,
            publishedCount = mySongs.count { it.visibilityEnum == SongVisibility.PUBLIC },
            playlistCount = playlists.size,
            onDismiss = { showProfile = false },
            onSaveProfile = { n, h, b -> vm.updateProfile(n, h, b) },
            onSignOut = {
                vm.synthEngine.pause()
                signOutFromSonora(credentialManager, scope)
            },
        )
    }

    if (showCreatePlaylist) {
        CreatePlaylistDialog(
            onDismiss = { showCreatePlaylist = false },
            onCreate = { name, desc ->
                showCreatePlaylist = false
                vm.createPlaylist(name, desc)
            },
        )
    }

    val songForPlaylist = playlistTargetSong
    if (songForPlaylist != null) {
        AddToPlaylistDialog(
            song = songForPlaylist,
            playlists = playlists,
            onDismiss = { playlistTargetSong = null },
            onSelectPlaylist = { pl ->
                playlistTargetSong = null
                vm.addSongToPlaylist(pl, songForPlaylist.id)
            },
            onCreateNew = { showCreatePlaylist = true },
        )
    }

    val songForExport = exportTargetSong
    if (songForExport != null) {
        ExportShareBottomSheet(
            song = songForExport,
            exportState = exportState,
            onDismiss = {
                exportTargetSong = null
                vm.resetExportState()
            },
            onPrepareExport = { format, duration ->
                vm.prepareExport(context, songForExport, format, duration)
            },
            onDownloadToMusic = { format, duration ->
                vm.downloadExportToMusic(context, songForExport, format, duration)
            },
            onCopyLink = {
                vm.copyTrackLink(context, songForExport)
            },
            onShareAudioFile = { targetPackage ->
                vm.shareAudioFile(context, songForExport, targetPackage)
            },
            onShareTextOnly = { includeLyrics, targetPackage ->
                vm.shareTextToPlatform(context, songForExport, includeLyrics, targetPackage)
            },
        )
    }
}
