package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Playlist
import com.example.data.model.Song
import com.example.data.model.SongVisibility
import com.example.ui.theme.ElectricRose
import com.example.ui.theme.NeonTeal
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.SoftViolet
import com.example.ui.theme.SunsetAmber
import com.example.ui.theme.SunsetCoral
import kotlin.math.sin

@Composable
fun SongCoverArt(
    coverKey: String,
    title: String,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
) {
    val drawableRes = when (coverKey.lowercase()) {
        "synthwave" -> R.drawable.img_cover_synthwave
        "lofi" -> R.drawable.img_cover_lofi
        "indie" -> R.drawable.img_cover_indie
        else -> null
    }
    val shape = RoundedCornerShape(cornerRadius)
    if (drawableRes != null) {
        Image(
            painter = painterResource(id = drawableRes),
            contentDescription = "$title album cover",
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(shape),
        )
    } else {
        val gradient = when (coverKey.lowercase()) {
            "neon" -> listOf(ElectricRose, SoftViolet, Color(0xFF1A1030))
            "crimson" -> listOf(SunsetCoral, ElectricRose, Color(0xFF280B18))
            "emerald" -> listOf(NeonTeal, Color(0xFF0B5269), Color(0xFF0B1922))
            else -> listOf(SunsetAmber, SunsetCoral, Color(0xFF23141E))
        }
        Box(
            modifier = modifier
                .clip(shape)
                .background(Brush.linearGradient(gradient)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = "$title cover icon",
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

@Composable
fun EqualizerBars(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    barColor: Color = SunsetCoral,
    barCount: Int = 4,
) {
    val transition = rememberInfiniteTransition(label = "eq")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "eqPhase",
    )
    Canvas(modifier = modifier) {
        val gap = size.width * 0.14f
        val barWidth = (size.width - gap * (barCount - 1)) / barCount
        for (i in 0 until barCount) {
            val hFrac = if (isPlaying) {
                (0.3f + 0.65f * ((sin(phase + i * 1.4f) + 1f) / 2f)).coerceIn(0.2f, 1f)
            } else {
                0.24f + (i % 2) * 0.12f
            }
            val barHeight = size.height * hFrac
            drawRoundRect(
                color = barColor,
                topLeft = Offset(i * (barWidth + gap), size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

@Composable
fun WaveformBarVisualizer(
    progress: Float,
    energies: List<Float>,
    activeColor: Color = SunsetCoral,
    inactiveColor: Color = ObsidianBorder,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val bars = energies.ifEmpty { List(36) { 0.35f + ((it * 19) % 10) * 0.06f } }
        val count = bars.size
        val step = size.width / count
        val barW = (step * 0.62f).coerceAtLeast(2f)
        bars.forEachIndexed { idx, value ->
            val x = idx * step + (step - barW) / 2f
            val frac = idx.toFloat() / count.coerceAtLeast(1)
            val h = (size.height * value.coerceIn(0.16f, 0.96f))
            drawRoundRect(
                color = if (frac <= progress) activeColor else inactiveColor,
                topLeft = Offset(x, (size.height - h) / 2f),
                size = Size(barW, h),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
            )
        }
    }
}

@Composable
fun SongTrackCard(
    song: Song,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isLiked: Boolean,
    isOwner: Boolean,
    onPlayClick: () -> Unit,
    onLikeClick: () -> Unit,
    onStudioClick: () -> Unit,
    onRemixClick: () -> Unit,
    onAddToPlaylistClick: () -> Unit,
    onShareClick: () -> Unit,
    onExportClick: (() -> Unit)? = null,
    onToggleVisibility: (() -> Unit)? = null,
    onDeleteClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("song_card_${song.id}")
            .clickable(onClick = onPlayClick),
        shape = RoundedCornerShape(18.dp),
        color = if (isCurrent) ObsidianSurfaceHigh else MaterialTheme.colorScheme.surface,
        border = if (isCurrent) {
            androidx.compose.foundation.BorderStroke(1.dp, SunsetCoral.copy(alpha = 0.65f))
        } else {
            androidx.compose.foundation.BorderStroke(1.dp, ObsidianBorder.copy(alpha = 0.55f))
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.size(64.dp)) {
                SongCoverArt(
                    coverKey = song.coverKey,
                    title = song.title,
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = 12.dp,
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = if (isCurrent) 0.45f else 0.22f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isCurrent && isPlaying) {
                        EqualizerBars(
                            isPlaying = true,
                            barColor = SunsetAmber,
                            modifier = Modifier.size(22.dp, 18.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Play ${song.title}",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isCurrent) SunsetAmber else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (song.instrumental) {
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            color = NeonTeal.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                text = "INST",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonTeal,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${song.creatorName} • ${song.genre}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${song.bpm} BPM • ${song.musicalKey}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    )
                    if (isOwner) {
                        Icon(
                            imageVector = if (song.visibilityEnum == SongVisibility.PUBLIC) Icons.Rounded.Public else Icons.Rounded.Lock,
                            contentDescription = if (song.visibilityEnum == SongVisibility.PUBLIC) "Public" else "Private",
                            tint = if (song.visibilityEnum == SongVisibility.PUBLIC) NeonTeal else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }

            IconButton(
                onClick = onLikeClick,
                modifier = Modifier.testTag("like_song_${song.id}"),
            ) {
                Icon(
                    imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (isLiked) "Unlike song" else "Like song",
                    tint = if (isLiked) ElectricRose else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("song_menu_${song.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More song actions",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("Open in Studio") },
                        leadingIcon = { Icon(Icons.Rounded.Tune, null) },
                        onClick = { menuExpanded = false; onStudioClick() },
                    )
                    DropdownMenuItem(
                        text = { Text("Remix Track") },
                        leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null) },
                        onClick = { menuExpanded = false; onRemixClick() },
                    )
                    DropdownMenuItem(
                        text = { Text("Add to Playlist") },
                        leadingIcon = { Icon(Icons.Rounded.PlaylistAdd, null) },
                        onClick = { menuExpanded = false; onAddToPlaylistClick() },
                    )
                    DropdownMenuItem(
                        text = { Text("Download & Share Audio") },
                        leadingIcon = { Icon(Icons.Rounded.Download, null, tint = NeonTeal) },
                        onClick = { menuExpanded = false; (onExportClick ?: onShareClick)() },
                    )
                    DropdownMenuItem(
                        text = { Text("Share Lyrics & Chords") },
                        leadingIcon = { Icon(Icons.Rounded.Share, null) },
                        onClick = { menuExpanded = false; onShareClick() },
                    )
                    if (isOwner && onToggleVisibility != null) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (song.visibilityEnum == SongVisibility.PUBLIC) "Make Private"
                                    else "Publish to Explore"
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    if (song.visibilityEnum == SongVisibility.PUBLIC) Icons.Rounded.Lock else Icons.Rounded.Public,
                                    null
                                )
                            },
                            onClick = { menuExpanded = false; onToggleVisibility() },
                        )
                    }
                    if (isOwner && onDeleteClick != null) {
                        DropdownMenuItem(
                            text = { Text("Delete Song", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error) },
                            onClick = { menuExpanded = false; onDeleteClick() },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FloatingMiniPlayer(
    song: Song,
    isPlaying: Boolean,
    progress: Float,
    onExpand: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("mini_player")
            .clickable(onClick = onExpand),
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurfaceHigh,
        border = androidx.compose.foundation.BorderStroke(1.dp, SunsetCoral.copy(alpha = 0.35f)),
        shadowElevation = 10.dp,
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SongCoverArt(
                    coverKey = song.coverKey,
                    title = song.title,
                    modifier = Modifier.size(44.dp),
                    cornerRadius = 10.dp,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        EqualizerBars(
                            isPlaying = isPlaying,
                            barColor = SunsetCoral,
                            modifier = Modifier.size(14.dp, 12.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${song.creatorName} • ${song.genre}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(
                    onClick = onPlayPause,
                    modifier = Modifier.testTag("mini_player_play_pause"),
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = SunsetAmber,
                        modifier = Modifier.size(28.dp),
                    )
                }
                IconButton(
                    onClick = onNext,
                    modifier = Modifier.testTag("mini_player_next"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next track",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(ObsidianBorder),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .height(2.5.dp)
                        .background(Brush.horizontalGradient(listOf(SunsetCoral, ElectricRose))),
                )
            }
        }
    }
}

@Composable
fun CreatePlaylistDialog(
    onDismiss: () -> Unit,
    onCreate: (name: String, description: String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Playlist", style = MaterialTheme.typography.headlineMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Playlist Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("playlist_name_input"),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Vibe / Description (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("playlist_desc_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name.ifBlank { "My Mix" }, description) },
                modifier = Modifier.testTag("confirm_create_playlist_button"),
            ) { Text("Create") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun AddToPlaylistDialog(
    song: Song,
    playlists: List<Playlist>,
    onDismiss: () -> Unit,
    onSelectPlaylist: (Playlist) -> Unit,
    onCreateNew: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add \"${song.title}\"", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            if (playlists.isEmpty()) {
                Text(
                    "You haven't created any playlists yet. Create your first playlist to organize your tracks!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    playlists.forEach { playlist ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectPlaylist(playlist) },
                            shape = RoundedCornerShape(12.dp),
                            color = ObsidianSurfaceHigh,
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.GraphicEq, null, tint = SunsetAmber)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(playlist.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${playlist.songIds.size} tracks",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onDismiss(); onCreateNew() }) {
                Text("+ New Playlist")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
fun PrimaryGradientButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val brush = if (enabled) {
        Brush.horizontalGradient(listOf(SunsetCoral, ElectricRose))
    } else {
        Brush.horizontalGradient(listOf(ObsidianBorder, ObsidianBorder))
    }
    Box(
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(27.dp))
            .background(brush)
            .clickable(enabled = enabled && !isLoading, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(22.dp),
            )
        } else {
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
            )
        }
    }
}

fun formatTimeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%d:%02d".format(min, sec)
}
