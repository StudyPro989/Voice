package com.example.ui.screens

import android.content.Intent
import android.speech.tts.TextToSpeech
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.EngineDiagnostics
import com.example.data.model.TtsVoiceInfo
import com.example.data.model.VoiceFilters
import com.example.data.model.VoiceSource
import com.example.ui.components.CreateAiVoiceSheet
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioCardContainer
import com.example.ui.components.StudioEmptyState
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.BlueContainer
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldContainer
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
import com.example.viewmodel.VoiceDesignerState

@Composable
fun VoiceLibraryScreen(
    allVoices: List<TtsVoiceInfo>,
    filteredVoices: List<TtsVoiceInfo>,
    selectedVoiceId: String,
    filters: VoiceFilters,
    diagnostics: EngineDiagnostics,
    previewingVoiceId: String?,
    voiceDesigner: VoiceDesignerState,
    openDesignerTrigger: Int = 0,
    onFiltersChange: ((VoiceFilters) -> VoiceFilters) -> Unit,
    onToggleFavorite: (TtsVoiceInfo) -> Unit,
    onPreviewVoice: (TtsVoiceInfo) -> Unit,
    onSelectVoice: (TtsVoiceInfo) -> Unit,
    onReloadVoices: () -> Unit,
    onGenerateCustomVoicePreview: (
        baseVoiceName: String,
        accentTag: String,
        styleTag: String,
        stylePrompt: String,
        sampleText: String
    ) -> Unit,
    onReplayCustomVoicePreview: () -> Unit,
    onSaveCustomVoice: (
        name: String,
        baseVoiceName: String,
        genderTag: String,
        accentTag: String,
        styleTag: String,
        stylePrompt: String,
        sampleText: String,
        onDone: () -> Unit
    ) -> Unit,
    onDeleteCustomVoice: (TtsVoiceInfo) -> Unit,
    onResetVoiceDesigner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showCreateSheet by remember { mutableStateOf(false) }
    var voicePendingDelete by remember { mutableStateOf<TtsVoiceInfo?>(null) }

    LaunchedEffect(openDesignerTrigger) {
        if (openDesignerTrigger > 0) {
            onResetVoiceDesigner()
            showCreateSheet = true
        }
    }

    val customCount = remember(allVoices) { allVoices.count { it.source == VoiceSource.CUSTOM_AI } }
    val aiStudioCount = remember(allVoices) { allVoices.count { it.source == VoiceSource.GEMINI_AI } }
    val deviceCount = remember(allVoices) { allVoices.count { it.source == VoiceSource.ON_DEVICE } }

    val availableLanguages = remember(allVoices) {
        allVoices.map { it.languageCode to it.languageLabel }
            .distinctBy { it.first }
            .sortedBy { it.second }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 920.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Voice Studio",
                subtitle = "$aiStudioCount AI Studio • $customCount custom • $deviceCount on-device",
                trailing = {
                    IconButton(
                        onClick = onReloadVoices,
                        modifier = Modifier.testTag("voices_reload_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Reload voices",
                            tint = ElectricBlue
                        )
                    }
                }
            )
        }

        // AI Voice Generator Hero Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(VioletContainer, BlueContainer.copy(alpha = 0.72f))
                        )
                    )
                    .border(1.dp, ElectricViolet.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(ElectricViolet.copy(alpha = 0.25f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = VioletSoft
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Generate Your Own AI Voice",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Design a custom voice with tone, accent, and style direction — preview real neural audio and save it for every script.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    GradientPrimaryButton(
                        text = "Create AI Voice",
                        icon = Icons.Rounded.GraphicEq,
                        onClick = {
                            onResetVoiceDesigner()
                            showCreateSheet = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "open_create_ai_voice_button"
                    )
                }
            }
        }

        // Search input
        item {
            OutlinedTextField(
                value = filters.query,
                onValueChange = { q -> onFiltersChange { it.copy(query = q) } },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voices_search_input"),
                placeholder = { Text("Search voice name, style, accent...", color = TextMuted) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = TextSecondary) },
                trailingIcon = {
                    if (filters.query.isNotEmpty()) {
                        IconButton(onClick = { onFiltersChange { it.copy(query = "") } }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = TextSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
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

        // Source Filter Chips Row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filters.sourceFilter == "ALL",
                    onClick = { onFiltersChange { it.copy(sourceFilter = "ALL") } },
                    label = { Text("All (${allVoices.size})") }
                )
                FilterChip(
                    selected = filters.sourceFilter == "GEMINI_AI",
                    onClick = { onFiltersChange { it.copy(sourceFilter = "GEMINI_AI") } },
                    label = { Text("AI Studio ($aiStudioCount)") },
                    leadingIcon = {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = BlueContainer,
                        selectedLabelColor = ElectricBlue,
                        selectedLeadingIconColor = ElectricBlue
                    )
                )
                FilterChip(
                    selected = filters.sourceFilter == "CUSTOM_AI",
                    onClick = { onFiltersChange { it.copy(sourceFilter = "CUSTOM_AI") } },
                    label = { Text("My Voices ($customCount)") },
                    leadingIcon = {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = VioletContainer,
                        selectedLabelColor = VioletSoft,
                        selectedLeadingIconColor = ElectricViolet
                    )
                )
                FilterChip(
                    selected = filters.sourceFilter == "ON_DEVICE",
                    onClick = { onFiltersChange { it.copy(sourceFilter = "ON_DEVICE") } },
                    label = { Text("On-Device ($deviceCount)") },
                    leadingIcon = {
                        Icon(Icons.Rounded.OfflinePin, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmeraldContainer,
                        selectedLabelColor = StudioEmerald,
                        selectedLeadingIconColor = StudioEmerald
                    )
                )
            }
        }

        // Secondary Filters (Favorites, Gender)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filters.favoritesOnly,
                    onClick = { onFiltersChange { it.copy(favoritesOnly = !it.favoritesOnly) } },
                    label = { Text("Favorites") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Favorite, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = VioletContainer,
                        selectedLabelColor = VioletSoft,
                        selectedLeadingIconColor = ElectricViolet
                    )
                )
                listOf("ALL" to "All Genders", "Female" to "Female", "Male" to "Male").forEach { (key, label) ->
                    FilterChip(
                        selected = filters.genderTag == key,
                        onClick = { onFiltersChange { it.copy(genderTag = key) } },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BlueContainer,
                            selectedLabelColor = ElectricBlue
                        )
                    )
                }
            }
        }

        // Language chips when multiple languages exist
        if (availableLanguages.size > 1) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = filters.languageCode == "ALL",
                        onClick = { onFiltersChange { it.copy(languageCode = "ALL") } },
                        label = { Text("All Languages") }
                    )
                    availableLanguages.forEach { (code, label) ->
                        FilterChip(
                            selected = filters.languageCode == code,
                            onClick = { onFiltersChange { it.copy(languageCode = code) } },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }

        // Show OS voice pack helper only when browsing On-Device voices
        if (filters.sourceFilter == "ON_DEVICE") {
            item {
                StudioCardContainer(
                    borderColor = StudioEmerald.copy(alpha = 0.35f),
                    containerColor = EmeraldContainer.copy(alpha = 0.35f),
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Offline Voice Packs",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                            Text(
                                text = "Engine: ${diagnostics.activeEngineLabel}. Download offline voice packs from your Android speech settings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)
                                runCatching { context.startActivity(intent) }
                                    .onFailure {
                                        runCatching { context.startActivity(Intent("com.android.settings.TTS_SETTINGS")) }
                                    }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                tint = StudioEmerald,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Get Packs", color = TextPrimary, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        if (filteredVoices.isEmpty()) {
            item {
                val emptyTitle = if (filters.sourceFilter == "CUSTOM_AI") {
                    "No custom voices yet"
                } else {
                    "No matching voices"
                }
                val emptyMsg = if (filters.sourceFilter == "CUSTOM_AI") {
                    "Tap Create AI Voice above to design your first custom neural voice with tone, accent, and style direction."
                } else {
                    "Try clearing your search or switching voice source filters."
                }
                StudioEmptyState(
                    title = emptyTitle,
                    message = emptyMsg,
                    actionLabel = if (filters.sourceFilter == "CUSTOM_AI") "Create AI Voice" else "Reset Filters",
                    onAction = {
                        if (filters.sourceFilter == "CUSTOM_AI") {
                            onResetVoiceDesigner()
                            showCreateSheet = true
                        } else {
                            onFiltersChange { VoiceFilters() }
                        }
                    }
                )
            }
        } else {
            items(filteredVoices, key = { it.id }) { voice ->
                val isSelected = voice.id == selectedVoiceId
                val isPreviewing = previewingVoiceId == voice.id

                val (sourceLabel, sourceColor, sourceBg, sourceIcon) = when (voice.source) {
                    VoiceSource.CUSTOM_AI -> Quad(
                        "CUSTOM AI",
                        VioletSoft,
                        VioletContainer,
                        Icons.Rounded.GraphicEq
                    )
                    VoiceSource.GEMINI_AI -> Quad(
                        "AI STUDIO",
                        ElectricBlue,
                        BlueContainer,
                        Icons.Rounded.AutoAwesome
                    )
                    VoiceSource.ON_DEVICE -> if (voice.isOffline) {
                        Quad("ON-DEVICE", StudioEmerald, EmeraldContainer, Icons.Rounded.OfflinePin)
                    } else {
                        Quad("NETWORK", StudioAmber, AmberContainer, Icons.Rounded.CloudQueue)
                    }
                }

                StudioCardContainer(
                    containerColor = if (isSelected) StudioCardElevated else StudioCard,
                    borderColor = if (isSelected) ElectricViolet else StudioBorder,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = voice.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${voice.languageLabel} • ${voice.countryLabel} • ${voice.genderTag}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (voice.source == VoiceSource.CUSTOM_AI) {
                                IconButton(
                                    onClick = { voicePendingDelete = voice },
                                    modifier = Modifier.testTag("voice_delete_${voice.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete custom voice",
                                        tint = StudioRose
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onToggleFavorite(voice) },
                                modifier = Modifier.testTag("voice_fav_${voice.id}")
                            ) {
                                Icon(
                                    imageVector = if (voice.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = if (voice.isFavorite) "Unfavorite voice" else "Favorite voice",
                                    tint = if (voice.isFavorite) ElectricViolet else TextMuted
                                )
                            }
                        }
                    }

                    if (voice.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = voice.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            text = sourceLabel,
                            color = sourceColor,
                            containerColor = sourceBg,
                            icon = sourceIcon
                        )
                        StatusPill(
                            text = voice.quality.label.uppercase(),
                            color = ElectricBlue,
                            containerColor = BlueContainer
                        )
                        StatusPill(
                            text = voice.styleTag.uppercase(),
                            color = VioletSoft,
                            containerColor = VioletContainer
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(BlueContainer)
                                .border(1.dp, ElectricBlue.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                .clickable(enabled = !isPreviewing) { onPreviewVoice(voice) }
                                .testTag("voice_preview_${voice.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isPreviewing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = ElectricBlue
                                    )
                                    Text("Generating...", style = MaterialTheme.typography.labelLarge, color = ElectricBlue)
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = ElectricBlue,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text("Preview", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) ElectricViolet else VioletContainer)
                                .clickable { onSelectVoice(voice) }
                                .testTag("voice_use_${voice.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    text = if (isSelected) "Selected" else "Use Voice",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isSelected) Color.White else VioletSoft
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Engine: ${voice.engineLabel} • ID: ${voice.id}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    if (showCreateSheet) {
        CreateAiVoiceSheet(
            designerState = voiceDesigner,
            onDismiss = {
                showCreateSheet = false
                onResetVoiceDesigner()
            },
            onGeneratePreview = onGenerateCustomVoicePreview,
            onReplayPreview = onReplayCustomVoicePreview,
            onSaveVoice = { name, base, gender, accent, style, prompt, sample ->
                onSaveCustomVoice(name, base, gender, accent, style, prompt, sample) {
                    showCreateSheet = false
                    onFiltersChange { it.copy(sourceFilter = "CUSTOM_AI") }
                }
            }
        )
    }

    val pendingDelete = voicePendingDelete
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { voicePendingDelete = null },
            containerColor = StudioCardElevated,
            title = { Text("Delete custom voice?", color = TextPrimary) },
            text = {
                Text(
                    "Remove \"${pendingDelete.displayName}\" and its saved sample audio from this device?",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteCustomVoice(pendingDelete)
                        voicePendingDelete = null
                    }
                ) {
                    Text("Delete", color = StudioRose)
                }
            },
            dismissButton = {
                TextButton(onClick = { voicePendingDelete = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
