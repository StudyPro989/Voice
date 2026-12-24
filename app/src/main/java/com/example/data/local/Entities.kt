package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val scriptText: String,
    val defaultVoiceId: String = "",
    val speechSpeed: Float = 1.0f,
    val speechPitch: Float = 1.0f,
    val chunkSizeChars: Int = 360,
    val combinedAudioPath: String? = null,
    val totalDurationMs: Long = 0L,
    val wordCount: Int = 0,
    val charCount: Int = 0,
    val completedChunks: Int = 0,
    val totalChunks: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "paragraph_chunks",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("projectId")]
)
data class ParagraphChunkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val projectId: Long,
    val chunkIndex: Int,
    val text: String,
    val voiceIdOverride: String? = null,
    val status: String = "PENDING",
    val audioPath: String? = null,
    val durationMs: Long = 0L,
    val errorMessage: String? = null
)

@Entity(tableName = "favorite_voices")
data class FavoriteVoiceEntity(
    @PrimaryKey val voiceId: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "download_history")
data class DownloadHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val projectId: Long? = null,
    val projectTitle: String,
    val fileName: String,
    val format: String,
    val fileSizeBytes: Long,
    val durationMs: Long,
    val voiceSummary: String,
    val localSourcePath: String?,
    val exportedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "studio_settings")
data class StudioSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val defaultSpeed: Float = 1.0f,
    val defaultPitch: Float = 1.0f,
    val defaultChunkSizeChars: Int = 360,
    val preferredEnginePackage: String = "",
    val enforceProjectVoiceConsistency: Boolean = false,
    val autoCombineOnComplete: Boolean = true,
    val preferredExportFormat: String = "WAV",
    val lastActiveProjectId: Long? = null
)

@Entity(tableName = "custom_voices")
data class CustomVoiceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val baseVoiceName: String,
    val genderTag: String,
    val accentTag: String,
    val styleTag: String,
    val stylePrompt: String,
    val sampleText: String,
    val sampleAudioPath: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)
