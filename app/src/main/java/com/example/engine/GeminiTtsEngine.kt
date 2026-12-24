package com.example.engine

import android.content.Context
import android.util.Log
import com.example.data.model.TtsVoiceInfo
import com.example.data.model.VoiceQualityLevel
import com.example.data.model.VoiceSource
import com.example.firebase.configureAppCheck
import com.example.firebase.ensureFirebaseInitialized
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.util.concurrent.ConcurrentHashMap

data class GeminiVoicePreset(
    val voiceName: String,
    val genderTag: String,
    val styleTag: String,
    val description: String
)

object GeminiTtsEngine {

    private const val TAG = "GeminiTtsEngine"
    const val ENGINE_PACKAGE = "com.google.firebase.ai.tts"
    const val ENGINE_LABEL = "Gemini Neural AI"

    // Primary model from Firebase AI Logic documentation (billing not required).
    // Failover covers transient overload or model lifecycle rollout differences.
    private const val PRIMARY_MODEL = "gemini-3.1-flash-tts-preview"
    private const val FALLBACK_MODEL = "gemini-3.8-flash-tts"

    private const val PRIMARY_TIMEOUT_MS = 28_000L
    private const val FALLBACK_TIMEOUT_MS = 32_000L

    private val modelCache = ConcurrentHashMap<String, GenerativeModel>()

    val prebuiltPresets: List<GeminiVoicePreset> = listOf(
        GeminiVoicePreset("Kore", "Female", "Firm", "Clear, authoritative studio narrator ideal for explainers and documentaries."),
        GeminiVoicePreset("Puck", "Male", "Upbeat", "Energetic, expressive creator voice great for YouTube intros and tech reviews."),
        GeminiVoicePreset("Charon", "Male", "Informative", "Deep, steady newsroom tone for educational essays and deep dives."),
        GeminiVoicePreset("Aoede", "Female", "Breezy", "Natural, airy conversational delivery suited for lifestyle and storytelling."),
        GeminiVoicePreset("Zephyr", "Female", "Bright", "Crisp, welcoming voice for tutorials, product launches, and shorts."),
        GeminiVoicePreset("Fenrir", "Male", "Excitable", "Bold, punchy energy built for trailers, gaming commentary, and hooks."),
        GeminiVoicePreset("Leda", "Female", "Youthful", "Fresh, lively cadence tailored for modern creator channels."),
        GeminiVoicePreset("Orus", "Male", "Firm", "Confident, grounded baritone for finance, science, and commentary."),
        GeminiVoicePreset("Callirrhoe", "Female", "Easy-going", "Relaxed, approachable narration for podcasts and vlogs."),
        GeminiVoicePreset("Autonoe", "Female", "Bright", "Polished, articulate tone for business presentations and guides."),
        GeminiVoicePreset("Enceladus", "Male", "Breathy", "Soft, atmospheric texture ideal for calm stories and intros."),
        GeminiVoicePreset("Iapetus", "Male", "Clear", "Clean, neutral broadcast clarity across long-form scripts."),
        GeminiVoicePreset("Umbriel", "Male", "Easy-going", "Warm, conversational cadence for casual breakdowns."),
        GeminiVoicePreset("Algieba", "Male", "Smooth", "Velvety, reassuring delivery suited for luxury brands and essays."),
        GeminiVoicePreset("Despina", "Female", "Smooth", "Silky, composed voice with natural pacing and warmth."),
        GeminiVoicePreset("Erinome", "Female", "Clear", "Sharp diction and balanced pacing for step-by-step tutorials."),
        GeminiVoicePreset("Algenib", "Male", "Gravelly", "Rich, textured dramatic voice for cinema and storytelling."),
        GeminiVoicePreset("Rasalgethi", "Male", "Informative", "Analytical, articulate host voice for science and history."),
        GeminiVoicePreset("Laomedeia", "Female", "Upbeat", "Cheerful, dynamic energy for promos and engaging shorts."),
        GeminiVoicePreset("Achernar", "Female", "Soft", "Gentle, intimate tone for reflections, wellness, and audiobooks."),
        GeminiVoicePreset("Alnilam", "Male", "Firm", "Commanding, resonant delivery for trailers and keynotes."),
        GeminiVoicePreset("Schedar", "Male", "Even", "Steady, unbiased narration for long technical scripts."),
        GeminiVoicePreset("Gacrux", "Female", "Mature", "Seasoned, trustworthy tone for journalism and case studies."),
        GeminiVoicePreset("Pulcherrima", "Female", "Forward", "Direct, expressive host voice with strong presence."),
        GeminiVoicePreset("Achird", "Male", "Friendly", "Warm, helpful companion tone for onboarding and how-tos."),
        GeminiVoicePreset("Zubenelgenubi", "Male", "Casual", "Natural everyday creator voice without sounding scripted."),
        GeminiVoicePreset("Vindemiatrix", "Female", "Gentle", "Calm, soothing cadence ideal for slow narration."),
        GeminiVoicePreset("Sadachbia", "Male", "Lively", "Expressive, upbeat storytelling voice with quick momentum."),
        GeminiVoicePreset("Sadaltager", "Male", "Knowledgeable", "Thoughtful, expert presenter voice for research and reviews."),
        GeminiVoicePreset("Sulafat", "Female", "Warm", "Rich, empathetic narration suited for emotional storytelling.")
    )

    fun studioVoices(): List<TtsVoiceInfo> = prebuiltPresets.map { preset ->
        TtsVoiceInfo(
            id = "gemini:${preset.voiceName}",
            displayName = preset.voiceName,
            languageCode = "multi",
            languageLabel = "Multilingual",
            countryLabel = "AI Studio",
            genderTag = preset.genderTag,
            styleTag = preset.styleTag,
            quality = VoiceQualityLevel.VERY_HIGH,
            isOffline = false,
            enginePackage = ENGINE_PACKAGE,
            engineLabel = ENGINE_LABEL,
            source = VoiceSource.GEMINI_AI,
            baseVoiceName = preset.voiceName,
            description = preset.description
        )
    }

    @OptIn(PublicPreviewAPI::class)
    private fun getOrCreateModel(
        context: Context,
        modelName: String,
        voiceName: String
    ): GenerativeModel {
        val app = ensureFirebaseInitialized(context).getOrThrow()
        configureAppCheck(context, null)
        val safeVoice = voiceName.trim().ifBlank { "Kore" }
        val key = "${app.name}::$modelName::$safeVoice"
        return modelCache.getOrPut(key) {
            Firebase.ai(app = app, backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = modelName,
                generationConfig = generationConfig {
                    responseModalities = listOf(ResponseModality.AUDIO)
                    speechConfig = SpeechConfig(voice = Voice(safeVoice))
                }
            )
        }
    }

    /**
     * Generates real neural speech audio via Firebase AI Logic (no API key required)
     * and writes a playable RIFF/WAVE file to [outputFile].
     */
    suspend fun synthesizeToWavFile(
        context: Context,
        text: String,
        baseVoiceName: String,
        stylePrompt: String = "",
        speed: Float = 1.0f,
        pitch: Float = 1.0f,
        outputFile: File
    ): Result<File> = withContext(Dispatchers.IO) {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Enter text to generate voice audio."))
        }

        val resolvedVoice = baseVoiceName.trim()
            .removePrefix("gemini:")
            .ifBlank { "Kore" }

        val fullPrompt = buildTtsPrompt(cleanText, stylePrompt, speed, pitch)

        // Attempt 1: Primary Gemini TTS model
        val primaryAttempt = runCatchingModel(
            context = context.applicationContext ?: context,
            modelName = PRIMARY_MODEL,
            voiceName = resolvedVoice,
            prompt = fullPrompt,
            timeoutMs = PRIMARY_TIMEOUT_MS,
            outputFile = outputFile
        )
        if (primaryAttempt.isSuccess) {
            return@withContext primaryAttempt
        }

        val primaryErr = primaryAttempt.exceptionOrNull()
        if (primaryErr is CancellationException && primaryErr !is TimeoutCancellationException) {
            throw primaryErr
        }

        // Only fail over on transient overload, rate limits, timeouts, or model availability errors.
        // Never mask App Check HTTP 403 or invalid-argument HTTP 400 errors.
        if (primaryErr != null && shouldFailover(primaryErr)) {
            Log.w(TAG, "Primary TTS model $PRIMARY_MODEL failed (${primaryErr.message}); trying fallback $FALLBACK_MODEL")
            val fallbackAttempt = runCatchingModel(
                context = context.applicationContext ?: context,
                modelName = FALLBACK_MODEL,
                voiceName = resolvedVoice,
                prompt = fullPrompt,
                timeoutMs = FALLBACK_TIMEOUT_MS,
                outputFile = outputFile
            )
            if (fallbackAttempt.isSuccess) {
                return@withContext fallbackAttempt
            }
            val fallbackErr = fallbackAttempt.exceptionOrNull()
            if (fallbackErr is CancellationException && fallbackErr !is TimeoutCancellationException) {
                throw fallbackErr
            }
            return@withContext Result.failure(
                IllegalStateException(formatUserFacingError(fallbackErr ?: primaryErr), fallbackErr ?: primaryErr)
            )
        }

        Result.failure(
            IllegalStateException(formatUserFacingError(primaryErr), primaryErr)
        )
    }

    private suspend fun runCatchingModel(
        context: Context,
        modelName: String,
        voiceName: String,
        prompt: String,
        timeoutMs: Long,
        outputFile: File
    ): Result<File> {
        return try {
            val model = getOrCreateModel(context, modelName, voiceName)
            val response = withTimeout(timeoutMs) {
                model.generateContent(prompt)
            }
            val parts = response.candidates.flatMap { it.content.parts }
            val audioPart = parts
                .filterIsInstance<InlineDataPart>()
                .firstOrNull { !it.isThought && (it.mimeType.startsWith("audio/") || it.mimeType.isBlank()) }
                ?: parts.filterIsInstance<InlineDataPart>().firstOrNull { !it.isThought }

            if (audioPart == null || audioPart.inlineData.isEmpty()) {
                val returnedText = response.text?.take(120).orEmpty()
                val msg = if (returnedText.isNotBlank()) {
                    "Model $modelName returned text instead of audio: $returnedText"
                } else {
                    "Model $modelName returned no audio data."
                }
                Log.e(TAG, msg)
                return Result.failure(IllegalStateException(msg))
            }

            Log.d(TAG, "Received ${audioPart.inlineData.size} audio bytes (${audioPart.mimeType}) from $modelName voice=$voiceName")
            WavAudioEngine.writeRawPcmOrWavToFile(
                audioBytes = audioPart.inlineData,
                mimeType = audioPart.mimeType.ifBlank { "audio/L16;codec=pcm;rate=24000" },
                outputFile = outputFile
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "TTS request timed out on $modelName after ${timeoutMs}ms", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "TTS synthesis failed on $modelName voice=$voiceName", e)
            Result.failure(e)
        }
    }

    private fun buildTtsPrompt(
        text: String,
        stylePrompt: String,
        speed: Float,
        pitch: Float
    ): String {
        val directions = mutableListOf<String>()
        val cleanStyle = stylePrompt.trim()
        if (cleanStyle.isNotEmpty()) {
            directions.add(cleanStyle)
        }
        when {
            speed <= 0.78f -> directions.add("speak slowly and deliberately")
            speed <= 0.90f -> directions.add("speak at a relaxed, slightly slower pace")
            speed >= 1.35f -> directions.add("speak quickly and briskly")
            speed >= 1.15f -> directions.add("speak at a slightly faster, energetic pace")
        }
        when {
            pitch <= 0.80f -> directions.add("use a noticeably deeper, lower register")
            pitch >= 1.22f -> directions.add("use a slightly brighter, higher vocal register")
        }

        if (directions.isEmpty()) {
            return text
        }

        val combined = directions.joinToString("; ")
        return "Read the following text aloud with this voice direction: $combined. Output only the spoken reading with no extra commentary.\n\n$text"
    }

    private fun shouldFailover(error: Throwable): Boolean {
        if (error is TimeoutCancellationException || error is QuotaExceededException) {
            return true
        }
        val msg = error.message.orEmpty().lowercase()
        // Never hide App Check / auth / bad input failures
        if (msg.contains("403") || msg.contains("app check") || msg.contains("attestation") || msg.contains("permission")) {
            return false
        }
        return msg.contains("429") ||
            msg.contains("503") ||
            msg.contains("500") ||
            msg.contains("404") ||
            msg.contains("not found") ||
            msg.contains("deprecated") ||
            msg.contains("unavailable") ||
            msg.contains("overloaded") ||
            msg.contains("timeout") ||
            msg.contains("quota")
    }

    private fun formatUserFacingError(error: Throwable?): String {
        if (error == null) return "AI voice generation failed."
        if (error is TimeoutCancellationException) {
            return "AI voice request timed out. Check your connection and try a shorter chunk."
        }
        if (error is QuotaExceededException) {
            return "AI voice rate limit reached temporarily. Wait a few seconds and retry."
        }
        val msg = error.message.orEmpty()
        val lower = msg.lowercase()
        return when {
            lower.contains("not initialized") || lower.contains("firebaseapp") || lower.contains("google_app_id") ->
                "AI voice engine is not initialized in this build. Please restart the app or check Firebase configuration."
            lower.contains("403") || lower.contains("app check") || lower.contains("attestation") ->
                "AI voice request was rejected by App Check. Restart the app or check your network connection."
            lower.contains("unable to resolve host") || lower.contains("network") || lower.contains("connection") ->
                "No internet connection for AI Studio voices. Switch to an On-Device voice or reconnect."
            msg.isNotBlank() -> msg
            else -> "AI voice generation failed."
        }
    }
}
