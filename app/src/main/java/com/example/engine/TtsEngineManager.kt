package com.example.engine

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.StatFs
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.data.model.EngineDiagnostics
import com.example.data.model.EngineInfo
import com.example.data.model.TtsVoiceInfo
import com.example.data.model.VoiceQualityLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume

class TtsEngineManager(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val ttsRef = AtomicReference<TextToSpeech?>(null)
    private var voiceMap: Map<String, Voice> = emptyMap()
    private val synthesisMutex = Mutex()
    private var currentEnginePkg: String = ""
    private var isShutdown = false

    private val _voices = MutableStateFlow<List<TtsVoiceInfo>>(emptyList())
    val voices: StateFlow<List<TtsVoiceInfo>> = _voices.asStateFlow()

    private val _diagnostics = MutableStateFlow(EngineDiagnostics())
    val diagnostics: StateFlow<EngineDiagnostics> = _diagnostics.asStateFlow()

    fun initialize(preferredEnginePackage: String = "") {
        isShutdown = false
        _diagnostics.value = _diagnostics.value.copy(
            isInitializing = true,
            isTtsReady = false,
            initError = null
        )
        releaseTtsOnly()

        val discovered = discoverInstalledEnginesViaPackageManager()
        val candidates = buildEngineCandidates(preferredEnginePackage, discovered)
        tryInitializeCandidate(candidates, index = 0, discovered = discovered)
    }

    private fun buildEngineCandidates(
        preferred: String,
        discovered: List<EngineInfo>
    ): List<String> {
        val list = mutableListOf<String>()
        if (preferred.isNotBlank()) list.add(preferred)
        list.add("") // System default engine
        discovered.forEach { info ->
            if (info.packageName.isNotBlank() && !list.contains(info.packageName)) {
                list.add(info.packageName)
            }
        }
        return list.distinct()
    }

    private fun tryInitializeCandidate(
        candidates: List<String>,
        index: Int,
        discovered: List<EngineInfo>
    ) {
        if (isShutdown) return
        if (index >= candidates.size) {
            _voices.value = emptyList()
            _diagnostics.value = buildDiagnostics(
                isReady = false,
                activePkg = "",
                activeLabel = "Unavailable",
                engines = discovered,
                loadedVoices = emptyList(),
                initError = "No working on-device TextToSpeech engine found. Install or enable a speech engine (e.g. Speech Services by Google) in Android Settings, then tap Retry Engine."
            )
            return
        }

        val candidatePkg = candidates[index]
        val localRef = AtomicReference<TextToSpeech?>(null)
        val handled = AtomicBoolean(false)

        val listener = TextToSpeech.OnInitListener { status ->
            // Defer to main looper so localRef / ttsRef are guaranteed assigned even on synchronous callback.
            mainHandler.post {
                if (isShutdown || !handled.compareAndSet(false, true)) return@post
                val activeTts = localRef.get() ?: ttsRef.get()
                if (status == TextToSpeech.SUCCESS && activeTts != null) {
                    ttsRef.set(activeTts)
                    val engines = mergeEngines(discovered, readInstalledEngines(activeTts))
                    val resolvedPkg = candidatePkg.ifBlank {
                        activeTts.defaultEngine.orEmpty()
                            .ifBlank { engines.firstOrNull()?.packageName.orEmpty() }
                    }
                    currentEnginePkg = resolvedPkg
                    val engineLabel = engines.firstOrNull { it.packageName == resolvedPkg }?.label
                        ?: resolvedPkg.ifBlank { "Android System TTS" }

                    ensureFallbackLanguage(activeTts)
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
                    try {
                        activeTts?.stop()
                        activeTts?.shutdown()
                    } catch (_: Exception) {
                    }
                    if (ttsRef.get() === activeTts) {
                        ttsRef.set(null)
                    }
                    tryInitializeCandidate(candidates, index + 1, discovered)
                }
            }
        }

        // Always construct TextToSpeech on the main thread for reliable service binding.
        mainHandler.post {
            if (isShutdown) return@post
            try {
                val created = if (candidatePkg.isNotBlank()) {
                    TextToSpeech(context.applicationContext, listener, candidatePkg)
                } else {
                    TextToSpeech(context.applicationContext, listener)
                }
                localRef.set(created)
                ttsRef.set(created)

                // Safety timeout in case a broken engine never calls onInit.
                mainHandler.postDelayed({
                    if (!isShutdown && handled.compareAndSet(false, true)) {
                        try {
                            created.stop()
                            created.shutdown()
                        } catch (_: Exception) {
                        }
                        if (ttsRef.get() === created) {
                            ttsRef.set(null)
                        }
                        tryInitializeCandidate(candidates, index + 1, discovered)
                    }
                }, 8_000L)
            } catch (_: Exception) {
                if (handled.compareAndSet(false, true)) {
                    tryInitializeCandidate(candidates, index + 1, discovered)
                }
            }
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
        val activeTts = ttsRef.get()
        if (activeTts == null || !_diagnostics.value.isTtsReady) {
            initialize(currentEnginePkg)
            return
        }
        val engines = mergeEngines(discoverInstalledEnginesViaPackageManager(), readInstalledEngines(activeTts))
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
            val activeTts = ttsRef.get()
                ?: return@withContext Result.failure(
                    IllegalStateException("Speech engine is not initialized. Tap Retry Engine to reconnect.")
                )

            if (!_diagnostics.value.isTtsReady) {
                return@withContext Result.failure(
                    IllegalStateException(_diagnostics.value.initError ?: "Speech engine is not ready.")
                )
            }

            if (text.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Cannot synthesize empty text."))
            }

            val firstAttempt = runSingleSynthesis(
                activeTts = activeTts,
                text = text,
                requestedVoiceId = voiceId,
                useFallbackVoice = false,
                speed = speed,
                pitch = pitch,
                outputFile = outputFile
            )
            if (firstAttempt.isSuccess) return@withContext firstAttempt

            // Automatically retry once with the best local/default voice if the chosen voice failed
            // (e.g., network voice offline or voice pack not downloaded yet).
            val fallbackAttempt = runSingleSynthesis(
                activeTts = activeTts,
                text = text,
                requestedVoiceId = voiceId,
                useFallbackVoice = true,
                speed = speed,
                pitch = pitch,
                outputFile = outputFile
            )
            if (fallbackAttempt.isSuccess) return@withContext fallbackAttempt

            firstAttempt
        }
    }

    /**
     * Direct speaker preview fallback when an engine blocks file synthesis.
     */
    fun speakDirectPreview(
        text: String,
        voiceId: String,
        speed: Float,
        pitch: Float
    ): Boolean {
        val activeTts = ttsRef.get() ?: return false
        if (!_diagnostics.value.isTtsReady || text.isBlank()) return false
        return try {
            applyVoiceOrFallback(activeTts, voiceId, forceFallback = false)
            activeTts.setSpeechRate(speed.coerceIn(0.5f, 2.0f))
            activeTts.setPitch(pitch.coerceIn(0.5f, 1.8f))
            val params = Bundle().apply {
                putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, "preview_${UUID.randomUUID()}")
            }
            activeTts.speak(text, TextToSpeech.QUEUE_FLUSH, params, params.getString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID)) == TextToSpeech.SUCCESS
        } catch (_: Exception) {
            false
        }
    }

    private suspend fun runSingleSynthesis(
        activeTts: TextToSpeech,
        text: String,
        requestedVoiceId: String,
        useFallbackVoice: Boolean,
        speed: Float,
        pitch: Float,
        outputFile: File
    ): Result<File> {
        outputFile.parentFile?.mkdirs()
        if (outputFile.exists()) outputFile.delete()

        applyVoiceOrFallback(activeTts, requestedVoiceId, forceFallback = useFallbackVoice)
        activeTts.setSpeechRate(speed.coerceIn(0.5f, 2.0f))
        activeTts.setPitch(pitch.coerceIn(0.5f, 1.8f))

        val utteranceId = "vf_${UUID.randomUUID()}"
        val result = withTimeoutOrNull(35_000L) {
            suspendCancellableCoroutine<Result<File>> { cont ->
                var pfd: ParcelFileDescriptor? = null

                fun closePfd() {
                    try {
                        pfd?.close()
                    } catch (_: Exception) {
                    }
                    pfd = null
                }

                activeTts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) = Unit

                    override fun onDone(id: String?) {
                        if (id == utteranceId && cont.isActive) {
                            closePfd()
                            cont.resume(Result.success(outputFile))
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(id: String?) {
                        if (id == utteranceId && cont.isActive) {
                            closePfd()
                            cont.resume(
                                Result.failure(
                                    IllegalStateException("Speech synthesis failed for this paragraph. Check that voice data is downloaded in Android TTS Settings.")
                                )
                            )
                        }
                    }

                    override fun onError(id: String?, errorCode: Int) {
                        if (id == utteranceId && cont.isActive) {
                            closePfd()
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
                    closePfd()
                }

                val params = Bundle().apply {
                    putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
                }

                val queueStatus = try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        // Use ParcelFileDescriptor on Android 11+ so cross-process TTS services
                        // can reliably write into app-private filesDir without path permission errors.
                        val fd = ParcelFileDescriptor.open(
                            outputFile,
                            ParcelFileDescriptor.MODE_READ_WRITE or
                                ParcelFileDescriptor.MODE_CREATE or
                                ParcelFileDescriptor.MODE_TRUNCATE
                        )
                        pfd = fd
                        activeTts.synthesizeToFile(text, params, fd, utteranceId)
                    } else {
                        activeTts.synthesizeToFile(text, params, outputFile, utteranceId)
                    }
                } catch (e: Exception) {
                    closePfd()
                    if (cont.isActive) {
                        cont.resume(
                            Result.failure(
                                IllegalStateException("Could not start audio file synthesis: ${e.localizedMessage}")
                            )
                        )
                    }
                    return@suspendCancellableCoroutine
                }

                if (queueStatus != TextToSpeech.SUCCESS && cont.isActive) {
                    closePfd()
                    cont.resume(
                        Result.failure(
                            IllegalStateException("Could not queue synthesis request (code $queueStatus). The voice engine may be busy or missing language data.")
                        )
                    )
                }
            }
        } ?: run {
            try {
                activeTts.stop()
            } catch (_: Exception) {
            }
            return Result.failure(
                IllegalStateException("Speech synthesis timed out after 35s. Try a shorter chunk size or switch TTS engine in Settings.")
            )
        }

        if (result.isFailure) return result

        // Give the TTS service a brief moment to flush buffers after onDone.
        if (!outputFile.exists() || outputFile.length() <= 44L) {
            delay(120L)
        }

        return if (outputFile.exists() && outputFile.length() > 44L) {
            Result.success(outputFile)
        } else {
            Result.failure(
                IllegalStateException("Engine returned empty audio data. Download an offline voice pack in Android TTS Settings and try again.")
            )
        }
    }

    private fun applyVoiceOrFallback(
        activeTts: TextToSpeech,
        voiceId: String,
        forceFallback: Boolean
    ) {
        if (!forceFallback) {
            val targetVoice = voiceMap[voiceId]
            if (targetVoice != null) {
                try {
                    if (activeTts.setVoice(targetVoice) == TextToSpeech.SUCCESS) {
                        return
                    }
                } catch (_: Exception) {
                }
            }
        }

        // Try best offline voice first, then default voice, then explicit Locale fallback.
        val offlineVoice = voiceMap.values.firstOrNull { voice ->
            val features = voice.features ?: emptySet()
            !voice.isNetworkConnectionRequired &&
                !features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) &&
                voice.locale?.language.equals("en", ignoreCase = true)
        } ?: voiceMap.values.firstOrNull { voice ->
            val features = voice.features ?: emptySet()
            !voice.isNetworkConnectionRequired &&
                !features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
        }

        if (offlineVoice != null) {
            try {
                if (activeTts.setVoice(offlineVoice) == TextToSpeech.SUCCESS) {
                    return
                }
            } catch (_: Exception) {
            }
        }

        try {
            val defaultVoice = activeTts.defaultVoice
            if (defaultVoice != null && activeTts.setVoice(defaultVoice) == TextToSpeech.SUCCESS) {
                return
            }
        } catch (_: Exception) {
        }

        ensureFallbackLanguage(activeTts)
    }

    private fun ensureFallbackLanguage(activeTts: TextToSpeech) {
        val localesToTry = listOf(Locale.getDefault(), Locale.US, Locale.UK)
        for (locale in localesToTry) {
            try {
                val res = activeTts.setLanguage(locale)
                if (res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED) {
                    return
                }
            } catch (_: Exception) {
            }
        }
    }

    fun stopSynthesis() {
        try {
            ttsRef.get()?.stop()
        } catch (_: Exception) {
        }
    }

    fun shutdown() {
        isShutdown = true
        releaseTtsOnly()
    }

    private fun releaseTtsOnly() {
        val prev = ttsRef.getAndSet(null)
        try {
            prev?.stop()
            prev?.shutdown()
        } catch (_: Exception) {
        }
    }

    private fun discoverInstalledEnginesViaPackageManager(): List<EngineInfo> {
        return try {
            val pm = context.packageManager
            val intent = Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE)
            val resolved = pm.queryIntentServices(intent, 0)
            resolved.mapNotNull { info ->
                val pkg = info.serviceInfo?.packageName ?: return@mapNotNull null
                val label = runCatching {
                    info.loadLabel(pm).toString()
                }.getOrDefault(pkg).ifBlank { pkg }
                EngineInfo(packageName = pkg, label = label, isDefault = false)
            }.distinctBy { it.packageName }
        } catch (_: Exception) {
            emptyList()
        }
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

    private fun mergeEngines(a: List<EngineInfo>, b: List<EngineInfo>): List<EngineInfo> {
        val map = linkedMapOf<String, EngineInfo>()
        b.forEach { map[it.packageName] = it }
        a.forEach { info ->
            if (!map.containsKey(info.packageName)) {
                map[info.packageName] = info
            }
        }
        return map.values.sortedByDescending { it.isDefault }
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
