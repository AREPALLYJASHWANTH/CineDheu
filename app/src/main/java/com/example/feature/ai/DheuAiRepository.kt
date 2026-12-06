package com.example.feature.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.repository.CatalogueRepository
import com.example.domain.model.CatalogueItem
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

data class AiTurn(
    val isUser: Boolean,
    val text: String
)

sealed interface AiStreamEvent {
    data class Delta(val accumulatedText: String) : AiStreamEvent
    data class Completed(
        val fullText: String,
        val matchedCatalogueItems: List<CatalogueItem>
    ) : AiStreamEvent
}

class DheuAiRepository(
    private val catalogueRepository: CatalogueRepository
) {
    private val systemPrompt = content {
        text(
            """
            You are Dheu AI, the friendly, knowledgeable cinema concierge and in-app guide for CineDheu (a native Android movie, web series, Bangla natok, and anime streaming app).
            Rules:
            1. Respond naturally in the user's language (English or বাংলা / Bengali). If the user writes in Bengali, reply in clear, natural Bengali.
            2. Help users discover movies, series, and anime, identify titles from screenshots, and troubleshoot app features (downloads, subtitles, servers, watchlist, backup).
            3. When recommending titles from the provided CineDheu catalog context, mention the exact titles clearly so the app can link recommendation cards.
            4. Keep responses concise, helpful, and formatted cleanly without excessive markdown clutter.
            5. Never claim capabilities that don't exist in CineDheu (CineDheu has no ads and uses Google Sign-In for cloud sync).
            """.trimIndent()
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemPrompt
        )

    private val primaryModel: GenerativeModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel: GenerativeModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    fun sendChatMessageStream(
        userText: String,
        screenshotBitmap: Bitmap?,
        history: List<AiTurn>
    ): Flow<AiStreamEvent> = flow {
        val catalogItems = catalogueRepository.getCachedCatalogueSnapshot()
        val relevantKnowledge = KnowledgeBase.findRelevant(userText)
        val enrichedPrompt = buildEnrichedPrompt(userText, catalogItems, relevantKnowledge)
        val sdkHistory: List<Content> = history.takeLast(12).map { turn ->
            content(role = if (turn.isUser) "user" else "model") {
                text(turn.text)
            }
        }

        val inputContent = content(role = "user") {
            if (screenshotBitmap != null) {
                image(screenshotBitmap)
            }
            text(enrichedPrompt)
        }

        val fullText = runWithFallback { model ->
            val chat = model.startChat(history = sdkHistory)
            val accumulated = StringBuilder()
            chat.sendMessageStream(inputContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    emit(AiStreamEvent.Delta(accumulated.toString()))
                }
            }
            accumulated.toString()
        }

        if (fullText.isBlank()) {
            throw IllegalStateException("Dheu AI returned an empty response. Please try again.")
        }

        val matchedItems = findMentionedCatalogueItems(fullText, userText, catalogItems)
        emit(AiStreamEvent.Completed(fullText, matchedItems))
    }

    private fun buildEnrichedPrompt(
        userText: String,
        catalog: List<CatalogueItem>,
        knowledge: List<KnowledgeEntry>
    ): String = buildString {
        if (catalog.isNotEmpty()) {
            appendLine("[CineDheu Live Catalog Sample]")
            catalog.take(28).forEach { item ->
                val meta = listOfNotNull(
                    item.mediaType.name.lowercase(),
                    item.language,
                    item.quality,
                    item.rating?.let { "rating $it" }
                ).joinToString(", ")
                appendLine("- ${item.title} ($meta)")
            }
            appendLine()
        }
        if (knowledge.isNotEmpty()) {
            appendLine("[CineDheu App Help Context]")
            knowledge.forEach { k ->
                appendLine("- ${k.title}: ${k.summary} Steps: ${k.steps.joinToString(" ")}")
            }
            appendLine()
        }
        append("User message: ")
        append(userText.ifBlank { "Please identify the movie, series, or anime shown in this screenshot and tell me about it." })
    }

    private fun findMentionedCatalogueItems(
        replyText: String,
        userText: String,
        catalog: List<CatalogueItem>
    ): List<CatalogueItem> {
        val combinedLower = (replyText + "\n" + userText).lowercase()
        return catalog.filter { item ->
            val cleanTitle = item.title
                .replace(Regex("\\s*\\(\\d{4}\\)"), "")
                .trim()
                .lowercase()
            cleanTitle.length >= 3 && combinedLower.contains(cleanTitle)
        }.take(6)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; falling back to gemini-3.5-flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private companion object {
        const val TAG = "DheuAiRepository"
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L
        val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
        val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
        val TRANSIENT_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )
    }
}
