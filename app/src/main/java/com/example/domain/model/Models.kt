package com.example.domain.model

import java.security.MessageDigest

enum class MediaType {
    MOVIE,
    SERIES,
    ANIME,
    UNKNOWN;

    companion object {
        fun fromRaw(raw: String?): MediaType {
            val normalized = raw.orEmpty().trim().lowercase()
            return when {
                normalized.contains("anime") -> ANIME
                normalized.contains("series") || normalized.contains("tv") || normalized.contains("show") || normalized.contains("natok") || normalized.contains("drama") -> SERIES
                normalized.contains("movie") || normalized.contains("film") -> MOVIE
                else -> UNKNOWN
            }
        }

        fun fromEnumName(raw: String?): MediaType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: UNKNOWN
    }
}

fun stableHashId(raw: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
    return digest.take(16).joinToString("") { "%02x".format(it) }
}

data class CatalogueItem(
    val stableId: String,
    val title: String,
    val link: String,
    val image: String?,
    val mediaType: MediaType,
    val quality: String? = null,
    val language: String? = null,
    val views: String? = null,
    val uploadTime: String? = null,
    val pinned: Boolean = false,
    val seasonTag: String? = null,
    val episodeTag: String? = null,
    val rating: String? = null,
    val source: String? = null
)

data class OttPlatform(
    val name: String,
    val slug: String,
    val url: String,
    val logoUrl: String?
)

data class CategoryLink(
    val name: String,
    val url: String
)

data class HomeSection(
    val id: String,
    val title: String,
    val viewMore: String?,
    val items: List<CatalogueItem>
)

data class HomeCatalogue(
    val featured: List<CatalogueItem>,
    val ottPlatforms: List<OttPlatform>,
    val sections: List<HomeSection>,
    val genres: List<CategoryLink>,
    val languages: List<CategoryLink>,
    val fromCache: Boolean = false
)

data class CastMember(
    val name: String,
    val role: String,
    val image: String?
)

data class CommunityVerdict(
    val score: Double,
    val label: String,
    val totalVotes: Int,
    val mustWatch: Int,
    val good: Int,
    val average: Int
)

data class EpisodeItem(
    val id: String,
    val epNum: String,
    val season: String,
    val title: String,
    val link: String,
    val image: String?,
    val sourcesCount: Int
)

data class SeasonGroup(
    val name: String,
    val seasonNum: String,
    val episodes: List<EpisodeItem>
)

data class MediaDetails(
    val stableId: String,
    val url: String,
    val title: String,
    val subtitle: String?,
    val tagline: String?,
    val mediaType: MediaType,
    val status: String?,
    val poster: String?,
    val backdrop: String?,
    val synopsis: String?,
    val rating: String?,
    val tmdbRating: String?,
    val voteCount: Int?,
    val releaseYear: String?,
    val releaseDate: String?,
    val duration: String?,
    val certification: String?,
    val director: String?,
    val studios: List<String>,
    val quality: String?,
    val resolution: String?,
    val country: String?,
    val totalEpisodes: Int?,
    val totalSeasons: Int?,
    val genres: List<String>,
    val languages: List<String>,
    val trailerYoutubeId: String?,
    val trailerUrl: String?,
    val cast: List<CastMember>,
    val screenshots: List<String>,
    val related: List<CatalogueItem>,
    val communityVerdict: CommunityVerdict?,
    val seasons: List<SeasonGroup> = emptyList()
)

data class ExternalAudio(
    val label: String,
    val language: String,
    val url: String
)

data class ExternalSubtitle(
    val label: String,
    val language: String,
    val url: String,
    val format: String?
)

data class StreamSource(
    val server: String,
    val language: String?,
    val quality: String?,
    val resolutionHeight: Int,
    val type: String?,
    val fileName: String?,
    val link: String,
    val downloadUrl: String?,
    val externalAudio: List<ExternalAudio>,
    val subtitles: List<ExternalSubtitle>,
    val bypassed: Boolean
)

data class DownloadOption(
    val server: String,
    val language: String?,
    val quality: String?,
    val fileName: String?,
    val link: String,
    val direct: Boolean
)

data class StreamsBundle(
    val title: String?,
    val episodeId: String?,
    val posterImage: String?,
    val thumbnailImage: String?,
    val streams: List<StreamSource>,
    val downloads: List<DownloadOption>
)

enum class QualityPreference(val label: String, val maxHeight: Int) {
    AUTO("Auto (Recommended)", Int.MAX_VALUE),
    FHD_1080P("1080p Full HD", 1080),
    HD_720P("720p HD", 720),
    SD_480P("480p Data Saver", 480);

    companion object {
        fun fromName(raw: String?): QualityPreference =
            entries.firstOrNull { it.name == raw } ?: AUTO
    }
}

enum class PreloadDuration(val label: String, val bufferMs: Int) {
    MIN_1("1 min", 60_000),
    MIN_2("2 min (Recommended)", 120_000),
    MIN_3("3 min", 180_000),
    MIN_5("5 min (Max)", 300_000);

    companion object {
        fun fromName(raw: String?): PreloadDuration =
            entries.firstOrNull { it.name == raw } ?: MIN_2
    }
}

enum class SubtitleFontScale(val label: String, val scale: Float) {
    SMALL("Small", 0.85f),
    NORMAL("Normal", 1.0f),
    LARGE("Large", 1.25f),
    EXTRA_LARGE("Extra Large", 1.5f);

    companion object {
        fun fromName(raw: String?): SubtitleFontScale =
            entries.firstOrNull { it.name == raw } ?: NORMAL
    }
}

enum class SubtitleTextColor(val label: String, val argb: Long) {
    WHITE("White", 0xFFFFFFFF),
    YELLOW("Warm Yellow", 0xFFFFF59D),
    CYAN("Cyan", 0xFF1FD9EE),
    GREEN("Mint Green", 0xFF3FE080),
    CUSTOM("Custom", 0xFFFFFFFF);

    companion object {
        fun fromName(raw: String?): SubtitleTextColor =
            entries.firstOrNull { it.name == raw } ?: WHITE
    }
}

enum class SubtitleEdgeStyle(val label: String) {
    DROP_SHADOW("Drop Shadow"),
    OUTLINE("Outline"),
    NONE("None");

    companion object {
        fun fromName(raw: String?): SubtitleEdgeStyle =
            entries.firstOrNull { it.name == raw } ?: DROP_SHADOW
    }
}

enum class SubtitleFontFamily(val label: String) {
    SANS_BOLD("Sans Bold"),
    CLEAN_REGULAR("Clean Regular"),
    MEDIUM_DISPLAY("Medium Display"),
    SERIF("Serif"),
    SERIF_REGULAR("Serif Regular"),
    CONDENSED("Condensed"),
    SOFT_LIGHT("Soft Light"),
    MONOSPACE("Monospace");

    companion object {
        fun fromName(raw: String?): SubtitleFontFamily =
            entries.firstOrNull { it.name == raw } ?: SANS_BOLD
    }
}

data class PlaybackSettings(
    val preferredAudioLanguage: String = "Bangla",
    val preferredSubtitleLanguage: String = "Off",
    val subtitlesEnabledByDefault: Boolean = false,
    val qualityPreference: QualityPreference = QualityPreference.AUTO,
    val preloadDuration: PreloadDuration = PreloadDuration.MIN_2,
    val defaultPlaybackSpeed: Float = 1.0f,
    val seekStepSeconds: Int = 10,
    val autoPlayNextEpisode: Boolean = true,
    val dataSaverEnabled: Boolean = false,
    val gesturesEnabled: Boolean = true,
    val doubleTapSeekEnabled: Boolean = true,
    val horizontalSwipeSeekEnabled: Boolean = true,
    val singleTapToggleControls: Boolean = true,
    val longPressSpeedBoostEnabled: Boolean = true,
    val wifiOnlyDownloads: Boolean = false,
    val subtitleFontScale: SubtitleFontScale = SubtitleFontScale.NORMAL,
    val subtitleBgOpaque: Boolean = true,
    val subtitleBgOpacity: Float = 0.75f,
    val subtitleTextColor: SubtitleTextColor = SubtitleTextColor.WHITE,
    val subtitleCustomColorArgb: Int = -1,
    val subtitleEdgeStyle: SubtitleEdgeStyle = SubtitleEdgeStyle.DROP_SHADOW,
    val subtitleFontFamily: SubtitleFontFamily = SubtitleFontFamily.SANS_BOLD
)

enum class DownloadState {
    QUEUED,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELLED;

    companion object {
        fun fromName(raw: String?): DownloadState =
            entries.firstOrNull { it.name == raw } ?: FAILED
    }
}

data class DownloadRecord(
    val downloadId: String,
    val mediaId: String,
    val episodeId: String?,
    val title: String,
    val episodeTitle: String?,
    val contentUrl: String,
    val streamUrl: String,
    val localUri: String?,
    val posterUrl: String?,
    val qualityLabel: String?,
    val state: DownloadState,
    val bytesDownloaded: Long,
    val totalBytes: Long,
    val speedBytesPerSec: Long,
    val updatedAt: Long,
    val failureReason: String?
)

data class WatchProgress(
    val progressKey: String,
    val mediaId: String,
    val episodeId: String?,
    val title: String,
    val subtitle: String?,
    val contentUrl: String,
    val seriesUrl: String?,
    val posterUrl: String?,
    val backdropUrl: String?,
    val mediaType: MediaType,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAtMs: Long
)

data class WatchlistEntry(
    val stableId: String,
    val title: String,
    val contentUrl: String,
    val posterUrl: String?,
    val backdropUrl: String?,
    val mediaType: MediaType,
    val quality: String?,
    val language: String?,
    val rating: String?,
    val overview: String?,
    val addedAtMs: Long
)

data class SearchHistoryItem(
    val id: String,
    val query: String,
    val searchedAtMs: Long
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
