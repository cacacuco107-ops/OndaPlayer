package com.onda.player

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.onda.player.data.DetailType
import com.onda.player.data.Track
import com.onda.player.ui.OndaTab
import com.onda.player.ui.OndaViewModel
import com.onda.player.ui.components.AddToPlaylistDialog
import com.onda.player.ui.components.ConfirmDeleteTrackDialog
import com.onda.player.ui.components.CreatePlaylistDialog
import com.onda.player.ui.components.OndaBottomDock
import com.onda.player.ui.components.OndaTopBar
import com.onda.player.ui.components.TrackOptionsSheet
import com.onda.player.ui.components.TrackSpecsDialog
import com.onda.player.ui.screens.DetailScreen
import com.onda.player.ui.screens.EqualizerScreen
import com.onda.player.ui.screens.LibraryScreen
import com.onda.player.ui.screens.NowPlayingScreen
import com.onda.player.ui.screens.SearchScreen
import com.onda.player.ui.screens.SettingsScreen
import com.onda.player.ui.theme.OndaTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val viewModel: OndaViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val initialPerm = hasAudioPermission()
        viewModel.onPermissionUpdated(initialPerm)
        handleIncomingAudioIntent(intent)

        setContent {
            OndaApp(viewModel = viewModel)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingAudioIntent(intent)
    }

    private fun handleIncomingAudioIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.let { uri -> viewModel.importAndPlayUri(uri) }
        }
    }

    private fun hasAudioPermission(): Boolean {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED
    }
}

@Composable
private fun OndaApp(viewModel: OndaViewModel) {
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var optionsTrack by remember { mutableStateOf<Track?>(null) }
    var playlistDialogTrack by remember { mutableStateOf<Track?>(null) }
    var specsDialogTrack by remember { mutableStateOf<Track?>(null) }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var pendingLrcTrackId by remember { mutableStateOf<String?>(null) }
    var confirmDeleteTrack by remember { mutableStateOf<Track?>(null) }
    var pendingDeleteTrack by remember { mutableStateOf<Track?>(null) }

    val deleteSenderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val track = pendingDeleteTrack
        pendingDeleteTrack = null
        if (result.resultCode == Activity.RESULT_OK && track != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                viewModel.onTrackDeleted(track.id)
            } else {
                when (val retry = viewModel.requestDeleteTrack(track)) {
                    is OndaViewModel.DeleteOutcome.Failed -> viewModel.showMessage(retry.message)
                    else -> Unit
                }
            }
        }
    }

    val executeDelete: (Track) -> Unit = { track ->
        when (val outcome = viewModel.requestDeleteTrack(track)) {
            is OndaViewModel.DeleteOutcome.Deleted -> Unit
            is OndaViewModel.DeleteOutcome.NeedsSystemConfirmation -> {
                pendingDeleteTrack = track
                deleteSenderLauncher.launch(
                    IntentSenderRequest.Builder(outcome.intentSender).build()
                )
            }
            is OndaViewModel.DeleteOutcome.Failed -> viewModel.showMessage(outcome.message)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val audioPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        viewModel.onPermissionUpdated(grants[audioPerm] == true)
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) viewModel.addSafFolder(uri)
    }

    val cloudCopyFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) viewModel.copyLibraryToCloudFolder(uri)
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) viewModel.exportBackup(uri)
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importBackup(uri)
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importAndPlayUri(uri)
    }

    val lrcPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val targetId = pendingLrcTrackId
        if (uri != null && targetId != null) {
            viewModel.linkLyricsFile(targetId, uri)
        }
        pendingLrcTrackId = null
    }

    val requestAudioPermissions: () -> Unit = {
        val perms = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.READ_MEDIA_AUDIO)
                add(Manifest.permission.READ_MEDIA_VIDEO)
                add(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }
        permissionLauncher.launch(perms.toTypedArray())
    }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatusMessage()
    }

    BackHandler(enabled = state.showNowPlaying || state.detailDestination != null) {
        if (state.showNowPlaying) {
            viewModel.closeNowPlaying()
        } else {
            viewModel.closeDetail()
        }
    }

    OndaTheme(
        themeMode = state.themeMode,
        language = state.language,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.surface,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    OndaTopBar(
                        eqPreset = state.eqState.preset,
                        eqEnabled = state.eqState.enabled,
                        themeMode = state.themeMode,
                        isScanning = state.isScanning,
                        onEqChipClick = { viewModel.setSelectedTab(OndaTab.EQUALIZER) },
                        onThemeToggle = { viewModel.cycleThemeMode() },
                        onScanClick = {
                            if (state.hasStoragePermission) {
                                viewModel.rescanLibrary()
                            } else {
                                requestAudioPermissions()
                            }
                        },
                    )
                },
                bottomBar = {
                    OndaBottomDock(
                        currentTrack = state.currentTrack,
                        isPlaying = state.isPlaying,
                        progressFlow = viewModel.playbackProgress,
                        selectedTab = state.selectedTab,
                        loadArt = viewModel::loadAlbumArt,
                        getCachedArt = viewModel::getCachedArt,
                        onTabSelected = viewModel::setSelectedTab,
                        onMiniPlayerClick = { viewModel.openNowPlaying(0) },
                        onLyricsClick = { viewModel.openNowPlaying(1) },
                        onPlayPauseClick = viewModel::togglePlayPause,
                    )
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    val detail = state.detailDestination
                    if (detail != null) {
                        val moods = state.moodCategories
                        val detailTracks = remember(detail, state.tracks, state.playlists, state.favorites, moods) {
                            when (detail.type) {
                                DetailType.ALBUM -> state.albums.firstOrNull { it.key == detail.id }?.tracks.orEmpty()
                                DetailType.PLAYLIST -> {
                                    val ids = state.playlists.firstOrNull { it.id == detail.id }?.trackIds.orEmpty()
                                    val map = state.tracks.associateBy { it.id }
                                    ids.mapNotNull { map[it] }
                                }
                                DetailType.FOLDER -> state.folders.firstOrNull { it.path == detail.id }?.tracks.orEmpty()
                                DetailType.GENRE -> state.genres.firstOrNull { it.name == detail.id }?.tracks.orEmpty()
                                DetailType.MOOD -> moods.firstOrNull { it.id == detail.id }?.tracks.orEmpty()
                            }
                        }
                        DetailScreen(
                            destination = detail,
                            tracks = detailTracks,
                            currentTrackId = state.currentTrack?.id,
                            loadArt = viewModel::loadAlbumArt,
                            onBack = viewModel::closeDetail,
                            onPlayTracks = viewModel::playTracks,
                            onTrackOptions = { optionsTrack = it },
                            onDeletePlaylist = if (detail.type == DetailType.PLAYLIST) {
                                { id -> viewModel.deletePlaylist(id) }
                            } else null,
                        )
                    } else {
                        when (state.selectedTab) {
                            OndaTab.LIBRARY -> LibraryScreen(
                                state = state,
                                loadArt = viewModel::loadAlbumArt,
                                getCachedArt = viewModel::getCachedArt,
                                onPlayTracks = viewModel::playTracks,
                                onOpenDetail = viewModel::openDetail,
                                onTrackOptions = { optionsTrack = it },
                                onCreatePlaylistClick = { showCreatePlaylist = true },
                                onRequestPermission = requestAudioPermissions,
                                onAddFolderClick = { folderPickerLauncher.launch(null) },
                                onPickFilesClick = { filePickerLauncher.launch(arrayOf("audio/*", "video/mp4")) },
                                onLoadDemoClick = viewModel::loadDemoTracks,
                            )
                            OndaTab.SEARCH -> SearchScreen(
                                state = state,
                                moodCategories = state.moodCategories,
                                onQueryChange = viewModel::setSearchQuery,
                                onPlayTracks = viewModel::playTracks,
                                onOpenDetail = viewModel::openDetail,
                                onTrackOptions = { optionsTrack = it },
                                onAddFolderClick = { folderPickerLauncher.launch(null) },
                            )
                            OndaTab.EQUALIZER -> EqualizerScreen(
                                eqState = state.eqState,
                                onToggleEnabled = viewModel::setEqEnabled,
                                onSelectPreset = viewModel::applyEqPreset,
                                onBandLevelChange = viewModel::setEqBand,
                                onBassBoostChange = viewModel::setBassBoost,
                                onVirtualizerChange = viewModel::setVirtualizer,
                            )
                            OndaTab.SETTINGS -> SettingsScreen(
                                state = state,
                                onLanguageSelect = viewModel::setLanguage,
                                onThemeModeSelect = viewModel::setThemeMode,
                                onExportBackupClick = {
                                    val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
                                    exportBackupLauncher.launch("onda_backup_$stamp.json")
                                },
                                onImportBackupClick = {
                                    importBackupLauncher.launch(arrayOf("application/json", "*/*"))
                                },
                                onCopyLibraryToCloudClick = {
                                    cloudCopyFolderLauncher.launch(null)
                                },
                                onAddFolderClick = { folderPickerLauncher.launch(null) },
                                onPickMediaClick = { filePickerLauncher.launch(arrayOf("audio/*", "video/mp4")) },
                                onRescanClick = viewModel::rescanLibrary,
                            )
                        }
                    }
                }
            }

            // Full Now Playing / MP4 Video Overlay
            AnimatedVisibility(
                visible = state.showNowPlaying && state.currentTrack != null,
                enter = slideInVertically(animationSpec = tween(180)) { it },
                exit = slideOutVertically(animationSpec = tween(140)) { it },
            ) {
                NowPlayingScreen(
                    state = state,
                    progressFlow = viewModel.playbackProgress,
                    player = viewModel.activePlayer,
                    initialTab = state.nowPlayingInitialTab,
                    loadArt = viewModel::loadAlbumArt,
                    getCachedArt = viewModel::getCachedArt,
                    onDismiss = viewModel::closeNowPlaying,
                    onPlayPause = viewModel::togglePlayPause,
                    onNext = viewModel::skipNext,
                    onPrevious = viewModel::skipPrevious,
                    onSeek = viewModel::seekTo,
                    onToggleShuffle = viewModel::toggleShuffle,
                    onCycleRepeat = viewModel::cycleRepeatMode,
                    onToggleFavorite = viewModel::toggleFavorite,
                    onOpenEq = { viewModel.setSelectedTab(OndaTab.EQUALIZER) },
                    onAddToPlaylist = { playlistDialogTrack = it },
                    onLinkLyrics = { t ->
                        pendingLrcTrackId = t.id
                        lrcPickerLauncher.launch(arrayOf("*/*"))
                    },
                    onShareToCloud = viewModel::shareTrackToCloud,
                    onShowSpecs = { specsDialogTrack = it },
                    onPlayQueueIndex = viewModel::playQueueIndex,
                    onRemoveFromQueue = viewModel::removeFromQueue,
                )
            }

            // Option Sheet & Dialogs
            optionsTrack?.let { track ->
                val currentPlaylistId = state.detailDestination
                    ?.takeIf { it.type == DetailType.PLAYLIST }
                    ?.id
                TrackOptionsSheet(
                    track = track,
                    isFavorite = track.id in state.favorites,
                    onDismiss = { optionsTrack = null },
                    onPlayNext = { viewModel.playNext(track) },
                    onAddToQueue = { viewModel.addToQueue(track) },
                    onAddToPlaylist = { playlistDialogTrack = track },
                    onToggleFavorite = { viewModel.toggleFavorite(track.id) },
                    onLinkLyrics = {
                        pendingLrcTrackId = track.id
                        lrcPickerLauncher.launch(arrayOf("*/*"))
                    },
                    onShareToCloud = { viewModel.shareTrackToCloud(track) },
                    onShowDetails = { specsDialogTrack = track },
                    onRemoveFromPlaylist = currentPlaylistId?.let { plId ->
                        { viewModel.removeTrackFromPlaylist(plId, track.id) }
                    },
                    onDeleteTrack = {
                        val isMediaStoreR = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                            (track.uri.authority == MediaStore.AUTHORITY ||
                                track.uri.toString().startsWith("content://media/"))
                        if (isMediaStoreR) {
                            executeDelete(track)
                        } else {
                            confirmDeleteTrack = track
                        }
                    },
                )
            }

            confirmDeleteTrack?.let { track ->
                ConfirmDeleteTrackDialog(
                    track = track,
                    onDismiss = { confirmDeleteTrack = null },
                    onConfirm = {
                        confirmDeleteTrack = null
                        executeDelete(track)
                    },
                )
            }

            playlistDialogTrack?.let { track ->
                AddToPlaylistDialog(
                    playlists = state.playlists,
                    track = track,
                    onDismiss = { playlistDialogTrack = null },
                    onSelectPlaylist = { plId ->
                        viewModel.addTrackToPlaylist(plId, track.id)
                        playlistDialogTrack = null
                    },
                    onCreateNew = {
                        showCreatePlaylist = true
                    },
                )
            }

            if (showCreatePlaylist) {
                CreatePlaylistDialog(
                    onDismiss = { showCreatePlaylist = false },
                    onCreate = { name ->
                        viewModel.createPlaylist(name, playlistDialogTrack?.id)
                        showCreatePlaylist = false
                        playlistDialogTrack = null
                    },
                )
            }

            specsDialogTrack?.let { track ->
                TrackSpecsDialog(
                    track = track,
                    onDismiss = { specsDialogTrack = null },
                )
            }
        }
    }
}
