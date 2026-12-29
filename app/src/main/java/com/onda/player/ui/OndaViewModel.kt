package com.onda.player.ui

import android.app.Application
import android.app.RecoverableSecurityException
import android.content.ComponentName
import android.content.Intent
import android.content.IntentSender
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import java.io.File
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.onda.player.data.AlbumGroup
import com.onda.player.data.DetailDestination
import com.onda.player.data.EqPreset
import com.onda.player.data.EqState
import com.onda.player.data.FolderGroup
import com.onda.player.data.GenreGroup
import com.onda.player.data.LyricLine
import com.onda.player.data.MoodCategory
import com.onda.player.data.MusicRepository
import com.onda.player.data.Playlist
import com.onda.player.data.PreferencesStore
import com.onda.player.data.RepeatMode
import com.onda.player.data.SampleGenerator
import com.onda.player.data.Track
import com.onda.player.playback.EqualizerBridge
import com.onda.player.playback.PlaybackService
import com.onda.player.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import com.onda.player.data.CloudBackupManager
import com.onda.player.ui.theme.AppLanguage
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class OndaTab(val label: String) {
    LIBRARY("Biblioteca"),
    SEARCH("Buscar"),
    EQUALIZER("EQ"),
    SETTINGS("Ajustes"),
}

data class PlaybackProgress(
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
)

data class LibrarySnapshot(
    val totalSizeBytes: Long = 0L,
    val losslessCount: Int = 0,
    val lyricsCount: Int = 0,
    val videoCount: Int = 0,
    val albums: List<AlbumGroup> = emptyList(),
    val folders: List<FolderGroup> = emptyList(),
    val genres: List<GenreGroup> = emptyList(),
    val featuredTracks: List<Track> = emptyList(),
    val moodCategories: List<MoodCategory> = emptyList(),
)

data class OndaUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.ES,
    val selectedTab: OndaTab = OndaTab.LIBRARY,
    val detailDestination: DetailDestination? = null,
    val hasStoragePermission: Boolean = false,
    val isScanning: Boolean = false,
    val isBackingUp: Boolean = false,
    val backupProgressText: String? = null,
    val lastBackupMs: Long = 0L,
    val tracks: List<Track> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val favorites: Set<String> = emptySet(),
    val customFolderCount: Int = 0,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val currentLyrics: List<LyricLine> = emptyList(),
    val showNowPlaying: Boolean = false,
    val nowPlayingInitialTab: Int = 0, // 0=Player/Video, 1=Lyrics, 2=Queue
    val searchQuery: String = "",
    val eqState: EqState = EqState(),
    val statusMessage: String? = null,
    val snapshot: LibrarySnapshot = LibrarySnapshot(),
) {
    val currentTrack: Track? get() = queue.getOrNull(currentIndex)
    val totalSizeBytes: Long get() = snapshot.totalSizeBytes
    val losslessCount: Int get() = snapshot.losslessCount
    val lyricsCount: Int get() = snapshot.lyricsCount
    val videoCount: Int get() = snapshot.videoCount
    val albums: List<AlbumGroup> get() = snapshot.albums
    val folders: List<FolderGroup> get() = snapshot.folders
    val genres: List<GenreGroup> get() = snapshot.genres
    val featuredTracks: List<Track> get() = snapshot.featuredTracks
    val moodCategories: List<MoodCategory> get() = snapshot.moodCategories
}

class OndaViewModel(application: Application) : AndroidViewModel(application) {
    private val context = application.applicationContext
    private val prefs = PreferencesStore(context)
    private val repository = MusicRepository(context)
    private val backupManager = CloudBackupManager(context)

    private val _uiState = MutableStateFlow(
        OndaUiState(
            themeMode = prefs.loadThemeMode(),
            language = prefs.loadLanguage(),
            lastBackupMs = prefs.loadLastBackupMs(),
            playlists = prefs.loadPlaylists(),
            favorites = prefs.loadFavorites(),
            customFolderCount = prefs.loadCustomFolders().size,
        )
    )
    val uiState: StateFlow<OndaUiState> = _uiState.asStateFlow()

    private val _playbackProgress = MutableStateFlow(PlaybackProgress())
    val playbackProgress: StateFlow<PlaybackProgress> = _playbackProgress.asStateFlow()

    private var customFolders: MutableSet<String> = prefs.loadCustomFolders().toMutableSet()
    private var linkedLyrics: MutableMap<String, String> = prefs.loadLinkedLyrics().toMutableMap()
    private var demoTracksLoaded: Boolean = false

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null

    val activePlayer: Player? get() = mediaController

    init {
        EqualizerBridge.initFromPrefs(
            enabled = prefs.loadEqEnabled(),
            preset = prefs.loadEqPreset(),
            savedLevelsMb = prefs.loadEqCustomLevels(),
            bassStrength = prefs.loadBassBoost(),
            virtStrength = prefs.loadVirtualizer(),
        )

        viewModelScope.launch {
            EqualizerBridge.state.collect { eq ->
                _uiState.update { it.copy(eqState = eq) }
            }
        }

        connectMediaController()
        startProgressTicker()
    }

    private fun connectMediaController() {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        controllerFuture = MediaController.Builder(context, token).buildAsync()
        controllerFuture?.addListener({
            try {
                val controller = controllerFuture?.get() ?: return@addListener
                mediaController = controller
                controller.addListener(playerListener)
                syncFromPlayer(controller)
            } catch (_: Exception) {
            }
        }, MoreExecutors.directExecutor())
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val controller = mediaController ?: return
            syncFromPlayer(controller)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val controller = mediaController ?: return
            syncFromPlayer(controller)
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _uiState.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            val mode = when (repeatMode) {
                Player.REPEAT_MODE_ALL -> RepeatMode.ALL
                Player.REPEAT_MODE_ONE -> RepeatMode.ONE
                else -> RepeatMode.OFF
            }
            _uiState.update { it.copy(repeatMode = mode) }
        }
    }

    private fun syncFromPlayer(controller: MediaController) {
        val idx = controller.currentMediaItemIndex
        val prevTrackId = _uiState.value.currentTrack?.id
        val newPos = controller.currentPosition.coerceAtLeast(0L)
        val newDur = controller.duration.takeIf { it > 0 }
            ?: _uiState.value.queue.getOrNull(idx)?.durationMs ?: 0L
        _playbackProgress.value = PlaybackProgress(positionMs = newPos, durationMs = newDur)

        _uiState.update {
            it.copy(
                currentIndex = if (idx in it.queue.indices) idx else it.currentIndex,
                isPlaying = controller.isPlaying,
                shuffleEnabled = controller.shuffleModeEnabled,
                repeatMode = when (controller.repeatMode) {
                    Player.REPEAT_MODE_ALL -> RepeatMode.ALL
                    Player.REPEAT_MODE_ONE -> RepeatMode.ONE
                    else -> RepeatMode.OFF
                },
            )
        }

        val currentTrack = _uiState.value.currentTrack
        if (currentTrack != null && currentTrack.id != prevTrackId) {
            loadLyricsFor(currentTrack)
            enrichAndPatchTrack(currentTrack)
        }
    }

    private fun startProgressTicker() {
        viewModelScope.launch {
            while (true) {
                val controller = mediaController
                val showPlayer = _uiState.value.showNowPlaying
                if (controller != null && controller.isPlaying) {
                    val dur = controller.duration.takeIf { it > 0 } ?: _playbackProgress.value.durationMs
                    val pos = controller.currentPosition.coerceAtLeast(0L)
                    _playbackProgress.value = PlaybackProgress(positionMs = pos, durationMs = dur)
                }
                delay(if (showPlayer) 200L else 500L)
            }
        }
    }

    private suspend fun buildSnapshot(tracks: List<Track>, favorites: Set<String>): LibrarySnapshot =
        kotlinx.coroutines.withContext(Dispatchers.Default) {
            val totalSize = tracks.sumOf { it.sizeBytes }
            val lossless = tracks.count { it.isLossless }
            val lyrics = tracks.count { it.hasLyrics }
            val videos = tracks.count { it.isVideo }
            val albums = tracks
                .filterNot { it.isVideo }
                .groupBy { "${it.album.lowercase()}::${it.artist.lowercase()}" }
                .map { (key, list) ->
                    AlbumGroup(
                        key = key,
                        name = list.first().album,
                        artist = list.first().artist,
                        tracks = list,
                        representativeTrack = list.first(),
                    )
                }
                .sortedBy { it.name.lowercase() }
            val folders = tracks
                .groupBy { it.folderPath }
                .map { (path, list) ->
                    FolderGroup(
                        path = path,
                        displayName = path.substringAfterLast('/').ifBlank { path },
                        tracks = list,
                    )
                }
                .sortedBy { it.path.lowercase() }
            val genres = tracks
                .groupBy { it.genre }
                .map { (name, list) -> GenreGroup(name, list) }
                .sortedByDescending { it.tracks.size }
            val featured = tracks.filter { it.isLossless }.ifEmpty { tracks.filterNot { it.isVideo }.take(18) }
            val moods = repository.buildMoodCategories(tracks, favorites)
            LibrarySnapshot(
                totalSizeBytes = totalSize,
                losslessCount = lossless,
                lyricsCount = lyrics,
                videoCount = videos,
                albums = albums,
                folders = folders,
                genres = genres,
                featuredTracks = featured,
                moodCategories = moods,
            )
        }

    private fun refreshSnapshotAsync(tracks: List<Track> = _uiState.value.tracks, favorites: Set<String> = _uiState.value.favorites) {
        viewModelScope.launch {
            val snap = buildSnapshot(tracks, favorites)
            _uiState.update { it.copy(snapshot = snap) }
        }
    }

    fun onPermissionUpdated(granted: Boolean) {
        _uiState.update { it.copy(hasStoragePermission = granted) }
        if (granted || customFolders.isNotEmpty()) {
            rescanLibrary()
        }
    }

    fun rescanLibrary() {
        if (_uiState.value.isScanning) return
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true) }
            val scanned = repository.scanAll(customFolders, linkedLyrics)
            val combined = if (scanned.isEmpty() && demoTracksLoaded) {
                SampleGenerator.generate(context)
            } else {
                if (scanned.isNotEmpty()) demoTracksLoaded = false
                scanned
            }
            val snap = buildSnapshot(combined, _uiState.value.favorites)
            _uiState.update {
                it.copy(
                    tracks = combined,
                    snapshot = snap,
                    isScanning = false,
                    customFolderCount = customFolders.size,
                    statusMessage = if (scanned.isNotEmpty()) {
                        "${scanned.size} pistas encontradas"
                    } else null,
                )
            }
            // Batch-enrich top 24 tracks ONCE on IO to avoid 24 full UI recompositions
            launch(Dispatchers.IO) {
                val patches = mutableMapOf<String, Track>()
                combined.take(24).forEach { t ->
                    val enriched = repository.enrichTrackSpecs(t)
                    if (enriched != t) patches[t.id] = enriched
                }
                if (patches.isNotEmpty()) {
                    val patchedTracks = _uiState.value.tracks.map { patches[it.id] ?: it }
                    val updatedSnap = buildSnapshot(patchedTracks, _uiState.value.favorites)
                    _uiState.update { state ->
                        state.copy(
                            tracks = patchedTracks,
                            queue = state.queue.map { patches[it.id] ?: it },
                            snapshot = updatedSnap,
                        )
                    }
                }
            }
        }
    }

    fun loadDemoTracks() {
        viewModelScope.launch(Dispatchers.IO) {
            demoTracksLoaded = true
            val demos = SampleGenerator.generate(context)
            val merged = demos + _uiState.value.tracks.filterNot { t -> t.isDemo }
            val snap = buildSnapshot(merged, _uiState.value.favorites)
            _uiState.update {
                it.copy(
                    tracks = merged,
                    snapshot = snap,
                    statusMessage = "3 pistas de prueba WAV cargadas con letras .lrc",
                )
            }
        }
    }

    fun addSafFolder(treeUri: Uri) {
        try {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(treeUri, flags)
        } catch (_: Exception) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            } catch (_: Exception) {}
        }
        customFolders.add(treeUri.toString())
        prefs.saveCustomFolders(customFolders)
        _uiState.update { it.copy(customFolderCount = customFolders.size, statusMessage = "Carpeta vinculada, escaneando...") }
        rescanLibrary()
    }

    fun importAndPlayUri(uri: Uri) {
        viewModelScope.launch {
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "Archivo de audio"
            val ext = name.substringAfterLast('.', "mp3").uppercase()
            val extLow = ext.lowercase()
            val isLossless = ext in setOf("FLAC", "WAV", "ALAC", "AIFF")
            val mime = context.contentResolver.getType(uri)
            val isVideo = extLow in MusicRepository.VIDEO_EXTENSIONS ||
                (mime?.startsWith("video/") == true)
            val tempTrack = Track(
                id = "ext_${uri.toString().hashCode()}",
                uri = uri,
                title = name.substringBeforeLast('.'),
                artist = if (isVideo) "Video $ext" else "Archivo externo",
                album = if (isVideo) "Videos" else "Reproducción directa",
                mimeType = mime ?: if (isVideo) "video/*" else "audio/*",
                format = if (isVideo && extLow !in MusicRepository.VIDEO_EXTENSIONS) "VIDEO" else ext,
                genre = if (isVideo) "Videos" else "Sin género",
                isLossless = isLossless && !isVideo,
                isVideo = isVideo,
            )
            val enriched = repository.enrichTrackSpecs(tempTrack)
            val updated = listOf(enriched) + _uiState.value.tracks.filterNot { t -> t.id == enriched.id }
            val snap = buildSnapshot(updated, _uiState.value.favorites)
            _uiState.update {
                it.copy(tracks = updated, snapshot = snap)
            }
            playTracks(listOf(enriched), 0)
        }
    }

    fun linkLyricsFile(trackId: String, lrcUri: Uri) {
        try {
            context.contentResolver.takePersistableUriPermission(
                lrcUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        } catch (_: Exception) {}
        linkedLyrics[trackId] = lrcUri.toString()
        prefs.saveLinkedLyrics(linkedLyrics)

        _uiState.update { state ->
            state.copy(
                tracks = state.tracks.map { if (it.id == trackId) it.copy(lrcUri = lrcUri, hasLyrics = true) else it },
                queue = state.queue.map { if (it.id == trackId) it.copy(lrcUri = lrcUri, hasLyrics = true) else it },
                statusMessage = "Letra .lrc vinculada correctamente",
            )
        }
        refreshSnapshotAsync()
        val current = _uiState.value.currentTrack
        if (current != null && current.id == trackId) {
            loadLyricsFor(current)
        }
    }

    private fun loadLyricsFor(track: Track) {
        viewModelScope.launch {
            val lines = repository.loadLyrics(track)
            _uiState.update { it.copy(currentLyrics = lines) }
        }
    }

    private fun enrichAndPatchTrack(track: Track) {
        viewModelScope.launch {
            val enriched = repository.enrichTrackSpecs(track)
            if (enriched != track) {
                _uiState.update { state ->
                    state.copy(
                        tracks = state.tracks.map { if (it.id == enriched.id) enriched else it },
                        queue = state.queue.map { if (it.id == enriched.id) enriched else it },
                    )
                }
            }
        }
    }

    fun getCachedArt(track: Track): Bitmap? = repository.getCachedArt(track)

    suspend fun loadAlbumArt(track: Track): Bitmap? = repository.loadAlbumArt(track)

    fun buildMoodCategories(): List<MoodCategory> = _uiState.value.snapshot.moodCategories

    fun playTracks(tracks: List<Track>, startIndex: Int = 0, shuffle: Boolean = false) {
        if (tracks.isEmpty()) return
        val controller = mediaController ?: return
        val ordered = if (shuffle) tracks.shuffled() else tracks
        val safeIdx = if (shuffle) 0 else startIndex.coerceIn(0, ordered.lastIndex)

        val mediaItems = ordered.map { it.toMediaItem() }
        _playbackProgress.value = PlaybackProgress(positionMs = 0L, durationMs = ordered[safeIdx].durationMs)
        _uiState.update {
            it.copy(
                queue = ordered,
                currentIndex = safeIdx,
                shuffleEnabled = shuffle,
            )
        }
        controller.shuffleModeEnabled = false
        controller.setMediaItems(mediaItems, safeIdx, 0L)
        controller.prepare()
        controller.play()
        loadLyricsFor(ordered[safeIdx])
        enrichAndPatchTrack(ordered[safeIdx])
    }

    fun playQueueIndex(index: Int) {
        val controller = mediaController ?: return
        if (index !in _uiState.value.queue.indices) return
        controller.seekToDefaultPosition(index)
        controller.play()
        _playbackProgress.value = PlaybackProgress(positionMs = 0L, durationMs = _uiState.value.queue[index].durationMs)
        _uiState.update { it.copy(currentIndex = index) }
        loadLyricsFor(_uiState.value.queue[index])
    }

    fun playNext(track: Track) {
        val controller = mediaController
        val state = _uiState.value
        if (state.queue.isEmpty() || controller == null) {
            playTracks(listOf(track), 0)
            return
        }
        val insertIdx = (state.currentIndex + 1).coerceIn(0, state.queue.size)
        val newQueue = state.queue.toMutableList().apply { add(insertIdx, track) }
        controller.addMediaItem(insertIdx, track.toMediaItem())
        _uiState.update { it.copy(queue = newQueue, statusMessage = "Se reproducirá a continuación") }
    }

    fun addToQueue(track: Track) {
        val controller = mediaController
        val state = _uiState.value
        if (state.queue.isEmpty() || controller == null) {
            playTracks(listOf(track), 0)
            return
        }
        val newQueue = state.queue + track
        controller.addMediaItem(track.toMediaItem())
        _uiState.update { it.copy(queue = newQueue, statusMessage = "Añadida a la cola") }
    }

    fun removeFromQueue(index: Int) {
        val controller = mediaController ?: return
        val q = _uiState.value.queue
        if (index !in q.indices || q.size <= 1) return
        controller.removeMediaItem(index)
        val updated = q.toMutableList().apply { removeAt(index) }
        val newIdx = controller.currentMediaItemIndex.coerceIn(0, updated.lastIndex)
        _uiState.update { it.copy(queue = updated, currentIndex = newIdx) }
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.mediaItemCount == 0) {
            val all = _uiState.value.tracks
            if (all.isNotEmpty()) playTracks(all, 0)
            return
        }
        if (controller.isPlaying) controller.pause() else controller.play()
    }

    fun seekTo(ms: Long) {
        val controller = mediaController ?: return
        val clamped = ms.coerceAtLeast(0L)
        controller.seekTo(clamped)
        _playbackProgress.update { it.copy(positionMs = clamped) }
    }

    fun skipNext() {
        val controller = mediaController ?: return
        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
        } else if (_uiState.value.queue.isNotEmpty()) {
            controller.seekToDefaultPosition(0)
        }
        controller.play()
    }

    fun skipPrevious() {
        val controller = mediaController ?: return
        if (controller.currentPosition > 3500L) {
            controller.seekTo(0L)
        } else if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
        } else {
            controller.seekTo(0L)
        }
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        val next = !controller.shuffleModeEnabled
        controller.shuffleModeEnabled = next
        _uiState.update { it.copy(shuffleEnabled = next) }
    }

    fun cycleRepeatMode() {
        val controller = mediaController ?: return
        val next = when (_uiState.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        controller.repeatMode = when (next) {
            RepeatMode.OFF -> Player.REPEAT_MODE_OFF
            RepeatMode.ALL -> Player.REPEAT_MODE_ALL
            RepeatMode.ONE -> Player.REPEAT_MODE_ONE
        }
        _uiState.update { it.copy(repeatMode = next) }
    }

    fun toggleFavorite(trackId: String) {
        val next = _uiState.value.favorites.toMutableSet()
        val added = if (trackId in next) {
            next.remove(trackId)
            false
        } else {
            next.add(trackId)
            true
        }
        prefs.saveFavorites(next)
        _uiState.update {
            it.copy(
                favorites = next,
                statusMessage = if (added) "Guardada en favoritas" else "Quitada de favoritas",
            )
        }
        refreshSnapshotAsync(favorites = next)
    }

    fun createPlaylist(name: String, initialTrackId: String? = null) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val newPlaylist = Playlist(
            id = "pl_${System.currentTimeMillis()}",
            name = clean,
            trackIds = if (initialTrackId != null) listOf(initialTrackId) else emptyList(),
        )
        val updated = listOf(newPlaylist) + _uiState.value.playlists
        prefs.savePlaylists(updated)
        _uiState.update { it.copy(playlists = updated, statusMessage = "Playlist \"$clean\" creada") }
    }

    fun deletePlaylist(playlistId: String) {
        val updated = _uiState.value.playlists.filterNot { it.id == playlistId }
        prefs.savePlaylists(updated)
        _uiState.update {
            it.copy(
                playlists = updated,
                detailDestination = if (it.detailDestination?.id == playlistId) null else it.detailDestination,
                statusMessage = "Playlist eliminada",
            )
        }
    }

    fun addTrackToPlaylist(playlistId: String, trackId: String) {
        val updated = _uiState.value.playlists.map { pl ->
            if (pl.id == playlistId && trackId !in pl.trackIds) {
                pl.copy(trackIds = pl.trackIds + trackId)
            } else pl
        }
        prefs.savePlaylists(updated)
        val plName = updated.firstOrNull { it.id == playlistId }?.name ?: "playlist"
        _uiState.update { it.copy(playlists = updated, statusMessage = "Añadida a \"$plName\"") }
    }

    fun removeTrackFromPlaylist(playlistId: String, trackId: String) {
        val updated = _uiState.value.playlists.map { pl ->
            if (pl.id == playlistId) pl.copy(trackIds = pl.trackIds - trackId) else pl
        }
        prefs.savePlaylists(updated)
        _uiState.update { it.copy(playlists = updated, statusMessage = "Quitada de la playlist") }
    }

    sealed class DeleteOutcome {
        data object Deleted : DeleteOutcome()
        data class NeedsSystemConfirmation(val intentSender: IntentSender) : DeleteOutcome()
        data class Failed(val message: String) : DeleteOutcome()
    }

    fun requestDeleteTrack(track: Track): DeleteOutcome {
        val uri = track.uri
        val cr = context.contentResolver

        // Local demo files or direct file:// URIs
        if (track.isDemo || uri.scheme == "file") {
            return try {
                val path = uri.path
                val deleted = if (!path.isNullOrBlank()) {
                    val f = File(path)
                    val ok = !f.exists() || f.delete()
                    if (track.isDemo) {
                        val lrc = File(f.parentFile, "${f.nameWithoutExtension}.lrc")
                        if (lrc.exists()) lrc.delete()
                    }
                    ok
                } else false
                if (deleted) {
                    onTrackDeleted(track.id)
                    DeleteOutcome.Deleted
                } else {
                    DeleteOutcome.Failed("No se pudo eliminar el archivo")
                }
            } catch (_: Exception) {
                DeleteOutcome.Failed("Error al eliminar el archivo")
            }
        }

        // MediaStore content://media/... tracks
        if (uri.authority == MediaStore.AUTHORITY || uri.toString().startsWith("content://media/")) {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                try {
                    val pi = MediaStore.createDeleteRequest(cr, listOf(uri))
                    DeleteOutcome.NeedsSystemConfirmation(pi.intentSender)
                } catch (_: Exception) {
                    DeleteOutcome.Failed("No se pudo solicitar permiso para eliminar esta pista")
                }
            } else {
                try {
                    val rows = cr.delete(uri, null, null)
                    if (rows > 0) {
                        onTrackDeleted(track.id)
                        DeleteOutcome.Deleted
                    } else {
                        DeleteOutcome.Failed("No se pudo eliminar la canción")
                    }
                } catch (e: SecurityException) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && e is RecoverableSecurityException) {
                        DeleteOutcome.NeedsSystemConfirmation(e.userAction.actionIntent.intentSender)
                    } else {
                        DeleteOutcome.Failed("Sin permiso para eliminar este archivo")
                    }
                } catch (_: Exception) {
                    DeleteOutcome.Failed("Error al eliminar el archivo")
                }
            }
        }

        // SAF document URI
        return try {
            val ok = DocumentsContract.deleteDocument(cr, uri) ||
                (DocumentFile.fromSingleUri(context, uri)?.delete() == true)
            if (ok) {
                onTrackDeleted(track.id)
                DeleteOutcome.Deleted
            } else {
                DeleteOutcome.Failed("La carpeta no permite eliminar archivos; vuelve a agregarla con permisos de escritura")
            }
        } catch (_: Exception) {
            DeleteOutcome.Failed("No se pudo eliminar este archivo externo")
        }
    }

    fun onTrackDeleted(trackId: String) {
        val state = _uiState.value
        val controller = mediaController

        // Clean playback queue safely
        val qIdx = state.queue.indexOfFirst { it.id == trackId }
        val newQueue = state.queue.filterNot { it.id == trackId }
        var newCurrentIdx = state.currentIndex
        var newPlaying = state.isPlaying
        var newPos = _playbackProgress.value.positionMs
        var newDur = _playbackProgress.value.durationMs
        var newShowNowPlaying = state.showNowPlaying
        var newLyrics = state.currentLyrics

        if (qIdx >= 0 && controller != null) {
            if (newQueue.isEmpty()) {
                controller.stop()
                controller.clearMediaItems()
                newCurrentIdx = -1
                newPlaying = false
                newPos = 0L
                newDur = 0L
                newShowNowPlaying = false
                newLyrics = emptyList()
            } else {
                controller.removeMediaItem(qIdx)
                newCurrentIdx = controller.currentMediaItemIndex.coerceIn(0, newQueue.lastIndex)
                newDur = newQueue.getOrNull(newCurrentIdx)?.durationMs ?: 0L
                if (qIdx == state.currentIndex) {
                    newPos = 0L
                    newQueue.getOrNull(newCurrentIdx)?.let { loadLyricsFor(it) }
                }
            }
        }
        _playbackProgress.value = PlaybackProgress(positionMs = newPos, durationMs = newDur)

        // Remove from favorites, playlists, linked lyrics
        val nextFavs = state.favorites - trackId
        prefs.saveFavorites(nextFavs)

        val nextPlaylists = state.playlists.map { pl ->
            if (trackId in pl.trackIds) pl.copy(trackIds = pl.trackIds - trackId) else pl
        }
        prefs.savePlaylists(nextPlaylists)

        if (linkedLyrics.remove(trackId) != null) {
            prefs.saveLinkedLyrics(linkedLyrics)
        }

        val nextTracks = state.tracks.filterNot { t -> t.id == trackId }
        _uiState.update {
            it.copy(
                tracks = nextTracks,
                queue = newQueue,
                currentIndex = newCurrentIdx,
                isPlaying = newPlaying,
                showNowPlaying = newShowNowPlaying,
                currentLyrics = newLyrics,
                favorites = nextFavs,
                playlists = nextPlaylists,
                statusMessage = "Canción eliminada",
            )
        }
        refreshSnapshotAsync(tracks = nextTracks, favorites = nextFavs)
    }

    fun showMessage(message: String) {
        _uiState.update { it.copy(statusMessage = message) }
    }

    fun setSelectedTab(tab: OndaTab) {
        _uiState.update { it.copy(selectedTab = tab, detailDestination = null) }
    }

    fun openDetail(destination: DetailDestination) {
        _uiState.update { it.copy(detailDestination = destination) }
    }

    fun closeDetail() {
        _uiState.update { it.copy(detailDestination = null) }
    }

    fun openNowPlaying(initialTab: Int = 0) {
        if (_uiState.value.currentTrack == null) return
        _uiState.update { it.copy(showNowPlaying = true, nowPlayingInitialTab = initialTab) }
    }

    fun closeNowPlaying() {
        _uiState.update { it.copy(showNowPlaying = false) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.saveThemeMode(mode)
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun cycleThemeMode() {
        val next = when (_uiState.value.themeMode) {
            ThemeMode.SYSTEM -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.DARK
            ThemeMode.DARK -> ThemeMode.SYSTEM
        }
        setThemeMode(next)
        _uiState.update { it.copy(statusMessage = "Tema: ${next.label}") }
    }

    fun setLanguage(language: AppLanguage) {
        prefs.saveLanguage(language)
        _uiState.update { it.copy(language = language, statusMessage = language.nativeName) }
    }

    fun exportBackup(destUri: Uri) {
        if (_uiState.value.isBackingUp) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBackingUp = true, backupProgressText = null) }
            val s = _uiState.value
            val ok = backupManager.exportBackupJson(
                destUri = destUri,
                themeMode = s.themeMode,
                language = s.language,
                favorites = s.favorites,
                playlists = s.playlists,
                eqState = s.eqState,
                linkedLyrics = linkedLyrics,
                tracks = s.tracks,
            )
            val now = System.currentTimeMillis()
            if (ok) prefs.saveLastBackupMs(now)
            _uiState.update {
                it.copy(
                    isBackingUp = false,
                    lastBackupMs = if (ok) now else it.lastBackupMs,
                    statusMessage = if (ok) "Respaldo guardado" else "No se pudo guardar el respaldo",
                )
            }
        }
    }

    fun importBackup(srcUri: Uri) {
        if (_uiState.value.isBackingUp) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBackingUp = true) }
            val payload = backupManager.importBackupJson(srcUri)
            if (payload == null) {
                _uiState.update { it.copy(isBackingUp = false, statusMessage = "Archivo de respaldo no válido") }
                return@launch
            }
            prefs.saveThemeMode(payload.themeMode)
            prefs.saveLanguage(payload.language)
            prefs.saveFavorites(payload.favorites)
            prefs.savePlaylists(payload.playlists)
            linkedLyrics = payload.linkedLyrics.toMutableMap()
            prefs.saveLinkedLyrics(linkedLyrics)
            EqualizerBridge.initFromPrefs(
                enabled = payload.eqEnabled,
                preset = payload.eqPreset,
                savedLevelsMb = payload.eqLevelsMb,
                bassStrength = payload.bassBoost,
                virtStrength = payload.virtualizer,
            )
            persistEq()

            val snap = buildSnapshot(_uiState.value.tracks, payload.favorites)
            _uiState.update {
                it.copy(
                    isBackingUp = false,
                    themeMode = payload.themeMode,
                    language = payload.language,
                    favorites = payload.favorites,
                    playlists = payload.playlists,
                    snapshot = snap,
                    statusMessage = "Respaldo restaurado (${payload.playlists.size} playlists)",
                )
            }
        }
    }

    fun copyLibraryToCloudFolder(destTreeUri: Uri) {
        val tracks = _uiState.value.tracks
        if (tracks.isEmpty()) {
            showMessage("No hay archivos para respaldar")
            return
        }
        if (_uiState.value.isBackingUp) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBackingUp = true, backupProgressText = "0 / ${tracks.size}") }
            val result = backupManager.copyTracksToFolder(tracks, destTreeUri) { done, total ->
                _uiState.update { it.copy(backupProgressText = "$done / $total") }
            }
            val now = System.currentTimeMillis()
            if (result.copiedCount > 0 || result.skippedCount > 0) {
                prefs.saveLastBackupMs(now)
            }
            val msg = buildString {
                append("${result.copiedCount} copiados")
                if (result.skippedCount > 0) append(" · ${result.skippedCount} ya existían")
                if (result.failedCount > 0) append(" · ${result.failedCount} error")
            }
            _uiState.update {
                it.copy(
                    isBackingUp = false,
                    backupProgressText = null,
                    lastBackupMs = if (result.copiedCount > 0 || result.skippedCount > 0) now else it.lastBackupMs,
                    statusMessage = msg,
                )
            }
        }
    }

    fun shareTrackToCloud(track: Track) {
        try {
            CloudBackupManager.shareTrack(context, track)
        } catch (_: Exception) {
            showMessage("No se pudo abrir el menú para compartir")
        }
    }

    fun setEqEnabled(enabled: Boolean) {
        EqualizerBridge.setEnabled(enabled)
        persistEq()
    }

    fun applyEqPreset(preset: EqPreset) {
        EqualizerBridge.applyPreset(preset)
        persistEq()
    }

    fun setEqBand(index: Int, levelMb: Int) {
        EqualizerBridge.setBandLevel(index, levelMb)
        persistEq()
    }

    fun setBassBoost(strength: Int) {
        EqualizerBridge.setBassBoost(strength)
        persistEq()
    }

    fun setVirtualizer(strength: Int) {
        EqualizerBridge.setVirtualizer(strength)
        persistEq()
    }

    private fun persistEq() {
        val eq = EqualizerBridge.state.value
        prefs.saveEq(
            enabled = eq.enabled,
            preset = eq.preset,
            levelsMb = eq.bands.map { it.levelMb },
            bassBoost = eq.bassBoostStrength,
            virtualizer = eq.virtualizerStrength,
        )
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun Track.toMediaItem(): MediaItem {
        val meta = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .build()
        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(uri)
            .setMediaMetadata(meta)
            .build()
    }

    override fun onCleared() {
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onCleared()
    }
}
