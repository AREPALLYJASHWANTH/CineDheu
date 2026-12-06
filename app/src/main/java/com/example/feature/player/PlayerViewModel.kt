package com.example.feature.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.PlaybackPreferencesStore
import com.example.data.repository.CatalogueRepository
import com.example.data.repository.DownloadRepository
import com.example.data.repository.UserCloudRepository
import com.example.domain.model.EpisodeItem
import com.example.domain.model.MediaType
import com.example.domain.model.PlaybackSettings
import com.example.domain.model.SeasonGroup
import com.example.domain.model.StreamSource
import com.example.domain.model.UiState
import com.example.domain.model.WatchProgress
import com.example.domain.model.stableHashId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PlayerPreparedData(
    val activeStream: StreamSource,
    val allStreams: List<StreamSource>,
    val seasons: List<SeasonGroup>,
    val resumePositionMs: Long,
    val isOffline: Boolean
)

class PlayerViewModel(
    private val contentUrl: String,
    private val seriesUrl: String?,
    private val mediaId: String,
    private val episodeId: String?,
    private val title: String,
    private val subtitle: String?,
    private val posterUrl: String?,
    private val backdropUrl: String?,
    private val offlineDownloadId: String?,
    private val catalogueRepository: CatalogueRepository,
    private val userCloudRepository: UserCloudRepository,
    private val downloadRepository: DownloadRepository,
    private val preferencesStore: PlaybackPreferencesStore,
    private val currentUserId: String
) : ViewModel() {

    private val _playerState = MutableStateFlow<UiState<PlayerPreparedData>>(UiState.Loading)
    val playerState: StateFlow<UiState<PlayerPreparedData>> = _playerState.asStateFlow()

    val settings: StateFlow<PlaybackSettings> = preferencesStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), PlaybackSettings())

    init {
        loadStream()
    }

    fun loadStream(preferredStream: StreamSource? = null) {
        viewModelScope.launch {
            _playerState.value = UiState.Loading
            val prefs = preferencesStore.settingsFlow.first()

            if (!offlineDownloadId.isNullOrBlank()) {
                val dl = downloadRepository.getDownloadById(offlineDownloadId)
                if (dl != null) {
                    val offlineSource = StreamSource(
                        server = "Offline Storage",
                        language = null,
                        quality = dl.qualityLabel,
                        resolutionHeight = 1080,
                        type = null,
                        fileName = null,
                        link = dl.localUri ?: dl.streamUrl,
                        downloadUrl = null,
                        externalAudio = emptyList(),
                        subtitles = emptyList(),
                        bypassed = true
                    )
                    _playerState.value = UiState.Success(
                        PlayerPreparedData(
                            activeStream = offlineSource,
                            allStreams = listOf(offlineSource),
                            seasons = emptyList(),
                            resumePositionMs = 0L,
                            isOffline = true
                        )
                    )
                    return@launch
                }
            }

            val streamsResult = catalogueRepository.getStreams(contentUrl, episodeId)
            val seasons = if (!seriesUrl.isNullOrBlank()) {
                catalogueRepository.getSeasonEpisodes(seriesUrl, null).getOrDefault(emptyList())
            } else emptyList()

            val progressList = runCatching {
                userCloudRepository.observeWatchProgress(currentUserId).first()
            }.getOrDefault(emptyList())

            val progressKey = stableHashId("$mediaId:${episodeId.orEmpty()}")
            val resumePos = progressList.firstOrNull {
                it.progressKey == progressKey || it.contentUrl == contentUrl
            }?.positionMs ?: 0L

            streamsResult.onSuccess { bundle ->
                if (bundle.streams.isEmpty()) {
                    _playerState.value = UiState.Error("No playable streams returned by the server.")
                } else {
                    val chosen = preferredStream ?: pickBestStream(bundle.streams, prefs)
                    _playerState.value = UiState.Success(
                        PlayerPreparedData(
                            activeStream = chosen,
                            allStreams = bundle.streams,
                            seasons = seasons,
                            resumePositionMs = resumePos,
                            isOffline = false
                        )
                    )
                }
            }.onFailure { err ->
                _playerState.value = UiState.Error(err.localizedMessage ?: "Failed to load stream.")
            }
        }
    }

    fun switchStream(newStream: StreamSource, currentPosMs: Long) {
        val current = (_playerState.value as? UiState.Success)?.data ?: return
        _playerState.value = UiState.Success(
            current.copy(
                activeStream = newStream,
                resumePositionMs = currentPosMs
            )
        )
    }

    fun saveProgress(positionMs: Long, durationMs: Long) {
        if (durationMs <= 0L || positionMs < 2000L) return
        val key = stableHashId("$mediaId:${episodeId.orEmpty()}")
        val mediaType = if (!seriesUrl.isNullOrBlank()) MediaType.SERIES else MediaType.MOVIE
        viewModelScope.launch {
            userCloudRepository.saveWatchProgress(
                WatchProgress(
                    progressKey = key,
                    mediaId = mediaId,
                    episodeId = episodeId,
                    title = title,
                    subtitle = subtitle,
                    contentUrl = contentUrl,
                    seriesUrl = seriesUrl,
                    posterUrl = posterUrl,
                    backdropUrl = backdropUrl,
                    mediaType = mediaType,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        }
    }

    fun findAdjacentEpisode(seasons: List<SeasonGroup>, offset: Int): EpisodeItem? {
        val flat = seasons.flatMap { it.episodes }
        val idx = flat.indexOfFirst { it.id == episodeId || it.link == contentUrl }
        if (idx == -1) return null
        return flat.getOrNull(idx + offset)
    }

    private fun pickBestStream(streams: List<StreamSource>, prefs: PlaybackSettings): StreamSource {
        val maxHeight = if (prefs.dataSaverEnabled) 480 else prefs.qualityPreference.maxHeight
        val langMatch = streams.filter {
            it.language?.contains(prefs.preferredAudioLanguage, ignoreCase = true) == true
        }.ifEmpty { streams }

        val withinCap = langMatch.filter { it.resolutionHeight <= maxHeight }.ifEmpty { langMatch }
        return withinCap.maxByOrNull { it.resolutionHeight } ?: streams.first()
    }
}
