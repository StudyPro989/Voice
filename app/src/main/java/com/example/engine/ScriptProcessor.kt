package com.example.engine

object ScriptProcessor {
    private val sentenceBoundaryRegex = Regex("(?<=[.!?])\\s+")

    fun countWords(text: String): Int {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return 0
        return trimmed.split(Regex("\\s+")).count { it.isNotBlank() }
    }

    fun countChars(text: String): Int = text.length

    fun estimateDurationMs(text: String, speechSpeed: Float): Long {
        val words = countWords(text)
        if (words == 0) return 0L
        val safeSpeed = speechSpeed.coerceIn(0.5f, 2.0f)
        val effectiveWpm = 150f * safeSpeed
        return ((words / effectiveWpm) * 60_000f).toLong()
    }

    /**
     * Detects paragraphs and subdivides long paragraphs into chunks no larger
     * than [maxChunkChars], preferring sentence boundaries and then spaces.
     */
    fun splitIntoChunks(script: String, maxChunkChars: Int): List<String> {
        val safeMax = maxChunkChars.coerceIn(100, 1200)
        val normalized = script
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .trim()
        if (normalized.isEmpty()) return emptyList()

        val rawParagraphs = normalized
            .split(Regex("\\n\\s*\\n+"))
            .flatMap { block ->
                // Also respect intentional single-line paragraph breaks for creator scripts
                block.split("\n")
            }
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val chunks = mutableListOf<String>()
        for (paragraph in rawParagraphs) {
            if (paragraph.length <= safeMax) {
                chunks.add(paragraph)
                continue
            }
            val sentences = paragraph.split(sentenceBoundaryRegex)
                .map { it.trim() }
                .filter { it.isNotBlank() }

            val buffer = StringBuilder()
            for (sentence in sentences) {
                if (sentence.length > safeMax) {
                    if (buffer.isNotEmpty()) {
                        chunks.add(buffer.toString().trim())
                        buffer.setLength(0)
                    }
                    chunks.addAll(splitByWordLength(sentence, safeMax))
                } else {
                    val needed = if (buffer.isEmpty()) sentence.length else buffer.length + 1 + sentence.length
                    if (needed > safeMax && buffer.isNotEmpty()) {
                        chunks.add(buffer.toString().trim())
                        buffer.setLength(0)
                    }
                    if (buffer.isNotEmpty()) buffer.append(' ')
                    buffer.append(sentence)
                }
            }
            if (buffer.isNotEmpty()) {
                chunks.add(buffer.toString().trim())
            }
        }
        return chunks
    }

    private fun splitByWordLength(text: String, maxLen: Int): List<String> {
        val words = text.split(Regex("\\s+")).filter { it.isNotBlank() }
        val result = mutableListOf<String>()
        val current = StringBuilder()
        for (word in words) {
            val needed = if (current.isEmpty()) word.length else current.length + 1 + word.length
            if (needed > maxLen && current.isNotEmpty()) {
                result.add(current.toString().trim())
                current.setLength(0)
            }
            if (current.isNotEmpty()) current.append(' ')
            current.append(word)
        }
        if (current.isNotEmpty()) result.add(current.toString().trim())
        return result
    }

    fun deriveProjectTitle(script: String): String {
        val firstLine = script
            .lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotBlank() } ?: return "Untitled Voiceover"
        val words = firstLine.split(Regex("\\s+")).take(5).joinToString(" ")
        return words.replace(Regex("[.,!?;:]+$"), "").take(42).ifBlank { "Untitled Voiceover" }
    }
}
