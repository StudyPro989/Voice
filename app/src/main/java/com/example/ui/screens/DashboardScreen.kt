package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ProjectEntity
import com.example.data.model.EngineDiagnostics
import com.example.data.model.Formatters
import com.example.data.model.TtsVoiceInfo
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioCardContainer
import com.example.ui.components.VoiceForgeBrandMark
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.BlueContainer
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.ObsidianBg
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

@Composable
fun DashboardScreen(
    diagnostics: EngineDiagnostics,
    projects: List<ProjectEntity>,
    favoriteVoices: List<TtsVoiceInfo>,
    previewingVoiceId: String?,
    onCreateNew: () -> Unit,
    onOpenVoices: () -> Unit,
    onOpenProjects: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProject: (ProjectEntity) -> Unit,
    onPreviewVoice: (TtsVoiceInfo) -> Unit,
    onUseVoice: (TtsVoiceInfo) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 920.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Header brand bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                VoiceForgeBrandMark()
                StatusPill(
                    text = when {
                        diagnostics.isInitializing -> "LOADING"
                        diagnostics.isTtsReady -> "LOCAL READY"
                        else -> "ENGINE ERROR"
                    },
                    color = when {
                        diagnostics.isInitializing -> StudioAmber
                        diagnostics.isTtsReady -> StudioEmerald
                        else -> StudioRose
                    },
                    containerColor = when {
                        diagnostics.isInitializing -> AmberContainer
                        diagnostics.isTtsReady -> EmeraldContainer
                        else -> RoseContainer
                    },
                    icon = when {
                        diagnostics.isInitializing -> Icons.Rounded.Memory
                        diagnostics.isTtsReady -> Icons.Rounded.CheckCircle
                        else -> Icons.Rounded.WarningAmber
                    }
                )
            }
        }

        // Hero Studio Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .border(1.dp, ElectricViolet.copy(alpha = 0.45f), RoundedCornerShape(26.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_voiceforge_hero_1797789022290),
                    contentDescription = "VOICEFORGE studio soundwave artwork",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    ObsidianBg.copy(alpha = 0.94f),
                                    ObsidianBg.copy(alpha = 0.78f),
                                    ObsidianBg.copy(alpha = 0.35f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp)
                ) {
                    StatusPill(
                        text = "NO API KEYS • NO ACCOUNTS",
                        color = VioletSoft,
                        containerColor = VioletContainer
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Forge Studio-Grade\nVoiceovers On-Device",
                        style = MaterialTheme.typography.displaySmall,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Write long creator scripts, assign paragraph voices, and export lossless WAV or AAC directly from your device.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.fillMaxWidth(0.9f)
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GradientPrimaryButton(
                            text = "Create Voiceover",
                            icon = Icons.Rounded.Add,
                            onClick = onCreateNew,
                            testTag = "dashboard_create_button"
                        )
                        Box(
                            modifier = Modifier
                                .height(50.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(StudioCard.copy(alpha = 0.85f))
                                .border(1.dp, StudioBorder, RoundedCornerShape(16.dp))
                                .clickable(onClick = onOpenVoices)
                                .padding(horizontal = 16.dp)
                                .testTag("dashboard_voices_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Voices",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }
        }

        // Engine & Hardware Metrics
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    label = "VOICES",
                    value = "${diagnostics.totalVoices}",
                    subtext = "${diagnostics.offlineVoices} offline",
                    icon = Icons.Rounded.RecordVoiceOver,
                    accent = ElectricViolet,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenVoices
                )
                MetricTile(
                    label = "LANGUAGES",
                    value = "${diagnostics.languageCount}",
                    subtext = if (diagnostics.supportsVulkanGpu) "Vulkan GPU" else "CPU Fallback",
                    icon = Icons.Rounded.Memory,
                    accent = ElectricBlue,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenSettings
                )
                MetricTile(
                    label = "LOCAL AUDIO",
                    value = Formatters.formatBytes(diagnostics.appAudioStorageBytes),
                    subtext = "${projects.size} projects",
                    icon = Icons.Rounded.Storage,
                    accent = StudioEmerald,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenSettings
                )
            }
        }

        // Engine Status Alert if failed
        if (diagnostics.initError != null) {
            item {
                StudioCardContainer(
                    borderColor = StudioRose.copy(alpha = 0.5f),
                    containerColor = RoseContainer
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = "Engine error",
                            tint = StudioRose
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Speech Engine Issue",
                                style = MaterialTheme.typography.titleMedium,
                                color = StudioRose
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = diagnostics.initError,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }
        }

        // Favorite Voices Strip
        item {
            SectionHeader(
                title = "Favorite Voices",
                subtitle = if (favoriteVoices.isEmpty()) "Star voices in the library for quick access" else "Real installed device voices",
                trailing = {
                    TextButton(onClick = onOpenVoices) {
                        Text("Explore", color = ElectricBlue)
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = ElectricBlue,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            )
            Spacer(modifier = Modifier.height(10.dp))
            if (favoriteVoices.isEmpty()) {
                StudioCardContainer(
                    onClick = onOpenVoices,
                    borderColor = StudioBorder
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(VioletContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = null,
                                tint = ElectricViolet
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Browse ${diagnostics.totalVoices} real device voices",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                            Text(
                                text = "Preview on-device speech and pin your go-to narrator.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    favoriteVoices.forEach { voice ->
                        StudioCardContainer(
                            modifier = Modifier.width(230.dp),
                            containerColor = StudioCardElevated,
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                StatusPill(
                                    text = if (voice.isOffline) "OFFLINE" else "NETWORK",
                                    color = if (voice.isOffline) StudioEmerald else StudioAmber,
                                    containerColor = if (voice.isOffline) EmeraldContainer else AmberContainer
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Favorite,
                                    contentDescription = null,
                                    tint = ElectricViolet,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = voice.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${voice.countryLabel} • ${voice.quality.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(BlueContainer)
                                        .clickable { onPreviewVoice(voice) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (previewingVoiceId == voice.id) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = ElectricBlue
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = "Preview ${voice.displayName}",
                                            tint = ElectricBlue
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(VioletContainer)
                                        .clickable { onUseVoice(voice) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Use Voice",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = VioletSoft
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recent Projects
        item {
            SectionHeader(
                title = "Recent Projects",
                subtitle = "Stored locally in Room on this device",
                trailing = {
                    if (projects.isNotEmpty()) {
                        TextButton(onClick = onOpenProjects) {
                            Text("View all", color = ElectricBlue)
                        }
                    }
                }
            )
        }

        if (projects.isEmpty()) {
            item {
                StudioCardContainer(onClick = onCreateNew) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(BlueContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = ElectricBlue
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "No voiceover projects yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Tap Create Voiceover to paste a script or import a .txt file.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        } else {
            items(projects.take(4), key = { it.id }) { project ->
                StudioCardContainer(
                    onClick = { onOpenProject(project) },
                    containerColor = StudioCard
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (project.combinedAudioPath != null) EmeraldContainer else VioletContainer
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AudioFile,
                                contentDescription = null,
                                tint = if (project.combinedAudioPath != null) StudioEmerald else ElectricViolet
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = project.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${project.wordCount} words • ${project.completedChunks}/${project.totalChunks} chunks • ${Formatters.formatDuration(project.totalDurationMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Open project",
                            tint = TextMuted
                        )
                    }
                }
            }
        }

        // Local Privacy Guarantee Card
        item {
            StudioCardContainer(
                borderColor = StudioEmerald.copy(alpha = 0.28f),
                containerColor = EmeraldContainer.copy(alpha = 0.38f),
                onClick = onOpenSettings
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = null,
                        tint = StudioEmerald
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Private Local Processing",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Scripts, drafts, and synthesized audio stay on this device. No ElevenLabs, OpenAI, or Google Cloud TTS keys are required. Tap to view runtime & model license details.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    subtext: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    StudioCardContainer(
        modifier = modifier,
        contentPadding = PaddingValues(12.dp),
        onClick = onClick
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtext,
            style = MaterialTheme.typography.bodySmall,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
