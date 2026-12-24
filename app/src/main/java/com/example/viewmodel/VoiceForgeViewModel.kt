package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.CustomVoiceEntity
import com.example.data.local.DownloadHistoryEntity
import com.example.data.local.ParagraphChunkEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.StudioSettingsEntity
import com.example.data.local.VoiceForgeDatabase
import com.example.data.model.ChunkStatus
import com.example.data.model.EngineDiagnostics
import com.example.data.model.ExportFormat
import com.example.data.model.Formatters
import com.example.data.model.GenerationState
import com.example.data.model.ParagraphItem
import com.example.data.model.PlaybackState
import com.example.data.model.TtsVoiceInfo
import com.example.data.model.VoiceFilters
import com.example.data.model.VoiceQualityLevel
import com.example.data.model.VoiceSource
import com.example.data.repository.VoiceForgeRepository
import com.example.engine.AudioPlaybackController
import com.example.engine.GeminiTtsEngine
import com.example.engine.ScriptProcessor
import com.example.engine.TtsEngineManager
import com.example.engine.WavAudioEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class EditorUiState(
    val projectId: Long = 0L,
    val title: String = "Untitled Voiceover",
    val scriptText: String = "",
    val defaultVoiceId: String = "",
    val speechSpeed: Float = 1.0f,
    val speechPitch: Float = 1.0f,
    val chunkSizeChars: Int = 360,
    val combinedAudioPath: String? = null,
    val totalDurationMs: Long = 0L,
    val wordCount: Int = 0,
    val charCount: Int = 0,
    val estimatedDurationMs: Long = 0L,
    val chunks: List<ParagraphItem> = emptyList(),
    val autoSaveStatus: String = "Local draft",
    val isExporting: Boolean = false
)

data class PendingExportRequest(
    val format: ExportFormat,
    val suggestedFileName: String,
    val sourceWavPath: String,
    val projectId: Long?,
    val projectTitle: String,
    val durationMs: Long,
    val voiceSummary: String
)

data class VoiceDesignerState(
    val isGenerating: Boolean = false,
    val isSaving: Boolean = false,
    val previewAudioPath: String? = null,
    val previewKey: String = "",
    val error: String? = null,
    val statusMessage: String = ""
)

class VoiceForgeViewModel(application: Application) : AndroidViewModel(application) {

    private val db = VoiceForgeDatabase.getInstance(application)
    private val repository = VoiceForgeRepository(application, db.dao())
    private val ttsEngine = TtsEngineManager(application)
    private val playbackController = AudioPlaybackController()

    private val _editor = MutableStateFlow(EditorUiState())
    val editor: StateFlow<EditorUiState> = _editor.asStateFlow()

    private val _generation = MutableStateFlow(GenerationState())
    val generation: StateFlow<GenerationState> = _generation.asStateFlow()

    private val _voiceFilters = MutableStateFlow(VoiceFilters())
    val voiceFilters: StateFlow<VoiceFilters> = _voiceFilters.asStateFlow()

    private val _previewingVoiceId = MutableStateFlow<String?>(null)
    val previewingVoiceId: StateFlow<String?> = _previewingVoiceId.asStateFlow()

    private val _pendingExport = MutableStateFlow<PendingExportRequest?>(null)
    val pendingExport: StateFlow<PendingExportRequest?> = _pendingExport.asStateFlow()

    private val _voiceDesigner = MutableStateFlow(VoiceDesignerState())
    val voiceDesigner: StateFlow<VoiceDesignerState> = _voiceDesigner.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val playback: StateFlow<PlaybackState> = playbackController.state
    val diagnostics: StateFlow<EngineDiagnostics> = ttsEngine.diagnostics

    val projects: StateFlow<List<ProjectEntity>> = repository.projectsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val downloadHistory: StateFlow<List<DownloadHistoryEntity>> = repository.downloadHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<StudioSettingsEntity> = repository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudioSettingsEntity())

    val favoriteVoiceIds: StateFlow<Set<String>> = repository.favoriteVoiceIdsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    private val customVoiceEntities: StateFlow<List<CustomVoiceEntity>> = repository.customVoicesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val geminiStudioVoices: List<TtsVoiceInfo> = GeminiTtsEngine.studioVoices()

    val allVoices: StateFlow<List<TtsVoiceInfo>> = combine(
        customVoiceEntities,
        ttsEngine.voices,
        repository.favoriteVoiceIdsFlow
    ) { customEntities, deviceVoices, favs ->
        val customMapped = customEntities.map { entity ->
            TtsVoiceInfo(
                id = "custom:${entity.id}",
                displayName = entity.name,
                languageCode = "multi",
                languageLabel = "Multilingual",
                countryLabel = entity.accentTag.ifBlank { "Custom AI" },
                genderTag = entity.genderTag.ifBlank { "Neutral" },
                styleTag = entity.styleTag.ifBlank { "Custom" },
                quality = VoiceQualityLevel.VERY_HIGH,
                isOffline = false,
                enginePackage = GeminiTtsEngine.ENGINE_PACKAGE,
                engineLabel = "Custom AI • ${entity.baseVoiceName}",
                isFavorite = favs.contains("custom:${entity.id}"),
                source = VoiceSource.CUSTOM_AI,
                baseVoiceName = entity.baseVoiceName,
                stylePrompt = entity.stylePrompt,
                description = entity.stylePrompt.ifBlank { "Custom voice built on ${entity.baseVoiceName}." },
                customVoiceId = entity.id,
                sampleAudioPath = entity.sampleAudioPath
            )
        }
        val studioMapped = geminiStudioVoices.map { it.copy(isFavorite = favs.contains(it.id)) }
        val deviceMapped = deviceVoices.map { it.copy(isFavorite = favs.contains(it.id)) }
        customMapped + studioMapped + deviceMapped
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        geminiStudioVoices
    )

    val filteredVoices: StateFlow<List<TtsVoiceInfo>> = combine(
        allVoices,
        _voiceFilters
    ) { voices, filters ->
        val q = filters.query.trim().lowercase()
        voices.filter { v ->
            val matchQuery = q.isEmpty() ||
                v.displayName.lowercase().contains(q) ||
                v.languageLabel.lowercase().contains(q) ||
                v.countryLabel.lowercase().contains(q) ||
                v.styleTag.lowercase().contains(q) ||
                v.description.lowercase().contains(q) ||
                v.baseVoiceName.lowercase().contains(q) ||
                v.id.lowercase().contains(q)
            val matchSource = when (filters.sourceFilter) {
                "GEMINI_AI" -> v.source == VoiceSource.GEMINI_AI
                "CUSTOM_AI" -> v.source == VoiceSource.CUSTOM_AI
                "ON_DEVICE" -> v.source == VoiceSource.ON_DEVICE
                else -> true
            }
            val matchLang = filters.languageCode == "ALL" || v.languageCode == filters.languageCode
            val matchGender = filters.genderTag == "ALL" || v.genderTag.equals(filters.genderTag, ignoreCase = true)
            val matchOffline = !filters.offlineOnly || v.isOffline
            val matchFav = !filters.favoritesOnly || v.isFavorite
            matchQuery && matchSource && matchLang && matchGender && matchOffline && matchFav
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), geminiStudioVoices)

    private var autoSaveJob: Job? = null
    private var generationJob: Job? = null
    private var designerJob: Job? = null
    private var isPausedFlag = false

    init {
        viewModelScope.launch {
            val savedSettings = repository.getSettings()
            ttsEngine.initialize(savedSettings.preferredEnginePackage)
            refreshStorageDiagnostics()

            val initialVoice = _editor.value.defaultVoiceId.ifBlank {
                geminiStudioVoices.firstOrNull { it.baseVoiceName == "Kore" }?.id
                    ?: geminiStudioVoices.first().id
            }

            _editor.value = _editor.value.copy(
                defaultVoiceId = initialVoice,
                speechSpeed = savedSettings.defaultSpeed,
                speechPitch = savedSettings.defaultPitch,
                chunkSizeChars = savedSettings.defaultChunkSizeChars
            )

            // Restore last active project if available
            val lastId = savedSettings.lastActiveProjectId
            if (lastId != null) {
                val lastProject = repository.getProject(lastId)
                if (lastProject != null) {
                    loadProjectIntoEditor(lastProject)
                }
            }
        }
    }

    fun refreshVoicesAndDiagnostics() {
        ttsEngine.reloadVoices()
        refreshStorageDiagnostics()
    }

    fun retryTtsEngineInit() {
        viewModelScope.launch {
            val savedSettings = repository.getSettings()
            ttsEngine.initialize(savedSettings.preferredEnginePackage)
            refreshStorageDiagnostics()
            emitMessage("Reconnecting to on-device speech engine...")
        }
    }

    fun refreshStorageDiagnostics() {
        viewModelScope.launch {
            val bytes = repository.calculateAudioStorageBytes()
            ttsEngine.refreshDiagnostics(bytes)
        }
    }

    fun updateVoiceFilters(transform: (VoiceFilters) -> VoiceFilters) {
        _voiceFilters.value = transform(_voiceFilters.value)
    }

    fun toggleFavoriteVoice(voice: TtsVoiceInfo) {
        viewModelScope.launch {
            repository.toggleFavoriteVoice(voice.id, voice.isFavorite)
            emitMessage(
                if (voice.isFavorite) "Removed from favorites" else "Added ${voice.displayName} to favorites"
            )
        }
    }

    fun selectDefaultVoice(voiceId: String) {
        _editor.value = _editor.value.copy(defaultVoiceId = voiceId)
        scheduleAutoSave()
        val label = allVoices.value.firstOrNull { it.id == voiceId }?.displayName ?: voiceId
        emitMessage("Project voice set to $label")
    }

    fun isAiVoiceId(voiceId: String): Boolean =
        voiceId.startsWith("gemini:") || voiceId.startsWith("custom:")

    private fun resolveVoiceById(voiceId: String): TtsVoiceInfo? =
        allVoices.value.firstOrNull { it.id == voiceId }
            ?: geminiStudioVoices.firstOrNull { it.id == voiceId }

    private suspend fun synthesizeChunkWithVoice(
        text: String,
        voiceId: String,
        speed: Float,
        pitch: Float,
        outputFile: File
    ): Result<File> {
        val voice = resolveVoiceById(voiceId)
        return when {
            voice?.source == VoiceSource.CUSTOM_AI -> {
                GeminiTtsEngine.synthesizeToWavFile(
                    context = getApplication(),
                    text = text,
                    baseVoiceName = voice.baseVoiceName,
                    stylePrompt = voice.stylePrompt,
                    speed = speed,
                    pitch = pitch,
                    outputFile = outputFile
                )
            }
            voice?.source == VoiceSource.GEMINI_AI || voiceId.startsWith("gemini:") -> {
                val baseName = voice?.baseVoiceName?.ifBlank { voiceId.removePrefix("gemini:") }
                    ?: voiceId.removePrefix("gemini:")
                GeminiTtsEngine.synthesizeToWavFile(
                    context = getApplication(),
                    text = text,
                    baseVoiceName = baseName,
                    stylePrompt = "",
                    speed = speed,
                    pitch = pitch,
                    outputFile = outputFile
                )
            }
            else -> {
                ttsEngine.synthesizeToWavFile(
                    text = text,
                    voiceId = voiceId,
                    speed = speed,
                    pitch = pitch,
                    outputFile = outputFile
                )
            }
        }
    }

    fun previewVoice(voice: TtsVoiceInfo) {
        if (voice.source == VoiceSource.ON_DEVICE && !diagnostics.value.isTtsReady) {
            emitMessage(diagnostics.value.initError ?: "On-device speech engine is still initializing.")
            return
        }

        // If custom voice already has its generated sample WAV, play it immediately
        val existingSample = voice.sampleAudioPath?.let { File(it) }
        if (voice.source == VoiceSource.CUSTOM_AI && existingSample != null && existingSample.exists() && existingSample.length() > 44L) {
            playbackController.playFile(existingSample.absolutePath, "Voice • ${voice.displayName}")
            return
        }

        viewModelScope.launch {
            _previewingVoiceId.value = voice.id
            val previewText = when {
                voice.source == VoiceSource.CUSTOM_AI ->
                    "Welcome to VoiceForge. This is ${voice.displayName}, your custom neural voice."
                voice.source == VoiceSource.GEMINI_AI ->
                    "Hello from VoiceForge. I am ${voice.displayName}, ready to bring your script to life."
                voice.languageCode == "en" ->
                    "Welcome to VoiceForge. This is a live on-device preview of this voice."
                else ->
                    "VoiceForge. ${voice.languageLabel}."
            }
            val file = repository.getPreviewAudioFile(voice.id)
            val result = synthesizeChunkWithVoice(
                text = previewText,
                voiceId = voice.id,
                speed = _editor.value.speechSpeed,
                pitch = _editor.value.speechPitch,
                outputFile = file
            )
            _previewingVoiceId.value = null
            result.onSuccess { wav ->
                playbackController.playFile(wav.absolutePath, "Preview • ${voice.displayName}")
                refreshStorageDiagnostics()
            }.onFailure { err ->
                if (voice.source == VoiceSource.ON_DEVICE) {
                    val spokeDirect = ttsEngine.speakDirectPreview(
                        text = previewText,
                        voiceId = voice.id,
                        speed = _editor.value.speechSpeed,
                        pitch = _editor.value.speechPitch
                    )
                    if (spokeDirect) {
                        emitMessage("Playing live preview via device speaker (file preview unavailable for this voice).")
                        return@onFailure
                    }
                }
                emitMessage(err.localizedMessage ?: "Preview failed for this voice.")
            }
        }
    }

    // Custom AI Voice Generator actions
    fun resetVoiceDesigner() {
        designerJob?.cancel()
        _voiceDesigner.value = VoiceDesignerState()
    }

    fun generateCustomVoicePreview(
        baseVoiceName: String,
        accentTag: String,
        styleTag: String,
        stylePrompt: String,
        sampleText: String
    ) {
        val textToSpeak = sampleText.trim()
            .ifBlank { "Hello! This is a brand new custom voice crafted inside VoiceForge Studio." }
        val combinedDirection = buildString {
            if (accentTag.isNotBlank() && accentTag != "Neutral") append("$accentTag accent. ")
            if (styleTag.isNotBlank()) append("$styleTag vocal tone. ")
            if (stylePrompt.isNotBlank()) append(stylePrompt.trim())
        }.trim()
        val key = "$baseVoiceName|$accentTag|$styleTag|$stylePrompt|$textToSpeak"

        designerJob?.cancel()
        designerJob = viewModelScope.launch {
            _voiceDesigner.value = VoiceDesignerState(
                isGenerating = true,
                statusMessage = "Generating neural voice sample with $baseVoiceName..."
            )
            val previewFile = repository.getPreviewAudioFile("designer_${baseVoiceName}_${System.currentTimeMillis()}")
            try {
                val result = GeminiTtsEngine.synthesizeToWavFile(
                    context = getApplication(),
                    text = textToSpeak,
                    baseVoiceName = baseVoiceName,
                    stylePrompt = combinedDirection,
                    speed = 1.0f,
                    pitch = 1.0f,
                    outputFile = previewFile
                )
                result.onSuccess { wav ->
                    _voiceDesigner.value = VoiceDesignerState(
                        isGenerating = false,
                        previewAudioPath = wav.absolutePath,
                        previewKey = key,
                        statusMessage = "Voice sample ready — tap Play or Save Voice"
                    )
                    playbackController.playFile(wav.absolutePath, "Custom Voice Preview")
                    refreshStorageDiagnostics()
                }.onFailure { err ->
                    _voiceDesigner.value = VoiceDesignerState(
                        isGenerating = false,
                        error = err.localizedMessage ?: "Could not generate voice sample."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun replayCustomVoicePreview() {
        val path = _voiceDesigner.value.previewAudioPath ?: return
        if (File(path).exists()) {
            playbackController.playFile(path, "Custom Voice Preview")
        }
    }

    fun saveCustomVoice(
        name: String,
        baseVoiceName: String,
        genderTag: String,
        accentTag: String,
        styleTag: String,
        stylePrompt: String,
        sampleText: String,
        onSaved: (TtsVoiceInfo?) -> Unit
    ) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) {
            _voiceDesigner.value = _voiceDesigner.value.copy(error = "Give your new voice a name first.")
            return
        }

        val textToSpeak = sampleText.trim()
            .ifBlank { "Hello! This is $cleanName, created inside VoiceForge Studio." }
        val combinedDirection = buildString {
            if (accentTag.isNotBlank() && accentTag != "Neutral") append("$accentTag accent. ")
            if (styleTag.isNotBlank()) append("$styleTag vocal tone. ")
            if (stylePrompt.isNotBlank()) append(stylePrompt.trim())
        }.trim()
        val key = "$baseVoiceName|$accentTag|$styleTag|$stylePrompt|$textToSpeak"

        viewModelScope.launch {
            _voiceDesigner.value = _voiceDesigner.value.copy(
                isSaving = true,
                error = null,
                statusMessage = "Saving custom voice..."
            )
            val savedFile = repository.getCustomVoiceSampleFile(cleanName)
            val existingPreview = _voiceDesigner.value.previewAudioPath
                ?.takeIf { _voiceDesigner.value.previewKey == key && File(it).exists() && File(it).length() > 44L }

            val audioPath: String? = if (existingPreview != null) {
                withContext(Dispatchers.IO) {
                    runCatching {
                        File(existingPreview).copyTo(savedFile, overwrite = true)
                        savedFile.absolutePath
                    }.getOrNull()
                }
            } else {
                val generated = GeminiTtsEngine.synthesizeToWavFile(
                    context = getApplication(),
                    text = textToSpeak,
                    baseVoiceName = baseVoiceName,
                    stylePrompt = combinedDirection,
                    speed = 1.0f,
                    pitch = 1.0f,
                    outputFile = savedFile
                )
                generated.onFailure { err ->
                    _voiceDesigner.value = _voiceDesigner.value.copy(
                        isSaving = false,
                        error = err.localizedMessage ?: "Failed to generate sample for this voice."
                    )
                    return@launch
                }.getOrNull()?.absolutePath
            }

            val newId = repository.saveCustomVoice(
                CustomVoiceEntity(
                    name = cleanName,
                    baseVoiceName = baseVoiceName,
                    genderTag = genderTag,
                    accentTag = accentTag,
                    styleTag = styleTag,
                    stylePrompt = combinedDirection,
                    sampleText = textToSpeak,
                    sampleAudioPath = audioPath
                )
            )
            val customVoiceIdString = "custom:$newId"
            _editor.value = _editor.value.copy(defaultVoiceId = customVoiceIdString)
            scheduleAutoSave()
            refreshStorageDiagnostics()
            _voiceDesigner.value = VoiceDesignerState()
            emitMessage("Saved custom voice \"$cleanName\"")
            onSaved(resolveVoiceById(customVoiceIdString))
        }
    }

    fun deleteCustomVoice(voice: TtsVoiceInfo) {
        val cid = voice.customVoiceId ?: return
        val entity = customVoiceEntities.value.firstOrNull { it.id == cid } ?: return
        viewModelScope.launch {
            repository.deleteCustomVoice(entity)
            if (_editor.value.defaultVoiceId == voice.id) {
                _editor.value = _editor.value.copy(
                    defaultVoiceId = geminiStudioVoices.firstOrNull { it.baseVoiceName == "Kore" }?.id.orEmpty()
                )
            }
            refreshStorageDiagnostics()
            emitMessage("Deleted custom voice \"${voice.displayName}\"")
        }
    }

    // Editor Actions
    fun updateScriptTitle(newTitle: String) {
        _editor.value = _editor.value.copy(title = newTitle)
        scheduleAutoSave()
    }

    fun updateScriptText(newText: String) {
        val current = _editor.value
        val chunkTexts = ScriptProcessor.splitIntoChunks(newText, current.chunkSizeChars)
        val mergedChunks = chunkTexts.mapIndexed { idx, txt ->
            val prev = current.chunks.getOrNull(idx)
            if (prev != null && prev.text == txt) {
                prev.copy(index = idx)
            } else {
                ParagraphItem(
                    index = idx,
                    text = txt,
                    voiceIdOverride = prev?.voiceIdOverride,
                    status = ChunkStatus.PENDING
                )
            }
        }
        val derivedTitle = if (current.title == "Untitled Voiceover" && newText.length > 20) {
            ScriptProcessor.deriveProjectTitle(newText)
        } else {
            current.title
        }
        _editor.value = current.copy(
            title = derivedTitle,
            scriptText = newText,
            wordCount = ScriptProcessor.countWords(newText),
            charCount = ScriptProcessor.countChars(newText),
            estimatedDurationMs = ScriptProcessor.estimateDurationMs(newText, current.speechSpeed),
            chunks = mergedChunks,
            autoSaveStatus = "Saving..."
        )
        scheduleAutoSave()
    }

    fun updateSpeechSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        val cur = _editor.value
        _editor.value = cur.copy(
            speechSpeed = clamped,
            estimatedDurationMs = ScriptProcessor.estimateDurationMs(cur.scriptText, clamped)
        )
        scheduleAutoSave()
    }

    fun updateSpeechPitch(pitch: Float) {
        _editor.value = _editor.value.copy(speechPitch = pitch.coerceIn(0.5f, 1.8f))
        scheduleAutoSave()
    }

    fun updateChunkSize(chunkSizeChars: Int) {
        val clamped = chunkSizeChars.coerceIn(120, 600)
        val cur = _editor.value
        val chunkTexts = ScriptProcessor.splitIntoChunks(cur.scriptText, clamped)
        val rebuilt = chunkTexts.mapIndexed { idx, txt ->
            val matching = cur.chunks.firstOrNull { it.text == txt && it.status == ChunkStatus.COMPLETED }
            if (matching != null) {
                matching.copy(index = idx)
            } else {
                ParagraphItem(index = idx, text = txt)
            }
        }
        _editor.value = cur.copy(
            chunkSizeChars = clamped,
            chunks = rebuilt
        )
        scheduleAutoSave()
    }

    fun setParagraphVoiceOverride(chunkIndex: Int, voiceId: String?) {
        val cur = _editor.value
        val updated = cur.chunks.map { chunk ->
            if (chunk.index == chunkIndex) chunk.copy(voiceIdOverride = voiceId) else chunk
        }
        _editor.value = cur.copy(chunks = updated)
        scheduleAutoSave()
    }

    fun applyVoiceToAllParagraphs(voiceId: String) {
        val cur = _editor.value
        val updated = cur.chunks.map { it.copy(voiceIdOverride = null) }
        _editor.value = cur.copy(
            defaultVoiceId = voiceId,
            chunks = updated
        )
        scheduleAutoSave()
        emitMessage("Voice applied across all paragraphs")
    }

    fun clearScript() {
        cancelGeneration()
        val cur = _editor.value
        _editor.value = cur.copy(
            scriptText = "",
            wordCount = 0,
            charCount = 0,
            estimatedDurationMs = 0L,
            chunks = emptyList(),
            combinedAudioPath = null,
            totalDurationMs = 0L,
            autoSaveStatus = "Cleared"
        )
        playbackController.clearLoadedAudio()
        scheduleAutoSave()
    }

    fun startNewProject() {
        cancelGeneration()
        playbackController.clearLoadedAudio()
        val curSettings = settings.value
        val fallbackVoice = _editor.value.defaultVoiceId.ifBlank {
            geminiStudioVoices.firstOrNull { it.baseVoiceName == "Kore" }?.id
                ?: geminiStudioVoices.first().id
        }
        _editor.value = EditorUiState(
            projectId = 0L,
            title = "Untitled Voiceover",
            defaultVoiceId = fallbackVoice,
            speechSpeed = curSettings.defaultSpeed,
            speechPitch = curSettings.defaultPitch,
            chunkSizeChars = curSettings.defaultChunkSizeChars,
            autoSaveStatus = "New local draft"
        )
        _generation.value = GenerationState()
    }

    fun loadSampleCreatorScript() {
        val sample = """
            Welcome back to the channel! Today we are breaking down three practical audio habits that instantly make your YouTube videos feel sharper and easier to watch.

            First, always tighten your opening ten seconds. Lead with the payoff, remove filler pauses, and let your pacing match the energy of your visual edit.

            Second, keep your script segmented into clean, spoken paragraphs. Reading short chunks improves natural rhythm and makes re-recording a single sentence effortless.
        """.trimIndent()
        updateScriptTitle("Sample YouTube Intro")
        updateScriptText(sample)
        emitMessage("Sample script loaded into editor")
    }

    fun importScriptFromUri(uri: Uri) {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                try {
                    val cr = getApplication<Application>().contentResolver
                    val displayName = cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                        if (c.moveToFirst()) c.getString(0) else null
                    }
                    val text = cr.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                    Pair(displayName, text)
                } catch (e: Exception) {
                    null
                }
            }
            if (loaded == null || loaded.second.isBlank()) {
                emitMessage("Could not read text from the selected file.")
            } else {
                val cleanTitle = loaded.first?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }
                if (cleanTitle != null) updateScriptTitle(cleanTitle)
                updateScriptText(loaded.second)
                emitMessage("Imported ${ScriptProcessor.countWords(loaded.second)} words from TXT file")
            }
        }
    }

    fun openProject(project: ProjectEntity) {
        cancelGeneration()
        viewModelScope.launch {
            loadProjectIntoEditor(project)
            repository.saveSettings(settings.value.copy(lastActiveProjectId = project.id))
        }
    }

    private suspend fun loadProjectIntoEditor(project: ProjectEntity) {
        val storedChunks = repository.getChunks(project.id)
        val chunkItems = if (storedChunks.isNotEmpty()) {
            storedChunks.map { entity ->
                val fileExists = entity.audioPath != null && File(entity.audioPath).exists()
                val status = runCatching { ChunkStatus.valueOf(entity.status) }.getOrDefault(ChunkStatus.PENDING)
                ParagraphItem(
                    id = entity.id,
                    index = entity.chunkIndex,
                    text = entity.text,
                    voiceIdOverride = entity.voiceIdOverride,
                    status = if (status == ChunkStatus.COMPLETED && !fileExists) ChunkStatus.PENDING else status,
                    audioPath = if (fileExists) entity.audioPath else null,
                    durationMs = if (fileExists) entity.durationMs else 0L,
                    errorMessage = entity.errorMessage
                )
            }
        } else {
            ScriptProcessor.splitIntoChunks(project.scriptText, project.chunkSizeChars).mapIndexed { idx, txt ->
                ParagraphItem(index = idx, text = txt)
            }
        }

        val combinedPath = project.combinedAudioPath?.takeIf { File(it).exists() }
        _editor.value = EditorUiState(
            projectId = project.id,
            title = project.title,
            scriptText = project.scriptText,
            defaultVoiceId = project.defaultVoiceId.ifBlank {
                _editor.value.defaultVoiceId.ifBlank {
                    geminiStudioVoices.firstOrNull { it.baseVoiceName == "Kore" }?.id
                        ?: geminiStudioVoices.first().id
                }
            },
            speechSpeed = project.speechSpeed,
            speechPitch = project.speechPitch,
            chunkSizeChars = project.chunkSizeChars,
            combinedAudioPath = combinedPath,
            totalDurationMs = if (combinedPath != null) project.totalDurationMs else 0L,
            wordCount = ScriptProcessor.countWords(project.scriptText),
            charCount = ScriptProcessor.countChars(project.scriptText),
            estimatedDurationMs = ScriptProcessor.estimateDurationMs(project.scriptText, project.speechSpeed),
            chunks = chunkItems,
            autoSaveStatus = "Loaded from device"
        )
        if (combinedPath != null) {
            playbackController.loadFileWithoutPlaying(combinedPath, project.title)
        } else {
            playbackController.clearLoadedAudio()
        }
    }

    fun renameProject(projectId: Long, newTitle: String) {
        if (newTitle.isBlank()) return
        viewModelScope.launch {
            repository.renameProject(projectId, newTitle)
            if (_editor.value.projectId == projectId) {
                _editor.value = _editor.value.copy(title = newTitle.trim())
            }
            emitMessage("Project renamed")
        }
    }

    fun deleteProject(projectId: Long) {
        viewModelScope.launch {
            if (_editor.value.projectId == projectId) {
                startNewProject()
            }
            repository.deleteProject(projectId)
            refreshStorageDiagnostics()
            emitMessage("Project and local audio deleted")
        }
    }

    // Real Incremental Generation Engine
    fun generateVoiceover(onlyFailedOrPending: Boolean = true) {
        val current = _editor.value
        if (current.scriptText.isBlank()) {
            emitMessage("Enter or import a script before generating.")
            return
        }
        val activeVoiceId = _editor.value.defaultVoiceId.ifBlank {
            geminiStudioVoices.first().id
        }
        if (_editor.value.defaultVoiceId.isBlank()) {
            _editor.value = _editor.value.copy(defaultVoiceId = activeVoiceId)
        }

        val enforceConsistency = settings.value.enforceProjectVoiceConsistency
        val usesDeviceTts = current.chunks.any { chunk ->
            val vId = if (enforceConsistency) activeVoiceId else (chunk.voiceIdOverride ?: activeVoiceId)
            !isAiVoiceId(vId)
        } || !isAiVoiceId(activeVoiceId)

        if (usesDeviceTts && diagnostics.value.isInitializing) {
            emitMessage("On-device speech engine is still initializing — please wait or pick an AI Studio voice.")
            return
        }
        if (usesDeviceTts && !diagnostics.value.isTtsReady) {
            val err = diagnostics.value.initError ?: "On-device speech engine is not ready. Switch to an AI Studio voice or tap Retry Engine."
            _generation.value = GenerationState(lastError = err, statusMessage = err)
            emitMessage(err)
            return
        }
        if (generationJob?.isActive == true) {
            emitMessage("Generation is already running.")
            return
        }

        isPausedFlag = false
        generationJob = viewModelScope.launch {
            val projectId = persistCurrentProjectImmediately()
            val workingChunks = _editor.value.chunks.toMutableList()
            if (workingChunks.isEmpty()) {
                _generation.value = GenerationState(lastError = "No valid paragraphs detected.")
                return@launch
            }

            val targets = workingChunks.indices.filter { idx ->
                if (!onlyFailedOrPending) true
                else {
                    val c = workingChunks[idx]
                    c.status != ChunkStatus.COMPLETED || c.audioPath == null || !File(c.audioPath).exists()
                }
            }

            if (targets.isEmpty() && _editor.value.combinedAudioPath != null && File(_editor.value.combinedAudioPath!!).exists()) {
                emitMessage("All paragraphs are already generated. Re-combining audio.")
                combineChunksIntoProject(projectId, workingChunks)
                return@launch
            }

            val enforceConsistency = settings.value.enforceProjectVoiceConsistency
            val totalCount = workingChunks.size
            var completedCount = workingChunks.count { it.status == ChunkStatus.COMPLETED && it.audioPath != null && File(it.audioPath).exists() }
            var failedCount = 0

            _generation.value = GenerationState(
                isRunning = true,
                isPaused = false,
                currentChunkIndex = targets.firstOrNull() ?: 0,
                totalChunks = totalCount,
                completedChunks = completedCount,
                failedChunks = 0,
                progressPercent = ((completedCount * 100f) / totalCount).toInt().coerceIn(0, 100),
                statusMessage = "Preparing on-device speech synthesis..."
            )

            for (idx in targets) {
                while (isPausedFlag) {
                    delay(200L)
                }

                val chunk = workingChunks[idx]
                workingChunks[idx] = chunk.copy(status = ChunkStatus.GENERATING, errorMessage = null)
                _editor.value = _editor.value.copy(chunks = workingChunks.toList())
                _generation.value = _generation.value.copy(
                    currentChunkIndex = idx,
                    statusMessage = "Synthesizing paragraph ${idx + 1} of $totalCount..."
                )

                val chosenVoiceId = if (enforceConsistency) {
                    _editor.value.defaultVoiceId
                } else {
                    chunk.voiceIdOverride ?: _editor.value.defaultVoiceId
                }

                val outFile = repository.getChunkAudioFile(projectId, idx)
                val result = synthesizeChunkWithVoice(
                    text = chunk.text,
                    voiceId = chosenVoiceId,
                    speed = _editor.value.speechSpeed,
                    pitch = _editor.value.speechPitch,
                    outputFile = outFile
                )

                if (result.isSuccess) {
                    val durMs = WavAudioEngine.readWavDurationMs(outFile)
                    workingChunks[idx] = chunk.copy(
                        status = ChunkStatus.COMPLETED,
                        audioPath = outFile.absolutePath,
                        durationMs = durMs,
                        errorMessage = null
                    )
                    completedCount = workingChunks.count { it.status == ChunkStatus.COMPLETED }
                } else {
                    val errMsg = result.exceptionOrNull()?.localizedMessage ?: "Synthesis failed"
                    workingChunks[idx] = chunk.copy(
                        status = ChunkStatus.FAILED,
                        errorMessage = errMsg
                    )
                    failedCount++
                    _generation.value = _generation.value.copy(lastError = errMsg)
                }

                _editor.value = _editor.value.copy(chunks = workingChunks.toList())
                persistChunks(projectId, workingChunks)
                val doneOrFailed = completedCount + failedCount
                _generation.value = _generation.value.copy(
                    completedChunks = completedCount,
                    failedChunks = failedCount,
                    progressPercent = ((doneOrFailed * 100f) / totalCount).toInt().coerceIn(0, 100)
                )
            }

            if (completedCount > 0 && settings.value.autoCombineOnComplete) {
                _generation.value = _generation.value.copy(
                    statusMessage = "Combining audio chunks into master WAV..."
                )
                combineChunksIntoProject(projectId, workingChunks)
            }

            val finalMsg = when {
                failedCount == 0 -> "Completed all $completedCount paragraphs"
                completedCount == 0 -> _generation.value.lastError ?: "Generation failed for all paragraphs."
                else -> "Completed $completedCount of $totalCount paragraphs ($failedCount failed — tap Retry)."
            }

            _generation.value = _generation.value.copy(
                isRunning = false,
                isPaused = false,
                statusMessage = finalMsg,
                progressPercent = if (failedCount == 0) 100 else ((completedCount * 100f) / totalCount).toInt()
            )
            refreshStorageDiagnostics()
            emitMessage(finalMsg)
        }
    }

    fun retrySingleParagraph(chunkIndex: Int) {
        val chunkPreview = _editor.value.chunks.getOrNull(chunkIndex) ?: return
        val voicePreviewId = if (settings.value.enforceProjectVoiceConsistency) {
            _editor.value.defaultVoiceId
        } else {
            chunkPreview.voiceIdOverride ?: _editor.value.defaultVoiceId
        }
        if (!isAiVoiceId(voicePreviewId) && !diagnostics.value.isTtsReady) {
            emitMessage(diagnostics.value.initError ?: "On-device speech engine not ready.")
            return
        }
        viewModelScope.launch {
            val projectId = persistCurrentProjectImmediately()
            val workingChunks = _editor.value.chunks.toMutableList()
            val chunk = workingChunks.getOrNull(chunkIndex) ?: return@launch

            workingChunks[chunkIndex] = chunk.copy(status = ChunkStatus.GENERATING, errorMessage = null)
            _editor.value = _editor.value.copy(chunks = workingChunks.toList())

            val chosenVoiceId = if (settings.value.enforceProjectVoiceConsistency) {
                _editor.value.defaultVoiceId
            } else {
                chunk.voiceIdOverride ?: _editor.value.defaultVoiceId
            }

            val outFile = repository.getChunkAudioFile(projectId, chunkIndex)
            val result = synthesizeChunkWithVoice(
                text = chunk.text,
                voiceId = chosenVoiceId,
                speed = _editor.value.speechSpeed,
                pitch = _editor.value.speechPitch,
                outputFile = outFile
            )

            result.onSuccess {
                val durMs = WavAudioEngine.readWavDurationMs(outFile)
                workingChunks[chunkIndex] = chunk.copy(
                    status = ChunkStatus.COMPLETED,
                    audioPath = outFile.absolutePath,
                    durationMs = durMs,
                    errorMessage = null
                )
                _editor.value = _editor.value.copy(chunks = workingChunks.toList())
                persistChunks(projectId, workingChunks)
                combineChunksIntoProject(projectId, workingChunks)
                emitMessage("Paragraph ${chunkIndex + 1} regenerated")
            }.onFailure { err ->
                workingChunks[chunkIndex] = chunk.copy(
                    status = ChunkStatus.FAILED,
                    errorMessage = err.localizedMessage ?: "Retry failed"
                )
                _editor.value = _editor.value.copy(chunks = workingChunks.toList())
                persistChunks(projectId, workingChunks)
                emitMessage(err.localizedMessage ?: "Retry failed")
            }
            refreshStorageDiagnostics()
        }
    }

    fun pauseGeneration() {
        isPausedFlag = true
        _generation.value = _generation.value.copy(
            isPaused = true,
            statusMessage = "Paused after current paragraph completes"
        )
    }

    fun resumeGeneration() {
        isPausedFlag = false
        _generation.value = _generation.value.copy(
            isPaused = false,
            statusMessage = "Resuming speech generation..."
        )
    }

    fun cancelGeneration() {
        isPausedFlag = false
        if (generationJob?.isActive == true) {
            generationJob?.cancel()
            ttsEngine.stopSynthesis()
            val cleaned = _editor.value.chunks.map {
                if (it.status == ChunkStatus.GENERATING) it.copy(status = ChunkStatus.PENDING) else it
            }
            _editor.value = _editor.value.copy(chunks = cleaned)
            _generation.value = _generation.value.copy(
                isRunning = false,
                isPaused = false,
                statusMessage = "Canceled — completed chunks preserved"
            )
            emitMessage("Generation canceled. Completed paragraphs were kept.")
        }
    }

    private suspend fun combineChunksIntoProject(projectId: Long, chunks: List<ParagraphItem>) {
        val completedFiles = chunks
            .sortedBy { it.index }
            .filter { it.status == ChunkStatus.COMPLETED && it.audioPath != null }
            .map { File(it.audioPath!!) }
            .filter { it.exists() && it.length() > 44L }

        if (completedFiles.isEmpty()) return

        val combinedFile = repository.getCombinedAudioFile(projectId)
        val combineResult = WavAudioEngine.combineWavFiles(completedFiles, combinedFile)
        val finalFileAndDuration: Pair<File, Long>? = combineResult.getOrNull()?.let { combinedFile to it }
            ?: if (completedFiles.size == 1) {
                val single = completedFiles.first()
                single to (chunks.firstOrNull { it.audioPath == single.absolutePath }?.durationMs ?: 0L)
            } else {
                null
            }

        if (finalFileAndDuration != null) {
            val (finalFile, totalDuration) = finalFileAndDuration
            _editor.value = _editor.value.copy(
                combinedAudioPath = finalFile.absolutePath,
                totalDurationMs = totalDuration
            )
            val existing = repository.getProject(projectId)
            if (existing != null) {
                repository.saveProject(
                    existing.copy(
                        combinedAudioPath = finalFile.absolutePath,
                        totalDurationMs = totalDuration,
                        completedChunks = completedFiles.size,
                        totalChunks = chunks.size
                    )
                )
            }
            playbackController.loadFileWithoutPlaying(finalFile.absolutePath, _editor.value.title)
        } else {
            emitMessage(
                "Could not combine audio chunks: ${combineResult.exceptionOrNull()?.localizedMessage ?: "Unsupported WAV format"}"
            )
        }
    }

    // Playback Controls
    fun togglePlayPause() {
        val pb = playbackController.state.value
        if (pb.activeAudioPath == null && _editor.value.combinedAudioPath != null) {
            playbackController.playFile(_editor.value.combinedAudioPath!!, _editor.value.title)
        } else {
            playbackController.togglePlayPause()
        }
    }

    fun playCombinedAudio() {
        val path = _editor.value.combinedAudioPath ?: return
        playbackController.playFile(path, _editor.value.title)
    }

    fun playParagraphPreview(item: ParagraphItem) {
        val path = item.audioPath ?: return
        playbackController.playFile(
            filePath = path,
            title = "Paragraph ${item.index + 1}",
            paragraphIndex = item.index
        )
    }

    fun seekPlayback(positionMs: Long) = playbackController.seekTo(positionMs)
    fun setPlaybackSpeed(speed: Float) = playbackController.setSpeed(speed)
    fun setPlaybackVolume(volume: Float) = playbackController.setVolume(volume)

    // Export via SAF (Zero Storage Permission)
    fun requestExportCurrentProject(format: ExportFormat) {
        val path = _editor.value.combinedAudioPath
        if (path == null || !File(path).exists()) {
            emitMessage("Generate audio first before exporting.")
            return
        }
        val voiceName = allVoices.value.firstOrNull { it.id == _editor.value.defaultVoiceId }?.displayName
            ?: "System Voice"
        val suggested = "${Formatters.sanitizeFileName(_editor.value.title)}.${format.extension}"
        _pendingExport.value = PendingExportRequest(
            format = format,
            suggestedFileName = suggested,
            sourceWavPath = path,
            projectId = _editor.value.projectId.takeIf { it > 0L },
            projectTitle = _editor.value.title,
            durationMs = _editor.value.totalDurationMs,
            voiceSummary = voiceName
        )
    }

    fun requestReExportFromHistory(entry: DownloadHistoryEntity, format: ExportFormat) {
        val path = entry.localSourcePath
        if (path == null || !File(path).exists()) {
            emitMessage("Original local WAV file is no longer available on device.")
            return
        }
        val suggested = "${Formatters.sanitizeFileName(entry.projectTitle)}.${format.extension}"
        _pendingExport.value = PendingExportRequest(
            format = format,
            suggestedFileName = suggested,
            sourceWavPath = path,
            projectId = entry.projectId,
            projectTitle = entry.projectTitle,
            durationMs = entry.durationMs,
            voiceSummary = entry.voiceSummary
        )
    }

    fun consumePendingExport() {
        _pendingExport.value = null
    }

    fun completeExportToUri(destUri: Uri, req: PendingExportRequest) {
        viewModelScope.launch {
            _editor.value = _editor.value.copy(isExporting = true)
            val sourceWav = File(req.sourceWavPath)
            val exportResult = withContext(Dispatchers.IO) {
                try {
                    val fileToCopy = when (req.format) {
                        ExportFormat.WAV -> sourceWav
                        ExportFormat.M4A -> {
                            val tempM4a = File(getApplication<Application>().cacheDir, "export_${System.currentTimeMillis()}.m4a")
                            val encoded = WavAudioEngine.encodeWavToM4a(sourceWav, tempM4a)
                            encoded.getOrThrow()
                        }
                    }

                    val cr = getApplication<Application>().contentResolver
                    cr.openOutputStream(destUri)?.use { out ->
                        fileToCopy.inputStream().use { input ->
                            input.copyTo(out)
                        }
                    } ?: throw IllegalStateException("Could not open destination file stream.")

                    val bytesWritten = fileToCopy.length()
                    if (req.format == ExportFormat.M4A && fileToCopy.exists()) {
                        fileToCopy.delete()
                    }
                    Result.success(bytesWritten)
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }

            _editor.value = _editor.value.copy(isExporting = false)
            exportResult.onSuccess { sizeBytes ->
                repository.addDownloadHistory(
                    DownloadHistoryEntity(
                        projectId = req.projectId,
                        projectTitle = req.projectTitle,
                        fileName = req.suggestedFileName,
                        format = req.format.name,
                        fileSizeBytes = sizeBytes,
                        durationMs = req.durationMs,
                        voiceSummary = req.voiceSummary,
                        localSourcePath = req.sourceWavPath
                    )
                )
                emitMessage("Saved ${req.format.name} (${Formatters.formatBytes(sizeBytes)})")
            }.onFailure { err ->
                emitMessage("Export failed: ${err.localizedMessage}")
            }
        }
    }

    // History & Settings
    fun deleteHistoryEntry(id: Long) {
        viewModelScope.launch {
            repository.deleteDownloadHistory(id)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearDownloadHistory()
            emitMessage("Export history cleared")
        }
    }

    fun updateSettings(transform: (StudioSettingsEntity) -> StudioSettingsEntity) {
        viewModelScope.launch {
            val updated = transform(repository.getSettings())
            repository.saveSettings(updated)
        }
    }

    fun switchTtsEngine(packageName: String) {
        viewModelScope.launch {
            val updated = repository.getSettings().copy(preferredEnginePackage = packageName)
            repository.saveSettings(updated)
            _editor.value = _editor.value.copy(defaultVoiceId = "")
            ttsEngine.initialize(packageName)
            emitMessage("Switching on-device speech engine...")
        }
    }

    fun clearCachedPreviews() {
        viewModelScope.launch {
            val freed = repository.clearCachedPreviews()
            refreshStorageDiagnostics()
            emitMessage("Cleared preview cache (${Formatters.formatBytes(freed)} freed)")
        }
    }

    fun clearAllGeneratedAudio() {
        viewModelScope.launch {
            playbackController.clearLoadedAudio()
            val freed = repository.clearAllGeneratedAudio()
            _editor.value = _editor.value.copy(
                combinedAudioPath = null,
                totalDurationMs = 0L,
                chunks = _editor.value.chunks.map {
                    it.copy(status = ChunkStatus.PENDING, audioPath = null, durationMs = 0L)
                }
            )
            refreshStorageDiagnostics()
            emitMessage("Removed local audio files (${Formatters.formatBytes(freed)} freed)")
        }
    }

    private fun scheduleAutoSave() {
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(800L)
            persistCurrentProjectImmediately()
        }
    }

    private suspend fun persistCurrentProjectImmediately(): Long {
        val cur = _editor.value
        val existingCreated = if (cur.projectId > 0L) {
            repository.getProject(cur.projectId)?.createdAt ?: System.currentTimeMillis()
        } else {
            System.currentTimeMillis()
        }
        val entity = ProjectEntity(
            id = cur.projectId,
            title = cur.title.ifBlank { "Untitled Voiceover" },
            scriptText = cur.scriptText,
            defaultVoiceId = cur.defaultVoiceId,
            speechSpeed = cur.speechSpeed,
            speechPitch = cur.speechPitch,
            chunkSizeChars = cur.chunkSizeChars,
            combinedAudioPath = cur.combinedAudioPath,
            totalDurationMs = cur.totalDurationMs,
            wordCount = cur.wordCount,
            charCount = cur.charCount,
            completedChunks = cur.chunks.count { it.status == ChunkStatus.COMPLETED },
            totalChunks = cur.chunks.size,
            createdAt = existingCreated,
            updatedAt = System.currentTimeMillis()
        )
        val savedId = repository.saveProject(entity)
        _editor.value = _editor.value.copy(
            projectId = savedId,
            autoSaveStatus = "Saved locally"
        )
        persistChunks(savedId, cur.chunks)
        val curSettings = repository.getSettings()
        if (curSettings.lastActiveProjectId != savedId) {
            repository.saveSettings(curSettings.copy(lastActiveProjectId = savedId))
        }
        return savedId
    }

    private suspend fun persistChunks(projectId: Long, chunks: List<ParagraphItem>) {
        val entities = chunks.map { item ->
            ParagraphChunkEntity(
                projectId = projectId,
                chunkIndex = item.index,
                text = item.text,
                voiceIdOverride = item.voiceIdOverride,
                status = item.status.name,
                audioPath = item.audioPath,
                durationMs = item.durationMs,
                errorMessage = item.errorMessage
            )
        }
        repository.replaceChunks(projectId, entities)
    }

    private fun emitMessage(message: String) {
        _messages.tryEmit(message)
    }

    override fun onCleared() {
        super.onCleared()
        generationJob?.cancel()
        playbackController.release()
        ttsEngine.shutdown()
    }
}
