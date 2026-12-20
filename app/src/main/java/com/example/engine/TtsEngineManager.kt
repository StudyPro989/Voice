package com.example.engine

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.data.model.EngineDiagnostics
import com.example.data.model.EngineInfo
import com.example.data.model.TtsVoiceInfo
import com.example.data.model.VoiceQualityLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume

class TtsEngineManager(private val context: Context) {

    private var tts: TextToSpeech? = null
    private var voiceMap: Map<String, Voice> = emptyMap()
    private val synthesisMutex = Mutex()
    private var currentEnginePkg: String = ""

    private val _voices = MutableStateFlow<List<TtsVoiceInfo>>(emptyList())
    val voices: StateFlow<List<TtsVoiceInfo>> = _voices.asStateFlow()

    private val _diagnostics = MutableStateFlow(EngineDiagnostics())
    val diagnostics: StateFlow<EngineDiagnostics> = _diagnostics.asStateFlow()

    fun initialize(preferredEnginePackage: String = "") {
        _diagnostics.value = _diagnostics.value.copy(
            isInitializing = true,
            initError = null
        )
        releaseTtsOnly()

        val initListener = TextToSpeech.OnInitListener { status ->
            if (status == TextToSpeech.SUCCESS) {
                val activeTts = tts ?: return@OnInitListener
                val engines = readInstalledEngines(activeTts)
                val resolvedPkg = preferredEnginePackage.ifBlank {
                    activeTts.defaultEngine ?: engines.firstOrNull()?.packageName.orEmpty()
                }
                currentEnginePkg = resolvedPkg
                val engineLabel = engines.firstOrNull { it.packageName == resolvedPkg }?.label
                    ?: resolvedPkg.ifBlank { "Android System TTS" }

                val loadedVoices = readRealVoices(activeTts, resolvedPkg, engineLabel)
                _voices.value = loadedVoices
                _diagnostics.value = buildDiagnostics(
                    isReady = true,
                    activePkg = resolvedPkg,
                    activeLabel = engineLabel,
                    engines = engines,
                    loadedVoices = loadedVoices,
                    initError = null
                )
            } else {
                val engines = try {
                    val temp = tts
                    if (temp != null) readInstalledEngines(temp) else emptyList()
                } catch (_: Exception) {
                    emptyList()
                }
                _voices.value = emptyList()
                _diagnostics.value = buildDiagnostics(
                    isReady = false,
                    activePkg = preferredEnginePackage,
                    activeLabel = "Unavailable",
                    engines = engines,
                    loadedVoices = emptyList(),
                    initError = "On-device TextToSpeech engine failed to initialize (status $status). Install or enable a speech engine in Android Settings."
                )
            }
        }

        tts = try {
            if (preferredEnginePackage.isNotBlank()) {
                TextToSpeech(context.applicationContext, initListener, preferredEnginePackage)
            } else {
                TextToSpeech(context.applicationContext, initListener)
            }
        } catch (e: Exception) {
            _diagnostics.value = buildDiagnostics(
                isReady = false,
                activePkg = preferredEnginePackage,
                activeLabel = "Unavailable",
                engines = emptyList(),
                loadedVoices = emptyList(),
                initError = e.localizedMessage ?: "Failed to bind Android TextToSpeech service."
            )
            null
        }
    }

    fun refreshDiagnostics(appAudioStorageBytes: Long) {
        val current = _diagnostics.value
        _diagnostics.value = current.copy(
            appAudioStorageBytes = appAudioStorageBytes,
            freeStorageMb = readFreeStorageMb(),
            availableRamMb = readAvailableRamMb()
        )
    }

    fun reloadVoices() {
        val activeTts = tts ?: return
        val engines = readInstalledEngines(activeTts)
        val engineLabel = engines.firstOrNull { it.packageName == currentEnginePkg }?.label
            ?: currentEnginePkg.ifBlank { "Android System TTS" }
        val loadedVoices = readRealVoices(activeTts, currentEnginePkg, engineLabel)
        _voices.value = loadedVoices
        _diagnostics.value = _diagnostics.value.copy(
            totalVoices = loadedVoices.size,
            offlineVoices = loadedVoices.count { it.isOffline },
            languageCount = loadedVoices.map { it.languageCode }.distinct().size,
            availableEngines = engines
        )
    }

    suspend fun synthesizeToWavFile(
        text: String,
        voiceId: String,
        speed: Float,
        pitch: Float,
        outputFile: File
    ): Result<File> = synthesisMutex.withLock {
        withContext(Dispatchers.IO) {
            val activeTts = tts
                ?: return@withContext Result.failure(IllegalStateException("Speech engine is not initialized."))

            if (!_diagnostics.value.isTtsReady) {
                return@withContext Result.failure(
                    IllegalStateException(_diagnostics.value.initError ?: "Speech engine is not ready.")
                )
            }

            if (text.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Cannot synthesize empty text."))
            }

            outputFile.parentFile?.mkdirs()
            if (outputFile.exists()) outputFile.delete()

            val targetVoice = voiceMap[voiceId]
            if (targetVoice != null) {
                try {
                    activeTts.voice = targetVoice
                } catch (e: Exception) {
                    return@withContext Result.failure(
                        IllegalStateException("Selected voice '${targetVoice.name}' could not be activated: ${e.localizedMessage}")
                    )
                }
            }

            activeTts.setSpeechRate(speed.coerceIn(0.5f, 2.0f))
            activeTts.setPitch(pitch.coerceIn(0.5f, 1.8f))

            val utteranceId = "vf_${UUID.randomUUID()}"
            val result = suspendCancellableCoroutine<Result<File>> { cont ->
                activeTts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) = Unit

                    override fun onDone(id: String?) {
                        if (id == utteranceId && cont.isActive) {
                            if (outputFile.exists() && outputFile.length() > 44L) {
                                cont.resume(Result.success(outputFile))
                            } else {
                                cont.resume(
                                    Result.failure(
                                        IllegalStateException("Engine finished without writing audio data. This voice may require downloading voice data in Android TTS Settings.")
                                    )
                                )
                            }
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(id: String?) {
                        if (id == utteranceId && cont.isActive) {
                            cont.resume(
                                Result.failure(
                                    IllegalStateException("Speech synthesis failed for utterance. Check voice availability in device settings.")
                                )
                            )
                        }
                    }

                    override fun onError(id: String?, errorCode: Int) {
                        if (id == utteranceId && cont.isActive) {
                            cont.resume(
                                Result.failure(
                                    IllegalStateException("Speech synthesis error (code $errorCode): ${describeTtsError(errorCode)}")
                                )
                            )
                        }
                    }
                })

                cont.invokeOnCancellation {
                    try {
                        activeTts.stop()
                    } catch (_: Exception) {
                    }
                }

                val params = Bundle()
                val queueStatus = activeTts.synthesizeToFile(text, params, outputFile, utteranceId)
                if (queueStatus != TextToSpeech.SUCCESS && cont.isActive) {
                    cont.resume(
                        Result.failure(
                            IllegalStateException("Could not queue synthesis request (code $queueStatus). The voice engine may be busy or missing language data.")
                        )
                    )
                }
            }

            result
        }
    }

    fun stopSynthesis() {
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
    }

    fun shutdown() {
        releaseTtsOnly()
    }

    private fun releaseTtsOnly() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
    }

    private fun readInstalledEngines(activeTts: TextToSpeech): List<EngineInfo> {
        val defaultPkg = activeTts.defaultEngine.orEmpty()
        return try {
            activeTts.engines.map { engine ->
                EngineInfo(
                    packageName = engine.name,
                    label = engine.label?.takeIf { it.isNotBlank() } ?: engine.name,
                    isDefault = engine.name == defaultPkg
                )
            }.sortedByDescending { it.isDefault }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun readRealVoices(
        activeTts: TextToSpeech,
        enginePkg: String,
        engineLabel: String
    ): List<TtsVoiceInfo> {
        val rawVoices: Set<Voice> = try {
            activeTts.voices ?: emptySet()
        } catch (_: Exception) {
            emptySet()
        }

        val map = mutableMapOf<String, Voice>()
        val items = rawVoices.mapNotNull { voice ->
            val locale = voice.locale ?: return@mapNotNull null
            map[voice.name] = voice
            val quality = when {
                voice.quality >= Voice.QUALITY_VERY_HIGH -> VoiceQualityLevel.VERY_HIGH
                voice.quality >= Voice.QUALITY_HIGH -> VoiceQualityLevel.HIGH
                voice.quality >= Voice.QUALITY_NORMAL -> VoiceQualityLevel.NORMAL
                voice.quality >= Voice.QUALITY_LOW -> VoiceQualityLevel.LOW
                else -> VoiceQualityLevel.UNKNOWN
            }
            val features = voice.features ?: emptySet()
            val isOffline = !voice.isNetworkConnectionRequired &&
                !features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)

            val langCode = locale.language.lowercase(Locale.US).ifBlank { "und" }
            val langLabel = locale.getDisplayLanguage(Locale.getDefault()).ifBlank { langCode.uppercase() }
            val countryLabel = locale.getDisplayCountry(Locale.getDefault()).ifBlank { "Global" }

            TtsVoiceInfo(
                id = voice.name,
                displayName = formatVoiceDisplayName(voice.name, langLabel, countryLabel),
                languageCode = langCode,
                languageLabel = langLabel,
                countryLabel = countryLabel,
                genderTag = inferGenderLabel(voice.name, features),
                styleTag = inferStyleLabel(voice.name, quality, isOffline),
                quality = quality,
                isOffline = isOffline,
                enginePackage = enginePkg,
                engineLabel = engineLabel
            )
        }.sortedWith(
            compareByDescending<TtsVoiceInfo> { it.isOffline }
                .thenByDescending { it.quality.sortRank }
                .thenBy { it.languageLabel }
                .thenBy { it.displayName }
        )

        voiceMap = map
        return items
    }

    private fun formatVoiceDisplayName(rawName: String, langLabel: String, country: String): String {
        val cleaned = rawName
            .removePrefix("en-us-x-")
            .removePrefix("en-gb-x-")
            .replace(Regex("^[a-z]{2,3}-[a-zA-Z]{2,4}-x-"), "")
            .replace("-local", "")
            .replace("-network", "")
            .replace("_", " ")
            .replace("-", " ")
            .trim()
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }

        return if (cleaned.isNotBlank() && cleaned.length <= 28) {
            "$langLabel • $cleaned"
        } else {
            "$langLabel ($country)"
        }
    }

    private fun inferGenderLabel(rawName: String, features: Set<String>): String {
        val combined = (rawName + " " + features.joinToString(" ")).lowercase(Locale.US)
        return when {
            combined.contains("female") || combined.contains("woman") -> "Female"
            combined.contains("male") || combined.contains("man") -> "Male"
            else -> "Neutral / Unspecified"
        }
    }

    private fun inferStyleLabel(
        rawName: String,
        quality: VoiceQualityLevel,
        isOffline: Boolean
    ): String {
        val lower = rawName.lowercase(Locale.US)
        return when {
            lower.contains("news") -> "Broadcast"
            lower.contains("story") -> "Storytelling"
            quality == VoiceQualityLevel.VERY_HIGH && isOffline -> "Studio Local"
            isOffline -> "On-Device"
            else -> "Network Voice"
        }
    }

    private fun buildDiagnostics(
        isReady: Boolean,
        activePkg: String,
        activeLabel: String,
        engines: List<EngineInfo>,
        loadedVoices: List<TtsVoiceInfo>,
        initError: String?
    ): EngineDiagnostics {
        val hasVulkan = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL)
        } else {
            false
        }
        return EngineDiagnostics(
            isTtsReady = isReady,
            isInitializing = false,
            activeEnginePackage = activePkg,
            activeEngineLabel = activeLabel,
            availableEngines = engines,
            totalVoices = loadedVoices.size,
            offlineVoices = loadedVoices.count { it.isOffline },
            languageCount = loadedVoices.map { it.languageCode }.distinct().size,
            supportsVulkanGpu = hasVulkan,
            cpuAbis = Build.SUPPORTED_ABIS.take(2).joinToString(", "),
            availableRamMb = readAvailableRamMb(),
            freeStorageMb = readFreeStorageMb(),
            appAudioStorageBytes = _diagnostics.value.appAudioStorageBytes,
            initError = initError
        )
    }

    private fun readAvailableRamMb(): Long {
        return try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            info.availMem / (1024L * 1024L)
        } catch (_: Exception) {
            0L
        }
    }

    private fun readFreeStorageMb(): Long {
        return try {
            val stat = StatFs(Environment.getDataDirectory().path)
            (stat.availableBlocksLong * stat.blockSizeLong) / (1024L * 1024L)
        } catch (_: Exception) {
            0L
        }
    }

    private fun describeTtsError(code: Int): String = when (code) {
        TextToSpeech.ERROR_SYNTHESIS -> "Synthesis processing error"
        TextToSpeech.ERROR_SERVICE -> "TTS service interrupted"
        TextToSpeech.ERROR_OUTPUT -> "Audio output file error"
        TextToSpeech.ERROR_NETWORK -> "Network connection required for this voice"
        TextToSpeech.ERROR_NETWORK_TIMEOUT -> "Voice network request timed out"
        TextToSpeech.ERROR_INVALID_REQUEST -> "Invalid synthesis request"
        TextToSpeech.ERROR_NOT_INSTALLED_YET -> "Voice pack not downloaded yet"
        else -> "Unknown engine error"
    }
}
