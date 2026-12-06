package com.example.feature.downloads

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.domain.model.DownloadRecord
import com.example.domain.model.DownloadState
import com.example.ui.theme.CineBackground
import com.example.ui.theme.CineGreen
import com.example.ui.theme.CineOrange
import com.example.ui.theme.CineOverlay10
import com.example.ui.theme.CineOverlay8
import com.example.ui.theme.CinePrimary
import com.example.ui.theme.CineRed
import com.example.ui.theme.CineSurface
import com.example.ui.theme.CineSurfaceVariant
import com.example.ui.theme.CineTextSecondary
import com.example.ui.theme.CineTextTertiary

@Composable
fun DownloadsScreen(
    viewModel: DownloadsViewModel,
    initialTab: Int,
    onPlayOffline: (DownloadRecord) -> Unit,
    onBack: () -> Unit,
    onOfflineBackBlocked: () -> Unit
) {
    val context = LocalContext.current
    val uiState by viewModel.downloadsUiState.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    var deleteCandidate by remember { mutableStateOf<DownloadRecord?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(uiState.downloading.size) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && uiState.downloading.isNotEmpty()) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    BackHandler {
        if (!viewModel.isOnline()) {
            onOfflineBackBlocked()
        } else {
            onBack()
        }
    }

    Scaffold(
        containerColor = CineBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        if (!viewModel.isOnline()) onOfflineBackBlocked() else onBack()
                    },
                    modifier = Modifier.testTag("downloads_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Downloads",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    val totalSizeMb = uiState.downloaded.sumOf { it.totalBytes.coerceAtLeast(it.bytesDownloaded) } / (1024f * 1024f)
                    Text(
                        text = "${uiState.downloaded.size} offline titles • ${"%.1f".format(totalSizeMb)} MB used",
                        style = MaterialTheme.typography.bodySmall,
                        color = CineTextSecondary
                    )
                }
            }

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = CineSurface,
                contentColor = Color.White,
                indicator = { tabPositions ->
                    if (selectedTab < tabPositions.size) {
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                            color = CinePrimary
                        )
                    }
                }
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Downloading (${uiState.downloading.size})") },
                    modifier = Modifier.testTag("downloads_tab_active")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Downloaded (${uiState.downloaded.size})") },
                    modifier = Modifier.testTag("downloads_tab_completed")
                )
            }

            val itemsList = if (selectedTab == 0) uiState.downloading else uiState.downloaded
            if (itemsList.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = if (selectedTab == 0) Icons.Rounded.DownloadForOffline else Icons.Rounded.DownloadDone,
                            contentDescription = null,
                            tint = CineTextTertiary,
                            modifier = Modifier.size(54.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (selectedTab == 0) "No active downloads" else "No offline downloads yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (selectedTab == 0) {
                                "Queued, paused, or failing downloads appear here."
                            } else {
                                "Download movies or episodes from any title page to watch offline."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = CineTextSecondary
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(itemsList, key = { it.downloadId }) { record ->
                        DownloadItemCard(
                            record = record,
                            onPause = { viewModel.pause(record.downloadId) },
                            onResume = { viewModel.resume(record.downloadId) },
                            onRetry = { viewModel.retry(record.downloadId) },
                            onPlay = { onPlayOffline(record) },
                            onDeleteRequest = { deleteCandidate = record }
                        )
                    }
                }
            }
        }
    }

    deleteCandidate?.let { candidate ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            containerColor = CineSurface,
            title = { Text("Delete download?", color = Color.White) },
            text = {
                Text(
                    "Remove \"${candidate.title}\" from offline storage?",
                    color = CineTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.delete(candidate.downloadId)
                        deleteCandidate = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CineRed)
                ) {
                    Text("Delete", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) {
                    Text("Cancel", color = CineTextSecondary)
                }
            }
        )
    }
}

@Composable
private fun DownloadItemCard(
    record: DownloadRecord,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onPlay: () -> Unit,
    onDeleteRequest: () -> Unit
) {
    Surface(
        color = CineSurface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, CineOverlay8, RoundedCornerShape(16.dp))
            .clickable(enabled = record.state == DownloadState.COMPLETED, onClick = onPlay)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = record.posterUrl,
                contentDescription = record.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(66.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(CineSurfaceVariant)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!record.episodeTitle.isNullOrBlank()) {
                    Text(
                        text = record.episodeTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = CineTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))

                when (record.state) {
                    DownloadState.COMPLETED -> {
                        val sizeMb = (record.totalBytes.coerceAtLeast(record.bytesDownloaded)) / (1024f * 1024f)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(color = CineGreen.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = record.qualityLabel ?: "Offline Ready",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CineGreen,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            if (sizeMb > 0f) {
                                Text(
                                    text = "${"%.1f".format(sizeMb)} MB",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CineTextSecondary
                                )
                            }
                        }
                    }

                    DownloadState.FAILED -> {
                        Text(
                            text = record.failureReason ?: "Download failed. Tap retry.",
                            style = MaterialTheme.typography.bodySmall,
                            color = CineRed,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    else -> {
                        val progress = if (record.totalBytes > 0L) {
                            (record.bytesDownloaded.toFloat() / record.totalBytes.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        LinearProgressIndicator(
                            progress = { progress },
                            color = if (record.state == DownloadState.PAUSED) CineOrange else CinePrimary,
                            trackColor = CineOverlay10,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        val pct = (progress * 100).toInt()
                        val dlMb = record.bytesDownloaded / (1024f * 1024f)
                        val totMb = record.totalBytes / (1024f * 1024f)
                        val statusText = when (record.state) {
                            DownloadState.PAUSED -> "Paused • $pct%"
                            DownloadState.QUEUED -> "Queued..."
                            else -> if (record.totalBytes > 0L) {
                                "$pct% • ${"%.1f".format(dlMb)} / ${"%.1f".format(totMb)} MB"
                            } else "Downloading..."
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = CineTextSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                when (record.state) {
                    DownloadState.DOWNLOADING, DownloadState.QUEUED -> {
                        IconButton(
                            onClick = onPause,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(CineOverlay8)
                        ) {
                            Icon(Icons.Rounded.Pause, contentDescription = "Pause", tint = Color.White)
                        }
                    }
                    DownloadState.PAUSED -> {
                        IconButton(
                            onClick = onResume,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(CinePrimary.copy(alpha = 0.2f))
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume", tint = CinePrimary)
                        }
                    }
                    DownloadState.FAILED -> {
                        IconButton(
                            onClick = onRetry,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(CineOrange.copy(alpha = 0.2f))
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Retry", tint = CineOrange)
                        }
                    }
                    DownloadState.COMPLETED -> {
                        IconButton(
                            onClick = onPlay,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(CinePrimary)
                                .testTag("play_offline_${record.downloadId.take(6)}")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Play offline", tint = Color.White)
                        }
                    }
                    DownloadState.CANCELLED -> Unit
                }

                IconButton(
                    onClick = onDeleteRequest,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = if (record.state == DownloadState.COMPLETED) Icons.Rounded.DeleteOutline else Icons.Rounded.Close,
                        contentDescription = "Delete download",
                        tint = CineTextSecondary
                    )
                }
            }
        }
    }
}
