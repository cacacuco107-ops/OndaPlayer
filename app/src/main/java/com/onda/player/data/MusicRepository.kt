package com.onda.player.data

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Collections
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

class MusicRepository(private val context: Context) {

    private data class AudioSpecs(
        val sampleRateHz: Int,
        val bitDepth: Int,
        val bitrateKbps: Int,
        val channels: Int,
    )

    private val specsCache = ConcurrentHashMap<String, AudioSpecs>()
    private val lrcDirCache = HashMap<String, Map<String, Uri>>()
    private val maxArtCacheKb = 24 * 1024 // 24 MB cap to prevent GC jank
    private val artCache = object : LruCache<String, Bitmap>(maxArtCacheKb) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }
    private val noArtSet: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())

    private val audioExtensions = setOf("mp3", "flac", "wav", "m4a", "alac", "aac", "ogg", "opus", "wma", "aiff")
    private val supportedExtensions = audioExtensions + VIDEO_EXTENSIONS

    companion object {
        val VIDEO_EXTENSIONS = setOf(
            "mp4", "m4v", "mkv", "webm", "mov", "avi", "3gp", "3gpp",
            "ts", "mts", "m2ts", "flv", "wmv", "mpg", "mpeg", "ogv", "vob", "asf",
        )
    }

    suspend fun scanAll(
        customFolderUris: Set<String>,
        linkedLyrics: Map<String, String>,
    ): List<Track> = withContext(Dispatchers.IO) {
        lrcDirCache.clear()
        val byKey = LinkedHashMap<String, Track>()

        // 1. Scan MediaStore audio
        try {
            scanMediaStore(linkedLyrics).forEach { track ->
                byKey[track.filePath.ifBlank { track.uri.toString() }] = track
            }
        } catch (_: SecurityException) {
            // Permission not granted yet
        } catch (_: Exception) {
            // Ignore unexpected MediaStore query failures
        }

        // 2. Scan ALL MediaStore videos (MP4, MKV, WebM, MOV, AVI, 3GP, etc.)
        try {
            scanMediaStoreVideos(linkedLyrics).forEach { track ->
                val k = track.filePath.ifBlank { track.uri.toString() }
                if (!byKey.containsKey(k)) {
                    byKey[k] = track
                }
            }
        } catch (_: SecurityException) {
        } catch (_: Exception) {}

        // 3. Scan persisted SAF folders
        customFolderUris.forEach { rawUri ->
            try {
                val treeUri = Uri.parse(rawUri)
                scanSafFolder(treeUri, linkedLyrics).forEach { track ->
                    val k = track.filePath.ifBlank { track.uri.toString() }
                    if (!byKey.containsKey(k)) {
                        byKey[k] = track
                    }
                }
            } catch (_: Exception) {
                // Folder revoked or deleted
            }
        }

        byKey.values.sortedByDescending { it.dateAddedSec }
    }

    private fun scanMediaStoreVideos(linkedLyrics: Map<String, String>): List<Track> {
        val videos = mutableListOf<Track>()
        val projection = mutableListOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.TITLE,
            MediaStore.Video.Media.ARTIST,
            MediaStore.Video.Media.ALBUM,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.DATA,
            MediaStore.Video.Media.DATE_ADDED,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection.add(MediaStore.Video.Media.RELATIVE_PATH)
        }

        val selection = "${MediaStore.Video.Media.DURATION} >= 1500"
        val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC"

        context.contentResolver.query(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            projection.toTypedArray(),
            selection,
            null,
            sortOrder,
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val titleIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
            val artistIdx = cursor.getColumnIndex(MediaStore.Video.Media.ARTIST)
            val albumIdx = cursor.getColumnIndex(MediaStore.Video.Media.ALBUM)
            val durIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val sizeIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
            val mimeIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
            val dataIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATA)
            val addedIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
            val relPathIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
            } else -1

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idIdx)
                val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                val dataPath = cursor.getString(dataIdx) ?: ""
                val mime = cursor.getString(mimeIdx) ?: "video/*"
                val fmt = detectFormat(dataPath, mime)
                val title = cursor.getString(titleIdx)?.takeIf { it.isNotBlank() }
                    ?: File(dataPath).nameWithoutExtension.ifBlank { "Video $fmt" }
                val artist = if (artistIdx >= 0) {
                    cursor.getString(artistIdx)?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Video $fmt"
                } else "Video $fmt"
                val album = if (albumIdx >= 0) {
                    cursor.getString(albumIdx)?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Videos"
                } else "Videos"
                val duration = cursor.getLong(durIdx)
                val size = cursor.getLong(sizeIdx)
                val added = cursor.getLong(addedIdx)
                val relPath = if (relPathIdx >= 0) cursor.getString(relPathIdx) else null
                val folderPath = normalizeFolderPath(relPath, dataPath)
                val trackId = "mv_$id"
                val manualLrc = linkedLyrics[trackId]?.let { Uri.parse(it) }
                val sidecar = manualLrc ?: findSidecarLrc(dataPath)
                val bitrate = if (duration > 0 && size > 0) ((size * 8L) / duration).toInt() else 0

                videos.add(
                    Track(
                        id = trackId,
                        uri = uri,
                        title = title,
                        artist = artist,
                        album = album,
                        durationMs = duration,
                        sizeBytes = size,
                        mimeType = mime,
                        format = fmt,
                        bitrateKbps = bitrate,
                        genre = "Videos",
                        folderPath = folderPath,
                        filePath = dataPath,
                        dateAddedSec = added,
                        lrcUri = sidecar,
                        hasLyrics = sidecar != null,
                        isLossless = false,
                        isHiRes = false,
                        isVideo = true,
                    )
                )
            }
        }
        return videos
    }

    private fun scanMediaStore(linkedLyrics: Map<String, String>): List<Track> {
        val tracks = mutableListOf<Track>()
        val projection = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.DATE_ADDED,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection.add(MediaStore.Audio.Media.RELATIVE_PATH)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            projection.add(MediaStore.Audio.Media.BITRATE)
            projection.add(MediaStore.Audio.Media.GENRE)
        }

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= 1500"
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection.toTypedArray(),
            selection,
            null,
            sortOrder,
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val sizeIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val mimeIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
            val dataIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
            val addedIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val relPathIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
            } else -1
            val bitrateIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)
            } else -1
            val genreIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                cursor.getColumnIndex(MediaStore.Audio.Media.GENRE)
            } else -1

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idIdx)
                val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                val dataPath = cursor.getString(dataIdx) ?: ""
                val title = cursor.getString(titleIdx)?.takeIf { it.isNotBlank() }
                    ?: File(dataPath).nameWithoutExtension.ifBlank { "Pista sin título" }
                val artist = cursor.getString(artistIdx)?.takeIf { it.isNotBlank() && it != "<unknown>" }
                    ?: "Artista desconocido"
                val album = cursor.getString(albumIdx)?.takeIf { it.isNotBlank() && it != "<unknown>" }
                    ?: "Sin álbum"
                val albumId = cursor.getLong(albumIdIdx)
                val duration = cursor.getLong(durIdx)
                val size = cursor.getLong(sizeIdx)
                val mime = cursor.getString(mimeIdx) ?: ""
                val added = cursor.getLong(addedIdx)
                val relPath = if (relPathIdx >= 0) cursor.getString(relPathIdx) else null
                val folderPath = normalizeFolderPath(relPath, dataPath)
                val rawBitrate = if (bitrateIdx >= 0) cursor.getInt(bitrateIdx) / 1000 else 0
                val rawGenre = if (genreIdx >= 0) cursor.getString(genreIdx)?.takeIf { it.isNotBlank() } else null
                val format = detectFormat(dataPath, mime)
                val isLossless = format in setOf("FLAC", "WAV", "ALAC", "AIFF")
                val trackId = "ms_$id"

                val manualLrc = linkedLyrics[trackId]?.let { Uri.parse(it) }
                val sidecarLrc = manualLrc ?: findSidecarLrc(dataPath)

                val cached = specsCache[uri.toString()]
                val bitrate = cached?.bitrateKbps?.takeIf { it > 0 }
                    ?: rawBitrate.takeIf { it > 0 }
                    ?: if (duration > 0 && size > 0) ((size * 8L) / duration).toInt() else 0
                val sampleRate = cached?.sampleRateHz ?: 44100
                val bitDepth = cached?.bitDepth ?: if (isLossless) 16 else 16
                val channels = cached?.channels ?: 2
                val genre = rawGenre ?: inferGenreFromPath(folderPath, format)

                tracks.add(
                    Track(
                        id = trackId,
                        uri = uri,
                        title = title,
                        artist = artist,
                        album = album,
                        albumId = albumId,
                        durationMs = duration,
                        sizeBytes = size,
                        mimeType = mime,
                        format = format,
                        sampleRateHz = sampleRate,
                        bitDepth = bitDepth,
                        bitrateKbps = bitrate,
                        channels = channels,
                        genre = genre,
                        folderPath = folderPath,
                        filePath = dataPath,
                        dateAddedSec = added,
                        lrcUri = sidecarLrc,
                        hasLyrics = sidecarLrc != null,
                        isLossless = isLossless,
                        isHiRes = isLossless && (bitDepth >= 24 || sampleRate >= 88200),
                    )
                )
            }
        }
        return tracks
    }

    private fun scanSafFolder(treeUri: Uri, linkedLyrics: Map<String, String>): List<Track> {
        val root = DocumentFile.fromTreeUri(context, treeUri) ?: return emptyList()
        val result = mutableListOf<Track>()
        walkSaf(root, "/${root.name ?: "Carpeta"}", linkedLyrics, result, depth = 0)
        return result
    }

    private fun walkSaf(
        dir: DocumentFile,
        currentPath: String,
        linkedLyrics: Map<String, String>,
        out: MutableList<Track>,
        depth: Int,
    ) {
        if (depth > 4) return
        val children = dir.listFiles()
        val lrcByBase = mutableMapOf<String, Uri>()
        children.forEach { f ->
            val n = f.name ?: return@forEach
            if (f.isFile && n.lowercase(Locale.ROOT).endsWith(".lrc")) {
                lrcByBase[n.substringBeforeLast('.').lowercase(Locale.ROOT)] = f.uri
            }
        }

        children.forEach { f ->
            val name = f.name ?: return@forEach
            if (f.isDirectory) {
                walkSaf(f, "$currentPath/$name", linkedLyrics, out, depth + 1)
            } else if (f.isFile) {
                val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                if (ext !in supportedExtensions) return@forEach
                val baseName = name.substringBeforeLast('.')
                val trackId = "saf_${f.uri.toString().hashCode()}"
                val isVideoFile = ext in VIDEO_EXTENSIONS || (f.type?.startsWith("video/") == true)
                val format = detectFormat(name, f.type ?: "")
                val isLossless = !isVideoFile && format in setOf("FLAC", "WAV", "ALAC", "AIFF")

                var title = baseName
                var artist = if (isVideoFile) "Video $format" else "Artista desconocido"
                var album = dir.name ?: if (isVideoFile) "Videos" else "Carpeta local"
                var duration = 0L
                var genre: String? = null
                val mmr = MediaMetadataRetriever()
                try {
                    mmr.setDataSource(context, f.uri)
                    mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }?.let { title = it }
                    mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }?.let { artist = it }
                    mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.takeIf { it.isNotBlank() }?.let { album = it }
                    mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.let { duration = it }
                    mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)?.takeIf { it.isNotBlank() }?.let { genre = it }
                } catch (_: Exception) {
                } finally {
                    try { mmr.release() } catch (_: Exception) {}
                }

                val specs = extractSpecs(f.uri, isLossless)
                val manualLrc = linkedLyrics[trackId]?.let { Uri.parse(it) }
                val sidecar = manualLrc ?: lrcByBase[baseName.lowercase(Locale.ROOT)]

                out.add(
                    Track(
                        id = trackId,
                        uri = f.uri,
                        title = title,
                        artist = artist,
                        album = album,
                        durationMs = duration,
                        sizeBytes = f.length(),
                        mimeType = f.type ?: if (isVideoFile) "video/*" else "audio/*",
                        format = format,
                        sampleRateHz = specs.sampleRateHz,
                        bitDepth = specs.bitDepth,
                        bitrateKbps = specs.bitrateKbps,
                        channels = specs.channels,
                        genre = genre ?: if (isVideoFile) "Videos" else inferGenreFromPath(currentPath, format),
                        folderPath = currentPath,
                        filePath = "$currentPath/$name",
                        dateAddedSec = (f.lastModified() / 1000L).coerceAtLeast(0L),
                        lrcUri = sidecar,
                        hasLyrics = sidecar != null,
                        isLossless = isLossless,
                        isHiRes = isLossless && (specs.bitDepth >= 24 || specs.sampleRateHz >= 88200),
                        isVideo = isVideoFile,
                    )
                )
            }
        }
    }

    suspend fun enrichTrackSpecs(track: Track): Track = withContext(Dispatchers.IO) {
        if (track.isDemo || specsCache.containsKey(track.uri.toString())) {
            val cached = specsCache[track.uri.toString()] ?: return@withContext track
            return@withContext track.copy(
                sampleRateHz = cached.sampleRateHz,
                bitDepth = cached.bitDepth,
                bitrateKbps = if (cached.bitrateKbps > 0) cached.bitrateKbps else track.bitrateKbps,
                channels = cached.channels,
                isHiRes = track.isLossless && (cached.bitDepth >= 24 || cached.sampleRateHz >= 88200),
            )
        }
        val specs = extractSpecs(track.uri, track.isLossless)
        track.copy(
            sampleRateHz = specs.sampleRateHz,
            bitDepth = specs.bitDepth,
            bitrateKbps = if (specs.bitrateKbps > 0) specs.bitrateKbps else track.bitrateKbps,
            channels = specs.channels,
            isHiRes = track.isLossless && (specs.bitDepth >= 24 || specs.sampleRateHz >= 88200),
        )
    }

    private fun extractSpecs(uri: Uri, isLossless: Boolean): AudioSpecs {
        specsCache[uri.toString()]?.let { return it }
        var sampleRate = 44100
        var channels = 2
        var bitDepth = 16
        var bitrateKbps = 0
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        sampleRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    }
                    if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        channels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    }
                    if (fmt.containsKey(MediaFormat.KEY_BIT_RATE)) {
                        bitrateKbps = fmt.getInteger(MediaFormat.KEY_BIT_RATE) / 1000
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && fmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                        bitDepth = when (fmt.getInteger(MediaFormat.KEY_PCM_ENCODING)) {
                            android.media.AudioFormat.ENCODING_PCM_24BIT_PACKED,
                            android.media.AudioFormat.ENCODING_PCM_FLOAT -> 24
                            android.media.AudioFormat.ENCODING_PCM_32BIT -> 32
                            else -> 16
                        }
                    } else if (isLossless && sampleRate >= 88200) {
                        bitDepth = 24
                    }
                    break
                }
            }
        } catch (_: Exception) {
        } finally {
            try { extractor.release() } catch (_: Exception) {}
        }
        val res = AudioSpecs(sampleRate, bitDepth, bitrateKbps, channels)
        specsCache[uri.toString()] = res
        return res
    }

    suspend fun loadLyrics(track: Track): List<LyricLine> = withContext(Dispatchers.IO) {
        val uri = track.lrcUri ?: return@withContext emptyList()
        return@withContext try {
            val content = if (uri.scheme == "file") {
                File(uri.path ?: "").takeIf { it.exists() }?.readText() ?: ""
            } else {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
            }
            LrcParser.parse(content)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getCachedArt(track: Track): Bitmap? {
        val key = if (track.albumId > 0) "alb_${track.albumId}" else track.uri.toString()
        return artCache.get(key)
    }

    suspend fun loadAlbumArt(track: Track): Bitmap? = withContext(Dispatchers.IO) {
        val key = if (track.albumId > 0) "alb_${track.albumId}" else track.uri.toString()
        artCache.get(key)?.let { return@withContext it }
        if (noArtSet.contains(key)) return@withContext null

        var bmp: Bitmap? = null
        val targetSizePx = 512
        if (track.albumId > 0) {
            try {
                val artUri = ContentUris.withAppendedId(
                    Uri.parse("content://media/external/audio/albumart"),
                    track.albumId,
                )
                bmp = decodeSampledFromUri(artUri, targetSizePx)
            } catch (_: Exception) {}
        }

        if (bmp == null && !track.isDemo) {
            val mmr = MediaMetadataRetriever()
            try {
                mmr.setDataSource(context, track.uri)
                if (track.isVideo) {
                    val frame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                        mmr.getScaledFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, targetSizePx, targetSizePx)
                    } else {
                        mmr.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    }
                    bmp = frame
                } else {
                    val bytes = mmr.embeddedPicture
                    if (bytes != null) {
                        bmp = decodeSampledFromBytes(bytes, targetSizePx)
                    }
                }
            } catch (_: Exception) {
            } finally {
                try { mmr.release() } catch (_: Exception) {}
            }
        }

        if (bmp != null) {
            artCache.put(key, bmp)
        } else {
            noArtSet.add(key)
        }
        bmp
    }

    private fun decodeSampledFromUri(uri: Uri, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        } ?: return null
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
        }
    }

    private fun decodeSampledFromBytes(bytes: ByteArray, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        while ((width / inSampleSize) > maxDim || (height / inSampleSize) > maxDim) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private fun findSidecarLrc(audioPath: String): Uri? {
        if (audioPath.isBlank()) return null
        return try {
            val audioFile = File(audioPath)
            val parent = audioFile.parentFile ?: return null
            val dirKey = parent.absolutePath
            val map = lrcDirCache.getOrPut(dirKey) {
                val found = mutableMapOf<String, Uri>()
                parent.listFiles()?.forEach { f ->
                    val name = f.name
                    if (f.isFile && name.endsWith(".lrc", ignoreCase = true) && f.canRead()) {
                        found[name.substringBeforeLast('.').lowercase(Locale.ROOT)] = Uri.fromFile(f)
                    }
                }
                found
            }
            map[audioFile.nameWithoutExtension.lowercase(Locale.ROOT)]
        } catch (_: Exception) {
            null
        }
    }

    private fun detectFormat(pathOrName: String, mime: String): String {
        val ext = pathOrName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val m = mime.lowercase(Locale.ROOT)
        return when {
            ext == "mp4" || m == "video/mp4" -> "MP4"
            ext == "m4v" -> "M4V"
            ext == "mkv" || m.contains("matroska") -> "MKV"
            ext == "webm" || m.contains("webm") -> "WEBM"
            ext == "mov" || m.contains("quicktime") -> "MOV"
            ext == "avi" || m.contains("x-msvideo") || m.contains("avi") -> "AVI"
            ext == "3gp" || ext == "3gpp" || m.contains("3gpp") -> "3GP"
            ext == "ts" || ext == "mts" || m.contains("mp2t") -> "TS"
            ext == "m2ts" -> "M2TS"
            ext == "flv" || m.contains("x-flv") -> "FLV"
            ext == "wmv" || ext == "asf" || m.contains("ms-wmv") -> "WMV"
            ext == "mpg" || ext == "mpeg" || m.contains("video/mpeg") -> "MPG"
            ext == "ogv" -> "OGV"
            ext == "vob" -> "VOB"
            ext in VIDEO_EXTENSIONS || m.startsWith("video/") -> ext.uppercase(Locale.ROOT).ifBlank { "VIDEO" }
            ext == "flac" || m.contains("flac") -> "FLAC"
            ext == "wav" || m.contains("wav") || m.contains("x-wav") -> "WAV"
            ext == "alac" || m.contains("alac") -> "ALAC"
            ext == "aiff" || ext == "aif" -> "AIFF"
            ext == "m4a" || m.contains("mp4") || m.contains("aac") -> "AAC"
            ext == "ogg" || m.contains("ogg") -> "OGG"
            ext == "opus" || m.contains("opus") -> "OPUS"
            else -> "MP3"
        }
    }

    private fun normalizeFolderPath(relPath: String?, fullPath: String): String {
        if (!relPath.isNullOrBlank()) {
            val trimmed = relPath.trimEnd('/')
            return if (trimmed.startsWith("/")) trimmed else "/$trimmed"
        }
        if (fullPath.isBlank()) return "/Música"
        val parent = File(fullPath).parent ?: return "/Música"
        return parent.replace("/storage/emulated/0", "").ifBlank { "/Música" }
    }

    private fun inferGenreFromPath(folderPath: String, format: String): String {
        val low = folderPath.lowercase(Locale.ROOT)
        return when {
            "jazz" in low -> "Jazz Acústico"
            "rock" in low -> "Rock Alternativo"
            "indie" in low -> "Indie"
            "electr" in low || "ambient" in low || "synth" in low -> "Electrónica Ambiental"
            "clasic" in low || "clásic" in low || "classic" in low || "ost" in low -> "Clásica y Cámara"
            "soundtrack" in low || "banda" in low -> "Bandas Sonoras"
            "pop" in low -> "Pop"
            "hip" in low || "rap" in low -> "Hip-Hop"
            "latin" in low || "salsa" in low || "cumbia" in low -> "Latina"
            "metal" in low -> "Metal"
            "blues" in low -> "Blues"
            format == "FLAC" -> "Colección FLAC"
            else -> "Sin género"
        }
    }

    fun buildMoodCategories(tracks: List<Track>, favorites: Set<String>): List<MoodCategory> {
        val lossless = tracks.filter { it.isLossless }
        val hiRes = tracks.filter { it.isHiRes }
        val withLyrics = tracks.filter { it.hasLyrics }
        val favs = tracks.filter { it.id in favorites }
        val chill = tracks.filter {
            val g = it.genre.lowercase(Locale.ROOT)
            val t = it.title.lowercase(Locale.ROOT)
            "jazz" in g || "ambient" in g || "clásic" in g || "clasic" in g || "nocturn" in t || "relax" in t || it.durationMs >= 270_000L
        }
        val focus = tracks.filter {
            val g = it.genre.lowercase(Locale.ROOT)
            "ambient" in g || "electr" in g || "clásic" in g || "banda" in g || "jazz" in g || it.isLossless
        }
        val energy = tracks.filter {
            val g = it.genre.lowercase(Locale.ROOT)
            "rock" in g || "metal" in g || "pop" in g || "hip" in g || "latin" in g || it.durationMs in 1..220_000L
        }

        return listOf(
            MoodCategory("lossless", "Lossless & Hi-Res", "${hiRes.size} en 24-bit", "FLAC", lossless),
            MoodCategory("favorites", "Tus favoritas", "Marcadas con corazón", "FAV", favs),
            MoodCategory("lyrics", "Con letra sincronizada", "Archivos .lrc vinculados", "LRC", withLyrics),
            MoodCategory("focus", "Enfoque de estudio", "Ambiental, jazz y clásica", "MIX", focus),
            MoodCategory("relax", "Sesión nocturna", "Pistas largas y cálidas", "MOOD", chill),
            MoodCategory("energy", "Energía", "Rock, pop y ritmo rápido", "MOOD", energy),
        ).filter { it.tracks.isNotEmpty() }
    }
}
