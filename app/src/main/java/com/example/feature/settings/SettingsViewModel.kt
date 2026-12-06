package com.example.feature.settings

import android.content.Context
import android.net.Uri
import android.os.StatFs
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.PlaybackPreferencesStore
import com.example.data.repository.BackupManager
import com.example.data.repository.CatalogueRepository
import com.example.data.repository.DownloadRepository
import com.example.data.repository.UserCloudRepository
import com.example.domain.model.PlaybackSettings
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class StorageStats(
    val freeSpaceGb: Float = 0f,
    val downloadsCount: Int = 0,
    val downloadsSizeMb: Float = 0f
)

class SettingsViewModel(
    private val context: Context,
    private val preferencesStore: PlaybackPreferencesStore,
    private val userCloudRepository: UserCloudRepository,
    private val catalogueRepository: CatalogueRepository,
    private val downloadRepository: DownloadRepository,
    private val backupManager: BackupManager,
    private val currentUserId: String
) : ViewModel() {

    val settings: StateFlow<PlaybackSettings> = preferencesStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), PlaybackSettings())

    val storageStats: StateFlow<StorageStats> = downloadRepository.observeDownloads()
        .map { list ->
            val bytes = list.sumOf { it.totalBytes.coerceAtLeast(it.bytesDownloaded) }
            val freeGb = runCatching {
                val stat = StatFs(context.filesDir.absolutePath)
                (stat.availableBlocksLong * stat.blockSizeLong) / (1024f * 1024f * 1024f)
            }.getOrDefault(0f)
            StorageStats(
                freeSpaceGb = freeGb,
                downloadsCount = list.size,
                downloadsSizeMb = bytes / (1024f * 1024f)
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StorageStats())

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    init {
        // Sync cloud preferences to local store on startup
        viewModelScope.launch {
            userCloudRepository.observePreferences(currentUserId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Error observing cloud preferences", firestoreError ?: error)
                }
                .collect { cloudPrefs ->
                    if (cloudPrefs != null) {
                        preferencesStore.save(cloudPrefs)
                    }
                }
        }
    }

    fun updateSettings(transform: (PlaybackSettings) -> PlaybackSettings) {
        viewModelScope.launch {
            val updated = transform(settings.value)
            preferencesStore.save(updated)
            userCloudRepository.savePreferences(updated).onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Saved locally; cloud sync pending."
            }
        }
    }

    fun clearImageAndCatalogueCache() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                catalogueRepository.clearCachedHome()
                runCatching { context.cacheDir.deleteRecursively() }
            }
            _statusMessage.value = "Catalogue & temporary cache cleared."
        }
    }

    fun clearContinueWatching() {
        viewModelScope.launch {
            userCloudRepository.clearAllWatchProgress().fold(
                onSuccess = { _statusMessage.value = "Continue Watching history cleared." },
                onFailure = { _statusMessage.value = it.localizedMessage ?: "Unable to clear history." }
            )
        }
    }

    fun deleteAllDownloads() {
        viewModelScope.launch {
            downloadRepository.deleteAllDownloads()
            _statusMessage.value = "All offline downloads removed."
        }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            val (wl, wp, sh) = combine(
                userCloudRepository.observeWatchlist(currentUserId),
                userCloudRepository.observeWatchProgress(currentUserId),
                userCloudRepository.observeSearchHistory(currentUserId)
            ) { a, b, c -> Triple(a, b, c.map { it.query }) }.first()

            backupManager.exportBackup(uri, wl, wp, sh).fold(
                onSuccess = { _statusMessage.value = it },
                onFailure = { _statusMessage.value = it.localizedMessage ?: "Export failed." }
            )
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            backupManager.importBackup(uri).fold(
                onSuccess = { _statusMessage.value = it },
                onFailure = { _statusMessage.value = it.localizedMessage ?: "Import failed." }
            )
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    private companion object {
        const val TAG = "SettingsViewModel"
    }
}
