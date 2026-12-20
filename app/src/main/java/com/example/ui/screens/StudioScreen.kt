package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.audio.PlaybackState
import com.example.data.model.Song
import com.example.data.model.StudioMixerState
import com.example.ui.components.SongCoverArt
import com.example.ui.theme.ElectricRose
import com.example.ui.theme.NeonTeal
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.SoftViolet
import com.example.ui.theme.SunsetAmber
import com.example.ui.theme.SunsetCoral

@Composable
fun StudioScreen(
    studioSong: Song?,
    mySongs: List<Song>,
    currentUserId: String,
    playback: PlaybackState,
    studioBusy: Boolean,
    isRecordingOverdub: Boolean,
    onSelectSong: (Song) -> Unit,
    onPlayPause: (Song) -> Unit,
    onJumpToSection: (Song, Int) -> Unit,
    onUpdateSongLocal: ((Song) -> Song) -> Unit,
    onUpdateMixer: ((StudioMixerState) -> StudioMixerState) -> Unit,
    onSaveChanges: () -> Unit,
    onExtendSong: (String) -> Unit,
    onRewriteSection: (Int, String) -> Unit,
    onRemixSong: (Song) -> Unit,
    onExportWav: (Song) -> Unit,
    onStartOverdub: () -> Unit,
    onStopOverdub: () -> Unit,
    onNavigateCreate: () -> Unit,
) {
    val context = LocalContext.current
    var showExtendDialog by remember { mutableStateOf(false) }
    var rewriteIndex by remember { mutableStateOf<Int?>(null) }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onStartOverdub()
    }

    val activeSong = studioSong ?: playback.song ?: mySongs.firstOrNull()

    if (activeSong == null) {
        Box(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.Tune, null, tint = SunsetCoral, modifier = Modifier.size(56.dp))
                Spacer(Modifier.height(14.dp))
                Text("Sonora Studio", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Create or select a song to unlock the multi-track stem mixer, timeline editor, AI extender & WAV exporter.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = onNavigateCreate,
                    modifier = Modifier.height(50.dp).testTag("studio_create_cta"),
                ) {
                    Text("Create a Track")
                }
            }
        }
        return
    }

    val isCurrentPlaying = playback.song?.id == activeSong.id && playback.isPlaying
    val isOwner = activeSong.userId == currentUserId
    val mixer = playback.mixer

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 190.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Sonora Studio", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        "Pro Multitrack & Structure Editor",
                        style = MaterialTheme.typography.labelMedium,
                        color = SunsetAmber,
                    )
                }
                if (studioBusy) {
                    CircularProgressIndicator(Modifier.size(22.dp), color = SunsetCoral, strokeWidth = 2.5.dp)
                    Spacer(Modifier.width(10.dp))
                }
                if (isOwner) {
                    Button(
                        onClick = onSaveChanges,
                        enabled = !studioBusy,
                        modifier = Modifier.height(48.dp).testTag("studio_save_button"),
                    ) {
                        Icon(Icons.Rounded.Save, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save")
                    }
                }
            }
        }

        // Quick Track Switcher
        if (mySongs.size > 1) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(mySongs) { _, s ->
                        val selected = s.id == activeSong.id
                        Surface(
                            onClick = { onSelectSong(s) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) SunsetCoral.copy(alpha = 0.2f) else ObsidianSurface,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (selected) SunsetCoral else ObsidianBorder
                            ),
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Text(
                                s.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) SunsetAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            )
                        }
                    }
                }
            }
        }

        // Active Track Transport Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = ObsidianSurface,
                border = androidx.compose.foundation.BorderStroke(1.dp, SunsetCoral.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SongCoverArt(activeSong.coverKey, activeSong.title, Modifier.size(60.dp), 12.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(activeSong.title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${activeSong.genre} • ${activeSong.bpm} BPM • ${activeSong.musicalKey}",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonTeal,
                        )
                        Text(
                            "Chords: ${activeSong.chordProgression.joinToString("  ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    Surface(
                        onClick = { onPlayPause(activeSong) },
                        shape = RoundedCornerShape(24.dp),
                        color = SunsetCoral,
                        modifier = Modifier.size(48.dp).testTag("studio_play_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                if (isCurrentPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isCurrentPlaying) "Pause" else "Play",
                                tint = Color.White,
                            )
                        }
                    }
                }
            }
        }

        // Song Structure Timeline Editor
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = ObsidianSurface,
                border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Structure Timeline", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        TextButton(
                            onClick = { showExtendDialog = true },
                            enabled = !studioBusy,
                            modifier = Modifier.testTag("studio_extend_button"),
                        ) {
                            Icon(Icons.Rounded.Add, null, tint = SunsetAmber, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Extend AI", color = SunsetAmber)
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(activeSong.sections) { idx, sec ->
                            val isActive = playback.song?.id == activeSong.id && playback.activeSectionIndex == idx
                            val blockColor = when {
                                sec.name.contains("Chorus", true) -> SunsetCoral
                                sec.name.contains("Drop", true) -> ElectricRose
                                sec.name.contains("Bridge", true) -> SoftViolet
                                sec.name.contains("Intro", true) || sec.name.contains("Outro", true) -> NeonTeal
                                else -> SunsetAmber
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isActive) blockColor.copy(alpha = 0.25f) else ObsidianSurfaceHigh,
                                border = androidx.compose.foundation.BorderStroke(
                                    if (isActive) 1.5.dp else 1.dp,
                                    if (isActive) blockColor else ObsidianBorder
                                ),
                                modifier = Modifier
                                    .width((sec.bars * 16L).coerceIn(104L, 176L).toInt().dp)
                                    .clickable { onJumpToSection(activeSong, idx) },
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            sec.name,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = blockColor,
                                            maxLines = 1,
                                            modifier = Modifier.weight(1f),
                                        )
                                        IconButton(
                                            onClick = { rewriteIndex = idx },
                                            modifier = Modifier.size(48.dp),
                                        ) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Rewrite section", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    Text("${sec.bars} bars • Energy ${sec.energy}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.height(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(ObsidianBorder),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(sec.energy / 100f)
                                                .height(5.dp)
                                                .background(blockColor),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Real-Time Multi-Track Stem Mixer
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = ObsidianSurface,
                border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Stem Mixer (Live Audio)", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text("M = Mute • S = Solo", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    StemChannelRow(
                        label = "Vocals Guide",
                        stemKey = "vocals",
                        color = ElectricRose,
                        volume = mixer.vocalsVol,
                        muted = mixer.mutedStems.contains("vocals"),
                        soloed = mixer.soloedStems.contains("vocals"),
                        onVolumeChange = { v -> onUpdateMixer { it.copy(vocalsVol = v) } },
                        onToggleMute = { onUpdateMixer { it.copy(mutedStems = toggleSet(it.mutedStems, "vocals")) } },
                        onToggleSolo = { onUpdateMixer { it.copy(soloedStems = toggleSet(it.soloedStems, "vocals")) } },
                    )
                    StemChannelRow(
                        label = "Drums & Perc",
                        stemKey = "drums",
                        color = SunsetCoral,
                        volume = mixer.drumsVol,
                        muted = mixer.mutedStems.contains("drums"),
                        soloed = mixer.soloedStems.contains("drums"),
                        onVolumeChange = { v -> onUpdateMixer { it.copy(drumsVol = v) } },
                        onToggleMute = { onUpdateMixer { it.copy(mutedStems = toggleSet(it.mutedStems, "drums")) } },
                        onToggleSolo = { onUpdateMixer { it.copy(soloedStems = toggleSet(it.soloedStems, "drums")) } },
                    )
                    StemChannelRow(
                        label = "Analog Bass",
                        stemKey = "bass",
                        color = SoftViolet,
                        volume = mixer.bassVol,
                        muted = mixer.mutedStems.contains("bass"),
                        soloed = mixer.soloedStems.contains("bass"),
                        onVolumeChange = { v -> onUpdateMixer { it.copy(bassVol = v) } },
                        onToggleMute = { onUpdateMixer { it.copy(mutedStems = toggleSet(it.mutedStems, "bass")) } },
                        onToggleSolo = { onUpdateMixer { it.copy(soloedStems = toggleSet(it.soloedStems, "bass")) } },
                    )
                    StemChannelRow(
                        label = "Chord Pads",
                        stemKey = "chords",
                        color = NeonTeal,
                        volume = mixer.chordsVol,
                        muted = mixer.mutedStems.contains("chords"),
                        soloed = mixer.soloedStems.contains("chords"),
                        onVolumeChange = { v -> onUpdateMixer { it.copy(chordsVol = v) } },
                        onToggleMute = { onUpdateMixer { it.copy(mutedStems = toggleSet(it.mutedStems, "chords")) } },
                        onToggleSolo = { onUpdateMixer { it.copy(soloedStems = toggleSet(it.soloedStems, "chords")) } },
                    )
                    StemChannelRow(
                        label = "Lead Synth",
                        stemKey = "lead",
                        color = SunsetAmber,
                        volume = mixer.leadVol,
                        muted = mixer.mutedStems.contains("lead"),
                        soloed = mixer.soloedStems.contains("lead"),
                        onVolumeChange = { v -> onUpdateMixer { it.copy(leadVol = v) } },
                        onToggleMute = { onUpdateMixer { it.copy(mutedStems = toggleSet(it.mutedStems, "lead")) } },
                        onToggleSolo = { onUpdateMixer { it.copy(soloedStems = toggleSet(it.soloedStems, "lead")) } },
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Vocal Lyric Guide (TTS)", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(
                            checked = mixer.vocalGuideEnabled,
                            onCheckedChange = { on -> onUpdateMixer { it.copy(vocalGuideEnabled = on) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = ElectricRose),
                        )
                    }
                }
            }
        }

        // Tempo & Key Pitch Transpose
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = ObsidianSurface,
                border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Master Tuning & Tempo", style = MaterialTheme.typography.titleMedium)
                    Column {
                        Row(Modifier.fillMaxWidth()) {
                            Text("Tempo", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text("${activeSong.bpm} BPM", style = MaterialTheme.typography.labelSmall, color = SunsetAmber)
                        }
                        Slider(
                            value = activeSong.bpm.toFloat(),
                            onValueChange = { v -> onUpdateSongLocal { it.copy(bpm = v.toLong()) } },
                            valueRange = 60f..180f,
                            colors = SliderDefaults.colors(thumbColor = SunsetAmber, activeTrackColor = SunsetAmber),
                        )
                    }
                    Column {
                        Row(Modifier.fillMaxWidth()) {
                            Text("Key Transpose (Live Pitch)", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text(
                                "${if (activeSong.transpose > 0) "+" else ""}${activeSong.transpose} st",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonTeal,
                            )
                        }
                        Slider(
                            value = activeSong.transpose.toFloat(),
                            onValueChange = { v -> onUpdateSongLocal { it.copy(transpose = v.toLong()) } },
                            valueRange = -12f..12f,
                            steps = 23,
                            colors = SliderDefaults.colors(thumbColor = NeonTeal, activeTrackColor = NeonTeal),
                        )
                    }
                }
            }
        }

        // Studio Action Buttons: Overdub Voice, Remix, Export WAV
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        if (isRecordingOverdub) {
                            onStopOverdub()
                        } else {
                            val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                            if (ok) onStartOverdub()
                            else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("studio_overdub_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        if (isRecordingOverdub) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        null,
                        tint = if (isRecordingOverdub) ElectricRose else SunsetCoral,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (isRecordingOverdub) "Stop" else "Overdub")
                }
                OutlinedButton(
                    onClick = { onRemixSong(activeSong) },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("studio_remix_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = SunsetAmber, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Remix")
                }
                OutlinedButton(
                    onClick = { onExportWav(activeSong) },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("studio_export_wav_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Rounded.Download, null, tint = NeonTeal, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Export")
                }
            }
        }

        // Editable Lyrics Sheet
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = ObsidianSurface,
                border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Lyrics & Arrangement Notes", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = activeSong.lyrics,
                        onValueChange = { v -> onUpdateSongLocal { it.copy(lyrics = v) } },
                        enabled = isOwner,
                        minLines = 5,
                        maxLines = 12,
                        placeholder = { Text("Instrumental track (no vocals)") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }

    if (showExtendDialog) {
        var dir by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showExtendDialog = false },
            title = { Text("Extend Song with AI") },
            text = {
                OutlinedTextField(
                    value = dir,
                    onValueChange = { dir = it },
                    label = { Text("Direction (e.g., soaring final chorus, acoustic outro)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = { showExtendDialog = false; onExtendSong(dir) }) {
                    Text("Extend")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExtendDialog = false }) { Text("Cancel") }
            },
        )
    }

    val secToRewrite = rewriteIndex
    if (secToRewrite != null) {
        var instruction by remember { mutableStateOf("") }
        val name = activeSong.sections.getOrNull(secToRewrite)?.name ?: "Section"
        AlertDialog(
            onDismissRequest = { rewriteIndex = null },
            title = { Text("Rewrite $name") },
            text = {
                OutlinedTextField(
                    value = instruction,
                    onValueChange = { instruction = it },
                    label = { Text("What should change?") },
                    placeholder = { Text("Make the hook catchier, softer mood, add imagery...") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = { rewriteIndex = null; onRewriteSection(secToRewrite, instruction) }) {
                    Text("Rewrite")
                }
            },
            dismissButton = {
                TextButton(onClick = { rewriteIndex = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun StemChannelRow(
    label: String,
    stemKey: String,
    color: Color,
    volume: Float,
    muted: Boolean,
    soloed: Boolean,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onToggleSolo: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(if (muted) ObsidianBorder else color),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(88.dp),
            maxLines = 1,
        )
        Slider(
            value = volume,
            onValueChange = onVolumeChange,
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = color,
                activeTrackColor = if (muted) ObsidianBorder else color,
            ),
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(4.dp))
        Surface(
            onClick = onToggleMute,
            shape = RoundedCornerShape(8.dp),
            color = if (muted) MaterialTheme.colorScheme.error else ObsidianSurfaceHigh,
            modifier = Modifier.minimumInteractiveComponentSize().size(36.dp).testTag("mute_$stemKey"),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text("M", style = MaterialTheme.typography.labelLarge, color = if (muted) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(4.dp))
        Surface(
            onClick = onToggleSolo,
            shape = RoundedCornerShape(8.dp),
            color = if (soloed) SunsetAmber else ObsidianSurfaceHigh,
            modifier = Modifier.minimumInteractiveComponentSize().size(36.dp).testTag("solo_$stemKey"),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text("S", style = MaterialTheme.typography.labelLarge, color = if (soloed) Color.Black else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun toggleSet(set: Set<String>, item: String): Set<String> =
    if (set.contains(item)) set - item else set + item
