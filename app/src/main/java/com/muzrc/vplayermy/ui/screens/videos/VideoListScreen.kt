package com.muzrc.vplayermy.ui.screens.videos

import android.app.Activity
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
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
import com.muzrc.vplayermy.core.media.MediaStoreScanner
import com.muzrc.vplayermy.data.model.VideoItem
import com.muzrc.vplayermy.data.model.VideoSortOption
import com.muzrc.vplayermy.ui.components.ConfirmDeleteDialog
import com.muzrc.vplayermy.ui.components.VideoGridCard
import com.muzrc.vplayermy.ui.components.VideoInfoDialog
import com.muzrc.vplayermy.ui.components.VideoListCard
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoListScreen(
    folderName: String,
    viewModel: VideoListViewModel,
    onBack: () -> Unit,
    onPlayVideo: (VideoItem) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val videos by viewModel.folderVideos.collectAsState()
    val isGridView by viewModel.isGridView.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()
    val isSearchActive by viewModel.isSearchActive.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val sortOption by viewModel.sortOption.collectAsState()

    var showSortMenu by remember { mutableStateOf(false) }
    var infoVideo by remember { mutableStateOf<VideoItem?>(null) }
    var confirmDeleteVideo by remember { mutableStateOf<VideoItem?>(null) }
    var pendingDeleteUri by remember { mutableStateOf<String?>(null) }

    val msgDeleted = stringResource(R.string.msg_video_deleted)
    val msgShareError = stringResource(R.string.msg_share_error)
    val shareChooserTitle = stringResource(R.string.share_chooser_title)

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

    fun requestDelete(video: VideoItem) {
        when (val res = MediaStoreScanner.deleteVideo(context, video.uri)) {
            is DeleteVideoResult.Deleted -> {
                viewModel.onVideoDeleted(video.uri)
                scope.launch { snackbarHostState.showSnackbar(msgDeleted) }
            }
            is DeleteVideoResult.NeedsConfirmation -> {
                pendingDeleteUri = video.uri
                deleteLauncher.launch(IntentSenderRequest.Builder(res.intentSender).build())
            }
            is DeleteVideoResult.Failed -> {
                scope.launch {
                    snackbarHostState.showSnackbar(
                        context.getString(R.string.msg_video_delete_failed, res.reason)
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
                            placeholder = { Text(stringResource(R.string.search_folder_hint)) },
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
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.action_back)
                            )
                        }
                    },
                    title = {
                        Text(
                            text = folderName,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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
                                    text = { Text(stringResource(R.string.sort_date_desc)) },
                                    onClick = {
                                        showSortMenu = false
                                        viewModel.setSortOption(VideoSortOption.DATE_DESC)
                                    },
                                    trailingIcon = if (sortOption == VideoSortOption.DATE_DESC) {
                                        { Text("•", color = MaterialTheme.colorScheme.primary) }
                                    } else null
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.sort_name_asc)) },
                                    onClick = {
                                        showSortMenu = false
                                        viewModel.setSortOption(VideoSortOption.NAME_ASC)
                                    },
                                    trailingIcon = if (sortOption == VideoSortOption.NAME_ASC) {
                                        { Text("•", color = MaterialTheme.colorScheme.primary) }
                                    } else null
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.sort_size_desc)) },
                                    onClick = {
                                        showSortMenu = false
                                        viewModel.setSortOption(VideoSortOption.SIZE_DESC)
                                    },
                                    trailingIcon = if (sortOption == VideoSortOption.SIZE_DESC) {
                                        { Text("•", color = MaterialTheme.colorScheme.primary) }
                                    } else null
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.sort_duration_desc)) },
                                    onClick = {
                                        showSortMenu = false
                                        viewModel.setSortOption(VideoSortOption.DURATION_DESC)
                                    },
                                    trailingIcon = if (sortOption == VideoSortOption.DURATION_DESC) {
                                        { Text("•", color = MaterialTheme.colorScheme.primary) }
                                    } else null
                                )
                            }
                        }
                        IconButton(onClick = { viewModel.toggleGridView() }) {
                            Icon(
                                imageVector = if (isGridView) Icons.Rounded.ViewList else Icons.Rounded.GridView,
                                contentDescription = stringResource(
                                    if (isGridView) R.string.action_view_list else R.string.action_view_grid
                                )
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            }
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = isScanning,
            onRefresh = { viewModel.refresh() },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (videos.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(
                            if (searchQuery.isNotBlank()) R.string.search_empty_title else R.string.video_list_empty
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (!isGridView) {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(videos, key = { it.uri }) { video ->
                        VideoListCard(
                            video = video,
                            onClick = { onPlayVideo(video) },
                            onShowInfo = { infoVideo = video },
                            onToggleWatched = { viewModel.toggleWatched(video) },
                            onShare = {
                                val ok = MediaStoreScanner.shareVideo(
                                    context, video.uri, video.mimeType, shareChooserTitle
                                )
                                if (!ok) scope.launch { snackbarHostState.showSnackbar(msgShareError) }
                            },
                            onDelete = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                    requestDelete(video)
                                } else {
                                    confirmDeleteVideo = video
                                }
                            }
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(videos, key = { it.uri }) { video ->
                        VideoGridCard(
                            video = video,
                            onClick = { onPlayVideo(video) },
                            onShowInfo = { infoVideo = video },
                            onToggleWatched = { viewModel.toggleWatched(video) },
                            onShare = {
                                val ok = MediaStoreScanner.shareVideo(
                                    context, video.uri, video.mimeType, shareChooserTitle
                                )
                                if (!ok) scope.launch { snackbarHostState.showSnackbar(msgShareError) }
                            },
                            onDelete = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                    requestDelete(video)
                                } else {
                                    confirmDeleteVideo = video
                                }
                            }
                        )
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
