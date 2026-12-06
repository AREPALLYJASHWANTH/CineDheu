package com.example.data.remote

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class HomeResponseDto(
    val source: String? = null,
    val url: String? = null,
    val totalSections: Int? = null,
    val ottAllUrl: String? = null,
    val ottPlatforms: List<OttPlatformDto> = emptyList(),
    val sections: List<HomeSectionDto> = emptyList(),
    val genres: List<CategoryLinkDto> = emptyList(),
    val languages: List<CategoryLinkDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class HomeSectionDto(
    val id: String = "",
    val title: String = "",
    val viewMore: String? = null,
    val count: Int? = null,
    val items: List<CatalogueItemDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class CatalogueItemDto(
    val title: String = "",
    val link: String = "",
    val image: String? = null,
    val type: String? = null,
    val quality: String? = null,
    val language: String? = null,
    val views: String? = null,
    val uploadTime: String? = null,
    val isPinned: Boolean? = null,
    val seasonTag: String? = null,
    val episodeTag: String? = null,
    val rating: String? = null,
    val source: String? = null
)

@JsonClass(generateAdapter = true)
data class OttPlatformDto(
    val name: String = "",
    val slug: String = "",
    val url: String = "",
    val logoUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class OttResponseDto(
    val source: String? = null,
    val ott: String? = null,
    val url: String? = null,
    val total: Int? = null,
    val results: List<CatalogueItemDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class CategoryLinkDto(
    val name: String = "",
    val url: String = ""
)

@JsonClass(generateAdapter = true)
data class DetailsResponseDto(
    val source: String? = null,
    val url: String? = null,
    val title: String? = null,
    val subtitle: String? = null,
    val tagline: String? = null,
    val type: String? = null,
    val status: String? = null,
    val poster: String? = null,
    val backdrop: String? = null,
    val synopsis: String? = null,
    val rating: String? = null,
    val tmdbRating: String? = null,
    val voteCount: Int? = null,
    val releaseYear: String? = null,
    val releaseDate: String? = null,
    val duration: String? = null,
    val certification: String? = null,
    val director: String? = null,
    val studios: List<String> = emptyList(),
    val quality: String? = null,
    val resolution: String? = null,
    val country: String? = null,
    val totalEpisodes: Int? = null,
    val totalSeasons: Int? = null,
    val seasonTag: String? = null,
    val genres: List<String> = emptyList(),
    val languages: List<String> = emptyList(),
    val trailerYoutubeId: String? = null,
    val trailerUrl: String? = null,
    val cast: List<CastMemberDto> = emptyList(),
    val screenshots: List<String> = emptyList(),
    val related: List<CatalogueItemDto> = emptyList(),
    val communityVerdict: CommunityVerdictDto? = null
)

@JsonClass(generateAdapter = true)
data class CastMemberDto(
    val name: String = "",
    val role: String? = null,
    val image: String? = null
)

@JsonClass(generateAdapter = true)
data class CommunityVerdictDto(
    val score: Double? = null,
    val label: String? = null,
    val totalVotes: Int? = null,
    val mustWatch: Int? = null,
    val good: Int? = null,
    val average: Int? = null
)

@JsonClass(generateAdapter = true)
data class EpisodesResponseDto(
    val metadata: DetailsResponseDto? = null,
    val seasons: List<SeasonDto> = emptyList(),
    val episodes: List<EpisodeDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class SeasonDto(
    val name: String = "",
    val seasonNum: String = "",
    val episodeCount: Int? = null,
    val episodes: List<EpisodeDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class EpisodeDto(
    val id: String = "",
    val epNum: String = "",
    val season: String = "",
    val title: String = "",
    val link: String = "",
    val image: String? = null,
    val sourcesCount: Int? = null
)

@JsonClass(generateAdapter = true)
data class StreamsResponseDto(
    val title: String? = null,
    val episodeId: String? = null,
    val posterImage: String? = null,
    val thumbnailImage: String? = null,
    val metadata: DetailsResponseDto? = null,
    val streams: List<StreamItemDto> = emptyList(),
    val downloads: List<DownloadItemDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class StreamItemDto(
    val server: String = "",
    val language: String? = null,
    val quality: String? = null,
    val type: String? = null,
    val fileName: String? = null,
    val link: String = "",
    val downloadUrl: String? = null,
    val externalAudio: List<ExternalAudioDto> = emptyList(),
    val subtitles: List<ExternalSubtitleDto> = emptyList(),
    val isBypassed: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class ExternalAudioDto(
    val label: String = "",
    val language: String? = null,
    val url: String = ""
)

@JsonClass(generateAdapter = true)
data class ExternalSubtitleDto(
    val label: String = "",
    val language: String? = null,
    val url: String = "",
    val format: String? = null
)

@JsonClass(generateAdapter = true)
data class DownloadItemDto(
    val server: String = "",
    val language: String? = null,
    val quality: String? = null,
    val fileName: String? = null,
    val link: String = "",
    val isDirect: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class SearchResponseDto(
    val source: String? = null,
    val query: String? = null,
    val total: Int? = null,
    val results: List<CatalogueItemDto> = emptyList()
)
