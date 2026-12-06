package com.example.feature.watchlist

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.UserCloudRepository
import com.example.domain.model.UiState
import com.example.domain.model.WatchlistEntry
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class WatchlistViewModel(
    private val userCloudRepository: UserCloudRepository,
    private val currentUserId: String
) : ViewModel() {

    val watchlistState: StateFlow<UiState<List<WatchlistEntry>>> =
        userCloudRepository.observeWatchlist(currentUserId)
            .map<List<WatchlistEntry>, UiState<List<WatchlistEntry>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing watchlist", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load watchlist."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    fun removeFromWatchlist(stableId: String) {
        viewModelScope.launch {
            userCloudRepository.removeFromWatchlist(stableId)
        }
    }

    private companion object {
        const val TAG = "WatchlistViewModel"
    }
}
