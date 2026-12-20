package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.AudioExportManager
import com.example.audio.ExportDuration
import com.example.audio.ExportFormat
import com.example.audio.ExportUiState
import com.example.data.model.Song
import com.example.ui.theme.ElectricRose
import com.example.ui.theme.NeonTeal
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.SoftViolet
import com.example.ui.theme.SunsetAmber
import com.example.ui.theme.SunsetCoral

private data class SocialTarget(
    val id: String,
    val label: String,
    val packageName: String?,
    val icon: ImageVector,
    val accent: Color,
)

private val SOCIAL_TARGETS = listOf(
    SocialTarget("whatsapp", "WhatsApp", "com.whatsapp", Icons.Rounded.Forum, Color(0xFF25D366)),
    SocialTarget("instagram", "Instagram", "com.instagram.android", Icons.Rounded.GraphicEq, Color(0xFFE1306C)),
    SocialTarget("telegram", "Telegram", "org.telegram.messenger", Icons.Rounded.Send, Color(0xFF2AABEE)),
    SocialTarget("x", "X", "com.twitter.android", Icons.Rounded.Tag, Color(0xFFECECF1)),
    SocialTarget("facebook", "Facebook", "com.facebook.katana", Icons.Rounded.Public, Color(0xFF1877F2)),
    SocialTarget("more", "More", null, Icons.Rounded.MoreHoriz, SunsetAmber),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportShareBottomSheet(
    song: Song,
    exportState: ExportUiState,
    onDismiss: () -> Unit,
    onPrepareExport: (ExportFormat, ExportDuration) -> Unit,
    onDownloadToMusic: (ExportFormat, ExportDuration) -> Unit,
    onCopyLink: () -> Unit,
    onShareAudioFile: (targetPackage: String?) -> Unit,
    onShareTextOnly: (includeLyrics: Boolean, targetPackage: String?) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedFormat by remember { mutableStateOf(ExportFormat.WAV) }
    var selectedDuration by remember { mutableStateOf(ExportDuration.PREVIEW_30) }
    val shareLink = remember(song.id, song.title) { AudioExportManager.buildShareableLink(song) }
    val isBusy = exportState is ExportUiState.Exporting
    val readyState = exportState as? ExportUiState.Ready
    val isMatchingReady = readyState != null &&
        readyState.format == selectedFormat &&
        readyState.durationSeconds == selectedDuration.seconds

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SongCoverArt(song.coverKey, song.title, Modifier.size(52.dp), 12.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Export & Share",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        "${song.title} • ${song.bpm} BPM • ${song.musicalKey}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close export sheet")
                }
            }

            // Format Selector
            Text("Audio Format", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ExportFormat.entries.forEach { fmt ->
                    val selected = selectedFormat == fmt
                    val accent = if (fmt == ExportFormat.WAV) NeonTeal else SunsetCoral
                    Surface(
                        onClick = { if (!isBusy) selectedFormat = fmt },
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) accent.copy(alpha = 0.16f) else ObsidianSurfaceHigh,
                        border = androidx.compose.foundation.BorderStroke(
                            if (selected) 1.5.dp else 1.dp,
                            if (selected) accent else ObsidianBorder,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_format_${fmt.extension}"),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    if (fmt == ExportFormat.WAV) Icons.Rounded.AudioFile else Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    fmt.label,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                fmt.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                            )
                        }
                    }
                }
            }

            // Duration Selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Export Length", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExportDuration.entries.forEach { dur ->
                        val selected = selectedDuration == dur
                        FilterChip(
                            selected = selected,
                            onClick = { if (!isBusy) selectedDuration = dur },
                            label = { Text(dur.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SunsetCoral,
                                selectedLabelColor = Color.White,
                                containerColor = ObsidianSurfaceHigh,
                            ),
                            modifier = Modifier.testTag("export_duration_${dur.seconds}"),
                        )
                    }
                }
            }

            // Live Export Progress / Ready Badge
            AnimatedVisibility(visible = exportState is ExportUiState.Exporting) {
                val st = exportState as? ExportUiState.Exporting
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SunsetCoral.copy(alpha = 0.14f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, SunsetCoral.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(st?.status.orEmpty(), style = MaterialTheme.typography.labelLarge, color = SunsetAmber)
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { (st?.progress ?: 0f).coerceIn(0f, 1f) },
                            color = SunsetCoral,
                            trackColor = ObsidianBorder,
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
                        )
                    }
                }
            }

            AnimatedVisibility(visible = exportState is ExportUiState.Ready) {
                val st = exportState as? ExportUiState.Ready
                if (st != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = NeonTeal.copy(alpha = 0.14f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, NeonTeal.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.CheckCircle, null, tint = NeonTeal, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${st.file.name} (${AudioExportManager.formatBytes(st.file.length())})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = NeonTeal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    st.savedToDevicePath?.let { "Saved to $it" } ?: "Ready to download or share audio file",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = exportState is ExportUiState.Error) {
                val msg = (exportState as? ExportUiState.Error)?.message.orEmpty()
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.15f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        msg,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            // Primary Export / Download & Share Audio Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = { onDownloadToMusic(selectedFormat, selectedDuration) },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SunsetCoral,
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("download_audio_button"),
                ) {
                    Icon(Icons.Rounded.Download, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Download ${selectedFormat.extension.uppercase()}", maxLines = 1)
                }

                OutlinedButton(
                    onClick = {
                        if (isMatchingReady) {
                            onShareAudioFile(null)
                        } else {
                            onPrepareExport(selectedFormat, selectedDuration)
                        }
                    },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("share_audio_file_button"),
                ) {
                    Icon(Icons.Rounded.Share, null, tint = SunsetAmber, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isMatchingReady) "Share File" else "Render File", maxLines = 1)
                }
            }

            // Shareable Link Box
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianSurfaceHigh,
                border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Shareable Track Link", style = MaterialTheme.typography.labelSmall, color = SunsetAmber)
                        Text(
                            shareLink,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        onClick = onCopyLink,
                        modifier = Modifier.testTag("copy_track_link_button"),
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy track link", tint = NeonTeal)
                    }
                }
            }

            // Social Platform Quick-Share Row
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (isMatchingReady) "Share Audio Directly To" else "Share Track Link To",
                    style = MaterialTheme.typography.titleMedium,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(SOCIAL_TARGETS, key = { it.id }) { target ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !isBusy) {
                                    if (isMatchingReady) {
                                        onShareAudioFile(target.packageName)
                                    } else {
                                        onShareTextOnly(false, target.packageName)
                                    }
                                }
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                                .testTag("share_platform_${target.id}"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(target.accent.copy(alpha = 0.16f))
                                    .border(1.dp, target.accent.copy(alpha = 0.45f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(target.icon, contentDescription = target.label, tint = target.accent, modifier = Modifier.size(22.dp))
                            }
                            Spacer(Modifier.height(5.dp))
                            Text(
                                target.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Share Full Lyrics & Chords Card
            OutlinedButton(
                onClick = { onShareTextOnly(true, null) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("share_lyrics_chords_button"),
            ) {
                Icon(Icons.Rounded.Description, null, tint = ElectricRose, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Share Full Lyrics, Chords & Link")
            }

            Text(
                "Note: AAC/M4A uses Android's built-in hardware encoder for compact social-ready files alongside lossless WAV.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
            )
            Spacer(Modifier.height(10.dp))
        }
    }
}
