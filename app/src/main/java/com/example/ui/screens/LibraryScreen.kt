package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.FollowedCreator
import com.example.data.model.LikedSongRef
import com.example.data.model.Playlist
import com.example.data.model.Song
import com.example.data.model.UiState
import com.example.ui.components.SongCoverArt
import com.example.ui.components.SongTrackCard
import com.example.ui.theme.ElectricRose
import com.example.ui.theme.NeonTeal
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SunsetAmber
import com.example.ui.theme.SunsetCoral
import com.example.ui.viewmodel.PlayHistoryEntry

private enum class TrackSortOption(val label: String) {
    NEWEST("Newest"),
    MOST_PLAYED("Most Played"),
    MOST_LIKED("Most Liked"),
    BPM("BPM"),
    TITLE("Title"),
}

@Composable
fun LibraryScreen(
    mySongsState: UiState<List<Song>>,
    publicSongs: List<Song>,
    playHistory: List<PlayHistoryEntry>,
    likedSongs: List<LikedSongRef>,
    playlists: List<Playlist>,
    following: List<FollowedCreator>,
    currentUserId: String,
    currentSongId: String?,
    isPlaying: Boolean,
    onPlaySong: (Song) -> Unit,
    onLikeSong: (Song) -> Unit,
    onStudioClick: (Song) -> Unit,
    onRemixClick: (Song) -> Unit,
    onAddToPlaylistClick: (Song) -> Unit,
    onShareClick: (Song) -> Unit,
    onExportSong: (Song) -> Unit,
    onToggleVisibility: (Song) -> Unit,
    onDeleteSong: (Song) -> Unit,
    onClearHistory: () -> Unit,
    onCreatePlaylistClick: () -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onNavigateCreate: () -> Unit,
) {
    var tabIndex by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var sortOption by remember { mutableStateOf(TrackSortOption.NEWEST) }

    val tabs = listOf("My Songs", "History", "Liked", "Playlists", "Following")
    val mySongs = (mySongsState as? UiState.Success)?.data.orEmpty()
    val allKnownSongs = remember(mySongs, publicSongs) {
        (mySongs + publicSongs).distinctBy { it.id }
    }
    val likedIds = remember(likedSongs) { likedSongs.map { it.songId }.toSet() }

    val filteredSortedMySongs = remember(mySongs, searchQuery, sortOption) {
        val q = searchQuery.trim()
        val filtered = if (q.isEmpty()) mySongs else {
            mySongs.filter { s ->
                s.title.contains(q, ignoreCase = true) ||
                    s.genre.contains(q, ignoreCase = true) ||
                    s.style.contains(q, ignoreCase = true) ||
                    s.lyrics.contains(q, ignoreCase = true)
            }
        }
        when (sortOption) {
            TrackSortOption.NEWEST -> filtered
            TrackSortOption.MOST_PLAYED -> filtered.sortedByDescending { it.playCount }
            TrackSortOption.MOST_LIKED -> filtered.sortedByDescending { it.likeCount }
            TrackSortOption.BPM -> filtered.sortedByDescending { it.bpm }
            TrackSortOption.TITLE -> filtered.sortedBy { it.title.lowercase() }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Library", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f))
            Button(
                onClick = onCreatePlaylistClick,
                modifier = Modifier.height(48.dp).testTag("library_new_playlist_button"),
            ) {
                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Playlist")
            }
        }

        ScrollableTabRow(
            selectedTabIndex = tabIndex,
            edgePadding = 16.dp,
            containerColor = Color.Transparent,
            indicator = { positions ->
                if (tabIndex < positions.size) {
                    TabRowDefaults.SecondaryIndicator(
                        Modifier.tabIndicatorOffset(positions[tabIndex]),
                        color = SunsetCoral,
                    )
                }
            },
        ) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = tabIndex == idx,
                    onClick = { tabIndex = idx },
                    text = {
                        Text(
                            title,
                            color = if (tabIndex == idx) SunsetAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    modifier = Modifier.testTag("library_tab_${title.lowercase().replace(" ", "_")}"),
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 190.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (tabIndex) {
                0 -> { // My Songs
                    if (mySongs.isNotEmpty()) {
                        item {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Search your tracks, styles, or lyrics...") },
                                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { searchQuery = "" }) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = ObsidianSurface,
                                    unfocusedContainerColor = ObsidianSurface,
                                    focusedBorderColor = SunsetCoral,
                                    unfocusedBorderColor = ObsidianBorder,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("library_search_input"),
                            )
                        }
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(TrackSortOption.entries) { option ->
                                    val selected = sortOption == option
                                    FilterChip(
                                        selected = selected,
                                        onClick = { sortOption = option },
                                        label = { Text(option.label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = SunsetCoral,
                                            selectedLabelColor = Color.White,
                                            containerColor = ObsidianSurface,
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = selected,
                                            borderColor = ObsidianBorder,
                                            selectedBorderColor = SunsetCoral,
                                        ),
                                        modifier = Modifier.testTag("library_sort_${option.name.lowercase()}"),
                                    )
                                }
                            }
                        }
                    }

                    if (mySongsState is UiState.Loading) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = SunsetCoral)
                            }
                        }
                    } else if (mySongs.isEmpty()) {
                        item {
                            EmptyLibraryCard(
                                icon = Icons.Rounded.LibraryMusic,
                                title = "No tracks yet",
                                message = "Generate your first AI song with custom lyrics or a hum!",
                                ctaLabel = "Create Song",
                                onCtaClick = onNavigateCreate,
                            )
                        }
                    } else if (filteredSortedMySongs.isEmpty()) {
                        item {
                            EmptyLibraryCard(
                                icon = Icons.Rounded.Search,
                                title = "No matching tracks",
                                message = "Try a different keyword or clear the search box.",
                            )
                        }
                    } else {
                        items(filteredSortedMySongs, key = { it.id }) { song ->
                            SongTrackCard(
                                song = song,
                                isCurrent = currentSongId == song.id,
                                isPlaying = isPlaying,
                                isLiked = likedIds.contains(song.id),
                                isOwner = true,
                                onPlayClick = { onPlaySong(song) },
                                onLikeClick = { onLikeSong(song) },
                                onStudioClick = { onStudioClick(song) },
                                onRemixClick = { onRemixClick(song) },
                                onAddToPlaylistClick = { onAddToPlaylistClick(song) },
                                onShareClick = { onShareClick(song) },
                                onExportClick = { onExportSong(song) },
                                onToggleVisibility = { onToggleVisibility(song) },
                                onDeleteClick = { onDeleteSong(song) },
                            )
                        }
                    }
                }
                1 -> { // History
                    if (playHistory.isEmpty()) {
                        item {
                            EmptyLibraryCard(
                                icon = Icons.Rounded.History,
                                title = "No listening history yet",
                                message = "Tracks you play appear here so you can replay, export, or share them anytime.",
                                ctaLabel = "Create Song",
                                onCtaClick = onNavigateCreate,
                            )
                        }
                    } else {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "${playHistory.size} recently played",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = onClearHistory,
                                    modifier = Modifier.testTag("clear_history_button"),
                                ) {
                                    Icon(Icons.Rounded.DeleteSweep, null, tint = ElectricRose, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Clear History", color = ElectricRose)
                                }
                            }
                        }
                        items(playHistory, key = { "${it.song.id}_${it.playedAtMs}" }) { entry ->
                            val song = entry.song
                            HistoryEntryCard(
                                song = song,
                                playedAtMs = entry.playedAtMs,
                                isCurrent = currentSongId == song.id,
                                isPlaying = isPlaying,
                                onPlayClick = { onPlaySong(song) },
                                onExportClick = { onExportSong(song) },
                            )
                        }
                    }
                }
                2 -> { // Liked
                    val likedFull = likedSongs.mapNotNull { ref -> allKnownSongs.firstOrNull { it.id == ref.songId } }
                    if (likedFull.isEmpty()) {
                        item {
                            EmptyLibraryCard(
                                icon = Icons.Rounded.Favorite,
                                title = "No liked tracks yet",
                                message = "Tap the heart icon on any track in Explore or My Songs.",
                            )
                        }
                    } else {
                        items(likedFull, key = { it.id }) { song ->
                            SongTrackCard(
                                song = song,
                                isCurrent = currentSongId == song.id,
                                isPlaying = isPlaying,
                                isLiked = true,
                                isOwner = song.userId == currentUserId,
                                onPlayClick = { onPlaySong(song) },
                                onLikeClick = { onLikeSong(song) },
                                onStudioClick = { onStudioClick(song) },
                                onRemixClick = { onRemixClick(song) },
                                onAddToPlaylistClick = { onAddToPlaylistClick(song) },
                                onShareClick = { onShareClick(song) },
                                onExportClick = { onExportSong(song) },
                            )
                        }
                    }
                }
                3 -> { // Playlists
                    if (playlists.isEmpty()) {
                        item {
                            EmptyLibraryCard(
                                icon = Icons.Rounded.QueueMusic,
                                title = "No playlists yet",
                                message = "Organize your favorite AI creations into shareable collections.",
                                ctaLabel = "Create Playlist",
                                onCtaClick = onCreatePlaylistClick,
                            )
                        }
                    } else {
                        items(playlists, key = { it.id }) { pl ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = ObsidianSurface,
                                border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianBorder),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    SongCoverArt(pl.coverKey, pl.name, Modifier.size(56.dp), 12.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(pl.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${pl.songIds.size} tracks${if (pl.description.isNotBlank()) " • ${pl.description}" else ""}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                    val firstSong = allKnownSongs.firstOrNull { pl.songIds.contains(it.id) }
                                    if (firstSong != null) {
                                        IconButton(onClick = { onPlaySong(firstSong) }) {
                                            Icon(Icons.Rounded.GraphicEq, contentDescription = "Play playlist", tint = SunsetAmber)
                                        }
                                    }
                                    IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Delete playlist", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
                4 -> { // Following
                    if (following.isEmpty()) {
                        item {
                            EmptyLibraryCard(
                                icon = Icons.Rounded.Person,
                                title = "Not following anyone yet",
                                message = "Discover rising AI musicians on the Explore feed.",
                            )
                        }
                    } else {
                        items(following, key = { it.creatorId }) { f ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = ObsidianSurface,
                                border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianBorder),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    val col = parseColorHex(f.avatarColor, ElectricRose)
                                    Box(
                                        modifier = Modifier.size(44.dp).clip(CircleShape).background(col.copy(alpha = 0.22f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(f.displayName.take(1).uppercase(), style = MaterialTheme.typography.titleLarge, color = col)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(f.displayName, style = MaterialTheme.typography.titleMedium)
                                        Text("@${f.handle}", style = MaterialTheme.typography.bodyMedium, color = NeonTeal)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryEntryCard(
    song: Song,
    playedAtMs: Long,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onPlayClick: () -> Unit,
    onExportClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianSurface,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (isCurrent) SunsetCoral.copy(alpha = 0.65f) else ObsidianBorder.copy(alpha = 0.55f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlayClick)
            .testTag("history_item_${song.id}"),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SongCoverArt(song.coverKey, song.title, Modifier.size(54.dp), 10.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        song.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isCurrent && isPlaying) SunsetAmber else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        color = SunsetAmber.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            if (song.modelVersion.contains("4.5")) "v4.5" else "v4",
                            style = MaterialTheme.typography.labelSmall,
                            color = SunsetAmber,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    "${song.creatorName} • ${song.genre} • ${song.playCount} plays",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    formatRelativeTime(playedAtMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonTeal,
                )
            }
            IconButton(
                onClick = onExportClick,
                modifier = Modifier.testTag("history_export_${song.id}"),
            ) {
                Icon(
                    Icons.Rounded.Download,
                    contentDescription = "Export and share ${song.title}",
                    tint = NeonTeal,
                )
            }
        }
    }
}

private fun formatRelativeTime(timestampMs: Long): String {
    val diffSec = ((System.currentTimeMillis() - timestampMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60 -> "Played just now"
        diffSec < 3600 -> "Played ${diffSec / 60}m ago"
        diffSec < 86400 -> "Played ${diffSec / 3600}h ago"
        else -> "Played ${diffSec / 86400}d ago"
    }
}

@Composable
private fun EmptyLibraryCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    message: String,
    ctaLabel: String? = null,
    onCtaClick: (() -> Unit)? = null,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ObsidianSurface,
        border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianBorder),
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(icon, null, tint = SunsetAmber, modifier = Modifier.size(40.dp))
            Spacer(Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (ctaLabel != null && onCtaClick != null) {
                Spacer(Modifier.height(14.dp))
                Button(onClick = onCtaClick) { Text(ctaLabel) }
            }
        }
    }
}
