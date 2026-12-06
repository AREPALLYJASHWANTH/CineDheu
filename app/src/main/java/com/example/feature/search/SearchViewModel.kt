package com.example.feature.search

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.CatalogueRepository
import com.example.data.repository.UserCloudRepository
import com.example.domain.model.CatalogueItem
import com.example.domain.model.SearchHistoryItem
import com.example.domain.model.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SearchViewModel(
    private val catalogueRepository: CatalogueRepository,
    private val userCloudRepository: UserCloudRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _resultsState = MutableStateFlow<UiState<List<CatalogueItem>>>(UiState.Success(emptyList()))
    val resultsState: StateFlow<UiState<List<CatalogueItem>>> = _resultsState.asStateFlow()

    val history: StateFlow<List<SearchHistoryItem>> =
        userCloudRepository.observeSearchHistory(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing search history", firestoreError ?: error)
                emit(emptyList())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = emptyList()
            )

    private var searchJob: Job? = null

    fun onQueryChanged(newQuery: String, immediate: Boolean = false) {
        _query.value = newQuery
        searchJob?.cancel()
        val trimmed = newQuery.trim()
        if (trimmed.isEmpty()) {
            _resultsState.value = UiState.Success(emptyList())
            return
        }
        searchJob = viewModelScope.launch {
            if (!immediate) delay(350L)
            _resultsState.value = UiState.Loading
            catalogueRepository.search(trimmed)
                .onSuccess { list ->
                    _resultsState.value = UiState.Success(list)
                    userCloudRepository.saveSearchQuery(trimmed)
                }
                .onFailure { err ->
                    _resultsState.value = UiState.Error(err.localizedMessage ?: "Search failed.")
                }
        }
    }

    fun deleteHistoryItem(id: String) {
        viewModelScope.launch {
            userCloudRepository.deleteSearchQuery(id)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            userCloudRepository.clearAllSearchHistory()
        }
    }

    private companion object {
        const val TAG = "SearchViewModel"
    }
}
