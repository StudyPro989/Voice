package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProjectEntity::class,
        ParagraphChunkEntity::class,
        FavoriteVoiceEntity::class,
        DownloadHistoryEntity::class,
        StudioSettingsEntity::class,
        CustomVoiceEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class VoiceForgeDatabase : RoomDatabase() {
    abstract fun dao(): VoiceForgeDao

    companion object {
        @Volatile
        private var INSTANCE: VoiceForgeDatabase? = null

        fun getInstance(context: Context): VoiceForgeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VoiceForgeDatabase::class.java,
                    "voiceforge_studio.db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
