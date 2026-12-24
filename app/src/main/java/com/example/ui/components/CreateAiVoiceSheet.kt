package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.GeminiTtsEngine
import com.example.ui.theme.BlueContainer
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.RoseContainer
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
import com.example.viewmodel.VoiceDesignerState

private val toneOptions = listOf(
    "Warm", "Firm", "Upbeat", "Smooth", "Storyteller", "Calm",
    "Dramatic", "Informative", "Energetic", "Breezy", "Friendly", "Crisp"
)

private val accentOptions = listOf(
    "Neutral", "American", "British", "Australian", "Indian", "Irish", "Scottish"
)

private val genderOptions = listOf("Female", "Male", "Neutral")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateAiVoiceSheet(
    designerState: VoiceDesignerState,
    onDismiss: () -> Unit,
    onGeneratePreview: (
        baseVoiceName: String,
        accentTag: String,
        styleTag: String,
        stylePrompt: String,
        sampleText: String
    ) -> Unit,
    onReplayPreview: () -> Unit,
    onSaveVoice: (
        name: String,
        baseVoiceName: String,
        genderTag: String,
        accentTag: String,
        styleTag: String,
        stylePrompt: String,
        sampleText: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val presets = remember { GeminiTtsEngine.prebuiltPresets }

    var voiceName by remember { mutableStateOf("") }
    var selectedBaseName by remember { mutableStateOf("Kore") }
    var selectedGender by remember { mutableStateOf("Female") }
    var selectedTone by remember { mutableStateOf("Warm") }
    var selectedAccent by remember { mutableStateOf("Neutral") }
    var stylePrompt by remember { mutableStateOf("Speak naturally like a polished creator host with clear pacing and expressive warmth.") }
    var sampleText by remember { mutableStateOf("Hey everyone, welcome back! Let me show you how this custom voice sounds inside VoiceForge.") }

    val activePreset = remember(selectedBaseName) {
        presets.firstOrNull { it.voiceName == selectedBaseName } ?: presets.first()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StudioCard
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 760.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(VioletContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = ElectricViolet
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AI Voice Generator",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "Craft a custom neural voice and preview real audio",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            // Voice Name
            OutlinedTextField(
                value = voiceName,
                onValueChange = { voiceName = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_voice_name_input"),
                label = { Text("Voice Name") },
                placeholder = { Text("e.g., Documentary Narrator, Late Night Host", color = TextMuted) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricViolet,
                    unfocusedBorderColor = StudioBorder,
                    focusedContainerColor = StudioCardElevated,
                    unfocusedContainerColor = StudioCardElevated,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                )
            )

            // Base Neural Voice Selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Base Studio Voice (${activePreset.voiceName} • ${activePreset.styleTag})",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
                Text(
                    text = activePreset.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.forEach { preset ->
                        val selected = preset.voiceName == selectedBaseName
                        FilterChip(
                            selected = selected,
                            onClick = {
                                selectedBaseName = preset.voiceName
                                selectedGender = preset.genderTag
                            },
                            label = {
                                Text(
                                    text = "${preset.voiceName} (${preset.styleTag})",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VioletContainer,
                                selectedLabelColor = VioletSoft
                            )
                        )
                    }
                }
            }

            // Tone & Delivery Chips
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Tone & Energy", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    toneOptions.forEach { tone ->
                        FilterChip(
                            selected = selectedTone == tone,
                            onClick = { selectedTone = tone },
                            label = { Text(tone) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BlueContainer,
                                selectedLabelColor = ElectricBlue
                            )
                        )
                    }
                }
            }

            // Accent Chips
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Accent", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    accentOptions.forEach { accent ->
                        FilterChip(
                            selected = selectedAccent == accent,
                            onClick = { selectedAccent = accent },
                            label = { Text(accent) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldContainer,
                                selectedLabelColor = StudioEmerald
                            )
                        )
                    }
                }
            }

            // Gender Label Chips
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Voice Label", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    genderOptions.forEach { gender ->
                        FilterChip(
                            selected = selectedGender == gender,
                            onClick = { selectedGender = gender },
                            label = { Text(gender) }
                        )
                    }
                }
            }

            // Style Direction Prompt
            OutlinedTextField(
                value = stylePrompt,
                onValueChange = { stylePrompt = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_voice_prompt_input"),
                label = { Text("Voice Direction Prompt") },
                placeholder = { Text("Describe emotion, cadence, age vibe, or microphone feel", color = TextMuted) },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricBlue,
                    unfocusedBorderColor = StudioBorder,
                    focusedContainerColor = StudioCardElevated,
                    unfocusedContainerColor = StudioCardElevated,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                )
            )

            // Sample Text
            OutlinedTextField(
                value = sampleText,
                onValueChange = { sampleText = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_voice_sample_input"),
                label = { Text("Test Sample Phrase") },
                minLines = 2,
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricViolet,
                    unfocusedBorderColor = StudioBorder,
                    focusedContainerColor = StudioCardElevated,
                    unfocusedContainerColor = StudioCardElevated,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                )
            )

            // Live generation status / error / replay banner
            if (designerState.isGenerating || designerState.isSaving) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(BlueContainer)
                        .border(1.dp, ElectricBlue.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = ElectricBlue
                    )
                    Text(
                        text = designerState.statusMessage.ifBlank { "Generating voice..." },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )
                }
            } else if (!designerState.error.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(RoseContainer)
                        .border(1.dp, StudioRose.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = StudioRose,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = designerState.error,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )
                }
            } else if (designerState.previewAudioPath != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(EmeraldContainer)
                        .border(1.dp, StudioEmerald.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .clickable { onReplayPreview() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = StudioEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = designerState.statusMessage.ifBlank { "Sample ready — tap to replay" },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = "Replay voice preview",
                            tint = StudioEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                        Text("Play", style = MaterialTheme.typography.labelLarge, color = StudioEmerald)
                    }
                }
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onGeneratePreview(
                            selectedBaseName,
                            selectedAccent,
                            selectedTone,
                            stylePrompt,
                            sampleText
                        )
                    },
                    enabled = !designerState.isGenerating && !designerState.isSaving,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("generate_voice_preview_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = ElectricBlue,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Generate", color = TextPrimary)
                }

                GradientPrimaryButton(
                    text = "Save Voice",
                    icon = Icons.Rounded.AutoAwesome,
                    enabled = !designerState.isGenerating && !designerState.isSaving,
                    isLoading = designerState.isSaving,
                    onClick = {
                        onSaveVoice(
                            voiceName,
                            selectedBaseName,
                            selectedGender,
                            selectedAccent,
                            selectedTone,
                            stylePrompt,
                            sampleText
                        )
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "save_custom_voice_button"
                )
            }
        }
    }
}
