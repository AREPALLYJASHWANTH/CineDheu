package com.example.feature.settings

import android.net.Uri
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.feature.auth.signOutUser
import com.example.ui.theme.CineBackground
import com.example.ui.theme.CineOverlay8
import com.example.ui.theme.CinePrimary
import com.example.ui.theme.CineRed
import com.example.ui.theme.CineSurface
import com.example.ui.theme.CineSurfaceVariant
import com.example.ui.theme.CineTextSecondary
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class SettingsSection(val title: String) {
    OVERVIEW("Settings"),
    SUBTITLES("Language & Subtitles Studio"),
    PLAYBACK("Playback & Streaming"),
    GESTURES("Player Gestures"),
    STORAGE("Storage, Downloads & Backup"),
    ABOUT("About CineDheu")
}

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onOpenDownloads: () -> Unit,
    onOpenAi: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val user = Firebase.auth.currentUser

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val stats by viewModel.storageStats.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    var currentSection by remember { mutableStateOf(SettingsSection.OVERVIEW) }
    var showDeleteAllDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) viewModel.exportBackup(uri)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) viewModel.importBackup(uri)
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    BackHandler(enabled = currentSection != SettingsSection.OVERVIEW) {
        currentSection = SettingsSection.OVERVIEW
    }

    Scaffold(
        containerColor = CineBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 110.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (currentSection != SettingsSection.OVERVIEW) {
                        IconButton(
                            onClick = { currentSection = SettingsSection.OVERVIEW },
                            modifier = Modifier.testTag("settings_sub_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back to Settings",
                                tint = Color.White
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = currentSection.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            when (currentSection) {
                SettingsSection.OVERVIEW -> {
                    item {
                        Surface(
                            color = CineSurface,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, CineOverlay8, RoundedCornerShape(18.dp))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (user?.photoUrl != null) {
                                    AsyncImage(
                                        model = user.photoUrl,
                                        contentDescription = "Profile photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(CircleShape)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(CircleShape)
                                            .background(CineSurfaceVariant),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Person, contentDescription = null, tint = Color.White)
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = user?.displayName ?: "CineDheu Viewer",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = user?.email ?: "Synced with Google Cloud",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CineTextSecondary
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        signOutUser(
                                            credentialManager = credentialManager,
                                            scope = scope
                                        )
                                    },
                                    modifier = Modifier.testTag("settings_sign_out_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                                        contentDescription = null,
                                        tint = CineRed,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Sign Out", color = Color.White)
                                }
                            }
                        }
                    }

                    item {
                        SettingsMenuTile(
                            icon = Icons.Rounded.Subtitles,
                            title = "Language & Subtitles Studio",
                            subtitle = "${settings.preferredAudioLanguage} audio • ${settings.subtitleFontScale.label} captions",
                            tag = "settings_menu_subtitles",
                            onClick = { currentSection = SettingsSection.SUBTITLES }
                        )
                    }
                    item {
                        SettingsMenuTile(
                            icon = Icons.Rounded.PlayCircleOutline,
                            title = "Playback & Streaming",
                            subtitle = "${settings.qualityPreference.label} • ${settings.defaultPlaybackSpeed}x speed",
                            tag = "settings_menu_playback",
                            onClick = { currentSection = SettingsSection.PLAYBACK }
                        )
                    }
                    item {
                        SettingsMenuTile(
                            icon = Icons.Rounded.TouchApp,
                            title = "Player Gestures",
                            subtitle = if (settings.gesturesEnabled) "Double-tap, swipe & 2x boost enabled" else "Gestures disabled",
                            tag = "settings_menu_gestures",
                            onClick = { currentSection = SettingsSection.GESTURES }
                        )
                    }
                    item {
                        SettingsMenuTile(
                            icon = Icons.Rounded.Backup,
                            title = "Storage, Downloads & Backup",
                            subtitle = "${stats.downloadsCount} offline downloads • Export/Restore JSON",
                            tag = "settings_menu_storage",
                            onClick = { currentSection = SettingsSection.STORAGE }
                        )
                    }
                    item {
                        SettingsMenuTile(
                            icon = Icons.Rounded.Download,
                            title = "Downloads Manager",
                            subtitle = "View active queue & completed offline videos",
                            tag = "settings_menu_downloads",
                            onClick = onOpenDownloads
                        )
                    }
                    item {
                        SettingsMenuTile(
                            icon = Icons.Rounded.AutoAwesome,
                            title = "Ask Dheu AI Assistant",
                            subtitle = "Bilingual recommendations, troubleshooting & screenshot lookup",
                            tag = "settings_menu_ai",
                            onClick = onOpenAi
                        )
                    }
                    item {
                        SettingsMenuTile(
                            icon = Icons.Rounded.Info,
                            title = "About CineDheu",
                            subtitle = "Version 1.0.5 • Ad-free Native Cinema",
                            tag = "settings_menu_about",
                            onClick = { currentSection = SettingsSection.ABOUT }
                        )
                    }
                }

                SettingsSection.SUBTITLES -> item {
                    LanguageAndSubtitlesPanel(settings = settings, onUpdate = viewModel::updateSettings)
                }

                SettingsSection.PLAYBACK -> item {
                    PlaybackAndStreamingPanel(settings = settings, onUpdate = viewModel::updateSettings)
                }

                SettingsSection.GESTURES -> item {
                    GesturesPanel(settings = settings, onUpdate = viewModel::updateSettings)
                }

                SettingsSection.STORAGE -> item {
                    StorageAndBackupPanel(
                        settings = settings,
                        stats = stats,
                        onUpdate = viewModel::updateSettings,
                        onClearCache = viewModel::clearImageAndCatalogueCache,
                        onClearHistory = viewModel::clearContinueWatching,
                        onDeleteAllDownloadsRequest = { showDeleteAllDialog = true },
                        onExportBackup = {
                            val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                            exportLauncher.launch("cinedheu_backup_$date.json")
                        },
                        onImportBackup = {
                            importLauncher.launch(arrayOf("application/json", "*/*"))
                        }
                    )
                }

                SettingsSection.ABOUT -> item {
                    SettingsCard("CineDheu — Cinema & Anime") {
                        Text(
                            text = "Version 1.0.5",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "CineDheu streams movies, web series, Bangla natok, and anime with adaptive ExoPlayer playback, offline downloads, Subtitle Studio customization, cloud-synced Watchlist & Continue Watching, and the bilingual Dheu AI guide.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CineTextSecondary
                        )
                    }
                }
            }
        }
    }

    if (showDeleteAllDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAllDialog = false },
            containerColor = CineSurface,
            title = { Text("Delete all downloads?", color = Color.White) },
            text = {
                Text(
                    "This will permanently delete all ${stats.downloadsCount} offline files (${"%.1f".format(stats.downloadsSizeMb)} MB).",
                    color = CineTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteAllDownloads()
                        showDeleteAllDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CineRed)
                ) {
                    Text("Delete All", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllDialog = false }) {
                    Text("Cancel", color = CineTextSecondary)
                }
            }
        )
    }
}

@Composable
private fun SettingsMenuTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        color = CineSurface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, CineOverlay8, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(CinePrimary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = CinePrimary, modifier = Modifier.size(22.dp))
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = CineTextSecondary)
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = CineTextSecondary
            )
        }
    }
}
