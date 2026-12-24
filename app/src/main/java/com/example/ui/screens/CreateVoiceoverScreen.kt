package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.StudioSettingsEntity
import com.example.data.model.ChunkStatus
import com.example.data.model.EngineDiagnostics
import com.example.data.model.ExportFormat
import com.example.data.model.Formatters
import com.example.data.model.GenerationState
import com.example.data.model.ParagraphItem
import com.example.data.model.PlaybackState
import com.example.data.model.TtsVoiceInfo
import com.example.ui.components.AudioPlayerCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.LiveEqualizerPulse
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioCardContainer
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.BlueContainer
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.RoseContainer
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioCardElevated
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioRose
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletContainer
import com.example.ui.theme.VioletSoft
import com.example.viewmodel.EditorUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateVoiceoverScreen(
    editor: EditorUiState,
    generation: GenerationState,
    playback: PlaybackState,
    diagnostics: EngineDiagnostics,
    settings: StudioSettingsEntity,
    voices: List<TtsVoiceInfo>,
    onTitleChange: (String) -> Unit,
    onScriptChange: (String) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onPitchChange: (Float) -> Unit,
    onChunkSizeChange: (Int) -> Unit,
    onToggleConsistency: (Boolean) -> Unit,
    onSelectDefaultVoice: (String) -> Unit,
    onApplyVoiceToAll: (String) -> Unit,
    onSetParagraphVoice: (Int, String?) -> Unit,
    onNewProject: () -> Unit,
    onLoadSample: () -> Unit,
    onClearScript: () -> Unit,
    onImportTxt: () -> Unit,
    onOpenVoiceLibrary: () -> Unit,
    onGenerate: (Boolean) -> Unit,
    onPauseGeneration: () -> Unit,
    onResumeGeneration: () -> Unit,
    onCancelGeneration: () -> Unit,
    onRetryParagraph: (Int) -> Unit,
    onPreviewParagraph: (ParagraphItem) -> Unit,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onPlaybackSpeedChange: (Float) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onExport: (ExportFormat) -> Unit,
    onRetryEngine: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val clipboard = LocalClipboardManager.current
    var showVoiceSettings by remember { mutableStateOf(true) }
    var voicePickerForChunk by remember { mutableStateOf<Int?>(null) } // null=closed, -1=global, >=0=chunk index
    var confirmClear by remember { mutableStateOf(false) }

    val activeVoice = remember(voices, editor.defaultVoiceId) {
        voices.firstOrNull { it.id == editor.defaultVoiceId }
    }
    val selectedVoiceIsAi = remember(activeVoice, editor.defaultVoiceId) {
        activeVoice?.source == com.example.data.model.VoiceSource.GEMINI_AI ||
            activeVoice?.source == com.example.data.model.VoiceSource.CUSTOM_AI ||
            editor.defaultVoiceId.startsWith("gemini:") ||
            editor.defaultVoiceId.startsWith("custom:")
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 920.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + Auto-save badge + New button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Create Voiceover",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Save,
                            contentDescription = null,
                            tint = StudioEmerald,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = editor.autoSaveStatus,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
                OutlinedButton(
                    onClick = onNewProject,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp).testTag("create_new_project_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NoteAdd,
                        contentDescription = null,
                        tint = ElectricBlue,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New", color = TextPrimary)
                }
            }
        }

        // Project Title Input
        item {
            OutlinedTextField(
                value = editor.title,
                onValueChange = onTitleChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("project_title_input"),
                label = { Text("Project Title") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricViolet,
                    unfocusedBorderColor = StudioBorder,
                    focusedContainerColor = StudioCard,
                    unfocusedContainerColor = StudioCard,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                )
            )
        }

        // Script Editor Card
        item {
            StudioCardContainer(contentPadding = PaddingValues(14.dp)) {
                // Toolbar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EditorChipAction(
                        label = "Paste",
                        icon = Icons.Rounded.ContentPaste,
                        onClick = {
                            val pasted = clipboard.getText()?.text.orEmpty()
                            if (pasted.isNotBlank()) {
                                val next = if (editor.scriptText.isBlank()) pasted else "${editor.scriptText}\n\n$pasted"
                                onScriptChange(next)
                            }
                        }
                    )
                    EditorChipAction(
                        label = "Import TXT",
                        icon = Icons.Rounded.FileUpload,
                        onClick = onImportTxt,
                        accent = ElectricBlue
                    )
                    EditorChipAction(
                        label = "Sample",
                        icon = Icons.Rounded.Description,
                        onClick = onLoadSample,
                        accent = VioletSoft
                    )
                    EditorChipAction(
                        label = "Clear",
                        icon = Icons.Rounded.DeleteOutline,
                        onClick = {
                            if (editor.scriptText.isNotBlank()) confirmClear = true
                        },
                        accent = StudioRose
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = editor.scriptText,
                    onValueChange = onScriptChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 190.dp, max = 380.dp)
                        .testTag("script_editor_input"),
                    placeholder = {
                        Text(
                            text = "Write or paste your YouTube script here.\n\nSeparate paragraphs with line breaks for automatic chunk detection and paragraph-level voice control. No daily character limits.",
                            color = TextMuted
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricViolet,
                        unfocusedBorderColor = StudioBorder,
                        focusedContainerColor = StudioCardElevated.copy(alpha = 0.65f),
                        unfocusedContainerColor = StudioCardElevated.copy(alpha = 0.45f),
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Live Stats Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${editor.wordCount} words  •  ${editor.charCount} chars",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                    Text(
                        text = "${editor.chunks.size} chunks  •  ~${Formatters.formatDuration(editor.estimatedDurationMs)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricBlue
                    )
                }
            }
        }

        // Collapsible Voice & Synthesis Settings Card
        item {
            StudioCardContainer(contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showVoiceSettings = !showVoiceSettings }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, tint = ElectricViolet)
                        Text(
                            text = "Voice & Synthesis Settings",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    Icon(
                        imageVector = if (showVoiceSettings) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = "Toggle voice settings",
                        tint = TextSecondary
                    )
                }

                AnimatedVisibility(visible = showVoiceSettings) {
                    Column(modifier = Modifier.padding(top = 12.dp)) {
                        // Project voice selector
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(StudioCardElevated)
                                .border(1.dp, StudioBorder, RoundedCornerShape(14.dp))
                                .clickable { voicePickerForChunk = -1 }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = ElectricBlue)
                                Column {
                                    Text(
                                        text = activeVoice?.displayName ?: "Choose a voice",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = activeVoice?.let {
                                            "${it.countryLabel} • ${it.source.badgeLabel}"
                                        } ?: "${voices.size} voices available",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                            TextButton(onClick = onOpenVoiceLibrary) {
                                Text("Library", color = ElectricBlue)
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Speaking Speed
                        LabeledSlider(
                            label = "Speaking Speed",
                            valueText = String.format("%.2fx", editor.speechSpeed),
                            value = editor.speechSpeed,
                            range = 0.5f..2.0f,
                            accent = ElectricViolet,
                            onValueChange = onSpeedChange
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        // Pitch Control
                        LabeledSlider(
                            label = "Pitch",
                            valueText = String.format("%.2fx", editor.speechPitch),
                            value = editor.speechPitch,
                            range = 0.5f..1.8f,
                            accent = ElectricBlue,
                            onValueChange = onPitchChange
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        // Chunk Size Control
                        LabeledSlider(
                            label = "Chunk Size",
                            valueText = "${editor.chunkSizeChars} chars",
                            value = editor.chunkSizeChars.toFloat(),
                            range = 120f..600f,
                            accent = StudioEmerald,
                            onValueChange = { onChunkSizeChange(it.toInt()) }
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Voice Consistency Toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Lock single voice across project",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Overrides paragraph voice selections for consistent narration.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Switch(
                                checked = settings.enforceProjectVoiceConsistency,
                                onCheckedChange = onToggleConsistency,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = ElectricViolet
                                )
                            )
                        }
                    }
                }
            }
        }

        // Generation Controls & Live Progress Card
        item {
            StudioCardContainer(
                borderColor = if (generation.isRunning) ElectricBlue.copy(alpha = 0.6f) else StudioBorder,
                containerColor = StudioCardElevated
            ) {
                if (generation.isRunning) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = generation.statusMessage.ifBlank { "Generating speech..." },
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                            Text(
                                text = "Paragraph ${(generation.currentChunkIndex + 1).coerceAtLeast(1)} of ${generation.totalChunks} • ${generation.completedChunks} done",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricBlue
                            )
                        }
                        Text(
                            text = "${generation.progressPercent}%",
                            style = MaterialTheme.typography.headlineSmall,
                            color = ElectricBlue
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { (generation.progressPercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape),
                        color = ElectricBlue,
                        trackColor = StudioBorder
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LiveEqualizerPulse(isActive = !generation.isPaused, height = 22.dp)
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { if (generation.isPaused) onResumeGeneration() else onPauseGeneration() },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("pause_resume_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                imageVector = if (generation.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                contentDescription = null,
                                tint = ElectricBlue
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (generation.isPaused) "Resume" else "Pause", color = TextPrimary)
                        }
                        OutlinedButton(
                            onClick = onCancelGeneration,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("cancel_generation_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, tint = StudioRose)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Cancel", color = StudioRose)
                        }
                    }
                } else {
                    val pendingOrFailed = editor.chunks.count { it.status != ChunkStatus.COMPLETED }
                    val hasCompleted = editor.chunks.any { it.status == ChunkStatus.COMPLETED }

                    GradientPrimaryButton(
                        text = when {
                            !selectedVoiceIsAi && diagnostics.isInitializing -> "Initializing Speech Engine..."
                            hasCompleted && pendingOrFailed > 0 -> "Generate Remaining ($pendingOrFailed)"
                            hasCompleted && pendingOrFailed == 0 -> "Regenerate Full Voiceover"
                            else -> "Generate Voiceover"
                        },
                        icon = Icons.Rounded.AutoAwesome,
                        enabled = editor.scriptText.isNotBlank() && (selectedVoiceIsAi || diagnostics.isTtsReady),
                        isLoading = !selectedVoiceIsAi && diagnostics.isInitializing,
                        onClick = { onGenerate(hasCompleted && pendingOrFailed > 0) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "generate_voiceover_button"
                    )

                    if (!selectedVoiceIsAi && diagnostics.initError != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = diagnostics.initError,
                            style = MaterialTheme.typography.bodySmall,
                            color = StudioRose
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onRetryEngine,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("retry_engine_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Retry Engine", color = TextPrimary)
                            }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(android.content.Intent("com.android.settings.TTS_SETTINGS"))
                                    }
                                },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("open_tts_settings_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("TTS Settings", color = VioletSoft)
                            }
                        }
                    } else if (!selectedVoiceIsAi && diagnostics.isTtsReady && voices.none { it.source == com.example.data.model.VoiceSource.ON_DEVICE }) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Using default system voice (${diagnostics.activeEngineLabel}). Tap Library to explore AI Studio voices.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    } else if (generation.statusMessage.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = generation.statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (generation.failedChunks > 0) StudioAmber else StudioEmerald
                        )
                    }
                }
            }
        }

        // Integrated Real Audio Player Card (when audio is loaded or generated)
        if (editor.combinedAudioPath != null || playback.activeAudioPath != null) {
            item {
                AudioPlayerCard(
                    playback = playback,
                    hasCombinedAudio = editor.combinedAudioPath != null,
                    isExporting = editor.isExporting,
                    onPlayPause = onPlayPause,
                    onSeek = onSeek,
                    onSpeedChange = onPlaybackSpeedChange,
                    onVolumeChange = onVolumeChange,
                    onExport = onExport
                )
            }
        }

        // Paragraph Chunks Breakdown
        if (editor.chunks.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Paragraph Chunks (${editor.chunks.size})",
                    subtitle = "Assign per-paragraph voices, preview audio, or retry failed segments"
                )
            }

            items(editor.chunks, key = { "${editor.projectId}_${it.index}_${it.text.hashCode()}" }) { chunk ->
                ParagraphChunkCard(
                    chunk = chunk,
                    voices = voices,
                    defaultVoiceId = editor.defaultVoiceId,
                    consistencyLocked = settings.enforceProjectVoiceConsistency,
                    isPlayingThis = playback.isPlaying && playback.activeParagraphIndex == chunk.index,
                    onPickVoice = { voicePickerForChunk = chunk.index },
                    onPreview = { onPreviewParagraph(chunk) },
                    onRetry = { onRetryParagraph(chunk.index) }
                )
            }
        }
    }

    // Clear Script confirmation dialog
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = StudioCardElevated,
            title = { Text("Clear script?", color = TextPrimary) },
            text = { Text("This clears the current editor text and unloads the preview track.", color = TextSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    onClearScript()
                }) { Text("Clear", color = StudioRose) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    // Voice Picker Bottom Sheet (global or per-paragraph)
    val pickerTarget = voicePickerForChunk
    if (pickerTarget != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { voicePickerForChunk = null },
            sheetState = sheetState,
            containerColor = StudioCard
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = if (pickerTarget == -1) "Select Project Voice" else "Voice for Paragraph ${pickerTarget + 1}",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (pickerTarget >= 0) {
                    TextButton(onClick = {
                        onSetParagraphVoice(pickerTarget, null)
                        voicePickerForChunk = null
                    }) {
                        Text("Use project default voice", color = ElectricBlue)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(voices, key = { it.id }) { voice ->
                        val isCurrent = if (pickerTarget == -1) {
                            voice.id == editor.defaultVoiceId
                        } else {
                            editor.chunks.getOrNull(pickerTarget)?.voiceIdOverride == voice.id
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isCurrent) VioletContainer else StudioCardElevated)
                                .border(
                                    1.dp,
                                    if (isCurrent) ElectricViolet else StudioBorder,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    if (pickerTarget == -1) {
                                        onSelectDefaultVoice(voice.id)
                                    } else {
                                        onSetParagraphVoice(pickerTarget, voice.id)
                                    }
                                    voicePickerForChunk = null
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = voice.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${voice.countryLabel} • ${voice.styleTag} • ${voice.source.badgeLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                            if (pickerTarget == -1) {
                                TextButton(onClick = {
                                    onApplyVoiceToAll(voice.id)
                                    voicePickerForChunk = null
                                }) {
                                    Text("All", color = ElectricBlue, style = MaterialTheme.typography.labelSmall)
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
private fun EditorChipAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    accent: Color = TextPrimary
) {
    Row(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(StudioCardElevated)
            .border(1.dp, StudioBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(17.dp))
        Text(text = label, style = MaterialTheme.typography.labelLarge, color = accent)
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text(text = valueText, style = MaterialTheme.typography.labelMedium, color = accent)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = StudioBorder
            )
        )
    }
}

@Composable
private fun ParagraphChunkCard(
    chunk: ParagraphItem,
    voices: List<TtsVoiceInfo>,
    defaultVoiceId: String,
    consistencyLocked: Boolean,
    isPlayingThis: Boolean,
    onPickVoice: () -> Unit,
    onPreview: () -> Unit,
    onRetry: () -> Unit
) {
    val effectiveVoiceId = if (consistencyLocked) defaultVoiceId else (chunk.voiceIdOverride ?: defaultVoiceId)
    val voiceLabel = voices.firstOrNull { it.id == effectiveVoiceId }?.displayName ?: "Default voice"

    val (pillText, pillColor, pillBg) = when (chunk.status) {
        ChunkStatus.PENDING -> Triple("READY", TextSecondary, StudioCardElevated)
        ChunkStatus.GENERATING -> Triple("SYNTHESIZING", ElectricBlue, BlueContainer)
        ChunkStatus.COMPLETED -> Triple("DONE • ${Formatters.formatDuration(chunk.durationMs)}", StudioEmerald, EmeraldContainer)
        ChunkStatus.FAILED -> Triple("FAILED", StudioRose, RoseContainer)
    }

    StudioCardContainer(
        borderColor = when (chunk.status) {
            ChunkStatus.GENERATING -> ElectricBlue
            ChunkStatus.FAILED -> StudioRose.copy(alpha = 0.6f)
            ChunkStatus.COMPLETED -> StudioEmerald.copy(alpha = 0.35f)
            ChunkStatus.PENDING -> StudioBorder
        },
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "PARAGRAPH ${chunk.index + 1} • ${chunk.text.length} chars",
                style = MaterialTheme.typography.labelMedium,
                color = TextMuted
            )
            StatusPill(
                text = pillText,
                color = pillColor,
                containerColor = pillBg,
                icon = when (chunk.status) {
                    ChunkStatus.COMPLETED -> Icons.Rounded.CheckCircle
                    ChunkStatus.FAILED -> Icons.Rounded.ErrorOutline
                    else -> null
                }
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = chunk.text,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis
        )
        if (!chunk.errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = chunk.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = StudioRose
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(StudioCardElevated)
                    .border(1.dp, StudioBorder, RoundedCornerShape(10.dp))
                    .clickable(enabled = !consistencyLocked, onClick = onPickVoice)
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = if (consistencyLocked) "Locked: $voiceLabel" else voiceLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (consistencyLocked) TextMuted else VioletSoft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            if (chunk.status == ChunkStatus.GENERATING) {
                Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = ElectricBlue
                    )
                }
            } else {
                if (chunk.status == ChunkStatus.COMPLETED && chunk.audioPath != null) {
                    IconButton(onClick = onPreview) {
                        Icon(
                            imageVector = if (isPlayingThis) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                            contentDescription = "Preview paragraph ${chunk.index + 1}",
                            tint = ElectricBlue
                        )
                    }
                }
                IconButton(onClick = onRetry) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Regenerate paragraph ${chunk.index + 1}",
                        tint = if (chunk.status == ChunkStatus.FAILED) StudioAmber else TextSecondary
                    )
                }
            }
        }
    }
}
