package com.muzrc.vplayermy.ui.screens.folders

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muzrc.vplayermy.R
import com.muzrc.vplayermy.core.media.DeleteVideoResult
import com.muzrc.vplayermy.core.media.FormatUtils
import com.muzrc.vplayermy.core.media.MediaPermissionHelper
import com.muzrc.vplayermy.core.media.MediaStoreScanner
import com.muzrc.vplayermy.data.model.FolderSortOption
import com.muzrc.vplayermy.data.model.MediaPermissionState
import com.muzrc.vplayermy.data.model.VideoFolder
import com.muzrc.vplayermy.data.model.VideoItem
import com.muzrc.vplayermy.ui.components.ConfirmDeleteDialog
import com.muzrc.vplayermy.ui.components.PartialPermissionBanner
import com.muzrc.vplayermy.ui.components.PermissionDeniedCard
import com.muzrc.vplayermy.ui.components.VideoInfoDialog
import com.muzrc.vplayermy.ui.components.VideoListCard
import com.muzrc.vplayermy.ui.components.VideoThumbnail
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoldersScreen(
    viewModel: FoldersViewModel,
    onFolderClick: (VideoFolder) -> Unit,
    onPlayVideo: (uri: String, title: String, folderId: String) -> Unit,
    onSettingsClick: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val permissionState by viewModel.permissionState.collectAsState()
    val folders by viewModel.sortedFolders.collectAsState()
    val continueWatching by viewModel.continueWatching.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()
    val isGridView by viewModel.isGridView.collectAsState()
    val isSearchActive by viewModel.isSearchActive.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val sortOption by viewModel.folderSortOption.collectAsState()
    val scanError by viewModel.scanError.collectAsState()

    var showSortMenu by remember { mutableStateOf(false) }
    var infoVideo by remember { mutableStateOf<VideoItem?>(null) }
    var confirmDeleteVideo by remember { mutableStateOf<VideoItem?>(null) }
    var pendingDeleteUri by remember { mutableStateOf<String?>(null) }

    val msgDeleted = stringResource(R.string.msg_video_deleted)
    val msgShareError = stringResource(R.string.msg_share_error)
    val msgSafError = stringResource(R.string.msg_saf_open_error)
    val shareChooserTitle = stringResource(R.string.share_chooser_title)
    val msgUndo = stringResource(R.string.msg_undo)

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissionAndScan()
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val title = uri.lastPathSegment?.substringAfterLast('/') ?: "Video"
            onPlayVideo(uri.toString(), title, "external_saf")
        }
    }

    val deleteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val uri = pendingDeleteUri
        pendingDeleteUri = null
        if (result.resultCode == Activity.RESULT_OK && uri != null) {
            viewModel.onVideoDeleted(uri)
            scope.launch { snackbarHostState.showSnackbar(msgDeleted) }
        }
    }

    LaunchedEffect(scanError) {
        val err = scanError
        if (!err.isNullOrBlank()) {
            snackbarHostState.showSnackbar(context.getString(R.string.msg_scan_error, err))
            viewModel.clearScanError()
        }
    }

    fun requestDelete(video: VideoItem) {
        when (val result = MediaStoreScanner.deleteVideo(context, video.uri)) {
            is DeleteVideoResult.Deleted -> {
                viewModel.onVideoDeleted(video.uri)
                scope.launch { snackbarHostState.showSnackbar(msgDeleted) }
            }
            is DeleteVideoResult.NeedsConfirmation -> {
                pendingDeleteUri = video.uri
                deleteLauncher.launch(IntentSenderRequest.Builder(result.intentSender).build())
            }
            is DeleteVideoResult.Failed -> {
                scope.launch {
                    snackbarHostState.showSnackbar(
                        context.getString(R.string.msg_video_delete_failed, result.reason)
                    )
                }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (isSearchActive) {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = { viewModel.setSearchActive(false) }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.action_back)
                            )
                        }
                    },
                    title = {
                        TextField(
                            value = searchQuery,
                            onValueChange = viewModel::updateSearchQuery,
                            placeholder = { Text(stringResource(R.string.search_all_hint)) },
                            singleLine = true,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    actions = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.action_clear)
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            } else {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.app_name),
                            fontWeight = FontWeight.Bold
                        )
                    },
                    actions = {
                        IconButton(onClick = { viewModel.setSearchActive(true) }) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = stringResource(R.string.action_search)
                            )
                        }
                        Box {
                            IconButton(onClick = { showSortMenu = true }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Sort,
                                    contentDescription = stringResource(R.string.action_sort)
                                )
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.sort_name_asc)) },
                                    onClick = {
                                        showSortMenu = false
                                        viewModel.setFolderSort(FolderSortOption.NAME_ASC)
                                    },
                                    trailingIcon = if (sortOption == FolderSortOption.NAME_ASC) {
                                        { Text("•", color = MaterialTheme.colorScheme.primary) }
                                    } else null
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.sort_date_desc)) },
                                    onClick = {
                                        showSortMenu = false
                                        viewModel.setFolderSort(FolderSortOption.DATE_DESC)
                                    },
                                    trailingIcon = if (sortOption == FolderSortOption.DATE_DESC) {
                                        { Text("•", color = MaterialTheme.colorScheme.primary) }
                                    } else null
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.sort_size_desc)) },
                                    onClick = {
                                        showSortMenu = false
                                        viewModel.setFolderSort(FolderSortOption.SIZE_DESC)
                                    },
                                    trailingIcon = if (sortOption == FolderSortOption.SIZE_DESC) {
                                        { Text("•", color = MaterialTheme.colorScheme.primary) }
                                    } else null
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.sort_count_desc)) },
                                    onClick = {
                                        showSortMenu = false
                                        viewModel.setFolderSort(FolderSortOption.COUNT_DESC)
                                    },
                                    trailingIcon = if (sortOption == FolderSortOption.COUNT_DESC) {
                                        { Text("•", color = MaterialTheme.colorScheme.primary) }
                                    } else null
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(
                                                if (isGridView) R.string.action_view_list else R.string.action_view_grid
                                            )
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            if (isGridView) Icons.Rounded.ViewList else Icons.Rounded.GridView,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        showSortMenu = false
                                        viewModel.toggleGridView()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_refresh)) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                                    },
                                    onClick = {
                                        showSortMenu = false
                                        viewModel.refreshLibrary()
                                    }
                                )
                            }
                        }
                        IconButton(onClick = onSettingsClick) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = stringResource(R.string.nav_settings)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            }
        },
        floatingActionButton = {
            if (!isSearchActive && permissionState != MediaPermissionState.DENIED) {
                ExtendedFloatingActionButton(
                    onClick = {
                        runCatching { openDocumentLauncher.launch(arrayOf("video/*")) }
                            .onFailure {
                                scope.launch { snackbarHostState.showSnackbar(msgSafError) }
                            }
                    },
                    icon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null) },
                    text = { Text(stringResource(R.string.action_open_file)) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (isSearchActive) {
                if (searchQuery.isNotBlank() && searchResults.isEmpty()) {
                    EmptyStateBlock(
                        title = stringResource(R.string.search_empty_title),
                        subtitle = stringResource(R.string.search_empty_subtitle)
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(searchResults, key = { it.uri }) { video ->
                            VideoListCard(
                                video = video,
                                showFolderName = true,
                                onClick = { onPlayVideo(video.uri, video.title, video.folderId) },
                                onShowInfo = { infoVideo = video },
                                onToggleWatched = { viewModel.toggleWatched(video) },
                                onShare = {
                                    val ok = MediaStoreScanner.shareVideo(
                                        context, video.uri, video.mimeType, shareChooserTitle
                                    )
                                    if (!ok) scope.launch { snackbarHostState.showSnackbar(msgShareError) }
                                },
                                onDelete = {
                                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                                        requestDelete(video)
                                    } else {
                                        confirmDeleteVideo = video
                                    }
                                }
                            )
                        }
                    }
                }
            } else if (permissionState == MediaPermissionState.DENIED) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    PermissionDeniedCard(
                        onGrantClick = {
                            permissionLauncher.launch(MediaPermissionHelper.getRequiredPermissions())
                        },
                        onOpenSettingsClick = {
                            MediaPermissionHelper.openAppSettings(context)
                        },
                        onOpenFileClick = {
                            runCatching { openDocumentLauncher.launch(arrayOf("video/*")) }
                                .onFailure {
                                    scope.launch { snackbarHostState.showSnackbar(msgSafError) }
                                }
                        }
                    )
                }
            } else {
                PullToRefreshBox(
                    isRefreshing = isScanning,
                    onRefresh = { viewModel.refreshLibrary() },
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (!isGridView) {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 8.dp,
                                bottom = 92.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (permissionState == MediaPermissionState.PARTIAL) {
                                item(key = "partial_banner") {
                                    PartialPermissionBanner(
                                        onAllowAllClick = {
                                            permissionLauncher.launch(
                                                MediaPermissionHelper.getRequiredPermissions()
                                            )
                                        }
                                    )
                                }
                            }
                            continueWatching?.let { resumeVideo ->
                                item(key = "continue_card") {
                                    ContinueWatchingCard(
                                        video = resumeVideo,
                                        onClick = {
                                            onPlayVideo(
                                                resumeVideo.uri,
                                                resumeVideo.title,
                                                resumeVideo.folderId
                                            )
                                        }
                                    )
                                }
                            }
                            if (folders.isEmpty() && !isScanning) {
                                item(key = "empty_folders") {
                                    EmptyStateBlock(
                                        title = stringResource(R.string.folder_empty_title),
                                        subtitle = stringResource(R.string.folder_empty_subtitle)
                                    )
                                }
                            } else {
                                items(folders, key = { it.id }) { folder ->
                                    FolderListRow(
                                        folder = folder,
                                        onClick = { onFolderClick(folder) },
                                        onHideClick = {
                                            viewModel.hideFolder(folder)
                                            scope.launch {
                                                val result = snackbarHostState.showSnackbar(
                                                    message = context.getString(
                                                        R.string.msg_folder_hidden,
                                                        folder.name
                                                    ),
                                                    actionLabel = msgUndo,
                                                    duration = SnackbarDuration.Short
                                                )
                                                if (result == SnackbarResult.ActionPerformed) {
                                                    viewModel.unhideFolder(folder.id)
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 8.dp,
                                bottom = 92.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (permissionState == MediaPermissionState.PARTIAL) {
                                item(span = { GridItemSpan(2) }, key = "partial_banner_grid") {
                                    PartialPermissionBanner(
                                        onAllowAllClick = {
                                            permissionLauncher.launch(
                                                MediaPermissionHelper.getRequiredPermissions()
                                            )
                                        }
                                    )
                                }
                            }
                            continueWatching?.let { resumeVideo ->
                                item(span = { GridItemSpan(2) }, key = "continue_card_grid") {
                                    ContinueWatchingCard(
                                        video = resumeVideo,
                                        onClick = {
                                            onPlayVideo(
                                                resumeVideo.uri,
                                                resumeVideo.title,
                                                resumeVideo.folderId
                                            )
                                        }
                                    )
                                }
                            }
                            if (folders.isEmpty() && !isScanning) {
                                item(span = { GridItemSpan(2) }, key = "empty_folders_grid") {
                                    EmptyStateBlock(
                                        title = stringResource(R.string.folder_empty_title),
                                        subtitle = stringResource(R.string.folder_empty_subtitle)
                                    )
                                }
                            } else {
                                items(folders, key = { it.id }) { folder ->
                                    FolderGridTile(
                                        folder = folder,
                                        onClick = { onFolderClick(folder) },
                                        onHideClick = {
                                            viewModel.hideFolder(folder)
                                            scope.launch {
                                                val result = snackbarHostState.showSnackbar(
                                                    message = context.getString(
                                                        R.string.msg_folder_hidden,
                                                        folder.name
                                                    ),
                                                    actionLabel = msgUndo,
                                                    duration = SnackbarDuration.Short
                                                )
                                                if (result == SnackbarResult.ActionPerformed) {
                                                    viewModel.unhideFolder(folder.id)
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    infoVideo?.let { video ->
        VideoInfoDialog(video = video, onDismiss = { infoVideo = null })
    }

    confirmDeleteVideo?.let { video ->
        ConfirmDeleteDialog(
            video = video,
            onConfirm = {
                confirmDeleteVideo = null
                requestDelete(video)
            },
            onDismiss = { confirmDeleteVideo = null }
        )
    }
}

@Composable
private fun ContinueWatchingCard(
    video: VideoItem,
    onClick: () -> Unit
) {
    val remaining = FormatUtils.formatRemainingTime(video.resumePositionMs, video.durationMs)
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VideoThumbnail(
                uri = video.uri,
                durationMs = video.durationMs,
                progressFraction = video.progressFraction,
                modifier = Modifier.width(108.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.action_continue_watching),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.continue_remaining, remaining),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp)
            )
        }
    }
}

@Composable
private fun FolderListRow(
    folder: VideoFolder,
    onClick: () -> Unit,
    onHideClick: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val countText = if (folder.videoCount == 1) {
        stringResource(R.string.folder_video_count_single)
    } else {
        stringResource(R.string.folder_video_count, folder.videoCount)
    }
    val subLine = listOf(
        countText,
        FormatUtils.formatFileSize(folder.totalSizeBytes),
        FormatUtils.formatDuration(folder.totalDurationMs)
    ).filter { it.isNotBlank() && it != "00:00" }.joinToString(" • ")

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Folder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.action_more_options),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.menu_hide_folder)) },
                        leadingIcon = {
                            Icon(Icons.Rounded.VisibilityOff, contentDescription = null)
                        },
                        onClick = {
                            menuExpanded = false
                            onHideClick()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderGridTile(
    folder: VideoFolder,
    onClick: () -> Unit,
    onHideClick: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val countText = if (folder.videoCount == 1) {
        stringResource(R.string.folder_video_count_single)
    } else {
        stringResource(R.string.folder_video_count, folder.videoCount)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            VideoThumbnail(
                uri = folder.previewUri,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = folder.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$countText • ${FormatUtils.formatFileSize(folder.totalSizeBytes)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.action_more_options),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_hide_folder)) },
                            leadingIcon = {
                                Icon(Icons.Rounded.VisibilityOff, contentDescription = null)
                            },
                            onClick = {
                                menuExpanded = false
                                onHideClick()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyStateBlock(title: String, subtitle: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.FolderOpen,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(48.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
