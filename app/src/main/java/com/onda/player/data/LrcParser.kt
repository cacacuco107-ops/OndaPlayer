package com.onda.player.data

object LrcParser {
    private val timeRegex = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val offsetRegex = Regex("""\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)

    fun parse(content: String): List<LyricLine> {
        if (content.isBlank()) return emptyList()
        var offsetMs = 0L
        val result = mutableListOf<LyricLine>()

        content.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty()) return@forEach

            offsetRegex.find(line)?.let { match ->
                offsetMs = match.groupValues[1].toLongOrNull() ?: 0L
                return@forEach
            }

            val matches = timeRegex.findAll(line).toList()
            if (matches.isEmpty()) return@forEach

            val text = line.replace(timeRegex, "").trim()
            if (text.isEmpty()) return@forEach

            matches.forEach { m ->
                val min = m.groupValues[1].toLongOrNull() ?: 0L
                val sec = m.groupValues[2].toLongOrNull() ?: 0L
                val fracRaw = m.groupValues[3]
                val fracMs = when (fracRaw.length) {
                    0 -> 0L
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    else -> fracRaw.take(3).toLongOrNull() ?: 0L
                }
                val ts = (min * 60_000L + sec * 1_000L + fracMs - offsetMs).coerceAtLeast(0L)
                result.add(LyricLine(timeMs = ts, text = text))
            }
        }

        return result.sortedBy { it.timeMs }
    }

    fun activeLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var idx = -1
        for (i in lines.indices) {
            if (lines[i].timeMs <= positionMs + 120L) {
                idx = i
            } else {
                break
            }
        }
        return idx
    }
}
