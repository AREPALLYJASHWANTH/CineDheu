package com.example.feature.details

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.PlaybackPreferencesStore
import com.example.data.repository.CatalogueRepository
import com.example.data.repository.DownloadRepository
import com.example.data.repository.UserCloudRepository
import com.example.domain.model.DownloadOption
import com.example.domain.model.EpisodeItem
import com.example.domain.model.MediaDetails
import com.example.domain.model.UiState
import com.example.domain.model.WatchProgress
import com.example.domain.model.WatchlistEntry
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DetailsViewModel(
    private val url: String,
    private val catalogueRepository: CatalogueRepository,
    private val userCloudRepository: UserCloudRepository,
    private val downloadRepository: DownloadRepository,
    private val preferencesStore: PlaybackPreferencesStore,
    private val currentUserId: String
) : ViewModel() {

    private val _detailsState = MutableStateFlow<UiState<MediaDetails>>(UiState.Loading)
    val detailsState: StateFlow<UiState<MediaDetails>> = _detailsState.asStateFlow()

    private val _downloadOptionsState = MutableStateFlow<UiState<List<DownloadOption>>?>(null)
    val downloadOptionsState: StateFlow<UiState<List<DownloadOption>>?> = _downloadOptionsState.asStateFlow()

    private val _downloadTargetTitle = MutableStateFlow("")
    val downloadTargetTitle: StateFlow<String> = _downloadTargetTitle.asStateFlow()

    private val _downloadTargetEpisodeId = MutableStateFlow<String?>(null)
    private val _downloadTargetUrl = MutableStateFlow(url)

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    val isWatchlisted: StateFlow<Boolean> =
        userCloudRepository.observeWatchlist(currentUserId)
            .map { list -> list.any { it.contentUrl == url } }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(false)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = false
            )

    val savedProgress: StateFlow<WatchProgress?> =
        userCloudRepository.observeWatchProgress(currentUserId)
            .map { list ->
                list.firstOrNull { it.contentUrl == url || it.seriesUrl == url }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(null)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = null
            )

    init {
        loadDetails(forceRefresh = false)
    }

    fun loadDetails(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _detailsState.value = UiState.Loading
            catalogueRepository.getDetails(url, forceRefresh)
                .onSuccess { _detailsState.value = UiState.Success(it) }
                .onFailure { err ->
                    _detailsState.value = UiState.Error(err.localizedMessage ?: "Failed to load details.")
                }
        }
    }

    fun toggleWatchlist(details: MediaDetails) {
        viewModelScope.launch {
            if (isWatchlisted.value) {
                userCloudRepository.removeFromWatchlist(details.stableId)
                    .onSuccess { _snackbarMessage.value = "Removed from Watchlist" }
                    .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to update watchlist" }
            } else {
                val entry = WatchlistEntry(
                    stableId = details.stableId,
                    title = details.title,
                    contentUrl = details.url,
                    posterUrl = details.poster,
                    backdropUrl = details.backdrop,
                    mediaType = details.mediaType,
                    quality = details.quality,
                    language = details.languages.firstOrNull(),
                    rating = details.tmdbRating ?: details.rating,
                    overview = details.synopsis,
                    addedAtMs = System.currentTimeMillis()
                )
                userCloudRepository.addToWatchlist(entry)
                    .onSuccess { _snackbarMessage.value = "Added to Watchlist" }
                    .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to update watchlist" }
            }
        }
    }

    fun openDownloadSheet(details: MediaDetails, episode: EpisodeItem? = null) {
        val targetUrl = episode?.link ?: details.url
        _downloadTargetUrl.value = targetUrl
        _downloadTargetEpisodeId.value = episode?.id
        _downloadTargetTitle.value = if (episode != null) {
            "S${episode.season} E${episode.epNum} • ${episode.title}"
        } else {
            details.title
        }
        _downloadOptionsState.value = UiState.Loading

        viewModelScope.launch {
            catalogueRepository.getStreams(targetUrl, episode?.id)
                .onSuccess { bundle ->
                    val options = bundle.downloads.ifEmpty {
                        bundle.streams.mapNotNull { s ->
                            val dlUrl = s.downloadUrl ?: s.link.takeIf { !it.endsWith(".m3u8", ignoreCase = true) }
                            dlUrl?.let {
                                DownloadOption(
                                    server = s.server,
                                    language = s.language,
                                    quality = s.quality,
                                    fileName = s.fileName,
                                    link = it,
                                    direct = s.bypassed
                                )
                            }
                        }
                    }
                    _downloadOptionsState.value = UiState.Success(options)
                }
                .onFailure { err ->
                    _downloadOptionsState.value = UiState.Error(
                        err.localizedMessage ?: "Unable to fetch download sources."
                    )
                }
        }
    }

    fun closeDownloadSheet() {
        _downloadOptionsState.value = null
    }

    fun startDownload(details: MediaDetails, option: DownloadOption) {
        viewModelScope.launch {
            val wifiOnly = preferencesStore.settingsFlow.first().wifiOnlyDownloads
            downloadRepository.enqueueDownload(
                mediaId = details.stableId,
                episodeId = _downloadTargetEpisodeId.value,
                title = details.title,
                episodeTitle = _downloadTargetEpisodeId.value?.let { _downloadTargetTitle.value },
                contentUrl = _downloadTargetUrl.value,
                streamUrl = option.link,
                posterUrl = details.poster,
                qualityLabel = option.quality ?: option.server,
                wifiOnly = wifiOnly
            ).onSuccess {
                _downloadOptionsState.value = null
                _snackbarMessage.value = "Download started • ${details.title}"
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Cannot start download"
            }
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    private companion object {
        const val TAG = "DetailsViewModel"
    }
}
