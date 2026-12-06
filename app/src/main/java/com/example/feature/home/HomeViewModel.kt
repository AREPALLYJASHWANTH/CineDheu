package com.example.feature.home

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.CatalogueRepository
import com.example.data.repository.DownloadRepository
import com.example.data.repository.UserCloudRepository
import com.example.domain.model.DownloadState
import com.example.domain.model.HomeCatalogue
import com.example.domain.model.UiState
import com.example.domain.model.WatchProgress
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HomeViewModel(
    private val catalogueRepository: CatalogueRepository,
    private val userCloudRepository: UserCloudRepository,
    downloadRepository: DownloadRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _homeState = MutableStateFlow<UiState<HomeCatalogue>>(UiState.Loading)
    val homeState: StateFlow<UiState<HomeCatalogue>> = _homeState.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    val continueWatching: StateFlow<List<WatchProgress>> =
        userCloudRepository.observeWatchProgress(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing watch progress", firestoreError ?: error)
                emit(emptyList())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = emptyList()
            )

    val activeDownloadsCount: StateFlow<Int> =
        downloadRepository.observeDownloads()
            .map { list ->
                list.count { it.state == DownloadState.DOWNLOADING || it.state == DownloadState.QUEUED }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = 0
            )

    init {
        loadHome(forceRefresh = false)
    }

    fun loadHome(forceRefresh: Boolean) {
        viewModelScope.launch {
            if (!forceRefresh && _homeState.value !is UiState.Success) {
                _homeState.value = UiState.Loading
            }
            if (forceRefresh) {
                _isRefreshing.value = true
            }
            catalogueRepository.getHome(forceRefresh = forceRefresh)
                .onSuccess { catalogue ->
                    _homeState.value = UiState.Success(catalogue)
                }
                .onFailure { err ->
                    _homeState.value = UiState.Error(
                        err.localizedMessage ?: "Unable to load content. Check your connection."
                    )
                }
            _isRefreshing.value = false
        }
    }

    fun removeContinueWatching(progressKey: String) {
        viewModelScope.launch {
            userCloudRepository.removeWatchProgress(progressKey)
        }
    }

    private companion object {
        const val TAG = "HomeViewModel"
    }
}
