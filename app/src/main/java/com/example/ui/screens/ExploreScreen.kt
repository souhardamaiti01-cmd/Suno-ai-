package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CreatorProfile
import com.example.data.model.GENRE_PRESETS
import com.example.data.model.Song
import com.example.data.model.UiState
import com.example.ui.components.SongTrackCard
import com.example.ui.theme.ElectricRose
import com.example.ui.theme.NeonTeal
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SunsetAmber
import com.example.ui.theme.SunsetCoral

@Composable
fun ExploreScreen(
    publicSongsState: UiState<List<Song>>,
    mySongs: List<Song>,
    creators: List<CreatorProfile>,
    likedSongIds: Set<String>,
    followingIds: Set<String>,
    currentUserId: String,
    currentSongId: String?,
    isPlaying: Boolean,
    onPlaySong: (Song) -> Unit,
    onLikeSong: (Song) -> Unit,
    onStudioClick: (Song) -> Unit,
    onRemixClick: (Song) -> Unit,
    onAddToPlaylistClick: (Song) -> Unit,
    onShareClick: (Song) -> Unit,
    onExportClick: (Song) -> Unit,
    onFollowCreator: (CreatorProfile) -> Unit,
    onNavigateCreate: () -> Unit,
    onOpenProfile: () -> Unit,
    userInitial: String,
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedGenre by remember { mutableStateOf("All") }

    val allFeedSongs = remember(publicSongsState, mySongs) {
        val pub = (publicSongsState as? UiState.Success)?.data.orEmpty()
        if (pub.isNotEmpty()) pub else mySongs
    }

    val filteredSongs = remember(allFeedSongs, searchQuery, selectedGenre) {
        allFeedSongs.filter { song ->
            val matchesGenre = selectedGenre == "All" ||
                song.genre.contains(selectedGenre, ignoreCase = true) ||
                song.style.contains(selectedGenre, ignoreCase = true)
            val q = searchQuery.trim()
            val matchesQuery = q.isEmpty() ||
                song.title.contains(q, ignoreCase = true) ||
                song.creatorName.contains(q, ignoreCase = true) ||
                song.genre.contains(q, ignoreCase = true) ||
                song.style.contains(q, ignoreCase = true) ||
                song.lyrics.contains(q, ignoreCase = true)
            matchesGenre && matchesQuery
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 180.dp),
    ) {
        // Header bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_sonora_mark),
                    contentDescription = "Sonora",
                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)),
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Sonora", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "AI Music & Community",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .testTag("profile_avatar_button")
                        .clickable(onClick = onOpenProfile),
                    color = Color.Transparent,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(SunsetCoral, ElectricRose))),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = userInitial.take(1).uppercase(),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                            )
                        }
                    }
                }
            }
        }

        // Hero Studio Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(172.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .testTag("explore_hero_banner")
                    .clickable(onClick = onNavigateCreate),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_studio),
                    contentDescription = "Create AI Music banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xE60B0B0F),
                                    Color(0x990B0B0F),
                                    Color.Transparent,
                                )
                            )
                        ),
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Surface(
                        color = SunsetCoral.copy(alpha = 0.24f),
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = SunsetAmber, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Sonora v4.5 Pro", style = MaterialTheme.typography.labelSmall, color = SunsetAmber)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Make any song\nin seconds",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                    )
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = SunsetCoral,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "Create Track",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                            )
                        }
                    }
                }
            }
        }

        // Search Bar
        item {
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search songs, lyrics, styles, creators...") },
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
                    .padding(horizontal = 16.dp)
                    .testTag("explore_search_input"),
            )
        }

        // Genre filter chips
        item {
            Spacer(Modifier.height(12.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(GENRE_PRESETS) { genre ->
                    val selected = selectedGenre == genre
                    FilterChip(
                        selected = selected,
                        onClick = { selectedGenre = genre },
                        label = { Text(genre) },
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
                        modifier = Modifier.testTag("genre_chip_${genre.lowercase().replace(" ", "_")}"),
                    )
                }
            }
        }

        // Rising Creators Strip
        if (creators.isNotEmpty()) {
            item {
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "Creators to Follow",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(creators.filter { it.userId != currentUserId }.ifEmpty { creators }) { creator ->
                        val isFollowed = followingIds.contains(creator.userId)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = ObsidianSurface,
                            border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianBorder),
                            modifier = Modifier.width(152.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                val accent = parseColorHex(creator.avatarColor, SunsetCoral)
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.25f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        creator.displayName.take(1).uppercase(),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = accent,
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(creator.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                Text(
                                    "@${creator.handle}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                                if (creator.userId != currentUserId) {
                                    Spacer(Modifier.height(8.dp))
                                    Surface(
                                        onClick = { onFollowCreator(creator) },
                                        shape = RoundedCornerShape(18.dp),
                                        color = if (isFollowed) NeonTeal.copy(alpha = 0.16f) else SunsetCoral,
                                        modifier = Modifier.minimumInteractiveComponentSize().height(36.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                if (isFollowed) Icons.Rounded.Check else Icons.Rounded.PersonAdd,
                                                contentDescription = null,
                                                tint = if (isFollowed) NeonTeal else Color.White,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                if (isFollowed) "Following" else "Follow",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (isFollowed) NeonTeal else Color.White,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Trending / Community Section Header
        item {
            Spacer(Modifier.height(22.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (selectedGenre == "All") "Trending Now" else "$selectedGenre Tracks",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${filteredSongs.size} songs",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(10.dp))
        }

        when {
            publicSongsState is UiState.Loading && filteredSongs.isEmpty() -> {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = SunsetCoral)
                    }
                }
            }
            filteredSongs.isEmpty() -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = ObsidianSurface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = SunsetAmber,
                                modifier = Modifier.size(40.dp),
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "Start the Sonora Feed",
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Create your first AI track from a prompt, poem, or hum and publish it to the community!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(16.dp))
                            Surface(
                                onClick = onNavigateCreate,
                                shape = RoundedCornerShape(24.dp),
                                color = SunsetCoral,
                            ) {
                                Text(
                                    "Create First Song",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                                )
                            }
                        }
                    }
                }
            }
            else -> {
                items(filteredSongs, key = { it.id.ifBlank { it.title } }) { song ->
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) {
                        SongTrackCard(
                            song = song,
                            isCurrent = currentSongId == song.id,
                            isPlaying = isPlaying,
                            isLiked = likedSongIds.contains(song.id),
                            isOwner = song.userId == currentUserId,
                            onPlayClick = { onPlaySong(song) },
                            onLikeClick = { onLikeSong(song) },
                            onStudioClick = { onStudioClick(song) },
                            onRemixClick = { onRemixClick(song) },
                            onAddToPlaylistClick = { onAddToPlaylistClick(song) },
                            onShareClick = { onShareClick(song) },
                            onExportClick = { onExportClick(song) },
                        )
                    }
                }
            }
        }
    }
}

fun parseColorHex(hex: String, fallback: Color): Color = try {
    Color(android.graphics.Color.parseColor(hex))
} catch (_: Exception) {
    fallback
}
