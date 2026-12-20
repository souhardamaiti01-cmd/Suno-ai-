package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.audio.PlaybackState
import com.example.audio.SonoraSynthEngine
import com.example.data.model.Song
import com.example.ui.components.SongCoverArt
import com.example.ui.components.WaveformBarVisualizer
import com.example.ui.components.formatTimeMs
import com.example.ui.theme.ElectricRose
import com.example.ui.theme.NeonTeal
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SunsetAmber
import com.example.ui.theme.SunsetCoral

@Composable
fun NowPlayingSheet(
    playback: PlaybackState,
    isLiked: Boolean,
    onDismiss: () -> Unit,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleLoop: () -> Unit,
    onToggleVocalGuide: () -> Unit,
    onLike: (Song) -> Unit,
    onOpenStudio: (Song) -> Unit,
    onRemix: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onShare: (Song) -> Unit,
    onExport: (Song) -> Unit,
) {
    val song = playback.song ?: return
    val progress = if (playback.durationMs > 0L) {
        (playback.positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val pulseScale by animateFloatAsState(
        targetValue = if (playback.isPlaying && playback.activeBeat % 4 == 0) 1.035f else 1f,
        label = "coverPulse",
    )

    val lyricLines = remember(song.lyrics) { SonoraSynthEngine.rememberLyricLines(song.lyrics) }
    val waveform = remember(song.sections) {
        if (song.sections.isNotEmpty()) {
            song.sections.flatMap { sec ->
                List(6) { idx -> ((sec.energy / 100f) * (0.72f + (idx % 3) * 0.14f)).coerceIn(0.2f, 0.96f) }
            }
        } else {
            List(36) { 0.35f + ((it * 13) % 10) * 0.06f }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF1F1320), ObsidianBackground, ObsidianBackground)
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_now_playing_button"),
                ) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Close player", modifier = Modifier.size(30.dp))
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("NOW PLAYING", style = MaterialTheme.typography.labelSmall, color = SunsetAmber)
                    Text("${song.bpm} BPM • ${song.musicalKey}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { onShare(song) }) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share track")
                }
            }

            Spacer(Modifier.height(16.dp))

            // Pulsing Album Art
            SongCoverArt(
                coverKey = song.coverKey,
                title = song.title,
                cornerRadius = 26.dp,
                modifier = Modifier
                    .size(256.dp)
                    .scale(pulseScale),
            )

            Spacer(Modifier.height(22.dp))

            // Title & Creator
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(song.title, style = MaterialTheme.typography.headlineMedium, maxLines = 2)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "${song.creatorName} • ${song.genre}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { onLike(song) }, modifier = Modifier.testTag("player_like_button")) {
                    Icon(
                        if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (isLiked) "Unlike" else "Like",
                        tint = if (isLiked) ElectricRose else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            // Interactive Waveform Scrubber
            WaveformBarVisualizer(
                progress = progress,
                energies = waveform,
                activeColor = SunsetCoral,
                inactiveColor = ObsidianBorder,
                modifier = Modifier.fillMaxWidth().height(42.dp),
            )
            Slider(
                value = progress,
                onValueChange = { frac -> onSeek((frac * playback.durationMs).toLong()) },
                colors = SliderDefaults.colors(
                    thumbColor = SunsetAmber,
                    activeTrackColor = SunsetCoral,
                    inactiveTrackColor = ObsidianBorder,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(formatTimeMs(playback.positionMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                Text(formatTimeMs(playback.durationMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(Modifier.height(12.dp))

            // Transport controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onToggleVocalGuide) {
                    Icon(
                        Icons.Rounded.RecordVoiceOver,
                        contentDescription = "Toggle Vocal Guide",
                        tint = if (playback.mixer.vocalGuideEnabled) ElectricRose else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onPrevious, modifier = Modifier.size(52.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", modifier = Modifier.size(34.dp))
                }
                Surface(
                    onClick = onPlayPause,
                    shape = CircleShape,
                    color = SunsetCoral,
                    modifier = Modifier.size(68.dp).testTag("player_play_pause_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playback.isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                }
                IconButton(onClick = onNext, modifier = Modifier.size(52.dp)) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next", modifier = Modifier.size(34.dp))
                }
                IconButton(onClick = onToggleLoop) {
                    Icon(
                        Icons.Rounded.Repeat,
                        contentDescription = "Toggle Loop",
                        tint = if (playback.isLooping) NeonTeal else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            // Action pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ActionPill(
                    icon = Icons.Rounded.Tune,
                    label = "Studio",
                    tint = NeonTeal,
                    onClick = { onDismiss(); onOpenStudio(song) },
                    modifier = Modifier.weight(1f),
                )
                ActionPill(
                    icon = Icons.Rounded.AutoAwesome,
                    label = "Remix",
                    tint = SunsetAmber,
                    onClick = { onDismiss(); onRemix(song) },
                    modifier = Modifier.weight(1f),
                )
                ActionPill(
                    icon = Icons.Rounded.PlaylistAdd,
                    label = "Playlist",
                    tint = ElectricRose,
                    onClick = { onAddToPlaylist(song) },
                    modifier = Modifier.weight(1f),
                )
                ActionPill(
                    icon = Icons.Rounded.Download,
                    label = "Export",
                    tint = SunsetCoral,
                    onClick = { onExport(song) },
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(22.dp))

            // Synced Karaoke Lyrics Card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = ObsidianSurface,
                border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (song.instrumental) "INSTRUMENTAL ARRANGEMENT" else "SYNCED LYRICS",
                        style = MaterialTheme.typography.labelSmall,
                        color = SunsetAmber,
                    )
                    Spacer(Modifier.height(10.dp))
                    if (song.chordProgression.isNotEmpty()) {
                        Text(
                            "Chords: ${song.chordProgression.joinToString("  •  ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonTeal,
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                    if (lyricLines.isEmpty()) {
                        Text(
                            "Pure instrumental vibes. Open Studio to adjust drums, bass, chord pads, and lead synth stems live!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    } else {
                        lyricLines.forEachIndexed { idx, line ->
                            val isActive = idx == playback.activeLyricIndex
                            Text(
                                text = line,
                                style = if (isActive) {
                                    MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                } else {
                                    MaterialTheme.typography.bodyLarge
                                },
                                color = if (isActive) SunsetAmber else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 5.dp),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
private fun ActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = ObsidianSurface,
        border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianBorder),
        modifier = modifier.minimumInteractiveComponentSize().height(58.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(19.dp))
            Spacer(Modifier.height(3.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}
