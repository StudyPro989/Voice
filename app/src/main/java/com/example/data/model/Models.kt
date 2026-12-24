package com.example.data.model

import androidx.annotation.Keep

enum class NavDestination(val route: String, val label: String) {
    DASHBOARD("dashboard", "Studio"),
    CREATE("create", "Create"),
    VOICES("voices", "Voices"),
    PROJECTS("projects", "Projects"),
    HISTORY("history", "Exports"),
    SETTINGS("settings", "Settings")
}

enum class VoiceQualityLevel(val label: String, val sortRank: Int) {
    VERY_HIGH("Studio HD", 4),
    HIGH("High", 3),
    NORMAL("Standard", 2),
    LOW("Compact", 1),
    UNKNOWN("System", 0)
}

enum class VoiceSource(val badgeLabel: String) {
    GEMINI_AI("AI STUDIO"),
    CUSTOM_AI("CUSTOM AI"),
    ON_DEVICE("ON-DEVICE")
}

data class TtsVoiceInfo(
    val id: String,
    val displayName: String,
    val languageCode: String,
    val languageLabel: String,
    val countryLabel: String,
    val genderTag: String,
    val styleTag: String,
    val quality: VoiceQualityLevel,
    val isOffline: Boolean,
    val enginePackage: String,
    val engineLabel: String,
    val isFavorite: Boolean = false,
    val source: VoiceSource = VoiceSource.ON_DEVICE,
    val baseVoiceName: String = "",
    val stylePrompt: String = "",
    val description: String = "",
    val customVoiceId: Long? = null,
    val sampleAudioPath: String? = null
)

enum class ChunkStatus {
    PENDING,
    GENERATING,
    COMPLETED,
    FAILED
}

data class ParagraphItem(
    val id: Long = 0L,
    val index: Int,
    val text: String,
    val voiceIdOverride: String? = null,
    val status: ChunkStatus = ChunkStatus.PENDING,
    val audioPath: String? = null,
    val durationMs: Long = 0L,
    val errorMessage: String? = null
)

@Keep
data class GenerationState(
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val currentChunkIndex: Int = -1,
    val totalChunks: Int = 0,
    val completedChunks: Int = 0,
    val failedChunks: Int = 0,
    val progressPercent: Int = 0,
    val statusMessage: String = "",
    val lastError: String? = null
)

data class PlaybackState(
    val isPlaying: Boolean = false,
    val activeAudioPath: String? = null,
    val activeTitle: String = "",
    val activeParagraphIndex: Int? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val volume: Float = 1.0f,
    val waveform: List<Float> = emptyList(),
    val error: String? = null
)

data class EngineInfo(
    val packageName: String,
    val label: String,
    val isDefault: Boolean
)

data class EngineDiagnostics(
    val isTtsReady: Boolean = false,
    val isInitializing: Boolean = true,
    val activeEnginePackage: String = "",
    val activeEngineLabel: String = "Initializing...",
    val availableEngines: List<EngineInfo> = emptyList(),
    val totalVoices: Int = 0,
    val offlineVoices: Int = 0,
    val languageCount: Int = 0,
    val supportsVulkanGpu: Boolean = false,
    val cpuAbis: String = "",
    val availableRamMb: Long = 0L,
    val freeStorageMb: Long = 0L,
    val appAudioStorageBytes: Long = 0L,
    val initError: String? = null
)

enum class ExportFormat(
    val extension: String,
    val mimeType: String,
    val displayLabel: String
) {
    WAV("wav", "audio/wav", "WAV (Lossless PCM)"),
    M4A("m4a", "audio/mp4", "M4A (Compressed AAC)")
}

data class VoiceFilters(
    val query: String = "",
    val languageCode: String = "ALL",
    val genderTag: String = "ALL",
    val sourceFilter: String = "ALL", // ALL, GEMINI_AI, CUSTOM_AI, ON_DEVICE
    val offlineOnly: Boolean = false,
    val favoritesOnly: Boolean = false
)

object Formatters {
    fun formatDuration(ms: Long): String {
        val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0) {
            String.format("%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format("%02d:%02d", minutes, seconds)
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format("%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format("%.2f MB", mb)
        return String.format("%.2f GB", mb / 1024.0)
    }

    fun sanitizeFileName(raw: String): String {
        val cleaned = raw.trim()
            .replace(Regex("[^a-zA-Z0-9._ -]"), "")
            .replace(Regex("\\s+"), "_")
            .take(48)
        return cleaned.ifBlank { "voiceforge_audio" }
    }
}
