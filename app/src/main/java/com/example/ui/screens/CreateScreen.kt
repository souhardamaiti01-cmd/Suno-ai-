package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.audio.VoiceRecorderManager
import com.example.data.model.AiGenerationState
import com.example.data.model.GENRE_PRESETS
import com.example.data.model.MUSICAL_KEYS
import com.example.data.model.ModelTier
import com.example.data.model.STYLE_TAG_PRESETS
import com.example.data.model.VocalMode
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.components.WaveformBarVisualizer
import com.example.ui.theme.ElectricRose
import com.example.ui.theme.NeonTeal
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.SunsetAmber
import com.example.ui.theme.SunsetCoral
import com.example.ui.viewmodel.CreateDraftState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateScreen(
    draft: CreateDraftState,
    generationState: AiGenerationState,
    recorderManager: VoiceRecorderManager,
    isRecording: Boolean,
    recordingPeaks: List<Float>,
    recordingElapsedMs: Long,
    onUpdateDraft: ((CreateDraftState) -> CreateDraftState) -> Unit,
    onInspireMe: () -> Unit,
    onGenerateLyrics: (String) -> Unit,
    onCreateSong: () -> Unit,
    onClearError: () -> Unit,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onUploadAudio: (android.net.Uri) -> Unit,
) {
    val context = LocalContext.current
    var showLyricTopicDialog by remember { mutableStateOf(false) }
    var showKeyMenu by remember { mutableStateOf(false) }
    var showModelMenu by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onStartRecording()
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onUploadAudio(uri)
    }

    val isGenerating = generationState is AiGenerationState.Generating

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 190.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header + Model Picker + Simple/Custom Segmented Control
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Create", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        if (draft.remixedFromId != null) "Remix mode active" else "AI Song & Lyric Studio",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (draft.remixedFromId != null) SunsetAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Box {
                    Surface(
                        onClick = { showModelMenu = true },
                        shape = RoundedCornerShape(18.dp),
                        color = ObsidianSurfaceHigh,
                        border = androidx.compose.foundation.BorderStroke(1.dp, SunsetCoral.copy(alpha = 0.45f)),
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("model_picker_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = SunsetAmber, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(draft.modelTier.badge, style = MaterialTheme.typography.labelLarge, color = SunsetAmber)
                        }
                    }
                    DropdownMenu(expanded = showModelMenu, onDismissRequest = { showModelMenu = false }) {
                        ModelTier.entries.forEach { tier ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(tier.label, style = MaterialTheme.typography.titleMedium)
                                        Text(tier.subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                },
                                onClick = {
                                    onUpdateDraft { it.copy(modelTier = tier) }
                                    showModelMenu = false
                                },
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Simple / Custom Toggle
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianSurface,
                border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(modifier = Modifier.padding(4.dp)) {
                    ModeTabPill(
                        label = "Simple",
                        selected = !draft.customMode,
                        onClick = { onUpdateDraft { it.copy(customMode = false) } },
                        modifier = Modifier.weight(1f).testTag("mode_simple_tab"),
                    )
                    ModeTabPill(
                        label = "Custom Studio",
                        selected = draft.customMode,
                        onClick = { onUpdateDraft { it.copy(customMode = true) } },
                        modifier = Modifier.weight(1f).testTag("mode_custom_tab"),
                    )
                }
            }
        }

        // Audio Seed Bar (Record / Hum / Upload Audio or MIDI)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurface,
                border = androidx.compose.foundation.BorderStroke(1.dp, if (isRecording) ElectricRose else ObsidianBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = if (isRecording) ElectricRose else NeonTeal,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isRecording) "Recording audio seed... ${recordingElapsedMs / 1000}s"
                            else "Start from Audio, Hum or MIDI",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        if (draft.audioSeed != null && !isRecording) {
                            IconButton(
                                onClick = { onUpdateDraft { it.copy(audioSeed = null) } },
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove audio seed", modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    if (isRecording) {
                        Spacer(Modifier.height(10.dp))
                        WaveformBarVisualizer(
                            progress = 1f,
                            energies = recordingPeaks.ifEmpty { List(24) { 0.25f } },
                            activeColor = ElectricRose,
                            modifier = Modifier.fillMaxWidth().height(44.dp),
                        )
                    } else if (draft.audioSeed != null) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = NeonTeal.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.MusicNote, null, tint = NeonTeal, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(draft.audioSeed.label, style = MaterialTheme.typography.labelLarge, color = NeonTeal)
                                    Text(
                                        "Detected: ~${draft.audioSeed.estimatedBpm} BPM • ${draft.audioSeed.estimatedRootNote} • Energy ${draft.audioSeed.averageEnergy}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                if (isRecording) {
                                    onStopRecording()
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) onStartRecording()
                                    else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("record_hum_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(
                                if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                contentDescription = null,
                                tint = if (isRecording) ElectricRose else SunsetCoral,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (isRecording) "Stop" else "Record", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                audioPickerLauncher.launch(arrayOf("audio/*", "application/octet-stream"))
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("upload_audio_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.UploadFile, null, tint = NeonTeal, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Upload", maxLines = 1)
                        }
                    }
                }
            }
        }

        // Simple Mode: Song Description Prompt + Inspire Me
        if (!draft.customMode) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ObsidianSurface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Song Description", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            TextButton(
                                onClick = onInspireMe,
                                modifier = Modifier.testTag("inspire_me_button"),
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(16.dp), tint = SunsetAmber)
                                Spacer(Modifier.width(4.dp))
                                Text("Inspire Me", color = SunsetAmber)
                            }
                        }
                        OutlinedTextField(
                            value = draft.prompt,
                            onValueChange = { v -> onUpdateDraft { it.copy(prompt = v) } },
                            placeholder = {
                                Text("e.g., A slow country song about a truck that finally gave up, or a rainy Bengali monsoon melody...")
                            },
                            minLines = 4,
                            maxLines = 6,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = SunsetCoral,
                                unfocusedBorderColor = ObsidianBorder,
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("song_prompt_input"),
                        )
                    }
                }
            }
        } else {
            // Custom Mode: Title, Lyrics Editor + AI Lyricist, Structure tags
            item {
                OutlinedTextField(
                    value = draft.title,
                    onValueChange = { v -> onUpdateDraft { it.copy(title = v) } },
                    label = { Text("Song Title") },
                    placeholder = { Text("Give your track a name...") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ObsidianSurface,
                        unfocusedContainerColor = ObsidianSurface,
                        focusedBorderColor = SunsetCoral,
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("custom_title_input"),
                )
            }

            if (!draft.instrumental) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = ObsidianSurface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Lyrics", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                TextButton(
                                    onClick = { showLyricTopicDialog = true },
                                    enabled = !draft.isWritingLyrics,
                                    modifier = Modifier.testTag("write_ai_lyrics_button"),
                                ) {
                                    if (draft.isWritingLyrics) {
                                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = SunsetAmber)
                                    } else {
                                        Icon(Icons.Rounded.AutoAwesome, null, tint = SunsetAmber, modifier = Modifier.size(16.dp))
                                    }
                                    Spacer(Modifier.width(4.dp))
                                    Text("Write with AI", color = SunsetAmber)
                                }
                            }

                            // Section Tag quick inserters
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                val tags = listOf("[Verse 1]", "[Pre-Chorus]", "[Chorus]", "[Verse 2]", "[Bridge]", "[Drop]", "[Outro]")
                                items(tags) { tag ->
                                    Surface(
                                        onClick = {
                                            val prefix = if (draft.lyrics.isBlank()) "" else "\n\n"
                                            onUpdateDraft { it.copy(lyrics = "${it.lyrics}$prefix$tag\n") }
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = ObsidianSurfaceHigh,
                                        modifier = Modifier.minimumInteractiveComponentSize(),
                                    ) {
                                        Text(
                                            tag,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SunsetAmber,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = draft.lyrics,
                                onValueChange = { v -> onUpdateDraft { it.copy(lyrics = v) } },
                                placeholder = { Text("Paste your poem, lyrics, notes, or tap 'Write with AI'...") },
                                minLines = 5,
                                maxLines = 10,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = SunsetCoral,
                                    unfocusedBorderColor = ObsidianBorder,
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("custom_lyrics_input"),
                            )
                        }
                    }
                }
            }

            // Style & Exclude Style
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ObsidianSurface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Style of Music", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = draft.style,
                            onValueChange = { v -> onUpdateDraft { it.copy(style = v) } },
                            placeholder = { Text("e.g., dreamy synthwave, airy vocals, punchy 808s") },
                            maxLines = 2,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("custom_style_input"),
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            STYLE_TAG_PRESETS.take(10).forEach { tag ->
                                val active = draft.style.contains(tag, ignoreCase = true)
                                FilterChip(
                                    selected = active,
                                    onClick = {
                                        onUpdateDraft { cur ->
                                            val updated = if (active) {
                                                cur.style.replace(tag, "").replace(", ,", ",").trim(',', ' ')
                                            } else {
                                                if (cur.style.isBlank()) tag else "${cur.style.trim()}, $tag"
                                            }
                                            cur.copy(style = updated)
                                        }
                                    },
                                    label = { Text(tag, style = MaterialTheme.typography.labelMedium) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SunsetCoral.copy(alpha = 0.25f),
                                        selectedLabelColor = SunsetAmber,
                                    ),
                                )
                            }
                        }
                        OutlinedTextField(
                            value = draft.excludeStyles,
                            onValueChange = { v -> onUpdateDraft { it.copy(excludeStyles = v) } },
                            label = { Text("Exclude Styles (negative prompt)") },
                            placeholder = { Text("e.g., no heavy metal, no autotune") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("exclude_style_input"),
                        )
                    }
                }
            }

            // Vocal Mode, Key, BPM, Weirdness, Style Influence
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ObsidianSurface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Vocal & Studio Controls", style = MaterialTheme.typography.titleMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            VocalMode.entries.filter { it != VocalMode.INSTRUMENTAL }.forEach { vm ->
                                val selected = draft.vocalMode == vm && !draft.instrumental
                                FilterChip(
                                    selected = selected,
                                    onClick = { onUpdateDraft { it.copy(vocalMode = vm, instrumental = false) } },
                                    label = { Text(vm.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ElectricRose.copy(alpha = 0.25f),
                                        selectedLabelColor = ElectricRose,
                                    ),
                                )
                            }
                        }

                        // Key picker + BPM slider
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Key Signature", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Box {
                                OutlinedButton(
                                    onClick = { showKeyMenu = true },
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Text(draft.keyOverride ?: "Auto Key")
                                }
                                DropdownMenu(expanded = showKeyMenu, onDismissRequest = { showKeyMenu = false }) {
                                    DropdownMenuItem(
                                        text = { Text("Auto Key") },
                                        onClick = { onUpdateDraft { it.copy(keyOverride = null) }; showKeyMenu = false },
                                    )
                                    MUSICAL_KEYS.forEach { k ->
                                        DropdownMenuItem(
                                            text = { Text(k) },
                                            onClick = { onUpdateDraft { it.copy(keyOverride = k) }; showKeyMenu = false },
                                        )
                                    }
                                }
                            }
                        }

                        Column {
                            Row(Modifier.fillMaxWidth()) {
                                Text("Tempo (BPM)", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Text(
                                    text = "${draft.bpmOverride ?: "Auto"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SunsetAmber,
                                )
                            }
                            Slider(
                                value = (draft.bpmOverride ?: 118).toFloat(),
                                onValueChange = { v -> onUpdateDraft { it.copy(bpmOverride = v.toInt()) } },
                                valueRange = 60f..180f,
                                colors = SliderDefaults.colors(thumbColor = SunsetCoral, activeTrackColor = SunsetCoral),
                            )
                        }

                        Column {
                            Row(Modifier.fillMaxWidth()) {
                                Text("Weirdness", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Text("${draft.weirdness.toInt()}%", style = MaterialTheme.typography.labelSmall, color = ElectricRose)
                            }
                            Slider(
                                value = draft.weirdness,
                                onValueChange = { v -> onUpdateDraft { it.copy(weirdness = v) } },
                                valueRange = 0f..100f,
                                colors = SliderDefaults.colors(thumbColor = ElectricRose, activeTrackColor = ElectricRose),
                            )
                        }

                        Column {
                            Row(Modifier.fillMaxWidth()) {
                                Text("Style Influence", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Text("${draft.styleInfluence.toInt()}%", style = MaterialTheme.typography.labelSmall, color = NeonTeal)
                            }
                            Slider(
                                value = draft.styleInfluence,
                                onValueChange = { v -> onUpdateDraft { it.copy(styleInfluence = v) } },
                                valueRange = 0f..100f,
                                colors = SliderDefaults.colors(thumbColor = NeonTeal, activeTrackColor = NeonTeal),
                            )
                        }
                    }
                }
            }
        }

        // Genre Picker (available in both Simple & Custom)
        item {
            Text("Genre", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(GENRE_PRESETS.filter { it != "All" }) { genre ->
                    val selected = draft.genre == genre
                    FilterChip(
                        selected = selected,
                        onClick = { onUpdateDraft { it.copy(genre = genre) } },
                        label = { Text(genre) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SunsetCoral,
                            selectedLabelColor = Color.White,
                            containerColor = ObsidianSurface,
                        ),
                    )
                }
            }
        }

        // Instrumental & Publish Toggles
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurface,
                border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.LibraryMusic, null, tint = NeonTeal)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Instrumental Only", style = MaterialTheme.typography.titleMedium)
                            Text("Beats & backing track without vocals", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = draft.instrumental,
                            onCheckedChange = { checked -> onUpdateDraft { it.copy(instrumental = checked) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = NeonTeal),
                            modifier = Modifier.testTag("instrumental_toggle"),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, null, tint = SunsetAmber)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Publish to Community Explore", style = MaterialTheme.typography.titleMedium)
                            Text("Let other Sonora listeners play & remix", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = draft.publishImmediately,
                            onCheckedChange = { checked -> onUpdateDraft { it.copy(publishImmediately = checked) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = SunsetCoral),
                            modifier = Modifier.testTag("publish_toggle"),
                        )
                    }
                }
            }
        }

        // Generation Status / Error Card
        item {
            AnimatedVisibility(visible = generationState is AiGenerationState.Generating) {
                val label = (generationState as? AiGenerationState.Generating)?.stageLabel.orEmpty()
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SunsetCoral.copy(alpha = 0.14f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, SunsetCoral.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(label, style = MaterialTheme.typography.titleMedium, color = SunsetAmber)
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
                            color = SunsetCoral,
                            trackColor = ObsidianBorder,
                        )
                    }
                }
            }
            AnimatedVisibility(visible = generationState is AiGenerationState.Error) {
                val msg = (generationState as? AiGenerationState.Error)?.message.orEmpty()
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            msg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onClearError) { Text("Dismiss") }
                    }
                }
            }
        }

        // Primary Create Button
        item {
            PrimaryGradientButton(
                text = if (draft.remixedFromId != null) "Generate Remix" else "Create Song",
                onClick = onCreateSong,
                enabled = !isGenerating,
                isLoading = isGenerating,
                modifier = Modifier.fillMaxWidth().testTag("create_song_submit_button"),
            )
        }
    }

    if (showLyricTopicDialog) {
        var topic by remember { mutableStateOf(draft.prompt) }
        AlertDialog(
            onDismissRequest = { showLyricTopicDialog = false },
            title = { Text("AI Lyricist") },
            text = {
                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("Topic, poem, notes, or mood") },
                    placeholder = { Text("e.g., Turn my study notes on gravity into a catchy rap...") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("ai_lyric_topic_input"),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLyricTopicDialog = false
                        onGenerateLyrics(topic)
                    },
                    modifier = Modifier.testTag("confirm_ai_lyrics_button"),
                ) {
                    Text("Write Lyrics")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLyricTopicDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun ModeTabPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) Brush.horizontalGradient(listOf(SunsetCoral, ElectricRose))
                else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
