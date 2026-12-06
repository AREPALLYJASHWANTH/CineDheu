package com.example.feature.ai

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.CatalogueItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChatMessageUi(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val attachedImage: Bitmap? = null,
    val isStreaming: Boolean = false,
    val isError: Boolean = false,
    val recommendations: List<CatalogueItem> = emptyList()
)

class DheuAiViewModel(
    private val aiRepository: DheuAiRepository
) : ViewModel() {

    private val _messages = MutableStateFlow(
        listOf(
            ChatMessageUi(
                id = "welcome",
                isUser = false,
                text = "স্বাগতম! I'm Dheu AI, your CineDheu cinema guide.\nAsk me for movie, web series, Bangla natok, or anime recommendations, upload a screenshot to identify a title, or ask how any CineDheu feature works."
            )
        )
    )
    val messages: StateFlow<List<ChatMessageUi>> = _messages.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private var activeJob: Job? = null

    fun sendMessage(userText: String, attachedBitmap: Bitmap?) {
        val cleanText = userText.trim()
        if (cleanText.isBlank() && attachedBitmap == null) return
        if (_isSending.value) return

        val historyBeforeTurn = _messages.value
            .filter { it.id != "welcome" && !it.isError && it.text.isNotBlank() }
            .map { AiTurn(isUser = it.isUser, text = it.text) }

        val userMsgId = "u_${System.currentTimeMillis()}"
        val modelMsgId = "m_${System.currentTimeMillis() + 1}"

        _messages.update { current ->
            current + ChatMessageUi(
                id = userMsgId,
                isUser = true,
                text = cleanText.ifBlank { "Identify this screenshot" },
                attachedImage = attachedBitmap
            ) + ChatMessageUi(
                id = modelMsgId,
                isUser = false,
                text = "",
                isStreaming = true
            )
        }
        _isSending.value = true

        activeJob = viewModelScope.launch {
            try {
                aiRepository.sendChatMessageStream(
                    userText = cleanText,
                    screenshotBitmap = attachedBitmap,
                    history = historyBeforeTurn
                ).collect { event ->
                    when (event) {
                        is AiStreamEvent.Delta -> {
                            updateMessage(modelMsgId) {
                                it.copy(text = event.accumulatedText, isStreaming = true)
                            }
                        }
                        is AiStreamEvent.Completed -> {
                            updateMessage(modelMsgId) {
                                it.copy(
                                    text = event.fullText,
                                    isStreaming = false,
                                    recommendations = event.matchedCatalogueItems
                                )
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                updateMessage(modelMsgId) {
                    it.copy(
                        text = e.localizedMessage ?: "Unable to reach Dheu AI right now. Please try again.",
                        isStreaming = false,
                        isError = true
                    )
                }
            } finally {
                _isSending.value = false
            }
        }
    }

    fun resetChat() {
        activeJob?.cancel()
        _isSending.value = false
        _messages.value = listOf(
            ChatMessageUi(
                id = "welcome",
                isUser = false,
                text = "New conversation started! Ask me in English or বাংলা about movies, series, anime, or CineDheu features."
            )
        )
    }

    private fun updateMessage(id: String, transform: (ChatMessageUi) -> ChatMessageUi) {
        _messages.update { list ->
            list.map { if (it.id == id) transform(it) else it }
        }
    }
}
