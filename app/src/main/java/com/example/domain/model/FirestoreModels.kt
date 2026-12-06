package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WatchlistEntryDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val stableId: String = "",
    val title: String = "",
    val contentUrl: String = "",
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val mediaType: String = MediaType.UNKNOWN.name,
    val quality: String? = null,
    val language: String? = null,
    val rating: String? = null,
    val overview: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): WatchlistEntry = WatchlistEntry(
        stableId = stableId.ifBlank { id },
        title = title,
        contentUrl = contentUrl,
        posterUrl = posterUrl,
        backdropUrl = backdropUrl,
        mediaType = MediaType.fromEnumName(mediaType),
        quality = quality,
        language = language,
        rating = rating,
        overview = overview,
        addedAtMs = (updatedAt ?: createdAt)?.toDate()?.time ?: 0L
    )

    companion object {
        fun toCreateMap(userId: String, item: WatchlistEntry): Map<String, Any> {
            val raw: Map<String, Any?> = mapOf(
                "userId" to userId,
                "stableId" to item.stableId.take(128),
                "title" to item.title.ifBlank { "Untitled" }.take(240),
                "contentUrl" to item.contentUrl.take(1000),
                "posterUrl" to item.posterUrl?.take(1000),
                "backdropUrl" to item.backdropUrl?.take(1000),
                "mediaType" to item.mediaType.name,
                "quality" to item.quality?.take(80),
                "language" to item.language?.take(80),
                "rating" to item.rating?.take(40),
                "overview" to item.overview?.take(2000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            @Suppress("UNCHECKED_CAST")
            return raw.filterValues { it != null } as Map<String, Any>
        }
    }
}

@Keep
@IgnoreExtraProperties
data class WatchProgressEntryDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val progressKey: String = "",
    val mediaId: String = "",
    val episodeId: String? = null,
    val title: String = "",
    val subtitle: String? = null,
    val contentUrl: String = "",
    val seriesUrl: String? = null,
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val mediaType: String = MediaType.UNKNOWN.name,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): WatchProgress = WatchProgress(
        progressKey = progressKey.ifBlank { id },
        mediaId = mediaId,
        episodeId = episodeId,
        title = title,
        subtitle = subtitle,
        contentUrl = contentUrl,
        seriesUrl = seriesUrl,
        posterUrl = posterUrl,
        backdropUrl = backdropUrl,
        mediaType = MediaType.fromEnumName(mediaType),
        positionMs = positionMs,
        durationMs = durationMs,
        updatedAtMs = (updatedAt ?: createdAt)?.toDate()?.time ?: 0L
    )

    companion object {
        fun toCreateMap(userId: String, progress: WatchProgress): Map<String, Any> {
            val raw: Map<String, Any?> = mapOf(
                "userId" to userId,
                "progressKey" to progress.progressKey.take(128),
                "mediaId" to progress.mediaId.take(128),
                "episodeId" to progress.episodeId?.take(128),
                "title" to progress.title.ifBlank { "Untitled" }.take(240),
                "subtitle" to progress.subtitle?.take(240),
                "contentUrl" to progress.contentUrl.take(1000),
                "seriesUrl" to progress.seriesUrl?.take(1000),
                "posterUrl" to progress.posterUrl?.take(1000),
                "backdropUrl" to progress.backdropUrl?.take(1000),
                "mediaType" to progress.mediaType.name,
                "positionMs" to progress.positionMs.coerceAtLeast(0L),
                "durationMs" to progress.durationMs.coerceAtLeast(0L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            @Suppress("UNCHECKED_CAST")
            return raw.filterValues { it != null } as Map<String, Any>
        }

        fun toUpdateMap(progress: WatchProgress): Map<String, Any> {
            val raw: Map<String, Any?> = mapOf(
                "mediaId" to progress.mediaId.take(128),
                "episodeId" to progress.episodeId?.take(128),
                "title" to progress.title.ifBlank { "Untitled" }.take(240),
                "subtitle" to progress.subtitle?.take(240),
                "contentUrl" to progress.contentUrl.take(1000),
                "seriesUrl" to progress.seriesUrl?.take(1000),
                "posterUrl" to progress.posterUrl?.take(1000),
                "backdropUrl" to progress.backdropUrl?.take(1000),
                "mediaType" to progress.mediaType.name,
                "positionMs" to progress.positionMs.coerceAtLeast(0L),
                "durationMs" to progress.durationMs.coerceAtLeast(0L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            @Suppress("UNCHECKED_CAST")
            return raw.filterValues { it != null } as Map<String, Any>
        }
    }
}

@Keep
@IgnoreExtraProperties
data class SearchHistoryEntryDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val query: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): SearchHistoryItem = SearchHistoryItem(
        id = id,
        query = query,
        searchedAtMs = (updatedAt ?: createdAt)?.toDate()?.time ?: 0L
    )
}

@Keep
@IgnoreExtraProperties
data class PlaybackPreferencesDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val preferredAudioLanguage: String = "Bangla",
    val preferredSubtitleLanguage: String = "Off",
    val subtitlesEnabledByDefault: Boolean = false,
    val qualityPreference: String = QualityPreference.AUTO.name,
    val preloadDuration: String = PreloadDuration.MIN_2.name,
    val defaultPlaybackSpeed: Double = 1.0,
    val seekStepSeconds: Long = 10L,
    val autoPlayNextEpisode: Boolean = true,
    val dataSaverEnabled: Boolean = false,
    val gesturesEnabled: Boolean = true,
    val doubleTapSeekEnabled: Boolean = true,
    val horizontalSwipeSeekEnabled: Boolean = true,
    val singleTapToggleControls: Boolean = true,
    val longPressSpeedBoostEnabled: Boolean = true,
    val wifiOnlyDownloads: Boolean = false,
    val subtitleFontScale: String = SubtitleFontScale.NORMAL.name,
    val subtitleBgOpaque: Boolean = true,
    val subtitleBgOpacity: Double = 0.75,
    val subtitleTextColor: String = SubtitleTextColor.WHITE.name,
    val subtitleCustomColorArgb: Long = -1L,
    val subtitleEdgeStyle: String = SubtitleEdgeStyle.DROP_SHADOW.name,
    val subtitleFontFamily: String = SubtitleFontFamily.SANS_BOLD.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): PlaybackSettings = PlaybackSettings(
        preferredAudioLanguage = preferredAudioLanguage.ifBlank { "Bangla" },
        preferredSubtitleLanguage = preferredSubtitleLanguage.ifBlank { "Off" },
        subtitlesEnabledByDefault = subtitlesEnabledByDefault,
        qualityPreference = QualityPreference.fromName(qualityPreference),
        preloadDuration = PreloadDuration.fromName(preloadDuration),
        defaultPlaybackSpeed = defaultPlaybackSpeed.toFloat().coerceIn(0.5f, 2.0f),
        seekStepSeconds = seekStepSeconds.toInt().coerceIn(5, 30),
        autoPlayNextEpisode = autoPlayNextEpisode,
        dataSaverEnabled = dataSaverEnabled,
        gesturesEnabled = gesturesEnabled,
        doubleTapSeekEnabled = doubleTapSeekEnabled,
        horizontalSwipeSeekEnabled = horizontalSwipeSeekEnabled,
        singleTapToggleControls = singleTapToggleControls,
        longPressSpeedBoostEnabled = longPressSpeedBoostEnabled,
        wifiOnlyDownloads = wifiOnlyDownloads,
        subtitleFontScale = SubtitleFontScale.fromName(subtitleFontScale),
        subtitleBgOpaque = subtitleBgOpaque,
        subtitleBgOpacity = subtitleBgOpacity.toFloat().coerceIn(0f, 1f),
        subtitleTextColor = SubtitleTextColor.fromName(subtitleTextColor),
        subtitleCustomColorArgb = subtitleCustomColorArgb.toInt(),
        subtitleEdgeStyle = SubtitleEdgeStyle.fromName(subtitleEdgeStyle),
        subtitleFontFamily = SubtitleFontFamily.fromName(subtitleFontFamily)
    )

    companion object {
        fun toCreateMap(userId: String, s: PlaybackSettings): Map<String, Any> =
            toUpdateMap(s) + mapOf(
                "userId" to userId,
                "createdAt" to FieldValue.serverTimestamp()
            )

        fun toUpdateMap(s: PlaybackSettings): Map<String, Any> = mapOf(
            "preferredAudioLanguage" to s.preferredAudioLanguage.take(40),
            "preferredSubtitleLanguage" to s.preferredSubtitleLanguage.take(40),
            "subtitlesEnabledByDefault" to s.subtitlesEnabledByDefault,
            "qualityPreference" to s.qualityPreference.name,
            "preloadDuration" to s.preloadDuration.name,
            "defaultPlaybackSpeed" to s.defaultPlaybackSpeed.toDouble().coerceIn(0.5, 2.0),
            "seekStepSeconds" to s.seekStepSeconds.toLong().coerceIn(5L, 30L),
            "autoPlayNextEpisode" to s.autoPlayNextEpisode,
            "dataSaverEnabled" to s.dataSaverEnabled,
            "gesturesEnabled" to s.gesturesEnabled,
            "doubleTapSeekEnabled" to s.doubleTapSeekEnabled,
            "horizontalSwipeSeekEnabled" to s.horizontalSwipeSeekEnabled,
            "singleTapToggleControls" to s.singleTapToggleControls,
            "longPressSpeedBoostEnabled" to s.longPressSpeedBoostEnabled,
            "wifiOnlyDownloads" to s.wifiOnlyDownloads,
            "subtitleFontScale" to s.subtitleFontScale.name,
            "subtitleBgOpaque" to s.subtitleBgOpaque,
            "subtitleBgOpacity" to s.subtitleBgOpacity.toDouble().coerceIn(0.0, 1.0),
            "subtitleTextColor" to s.subtitleTextColor.name,
            "subtitleCustomColorArgb" to s.subtitleCustomColorArgb.toLong(),
            "subtitleEdgeStyle" to s.subtitleEdgeStyle.name,
            "subtitleFontFamily" to s.subtitleFontFamily.name,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}
