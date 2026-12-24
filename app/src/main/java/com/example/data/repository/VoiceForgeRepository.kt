package com.example.data.repository

import android.content.Context
import com.example.data.local.DownloadHistoryEntity
import com.example.data.local.FavoriteVoiceEntity
import com.example.data.local.ParagraphChunkEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.StudioSettingsEntity
import com.example.data.local.VoiceForgeDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

class VoiceForgeRepository(
    context: Context,
    private val dao: VoiceForgeDao
) {
    private val audioRootDir: File = File(context.filesDir, "voiceforge_audio").apply { mkdirs() }
    private val previewDir: File = File(context.cacheDir, "voiceforge_previews").apply { mkdirs() }
    private val customVoicesDir: File = File(context.filesDir, "voiceforge_custom_voices").apply { mkdirs() }

    val projectsFlow: Flow<List<ProjectEntity>> = dao.observeAllProjects()
    val favoriteVoiceIdsFlow: Flow<Set<String>> = dao.observeFavoriteVoiceIds().map { it.toSet() }
    val downloadHistoryFlow: Flow<List<DownloadHistoryEntity>> = dao.observeDownloadHistory()
    val settingsFlow: Flow<StudioSettingsEntity> = dao.observeSettings().map { it ?: StudioSettingsEntity() }
    val customVoicesFlow: Flow<List<com.example.data.local.CustomVoiceEntity>> = dao.observeCustomVoices()

    fun getProjectAudioDir(projectId: Long): File =
        File(audioRootDir, "project_$projectId").apply { mkdirs() }

    fun getChunkAudioFile(projectId: Long, chunkIndex: Int): File =
        File(getProjectAudioDir(projectId), "chunk_${String.format("%04d", chunkIndex)}.wav")

    fun getCombinedAudioFile(projectId: Long): File =
        File(getProjectAudioDir(projectId), "combined_${System.currentTimeMillis()}.wav")

    fun getPreviewAudioFile(voiceId: String): File {
        val safe = voiceId.replace(Regex("[^a-zA-Z0-9_]"), "_").take(64)
        return File(previewDir, "preview_$safe.wav")
    }

    fun getCustomVoiceSampleFile(name: String): File {
        val safe = name.replace(Regex("[^a-zA-Z0-9_]"), "_").take(40).ifBlank { "custom_voice" }
        return File(customVoicesDir, "voice_${safe}_${System.currentTimeMillis()}.wav")
    }

    suspend fun getProject(projectId: Long): ProjectEntity? = dao.getProjectById(projectId)

    suspend fun saveProject(project: ProjectEntity): Long {
        return if (project.id == 0L) {
            dao.insertProject(project)
        } else {
            dao.updateProject(project.copy(updatedAt = System.currentTimeMillis()))
            project.id
        }
    }

    suspend fun renameProject(projectId: Long, newTitle: String) {
        dao.renameProject(projectId, newTitle.trim())
    }

    suspend fun deleteProject(projectId: Long) = withContext(Dispatchers.IO) {
        dao.deleteProjectById(projectId)
        val dir = File(audioRootDir, "project_$projectId")
        if (dir.exists()) {
            dir.deleteRecursively()
        }
    }

    suspend fun getChunks(projectId: Long): List<ParagraphChunkEntity> =
        dao.getChunksForProject(projectId)

    suspend fun replaceChunks(projectId: Long, chunks: List<ParagraphChunkEntity>) {
        dao.deleteChunksForProject(projectId)
        if (chunks.isNotEmpty()) {
            dao.insertChunks(chunks)
        }
    }

    suspend fun updateChunk(chunk: ParagraphChunkEntity) {
        dao.updateChunk(chunk)
    }

    suspend fun toggleFavoriteVoice(voiceId: String, currentlyFavorite: Boolean) {
        if (currentlyFavorite) {
            dao.deleteFavoriteVoice(voiceId)
        } else {
            dao.insertFavoriteVoice(FavoriteVoiceEntity(voiceId = voiceId))
        }
    }

    suspend fun addDownloadHistory(entry: DownloadHistoryEntity): Long =
        dao.insertDownloadHistory(entry)

    suspend fun deleteDownloadHistory(id: Long) = dao.deleteDownloadHistoryById(id)

    suspend fun clearDownloadHistory() = dao.clearDownloadHistory()

    suspend fun getSettings(): StudioSettingsEntity = dao.getSettings() ?: StudioSettingsEntity()

    suspend fun saveSettings(settings: StudioSettingsEntity) = dao.upsertSettings(settings)

    suspend fun saveCustomVoice(voice: com.example.data.local.CustomVoiceEntity): Long =
        dao.insertCustomVoice(voice)

    suspend fun deleteCustomVoice(voice: com.example.data.local.CustomVoiceEntity) = withContext(Dispatchers.IO) {
        dao.deleteCustomVoiceById(voice.id)
        voice.sampleAudioPath?.let { path ->
            runCatching { File(path).delete() }
        }
    }

    suspend fun calculateAudioStorageBytes(): Long = withContext(Dispatchers.IO) {
        folderSize(audioRootDir) + folderSize(previewDir) + folderSize(customVoicesDir)
    }

    suspend fun clearCachedPreviews(): Long = withContext(Dispatchers.IO) {
        val before = folderSize(previewDir)
        previewDir.listFiles()?.forEach { it.delete() }
        before
    }

    suspend fun clearAllGeneratedAudio(): Long = withContext(Dispatchers.IO) {
        val before = folderSize(audioRootDir) + folderSize(previewDir)
        audioRootDir.listFiles()?.forEach { it.deleteRecursively() }
        previewDir.listFiles()?.forEach { it.delete() }
        before
    }

    private fun folderSize(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length()
        return file.listFiles()?.sumOf { folderSize(it) } ?: 0L
    }
}
