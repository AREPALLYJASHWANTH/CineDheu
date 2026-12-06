package com.example.feature.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.PlaybackPreferencesStore
import com.example.data.repository.DownloadRepository
import com.example.domain.model.DownloadRecord
import com.example.domain.model.DownloadState
import com.example.domain.model.PlaybackSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DownloadsUiState(
    val downloading: List<DownloadRecord> = emptyList(),
    val downloaded: List<DownloadRecord> = emptyList()
)

class DownloadsViewModel(
    private val downloadRepository: DownloadRepository,
    private val preferencesStore: PlaybackPreferencesStore
) : ViewModel() {

    val downloadsUiState: StateFlow<DownloadsUiState> = downloadRepository.observeDownloads()
        .map { list ->
            val completed = list.filter { it.state == DownloadState.COMPLETED }
            val active = list.filter { it.state != DownloadState.COMPLETED && it.state != DownloadState.CANCELLED }
            DownloadsUiState(downloading = active, downloaded = completed)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = DownloadsUiState()
        )

    val settings: StateFlow<PlaybackSettings> = preferencesStore.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = PlaybackSettings()
        )

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun pause(downloadId: String) {
        viewModelScope.launch {
            downloadRepository.pauseDownload(downloadId)
        }
    }

    fun resume(downloadId: String) {
        viewModelScope.launch {
            val wifiOnly = preferencesStore.settingsFlow.first().wifiOnlyDownloads
            downloadRepository.resumeDownload(downloadId, wifiOnly).onFailure { err ->
                _message.value = err.localizedMessage ?: "Unable to resume download."
            }
        }
    }

    fun retry(downloadId: String) {
        viewModelScope.launch {
            val wifiOnly = preferencesStore.settingsFlow.first().wifiOnlyDownloads
            downloadRepository.retryDownload(downloadId, wifiOnly).onFailure { err ->
                _message.value = err.localizedMessage ?: "Unable to retry download."
            }
        }
    }

    fun delete(downloadId: String) {
        viewModelScope.launch {
            downloadRepository.deleteDownload(downloadId)
            _message.value = "Download removed."
        }
    }

    fun isOnline(): Boolean = downloadRepository.isOnline()

    fun clearMessage() {
        _message.value = null
    }
}
