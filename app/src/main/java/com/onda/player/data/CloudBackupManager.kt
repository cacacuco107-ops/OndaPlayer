package com.onda.player.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.onda.player.ui.theme.AppLanguage
import com.onda.player.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class BackupPayload(
    val themeMode: ThemeMode,
    val language: AppLanguage,
    val favorites: Set<String>,
    val playlists: List<Playlist>,
    val eqEnabled: Boolean,
    val eqPreset: EqPreset,
    val eqLevelsMb: List<Int>,
    val bassBoost: Int,
    val virtualizer: Int,
    val linkedLyrics: Map<String, String>,
)

data class CloudCopyResult(
    val copiedCount: Int,
    val skippedCount: Int,
    val failedCount: Int,
)

class CloudBackupManager(private val context: Context) {

    suspend fun exportBackupJson(
        destUri: Uri,
        themeMode: ThemeMode,
        language: AppLanguage,
        favorites: Set<String>,
        playlists: List<Playlist>,
        eqState: EqState,
        linkedLyrics: Map<String, String>,
        tracks: List<Track>,
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val root = JSONObject().apply {
                put("app", "Onda")
                put("schemaVersion", 2)
                put("exportedAtMs", System.currentTimeMillis())
                put("themeMode", themeMode.name)
                put("language", language.name)
                put("favorites", JSONArray().apply { favorites.forEach { put(it) } })
                put("playlists", JSONArray().apply {
                    playlists.forEach { pl ->
                        put(JSONObject().apply {
                            put("id", pl.id)
                            put("name", pl.name)
                            put("createdAtMs", pl.createdAtMs)
                            put("trackIds", JSONArray().apply { pl.trackIds.forEach { put(it) } })
                        })
                    }
                })
                put("eq", JSONObject().apply {
                    put("enabled", eqState.enabled)
                    put("preset", eqState.preset.name)
                    put("levelsMb", JSONArray().apply { eqState.bands.forEach { put(it.levelMb) } })
                    put("bassBoost", eqState.bassBoostStrength)
                    put("virtualizer", eqState.virtualizerStrength)
                })
                put("linkedLyrics", JSONObject().apply {
                    linkedLyrics.forEach { (k, v) -> put(k, v) }
                })
                put("libraryIndex", JSONArray().apply {
                    tracks.forEach { t ->
                        put(JSONObject().apply {
                            put("title", t.title)
                            put("artist", t.artist)
                            put("album", t.album)
                            put("format", t.format)
                            put("isVideo", t.isVideo)
                            put("durationMs", t.durationMs)
                            put("sizeBytes", t.sizeBytes)
                        })
                    }
                })
            }

            context.contentResolver.openOutputStream(destUri, "wt")?.use { out ->
                out.write(root.toString(2).toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: return@withContext false
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun importBackupJson(srcUri: Uri): BackupPayload? = withContext(Dispatchers.IO) {
        try {
            val text = context.contentResolver.openInputStream(srcUri)?.bufferedReader()?.use { it.readText() }
                ?: return@withContext null
            val root = JSONObject(text)
            val themeRaw = root.optString("themeMode", ThemeMode.SYSTEM.name)
            val theme = ThemeMode.entries.firstOrNull { it.name == themeRaw } ?: ThemeMode.SYSTEM
            val langRaw = root.optString("language", AppLanguage.ES.name)
            val lang = AppLanguage.entries.firstOrNull { it.name == langRaw } ?: AppLanguage.ES

            val favArr = root.optJSONArray("favorites") ?: JSONArray()
            val favs = buildSet {
                for (i in 0 until favArr.length()) add(favArr.getString(i))
            }

            val plArr = root.optJSONArray("playlists") ?: JSONArray()
            val playlists = buildList {
                for (i in 0 until plArr.length()) {
                    val o = plArr.getJSONObject(i)
                    val idsArr = o.optJSONArray("trackIds") ?: JSONArray()
                    val ids = buildList {
                        for (j in 0 until idsArr.length()) add(idsArr.getString(j))
                    }
                    add(
                        Playlist(
                            id = o.getString("id"),
                            name = o.getString("name"),
                            trackIds = ids,
                            createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
                        )
                    )
                }
            }

            val eqObj = root.optJSONObject("eq")
            val eqEnabled = eqObj?.optBoolean("enabled", true) ?: true
            val eqPresetRaw = eqObj?.optString("preset", EqPreset.STUDIO.name) ?: EqPreset.STUDIO.name
            val eqPreset = EqPreset.entries.firstOrNull { it.name == eqPresetRaw } ?: EqPreset.STUDIO
            val levelsArr = eqObj?.optJSONArray("levelsMb") ?: JSONArray()
            val eqLevels = buildList {
                for (i in 0 until levelsArr.length()) add(levelsArr.getInt(i))
            }.ifEmpty { eqPreset.gainsDb.map { (it * 100).toInt() } }
            val bassBoost = eqObj?.optInt("bassBoost", eqPreset.bassBoost) ?: eqPreset.bassBoost
            val virtualizer = eqObj?.optInt("virtualizer", eqPreset.virtualizer) ?: eqPreset.virtualizer

            val lyricsObj = root.optJSONObject("linkedLyrics")
            val lyricsMap = mutableMapOf<String, String>()
            if (lyricsObj != null) {
                val keys = lyricsObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    lyricsMap[k] = lyricsObj.getString(k)
                }
            }

            BackupPayload(
                themeMode = theme,
                language = lang,
                favorites = favs,
                playlists = playlists,
                eqEnabled = eqEnabled,
                eqPreset = eqPreset,
                eqLevelsMb = eqLevels,
                bassBoost = bassBoost,
                virtualizer = virtualizer,
                linkedLyrics = lyricsMap,
            )
        } catch (_: Exception) {
            null
        }
    }

    suspend fun copyTracksToFolder(
        tracks: List<Track>,
        destTreeUri: Uri,
        onProgress: (done: Int, total: Int) -> Unit,
    ): CloudCopyResult = withContext(Dispatchers.IO) {
        val rootDir = DocumentFile.fromTreeUri(context, destTreeUri)
            ?: return@withContext CloudCopyResult(0, 0, tracks.size)
        val existingNames = rootDir.listFiles().mapNotNull { it.name?.lowercase() }.toMutableSet()

        var copied = 0
        var skipped = 0
        var failed = 0
        val total = tracks.size
        val buffer = ByteArray(64 * 1024)

        tracks.forEachIndexed { idx, track ->
            try {
                val ext = track.format.lowercase().let { if (it == "aac") "m4a" else it }
                val rawName = if (track.filePath.isNotBlank()) {
                    File(track.filePath).name
                } else {
                    "${sanitizeFileName(track.title)}.$ext"
                }
                val fileName = if (rawName.contains('.')) rawName else "$rawName.$ext"
                if (fileName.lowercase() in existingNames) {
                    skipped++
                } else {
                    val mime = track.mimeType.ifBlank {
                        if (track.isVideo) "video/mp4" else "audio/*"
                    }
                    val target = rootDir.createFile(mime, fileName)
                    if (target == null) {
                        failed++
                    } else {
                        val input = if (track.uri.scheme == "file") {
                            File(track.uri.path ?: "").inputStream()
                        } else {
                            context.contentResolver.openInputStream(track.uri)
                        }
                        val output = context.contentResolver.openOutputStream(target.uri)
                        if (input == null || output == null) {
                            input?.close()
                            output?.close()
                            target.delete()
                            failed++
                        } else {
                            input.use { ins ->
                                output.use { outs ->
                                    var read = ins.read(buffer)
                                    while (read >= 0) {
                                        outs.write(buffer, 0, read)
                                        read = ins.read(buffer)
                                    }
                                    outs.flush()
                                }
                            }
                            existingNames.add(fileName.lowercase())
                            copied++
                        }
                    }
                }
            } catch (_: Exception) {
                failed++
            }
            onProgress(idx + 1, total)
        }
        CloudCopyResult(copied, skipped, failed)
    }

    private fun sanitizeFileName(raw: String): String {
        return raw.replace(Regex("""[\\/:*?"<>|]"""), "_").take(80).ifBlank { "onda_track" }
    }

    companion object {
        fun shareTrack(context: Context, track: Track) {
            val mime = track.mimeType.ifBlank {
                if (track.isVideo) "video/mp4" else "audio/*"
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, track.uri)
                putExtra(Intent.EXTRA_TITLE, track.title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, track.title).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }
}
