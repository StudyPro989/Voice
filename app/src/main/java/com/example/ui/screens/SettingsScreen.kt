package com.example.ui.screens

import android.content.Intent
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SettingsApplications
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.StudioSettingsEntity
import com.example.data.model.EngineDiagnostics
import com.example.data.model.Formatters
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioCardContainer
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.BlueContainer
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCardElevated
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioRose
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletContainer
import com.example.ui.theme.VioletSoft

@Composable
fun SettingsScreen(
    settings: StudioSettingsEntity,
    diagnostics: EngineDiagnostics,
    onUpdateSettings: ((StudioSettingsEntity) -> StudioSettingsEntity) -> Unit,
    onSwitchEngine: (String) -> Unit,
    onClearPreviews: () -> Unit,
    onClearAllAudio: () -> Unit,
    onRefreshDiagnostics: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var confirmClearAll by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 920.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Settings & Runtime",
                subtitle = "Engine availability, defaults, storage, licenses & privacy"
            )
        }

        // Real Hardware & Runtime Diagnostics
        item {
            StudioCardContainer(borderColor = ElectricBlue.copy(alpha = 0.4f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Memory, contentDescription = null, tint = ElectricBlue)
                    Text("Device & Acceleration", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Spacer(modifier = Modifier.height(12.dp))
                DiagRow("Active Speech Engine", diagnostics.activeEngineLabel)
                DiagRow("Installed Voices", "${diagnostics.totalVoices} (${diagnostics.offlineVoices} offline)")
                DiagRow("Languages Detected", "${diagnostics.languageCount}")
                DiagRow("Vulkan GPU Feature", if (diagnostics.supportsVulkanGpu) "Supported" else "Unavailable (CPU)")
                DiagRow("CPU Architectures", diagnostics.cpuAbis.ifBlank { "Unknown" })
                DiagRow("Available RAM", "${diagnostics.availableRamMb} MB")
                DiagRow("Free Device Storage", "${diagnostics.freeStorageMb} MB")
                DiagRow("App Audio Storage", Formatters.formatBytes(diagnostics.appAudioStorageBytes))
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onRefreshDiagnostics,
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Refresh", color = ElectricBlue)
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching { context.startActivity(Intent("com.android.settings.TTS_SETTINGS")) }
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.SettingsApplications, contentDescription = null, tint = VioletSoft, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("OS TTS", color = TextPrimary)
                    }
                }
            }
        }

        // Installed Speech Engine Selector
        if (diagnostics.availableEngines.isNotEmpty()) {
            item {
                StudioCardContainer {
                    Text(
                        text = "Installed Android Speech Engines",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Select any TTS engine installed on this device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    diagnostics.availableEngines.forEach { engine ->
                        val selected = diagnostics.activeEnginePackage == engine.packageName
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) VioletContainer else StudioCardElevated)
                                .border(1.dp, if (selected) ElectricViolet else StudioBorder, RoundedCornerShape(12.dp))
                                .clickable { onSwitchEngine(engine.packageName) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = { onSwitchEngine(engine.packageName) },
                                colors = RadioButtonDefaults.colors(selectedColor = ElectricViolet)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(engine.label, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(engine.packageName, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                            if (engine.isDefault) {
                                StatusPill("SYSTEM", StudioEmerald, EmeraldContainer)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            runCatching { context.startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)) }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Download Additional Voice Packs", color = TextPrimary)
                    }
                }
            }
        }

        // Default Studio Parameters
        item {
            StudioCardContainer {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = ElectricViolet)
                    Text("Studio Defaults", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Spacer(modifier = Modifier.height(12.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Default Speed", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text(String.format("%.2fx", settings.defaultSpeed), style = MaterialTheme.typography.labelMedium, color = ElectricViolet)
                }
                Slider(
                    value = settings.defaultSpeed,
                    onValueChange = { sp -> onUpdateSettings { it.copy(defaultSpeed = sp) } },
                    valueRange = 0.5f..2.0f,
                    colors = SliderDefaults.colors(thumbColor = ElectricViolet, activeTrackColor = ElectricViolet)
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Default Pitch", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text(String.format("%.2fx", settings.defaultPitch), style = MaterialTheme.typography.labelMedium, color = ElectricBlue)
                }
                Slider(
                    value = settings.defaultPitch,
                    onValueChange = { p -> onUpdateSettings { it.copy(defaultPitch = p) } },
                    valueRange = 0.5f..1.8f,
                    colors = SliderDefaults.colors(thumbColor = ElectricBlue, activeTrackColor = ElectricBlue)
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Default Chunk Size", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text("${settings.defaultChunkSizeChars} chars", style = MaterialTheme.typography.labelMedium, color = StudioEmerald)
                }
                Slider(
                    value = settings.defaultChunkSizeChars.toFloat(),
                    onValueChange = { c -> onUpdateSettings { it.copy(defaultChunkSizeChars = c.toInt()) } },
                    valueRange = 120f..600f,
                    colors = SliderDefaults.colors(thumbColor = StudioEmerald, activeTrackColor = StudioEmerald)
                )

                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-combine completed chunks", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text("Build master WAV automatically when generation finishes.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Switch(
                        checked = settings.autoCombineOnComplete,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(autoCombineOnComplete = v) } },
                        colors = SwitchDefaults.colors(checkedTrackColor = ElectricViolet, checkedThumbColor = Color.White)
                    )
                }
            }
        }

        // Open-Source Engine Compatibility & License Transparency
        item {
            StudioCardContainer(borderColor = StudioAmber.copy(alpha = 0.35f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = StudioAmber)
                    Text("Engine Availability & Licenses", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Spacer(modifier = Modifier.height(10.dp))

                EngineLicenseRow(
                    name = "Gemini Neural AI Voices (Firebase AI Logic)",
                    license = "Firebase App Check",
                    status = "ACTIVE",
                    statusColor = ElectricBlue,
                    statusBg = BlueContainer,
                    notes = "Powers 30+ studio voices and custom AI voice generation with zero API keys, zero sign-in, and no billing required. Requires internet when synthesizing AI Studio or Custom AI voices."
                )
                Spacer(modifier = Modifier.height(10.dp))
                EngineLicenseRow(
                    name = "Android On-Device Neural TTS",
                    license = "System Built-in",
                    status = "LOCAL",
                    statusColor = StudioEmerald,
                    statusBg = EmeraldContainer,
                    notes = "Runs completely offline on this device using installed system speech engines and voice packs."
                )
                Spacer(modifier = Modifier.height(10.dp))
                EngineLicenseRow(
                    name = "Kokoro-82M (kokoro-js)",
                    license = "Apache-2.0",
                    status = "WEB ONLY",
                    statusColor = StudioAmber,
                    statusBg = AmberContainer,
                    notes = "Designed for browser WebGPU/WASM runtimes. Not dynamically executed inside this native Android APK to comply with Google Play system integrity policies."
                )
                Spacer(modifier = Modifier.height(10.dp))
                EngineLicenseRow(
                    name = "Piper TTS",
                    license = "MIT",
                    status = "EXTERNAL",
                    statusColor = ElectricBlue,
                    statusBg = BlueContainer,
                    notes = "Open-source neural voice engine. Not bundled directly as native binaries here; compatible third-party TTS engines installed on Android appear automatically in the switcher above."
                )
                Spacer(modifier = Modifier.height(10.dp))
                EngineLicenseRow(
                    name = "Export Codecs (WAV & M4A/AAC)",
                    license = "Platform MediaCodec",
                    status = "ACTIVE",
                    statusColor = StudioEmerald,
                    statusBg = EmeraldContainer,
                    notes = "Lossless PCM WAV and hardware-accelerated AAC (M4A) run natively. Unlicensed MP3 software encoders are intentionally excluded."
                )
            }
        }

        // Storage Management
        item {
            StudioCardContainer {
                Text("Local Storage Management", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Currently using ${Formatters.formatBytes(diagnostics.appAudioStorageBytes)} for generated WAV chunks and voice previews.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onClearPreviews,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("clear_previews_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.CleaningServices, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Clear Previews", color = TextPrimary)
                    }
                    OutlinedButton(
                        onClick = { confirmClearAll = true },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("clear_all_audio_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = StudioRose, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Clear Audio", color = StudioRose)
                    }
                }
            }
        }

        // Privacy Statement
        item {
            StudioCardContainer(
                borderColor = StudioEmerald.copy(alpha = 0.35f),
                containerColor = EmeraldContainer.copy(alpha = 0.35f)
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.Security, contentDescription = null, tint = StudioEmerald)
                    Column {
                        Text("Privacy & Data Flow", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "• Saved scripts, custom voice profiles, and generated WAV/M4A audio stay on this device.\n• Zero mandatory accounts, paid API keys, or third-party TTS subscriptions.\n• Selecting AI Studio or Custom AI voices sends only the text and voice style prompt to Firebase AI Logic (Gemini TTS) to return real audio.\n• Selecting On-Device voices keeps speech synthesis strictly offline.\n• Import/export uses Android's Storage Access Framework with zero broad storage permissions.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }

    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            containerColor = StudioCardElevated,
            title = { Text("Delete all generated audio?", color = TextPrimary) },
            text = { Text("Your saved scripts stay intact in Room, but all locally generated WAV chunks and previews will be removed.", color = TextSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClearAll = false
                    onClearAllAudio()
                }) { Text("Delete Audio", color = StudioRose) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearAll = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }
}

@Composable
private fun DiagRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Text(text = value, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
    }
}

@Composable
private fun EngineLicenseRow(
    name: String,
    license: String,
    status: String,
    statusColor: Color,
    statusBg: Color,
    notes: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(StudioCardElevated)
            .border(1.dp, StudioBorder, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Text("License: $license", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusPill(status, statusColor, statusBg)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(notes, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
    }
}
