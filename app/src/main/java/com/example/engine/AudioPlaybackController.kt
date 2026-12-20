package com.example.engine

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import com.example.data.model.PlaybackState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

class AudioPlaybackController {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var tickerJob: Job? = null

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    fun playFile(
        filePath: String,
        title: String,
        paragraphIndex: Int? = null,
        preloadedWaveform: List<Float>? = null
    ) {
        val file = File(filePath)
        if (!file.exists() || file.length() <= 44L) {
            _state.value = _state.value.copy(
                isPlaying = false,
                error = "Audio file is missing or incomplete."
            )
            return
        }

        // If same file is paused, resume instead of recreating
        val current = _state.value
        if (current.activeAudioPath == filePath && mediaPlayer != null && !current.isPlaying) {
            resume()
            return
        }

        stop()

        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(filePath)
                prepare()
                setVolume(current.volume, current.volume)
                try {
                    playbackParams = PlaybackParams().setSpeed(current.playbackSpeed.coerceIn(0.5f, 2.0f))
                } catch (_: Exception) {
                }
                setOnCompletionListener {
                    _state.value = _state.value.copy(
                        isPlaying = false,
                        positionMs = _state.value.durationMs
                    )
                    tickerJob?.cancel()
                }
                setOnErrorListener { _, what, extra ->
                    _state.value = _state.value.copy(
                        isPlaying = false,
                        error = "Playback error (what=$what, extra=$extra)"
                    )
                    tickerJob?.cancel()
                    true
                }
                start()
            }
            mediaPlayer = mp
            _state.value = current.copy(
                isPlaying = true,
                activeAudioPath = filePath,
                activeTitle = title,
                activeParagraphIndex = paragraphIndex,
                positionMs = 0L,
                durationMs = mp.duration.toLong().coerceAtLeast(0L),
                waveform = preloadedWaveform ?: current.waveform,
                error = null
            )
            startPositionTicker()

            if (preloadedWaveform == null) {
                scope.launch {
                    val bars = WavAudioEngine.extractWaveform(file, 72)
                    if (_state.value.activeAudioPath == filePath && bars.isNotEmpty()) {
                        _state.value = _state.value.copy(waveform = bars)
                    }
                }
            }
        } catch (e: Exception) {
            _state.value = _state.value.copy(
                isPlaying = false,
                error = e.localizedMessage ?: "Failed to play generated audio."
            )
        }
    }

    fun loadFileWithoutPlaying(filePath: String, title: String) {
        val file = File(filePath)
        if (!file.exists() || file.length() <= 44L) return
        if (_state.value.activeAudioPath == filePath) return
        stop()
        scope.launch {
            val dur = WavAudioEngine.readWavDurationMs(file)
            val bars = WavAudioEngine.extractWaveform(file, 72)
            _state.value = _state.value.copy(
                isPlaying = false,
                activeAudioPath = filePath,
                activeTitle = title,
                activeParagraphIndex = null,
                positionMs = 0L,
                durationMs = dur,
                waveform = bars,
                error = null
            )
        }
    }

    fun togglePlayPause() {
        val mp = mediaPlayer
        if (mp == null) {
            val path = _state.value.activeAudioPath ?: return
            playFile(path, _state.value.activeTitle, _state.value.activeParagraphIndex, _state.value.waveform)
            return
        }
        if (mp.isPlaying) {
            pause()
        } else {
            resume()
        }
    }

    fun pause() {
        try {
            mediaPlayer?.pause()
            tickerJob?.cancel()
            _state.value = _state.value.copy(isPlaying = false)
        } catch (_: Exception) {
        }
    }

    fun resume() {
        val mp = mediaPlayer ?: return
        try {
            if (_state.value.positionMs >= _state.value.durationMs && _state.value.durationMs > 0) {
                mp.seekTo(0)
            }
            mp.start()
            _state.value = _state.value.copy(isPlaying = true, error = null)
            startPositionTicker()
        } catch (_: Exception) {
        }
    }

    fun seekTo(positionMs: Long) {
        val dur = _state.value.durationMs
        val clamped = positionMs.coerceIn(0L, dur.coerceAtLeast(0L))
        try {
            mediaPlayer?.seekTo(clamped.toInt())
        } catch (_: Exception) {
        }
        _state.value = _state.value.copy(positionMs = clamped)
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        _state.value = _state.value.copy(playbackSpeed = clamped)
        val mp = mediaPlayer ?: return
        try {
            val wasPlaying = mp.isPlaying
            mp.playbackParams = PlaybackParams().setSpeed(clamped)
            if (!wasPlaying) mp.pause()
        } catch (_: Exception) {
        }
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        _state.value = _state.value.copy(volume = clamped)
        try {
            mediaPlayer?.setVolume(clamped, clamped)
        } catch (_: Exception) {
        }
    }

    fun stop() {
        tickerJob?.cancel()
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        _state.value = _state.value.copy(
            isPlaying = false,
            positionMs = 0L
        )
    }

    fun clearLoadedAudio() {
        stop()
        _state.value = _state.value.copy(
            activeAudioPath = null,
            activeTitle = "",
            activeParagraphIndex = null,
            durationMs = 0L,
            waveform = emptyList(),
            error = null
        )
    }

    fun release() {
        stop()
    }

    private fun startPositionTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (true) {
                val mp = mediaPlayer ?: break
                if (mp.isPlaying) {
                    _state.value = _state.value.copy(
                        positionMs = mp.currentPosition.toLong().coerceAtLeast(0L),
                        durationMs = mp.duration.toLong().coerceAtLeast(_state.value.durationMs)
                    )
                }
                delay(60L)
            }
        }
    }
}
