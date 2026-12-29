package com.onda.player.data

import android.net.Uri

data class Track(
    val id: String,
    val uri: Uri,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long = -1L,
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val mimeType: String = "",
    val format: String = "MP3",
    val sampleRateHz: Int = 44100,
    val bitDepth: Int = 16,
    val bitrateKbps: Int = 0,
    val channels: Int = 2,
    val genre: String = "Sin género",
    val folderPath: String = "/Música",
    val filePath: String = "",
    val dateAddedSec: Long = 0L,
    val lrcUri: Uri? = null,
    val hasLyrics: Boolean = false,
    val isLossless: Boolean = false,
    val isHiRes: Boolean = false,
    val isDemo: Boolean = false,
    val isVideo: Boolean = false,
) {
    val compactSpec: String
        get() {
            if (isVideo) {
                return if (bitrateKbps > 0) "$format · ${bitrateKbps}k" else "$format VID"
            }
            val srKhz = when {
                sampleRateHz >= 176400 -> (sampleRateHz / 1000).toString()
                sampleRateHz >= 96000 -> (sampleRateHz / 1000).toString()
                sampleRateHz >= 88200 -> "88"
                sampleRateHz >= 48000 -> "48"
                sampleRateHz >= 44100 -> "44"
                sampleRateHz > 0 -> (sampleRateHz / 1000).toString()
                else -> "44"
            }
            return when {
                isLossless -> "$format $bitDepth/$srKhz"
                bitrateKbps > 0 -> "$format $bitrateKbps"
                else -> format
            }
        }

    val detailedSpec: String
        get() {
            val sr = if (sampleRateHz > 0) {
                val khz = sampleRateHz / 1000.0
                if (khz % 1.0 == 0.0) "${khz.toInt()} kHz" else String.format("%.1f kHz", khz)
            } else "44.1 kHz"
            val ch = if (channels == 1) "Mono" else "Estéreo"
            val size = formatSize(sizeBytes)
            return if (isLossless) {
                "$format $bitDepth-bit · $sr · $ch · $size"
            } else {
                val br = if (bitrateKbps > 0) "$bitrateKbps kbps · " else ""
                "$format · $br$sr · $ch · $size"
            }
        }
}

data class AlbumGroup(
    val key: String,
    val name: String,
    val artist: String,
    val tracks: List<Track>,
    val representativeTrack: Track,
) {
    val hasLossless: Boolean get() = tracks.any { it.isLossless }
    val primarySpec: String
        get() = tracks.maxByOrNull { (if (it.isHiRes) 100000 else 0) + (if (it.isLossless) 10000 else 0) + it.sampleRateHz }
            ?.compactSpec ?: "MP3"
}

data class FolderGroup(
    val path: String,
    val displayName: String,
    val tracks: List<Track>,
) {
    val totalSizeBytes: Long get() = tracks.sumOf { it.sizeBytes }
    val albumCount: Int get() = tracks.map { it.album }.distinct().size
    val badge: String
        get() = when {
            tracks.any { it.isHiRes } -> "HI-RES"
            tracks.any { it.isLossless } -> "FLAC"
            else -> tracks.firstOrNull()?.format ?: "MP3"
        }
}

data class GenreGroup(
    val name: String,
    val tracks: List<Track>,
) {
    val primarySpec: String
        get() = when {
            tracks.any { it.isHiRes } -> "FLAC 24-bit"
            tracks.any { it.isLossless } -> "FLAC / WAV"
            else -> tracks.firstOrNull()?.compactSpec ?: "MP3"
        }
    val hasLossless: Boolean get() = tracks.any { it.isLossless }
}

data class MoodCategory(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String,
    val tracks: List<Track>,
)

data class Playlist(
    val id: String,
    val name: String,
    val trackIds: List<String>,
    val createdAtMs: Long = System.currentTimeMillis(),
)

data class LyricLine(
    val timeMs: Long,
    val text: String,
)

enum class EqPreset(
    val label: String,
    /** Normalized band gains in decibels for 5 canonical centers (60, 230, 910, 3.6k, 14k Hz). */
    val gainsDb: List<Float>,
    val bassBoost: Int,
    val virtualizer: Int,
) {
    FLAT("Plano", listOf(0f, 0f, 0f, 0f, 0f), 0, 0),
    STUDIO("Estudio", listOf(1.5f, 0.5f, 0f, 1.5f, 2.5f), 15, 20),
    BASS_HIFI("Graves Hi-Fi", listOf(5.0f, 3.0f, 0f, 0.5f, 1.0f), 55, 15),
    VOCAL("Vocal", listOf(-1.5f, 1.0f, 4.0f, 3.0f, 0.5f), 0, 25),
    ELECTRONIC("Electrónica", listOf(4.5f, 1.5f, -1.0f, 2.5f, 4.0f), 45, 35),
    ACOUSTIC("Acústico", listOf(2.0f, 1.0f, 1.5f, 2.5f, 2.0f), 10, 30),
    CUSTOM("Personalizado", listOf(0f, 0f, 0f, 0f, 0f), 0, 0),
}

data class EqBandUi(
    val index: Int,
    val centerFreqHz: Int,
    val levelMb: Int,
    val minMb: Int,
    val maxMb: Int,
) {
    val freqLabel: String
        get() = if (centerFreqHz >= 1000) {
            val khz = centerFreqHz / 1000.0
            if (khz % 1.0 == 0.0) "${khz.toInt()} kHz" else String.format("%.1f kHz", khz)
        } else {
            "$centerFreqHz Hz"
        }

    val dbLabel: String
        get() {
            val db = levelMb / 100f
            return if (db > 0f) String.format("+%.1f", db) else String.format("%.1f", db)
        }
}

data class EqState(
    val enabled: Boolean = true,
    val preset: EqPreset = EqPreset.STUDIO,
    val bands: List<EqBandUi> = defaultEqBands(),
    val bassBoostStrength: Int = 15, // 0..100
    val virtualizerStrength: Int = 20, // 0..100
    val hardwareAttached: Boolean = false,
)

fun defaultEqBands(): List<EqBandUi> {
    val freqs = listOf(60, 230, 910, 3600, 14000)
    val studio = EqPreset.STUDIO.gainsDb
    return freqs.mapIndexed { idx, freq ->
        EqBandUi(
            index = idx,
            centerFreqHz = freq,
            levelMb = (studio[idx] * 100).toInt(),
            minMb = -1500,
            maxMb = 1500,
        )
    }
}

enum class RepeatMode {
    OFF, ALL, ONE
}

enum class DetailType {
    ALBUM, PLAYLIST, FOLDER, GENRE, MOOD
}

data class DetailDestination(
    val type: DetailType,
    val id: String,
    val title: String,
    val subtitle: String,
)

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSec = ms / 1000L
    val hours = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hours > 0) {
        String.format("%d:%02d:%02d", hours, mins, secs)
    } else {
        String.format("%d:%02d", mins, secs)
    }
}

fun formatDurationWords(ms: Long): String {
    val totalMins = ms / 60000L
    val hours = totalMins / 60L
    val mins = totalMins % 60L
    return if (hours > 0) "$hours h $mins min" else "$mins min"
}

fun formatSize(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        String.format("%.1f GB", mb / 1024.0)
    } else {
        String.format("%.1f MB", mb)
    }
}
