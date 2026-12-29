package com.muzrc.vplayermy.ui.screens.player

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muzrc.vplayermy.R
import com.muzrc.vplayermy.core.media.FormatUtils
import com.muzrc.vplayermy.core.media.MediaStoreScanner
import com.muzrc.vplayermy.data.model.VideoItem
import com.muzrc.vplayermy.data.repository.VideoRepository
import com.muzrc.vplayermy.ui.components.VideoThumbnail
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerPlaceholderScreen(
    uriString: String,
    fallbackTitle: String,
    repository: VideoRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var resolvedVideo by remember { mutableStateOf<VideoItem?>(null) }
    var resumePositionMs by remember { mutableLongStateOf(0L) }

    val msgSaved = stringResource(R.string.player_msg_resume_saved)
    val msgNoExternal = stringResource(R.string.player_msg_no_external_app)

    LaunchedEffect(uriString) {
        val fromLibrary = repository.allVideos.value.firstOrNull { it.uri == uriString }
        val video = fromLibrary ?: MediaStoreScanner.querySingleVideo(context, Uri.parse(uriString))
        val progress = repository.getProgress(uriString)
        resolvedVideo = video
        resumePositionMs = progress?.positionMs ?: video.resumePositionMs
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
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
                        text = resolvedVideo?.title ?: fallbackTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val video = resolvedVideo
            VideoThumbnail(
                uri = uriString,
                durationMs = video?.durationMs ?: 0L,
                progressFraction = if (video != null && video.durationMs > 0L && resumePositionMs > 0L) {
                    (resumePositionMs.toFloat() / video.durationMs.toFloat()).coerceIn(0f, 1f)
                } else 0f,
                modifier = Modifier.fillMaxWidth()
            )

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    text = stringResource(R.string.player_phase3_badge),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.player_phase3_notice),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${stringResource(R.string.player_saved_resume)}: ${FormatUtils.formatDuration(resumePositionMs)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (video != null) {
                        val meta = FormatUtils.buildMetaLine(
                            width = video.width,
                            height = video.height,
                            container = video.container,
                            sizeBytes = video.sizeBytes
                        )
                        if (meta.isNotEmpty()) {
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (video != null) {
                Button(
                    onClick = {
                        val nextPos = if (video.durationMs > 0L) {
                            (resumePositionMs + 30_000L).coerceAtMost((video.durationMs - 5_000L).coerceAtLeast(30_000L))
                        } else {
                            resumePositionMs + 30_000L
                        }
                        scope.launch {
                            repository.saveProgress(video, nextPos, isWatched = false)
                            resumePositionMs = nextPos
                            snackbarHostState.showSnackbar(msgSaved)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.player_test_save_progress))
                }

                OutlinedButton(
                    onClick = {
                        scope.launch {
                            repository.saveProgress(video, 0L, isWatched = false)
                            resumePositionMs = 0L
                            snackbarHostState.showSnackbar(msgSaved)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.player_test_reset_progress))
                }
            }

            OutlinedButton(
                onClick = {
                    val launched = runCatching {
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(Uri.parse(uriString), video?.mimeType ?: "video/*")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(intent)
                    }.isSuccess
                    if (!launched) {
                        scope.launch { snackbarHostState.showSnackbar(msgNoExternal) }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.player_open_external))
            }
        }
    }
}
