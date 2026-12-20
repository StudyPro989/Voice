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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.EngineDiagnostics
import com.example.data.model.TtsVoiceInfo
import com.example.data.model.VoiceFilters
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
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletContainer
import com.example.ui.theme.VioletSoft

@Composable
fun VoiceLibraryScreen(
    allVoices: List<TtsVoiceInfo>,
    filteredVoices: List<TtsVoiceInfo>,
    selectedVoiceId: String,
    filters: VoiceFilters,
    diagnostics: EngineDiagnostics,
    previewingVoiceId: String?,
    onFiltersChange: ((VoiceFilters) -> VoiceFilters) -> Unit,
    onToggleFavorite: (TtsVoiceInfo) -> Unit,
    onPreviewVoice: (TtsVoiceInfo) -> Unit,
    onSelectVoice: (TtsVoiceInfo) -> Unit,
    onReloadVoices: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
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
                title = "Voice Library",
                subtitle = "${filteredVoices.size} of ${allVoices.size} real device voices • ${diagnostics.activeEngineLabel}",
                trailing = {
                    IconButton(
                        onClick = onReloadVoices,
                        modifier = Modifier.testTag("voices_reload_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Reload installed voices",
                            tint = ElectricBlue
                        )
                    }
                }
            )
        }

        // On-demand system voice pack installer action
        item {
            StudioCardContainer(
                borderColor = ElectricBlue.copy(alpha = 0.35f),
                containerColor = BlueContainer.copy(alpha = 0.45f),
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Real Voices Only",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Text(
                            text = "Only voices actually installed by your Android speech engine are listed. Download more offline packs on demand.",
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
                            tint = ElectricBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Get Packs", color = TextPrimary, style = MaterialTheme.typography.labelLarge)
                    }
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
                placeholder = { Text("Search voice name, accent, language...", color = TextMuted) },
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

        // Filter Chips Row (Offline, Favorites, Gender)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filters.offlineOnly,
                    onClick = { onFiltersChange { it.copy(offlineOnly = !it.offlineOnly) } },
                    label = { Text("On-Device") },
                    leadingIcon = {
                        Icon(Icons.Rounded.OfflinePin, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmeraldContainer,
                        selectedLabelColor = StudioEmerald,
                        selectedLeadingIconColor = StudioEmerald
                    )
                )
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

        // Language chips (derived strictly from real installed voices)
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
                        label = { Text("All Languages (${allVoices.size})") }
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

        if (filteredVoices.isEmpty()) {
            item {
                StudioEmptyState(
                    title = if (allVoices.isEmpty()) "No voices reported by engine" else "No matching voices",
                    message = if (allVoices.isEmpty()) {
                        "Your device TTS engine did not return any installed voices. Tap Get Packs above to download real voice data."
                    } else {
                        "Try clearing your search or disabling the On-Device / Favorites filter."
                    },
                    actionLabel = if (allVoices.isNotEmpty()) "Reset Filters" else "Reload Voices",
                    onAction = {
                        if (allVoices.isNotEmpty()) onFiltersChange { VoiceFilters() }
                        else onReloadVoices()
                    }
                )
            }
        } else {
            items(filteredVoices, key = { it.id }) { voice ->
                val isSelected = voice.id == selectedVoiceId
                val isPreviewing = previewingVoiceId == voice.id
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

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            text = if (voice.isOffline) "ON-DEVICE" else "NETWORK",
                            color = if (voice.isOffline) StudioEmerald else StudioAmber,
                            containerColor = if (voice.isOffline) EmeraldContainer else AmberContainer,
                            icon = if (voice.isOffline) Icons.Rounded.OfflinePin else Icons.Rounded.CloudQueue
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
                                .clickable(enabled = !isPreviewing) { onPreviewVoice(voice) },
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
                                    Text("Rendering...", style = MaterialTheme.typography.labelLarge, color = ElectricBlue)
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
                                .clickable { onSelectVoice(voice) },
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
}
