package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VoiceForgeDao {
    // Projects
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeAllProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :projectId LIMIT 1")
    suspend fun getProjectById(projectId: Long): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: ProjectEntity): Long

    @Update
    suspend fun updateProject(project: ProjectEntity)

    @Query("UPDATE projects SET title = :title, updatedAt = :updatedAt WHERE id = :projectId")
    suspend fun renameProject(projectId: Long, title: String, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM projects WHERE id = :projectId")
    suspend fun deleteProjectById(projectId: Long)

    // Paragraph Chunks
    @Query("SELECT * FROM paragraph_chunks WHERE projectId = :projectId ORDER BY chunkIndex ASC")
    fun observeChunksForProject(projectId: Long): Flow<List<ParagraphChunkEntity>>

    @Query("SELECT * FROM paragraph_chunks WHERE projectId = :projectId ORDER BY chunkIndex ASC")
    suspend fun getChunksForProject(projectId: Long): List<ParagraphChunkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChunks(chunks: List<ParagraphChunkEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChunk(chunk: ParagraphChunkEntity): Long

    @Update
    suspend fun updateChunk(chunk: ParagraphChunkEntity)

    @Query("DELETE FROM paragraph_chunks WHERE projectId = :projectId")
    suspend fun deleteChunksForProject(projectId: Long)

    // Favorite Voices
    @Query("SELECT voiceId FROM favorite_voices ORDER BY addedAt DESC")
    fun observeFavoriteVoiceIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavoriteVoice(favorite: FavoriteVoiceEntity)

    @Query("DELETE FROM favorite_voices WHERE voiceId = :voiceId")
    suspend fun deleteFavoriteVoice(voiceId: String)

    // Download History
    @Query("SELECT * FROM download_history ORDER BY exportedAt DESC")
    fun observeDownloadHistory(): Flow<List<DownloadHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDownloadHistory(item: DownloadHistoryEntity): Long

    @Query("DELETE FROM download_history WHERE id = :id")
    suspend fun deleteDownloadHistoryById(id: Long)

    @Query("DELETE FROM download_history")
    suspend fun clearDownloadHistory()

    // Studio Settings
    @Query("SELECT * FROM studio_settings WHERE id = 1 LIMIT 1")
    fun observeSettings(): Flow<StudioSettingsEntity?>

    @Query("SELECT * FROM studio_settings WHERE id = 1 LIMIT 1")
    suspend fun getSettings(): StudioSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: StudioSettingsEntity)

    // Custom AI Voices
    @Query("SELECT * FROM custom_voices ORDER BY createdAt DESC")
    fun observeCustomVoices(): Flow<List<CustomVoiceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomVoice(voice: CustomVoiceEntity): Long

    @Query("DELETE FROM custom_voices WHERE id = :id")
    suspend fun deleteCustomVoiceById(id: Long)
}
