package com.example.engine

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

data class ParsedWav(
    val sampleRate: Int,
    val channels: Int,
    val bitsPerSample: Int,
    val pcmSamplesMono16: ShortArray
) {
    val durationMs: Long
        get() = if (sampleRate > 0) (pcmSamplesMono16.size * 1000L) / sampleRate else 0L
}

object WavAudioEngine {

    suspend fun readWavDurationMs(file: File): Long = withContext(Dispatchers.IO) {
        parseWavFile(file)?.durationMs ?: 0L
    }

    /**
     * Parses a real RIFF/WAVE file (PCM 8/16/24/32-bit, IEEE Float32, or WAVE_FORMAT_EXTENSIBLE),
     * tolerating streaming placeholder data chunk sizes and downmixing to mono 16-bit PCM.
     */
    fun parseWavFile(file: File): ParsedWav? {
        if (!file.exists() || file.length() < 44L) return null
        return try {
            val bytes = file.readBytes()
            if (bytes.size < 44) return null
            val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)

            val riff = String(bytes, 0, 4, Charsets.US_ASCII)
            val wave = String(bytes, 8, 4, Charsets.US_ASCII)
            if (riff != "RIFF" || wave != "WAVE") return null

            var offset = 12
            var audioFormat = 1
            var channels = 1
            var sampleRate = 22050
            var bitsPerSample = 16
            var dataOffset = -1
            var dataSize = 0

            while (offset + 8 <= bytes.size) {
                val chunkId = String(bytes, offset, 4, Charsets.US_ASCII)
                val chunkSize = bb.getInt(offset + 4)
                val payloadStart = offset + 8

                if (chunkId == "data") {
                    dataOffset = payloadStart
                    dataSize = if (chunkSize <= 0 || payloadStart + chunkSize > bytes.size) {
                        (bytes.size - payloadStart).coerceAtLeast(0)
                    } else {
                        chunkSize
                    }
                    break
                }

                if (chunkSize < 0 || payloadStart + chunkSize > bytes.size) {
                    break
                }

                if (chunkId == "fmt " && chunkSize >= 16) {
                    audioFormat = bb.getShort(payloadStart).toInt() and 0xFFFF
                    channels = (bb.getShort(payloadStart + 2).toInt() and 0xFFFF).coerceAtLeast(1)
                    sampleRate = bb.getInt(payloadStart + 4).coerceAtLeast(8000)
                    bitsPerSample = (bb.getShort(payloadStart + 14).toInt() and 0xFFFF).coerceAtLeast(8)
                    if (audioFormat == 0xFFFE && chunkSize >= 40) {
                        // Read SubFormat GUID's first 2 bytes (1 = PCM, 3 = IEEE_FLOAT).
                        audioFormat = bb.getShort(payloadStart + 24).toInt() and 0xFFFF
                    }
                }
                offset = payloadStart + chunkSize + (chunkSize and 1)
            }

            if (dataOffset < 0 || dataSize <= 0) return null
            if (audioFormat != 1 && audioFormat != 3) return null

            val samples: ShortArray = when {
                audioFormat == 1 && bitsPerSample == 16 -> {
                    val frames = (dataSize / 2) / channels
                    val mono = ShortArray(frames)
                    var pos = dataOffset
                    for (i in 0 until frames) {
                        var sum = 0
                        for (c in 0 until channels) {
                            sum += bb.getShort(pos).toInt()
                            pos += 2
                        }
                        mono[i] = (sum / channels).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    }
                    mono
                }
                audioFormat == 1 && bitsPerSample == 8 -> {
                    val frames = dataSize / channels
                    val mono = ShortArray(frames)
                    var pos = dataOffset
                    for (i in 0 until frames) {
                        var sum = 0
                        for (c in 0 until channels) {
                            val unsigned = bytes[pos].toInt() and 0xFF
                            sum += (unsigned - 128) * 256
                            pos++
                        }
                        mono[i] = (sum / channels).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    }
                    mono
                }
                audioFormat == 1 && bitsPerSample == 24 -> {
                    val frames = (dataSize / 3) / channels
                    val mono = ShortArray(frames)
                    var pos = dataOffset
                    for (i in 0 until frames) {
                        var sum = 0
                        for (c in 0 until channels) {
                            val b1 = bytes[pos + 1].toInt() and 0xFF
                            val b2 = bytes[pos + 2].toInt() // signed high byte
                            sum += (b2 shl 8) or b1
                            pos += 3
                        }
                        mono[i] = (sum / channels).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    }
                    mono
                }
                audioFormat == 1 && bitsPerSample == 32 -> {
                    val frames = (dataSize / 4) / channels
                    val mono = ShortArray(frames)
                    var pos = dataOffset
                    for (i in 0 until frames) {
                        var sum = 0L
                        for (c in 0 until channels) {
                            sum += bb.getInt(pos).toLong() shr 16
                            pos += 4
                        }
                        mono[i] = (sum / channels).coerceIn(Short.MIN_VALUE.toLong(), Short.MAX_VALUE.toLong()).toShort()
                    }
                    mono
                }
                audioFormat == 3 && bitsPerSample == 32 -> {
                    val frames = (dataSize / 4) / channels
                    val mono = ShortArray(frames)
                    var pos = dataOffset
                    for (i in 0 until frames) {
                        var sum = 0f
                        for (c in 0 until channels) {
                            sum += bb.getFloat(pos)
                            pos += 4
                        }
                        val scaled = (sum / channels) * 32767f
                        mono[i] = scaled.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    }
                    mono
                }
                else -> return null
            }

            ParsedWav(sampleRate, 1, 16, samples)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Combines multiple WAV chunk files in order, normalizing sample rates if voices differ,
     * and inserts a natural 220ms pause between paragraphs.
     */
    suspend fun combineWavFiles(
        chunkFiles: List<File>,
        outputFile: File,
        pauseBetweenChunksMs: Int = 220
    ): Result<Long> = withContext(Dispatchers.IO) {
        try {
            val validFiles = chunkFiles.filter { it.exists() && it.length() > 44L }
            if (validFiles.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("No completed audio chunks to combine."))
            }

            val parsedList = validFiles.mapNotNull { parseWavFile(it) }
            if (parsedList.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Generated audio files could not be decoded as WAV."))
            }

            val targetSampleRate = parsedList.maxOf { it.sampleRate }
            val pauseSamples = ((targetSampleRate * pauseBetweenChunksMs) / 1000L).toInt().coerceAtLeast(0)

            var totalSamples = 0L
            val normalizedChunks = parsedList.map { wav ->
                val samples = if (wav.sampleRate == targetSampleRate) {
                    wav.pcmSamplesMono16
                } else {
                    resampleLinear(wav.pcmSamplesMono16, wav.sampleRate, targetSampleRate)
                }
                totalSamples += samples.size
                samples
            }
            totalSamples += pauseSamples.toLong() * (normalizedChunks.size - 1).coerceAtLeast(0)

            outputFile.parentFile?.mkdirs()
            val dataByteCount = totalSamples * 2L
            DataOutputStream(BufferedOutputStream(FileOutputStream(outputFile))).use { out ->
                writeWavHeader(out, targetSampleRate, 1, 16, dataByteCount)
                val silenceBytes = ByteArray(pauseSamples * 2)
                normalizedChunks.forEachIndexed { idx, samples ->
                    val chunkBytes = ByteArray(samples.size * 2)
                    ByteBuffer.wrap(chunkBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(samples)
                    out.write(chunkBytes)
                    if (idx < normalizedChunks.lastIndex && pauseSamples > 0) {
                        out.write(silenceBytes)
                    }
                }
            }

            val durationMs = if (targetSampleRate > 0) (totalSamples * 1000L) / targetSampleRate else 0L
            Result.success(durationMs)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Extracts real RMS waveform bar amplitudes (normalized 0.08f..1.0f) directly from PCM WAV samples.
     */
    suspend fun extractWaveform(file: File, barCount: Int = 72): List<Float> = withContext(Dispatchers.IO) {
        val parsed = parseWavFile(file) ?: return@withContext emptyList()
        val samples = parsed.pcmSamplesMono16
        if (samples.isEmpty() || barCount <= 0) return@withContext emptyList()

        val blockSize = (samples.size.toFloat() / barCount).coerceAtLeast(1f)
        val rawLevels = FloatArray(barCount)
        var maxRms = 0f

        for (b in 0 until barCount) {
            val start = (b * blockSize).toInt().coerceIn(0, samples.lastIndex)
            val end = ((b + 1) * blockSize).toInt().coerceIn(start + 1, samples.size)
            var sumSq = 0.0
            var count = 0
            val step = ((end - start) / 400).coerceAtLeast(1)
            var i = start
            while (i < end) {
                val norm = samples[i] / 32768.0
                sumSq += norm * norm
                count++
                i += step
            }
            val rms = if (count > 0) sqrt(sumSq / count).toFloat() else 0f
            rawLevels[b] = rms
            if (rms > maxRms) maxRms = rms
        }

        if (maxRms <= 0.0001f) {
            List(barCount) { 0.1f }
        } else {
            rawLevels.map { (it / maxRms).coerceIn(0.08f, 1.0f) }
        }
    }

    /**
     * Encodes a real PCM WAV file into a compressed M4A (AAC-LC) file using Android's
     * hardware/platform MediaCodec + MediaMuxer with zero external native libraries.
     */
    suspend fun encodeWavToM4a(wavFile: File, outputM4aFile: File): Result<File> = withContext(Dispatchers.IO) {
        var codec: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        try {
            val parsed = parseWavFile(wavFile)
                ?: return@withContext Result.failure(IllegalStateException("Unable to read source WAV file."))
            val pcmSamples = parsed.pcmSamplesMono16
            val sampleRate = parsed.sampleRate
            val channels = 1
            val bitRate = if (sampleRate >= 22050) 128_000 else 96_000

            val format = MediaFormat.createAudioFormat(
                MediaFormat.MIMETYPE_AUDIO_AAC,
                sampleRate,
                channels
            ).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, bitRate)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16 * 1024)
            }

            outputM4aFile.parentFile?.mkdirs()
            if (outputM4aFile.exists()) outputM4aFile.delete()

            codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()

            muxer = MediaMuxer(outputM4aFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var trackIndex = -1
            val bufferInfo = MediaCodec.BufferInfo()

            var sampleCursor = 0
            var inputDone = false
            var outputDone = false
            val pcmBytesPerSample = 2

            while (!outputDone) {
                if (!inputDone) {
                    val inIndex = codec.dequeueInputBuffer(10_000)
                    if (inIndex >= 0) {
                        val inBuffer = codec.getInputBuffer(inIndex) ?: continue
                        inBuffer.clear()
                        if (sampleCursor >= pcmSamples.size) {
                            val ptsUs = (sampleCursor * 1_000_000L) / sampleRate
                            codec.queueInputBuffer(
                                inIndex,
                                0,
                                0,
                                ptsUs,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            inputDone = true
                        } else {
                            val maxSamples = (inBuffer.remaining() / pcmBytesPerSample)
                            val count = minOf(maxSamples, pcmSamples.size - sampleCursor)
                            val tmp = ByteArray(count * 2)
                            ByteBuffer.wrap(tmp).order(ByteOrder.LITTLE_ENDIAN)
                                .asShortBuffer()
                                .put(pcmSamples, sampleCursor, count)
                            inBuffer.put(tmp)
                            val ptsUs = (sampleCursor * 1_000_000L) / sampleRate
                            codec.queueInputBuffer(inIndex, 0, tmp.size, ptsUs, 0)
                            sampleCursor += count
                        }
                    }
                }

                val outIndex = codec.dequeueOutputBuffer(bufferInfo, 10_000)
                when {
                    outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        if (!muxerStarted) {
                            trackIndex = muxer.addTrack(codec.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                    }
                    outIndex >= 0 -> {
                        val outBuffer = codec.getOutputBuffer(outIndex)
                        if (outBuffer != null &&
                            bufferInfo.size > 0 &&
                            (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 &&
                            muxerStarted
                        ) {
                            outBuffer.position(bufferInfo.offset)
                            outBuffer.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(trackIndex, outBuffer, bufferInfo)
                        }
                        codec.releaseOutputBuffer(outIndex, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }

            Result.success(outputM4aFile)
        } catch (e: Exception) {
            Result.failure(IllegalStateException("M4A AAC encoding failed: ${e.localizedMessage}", e))
        } finally {
            try {
                codec?.stop()
                codec?.release()
            } catch (_: Exception) {
            }
            try {
                if (muxerStarted) muxer?.stop()
                muxer?.release()
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Writes audio returned by Gemini TTS into a playable RIFF/WAVE file.
     * If bytes already begin with a RIFF/WAVE header, writes them directly; otherwise wraps
     * raw mono 16-bit little-endian PCM (e.g., audio/L16;codec=pcm;rate=24000) with a WAV header.
     */
    suspend fun writeRawPcmOrWavToFile(
        audioBytes: ByteArray,
        mimeType: String,
        outputFile: File
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            if (audioBytes.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Audio response was empty."))
            }
            outputFile.parentFile?.mkdirs()

            val isAlreadyWav = audioBytes.size >= 12 &&
                audioBytes[0] == 'R'.code.toByte() &&
                audioBytes[1] == 'I'.code.toByte() &&
                audioBytes[2] == 'F'.code.toByte() &&
                audioBytes[3] == 'F'.code.toByte() &&
                audioBytes[8] == 'W'.code.toByte() &&
                audioBytes[9] == 'A'.code.toByte() &&
                audioBytes[10] == 'V'.code.toByte() &&
                audioBytes[11] == 'E'.code.toByte()

            if (isAlreadyWav) {
                outputFile.writeBytes(audioBytes)
                return@withContext Result.success(outputFile)
            }

            val rateMatch = Regex("rate=(\\d+)").find(mimeType.lowercase())
            val sampleRate = rateMatch?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(8000, 96000) ?: 24000
            val channelsMatch = Regex("channels=(\\d+)").find(mimeType.lowercase())
            val channels = channelsMatch?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 2) ?: 1

            // Ensure even byte count for 16-bit PCM frames
            val alignedLength = audioBytes.size - (audioBytes.size % (2 * channels))
            if (alignedLength <= 0) {
                return@withContext Result.failure(IllegalStateException("PCM audio payload was too short."))
            }

            DataOutputStream(BufferedOutputStream(FileOutputStream(outputFile))).use { out ->
                writeWavHeader(out, sampleRate, channels, 16, alignedLength.toLong())
                out.write(audioBytes, 0, alignedLength)
            }
            Result.success(outputFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun resampleLinear(input: ShortArray, fromRate: Int, toRate: Int): ShortArray {
        if (input.isEmpty() || fromRate == toRate || fromRate <= 0 || toRate <= 0) return input
        val ratio = fromRate.toDouble() / toRate.toDouble()
        val outLen = (input.size / ratio).toInt().coerceAtLeast(1)
        val out = ShortArray(outLen)
        for (i in 0 until outLen) {
            val srcPos = i * ratio
            val idx0 = srcPos.toInt().coerceIn(0, input.lastIndex)
            val idx1 = (idx0 + 1).coerceIn(0, input.lastIndex)
            val frac = srcPos - idx0
            val interpolated = input[idx0] * (1.0 - frac) + input[idx1] * frac
            out[i] = interpolated.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun writeWavHeader(
        out: DataOutputStream,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int,
        dataLengthBytes: Long
    ) {
        val byteRate = sampleRate * channels * (bitsPerSample / 8)
        val blockAlign = channels * (bitsPerSample / 8)
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt((36L + dataLengthBytes).toInt())
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16)
        header.putShort(1.toShort())
        header.putShort(channels.toShort())
        header.putInt(sampleRate)
        header.putInt(byteRate)
        header.putShort(blockAlign.toShort())
        header.putShort(bitsPerSample.toShort())
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(dataLengthBytes.toInt())
        out.write(header.array())
    }
}
