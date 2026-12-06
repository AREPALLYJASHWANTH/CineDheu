package com.example.data.repository

import android.util.Log
import com.example.core.database.HomeCacheDao
import com.example.core.database.HomeCacheEntity
import com.example.data.remote.CatalogueItemDto
import com.example.data.remote.DetailsResponseDto
import com.example.data.remote.EpisodeDto
import com.example.data.remote.HomeResponseDto
import com.example.data.remote.MovieLinkBdApi
import com.example.data.remote.StreamsResponseDto
import com.example.domain.model.CastMember
import com.example.domain.model.CatalogueItem
import com.example.domain.model.CategoryLink
import com.example.domain.model.CommunityVerdict
import com.example.domain.model.DownloadOption
import com.example.domain.model.EpisodeItem
import com.example.domain.model.HomeCatalogue
import com.example.domain.model.HomeSection
import com.example.domain.model.MediaDetails
import com.example.domain.model.MediaType
import com.example.domain.model.OttPlatform
import com.example.domain.model.SeasonGroup
import com.example.domain.model.StreamSource
import com.example.domain.model.StreamsBundle
import com.example.domain.model.ExternalAudio
import com.example.domain.model.ExternalSubtitle
import com.example.domain.model.stableHashId
import com.squareup.moshi.Moshi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

class CatalogueRepository(
    private val api: MovieLinkBdApi,
    private val homeCacheDao: HomeCacheDao,
    private val moshi: Moshi
) {
    private val homeAdapter = moshi.adapter(HomeResponseDto::class.java)
    private val detailsCache = ConcurrentHashMap<String, MediaDetails>()

    @Volatile
    private var latestCatalogueItems: List<CatalogueItem> = emptyList()

    fun getCachedCatalogueSnapshot(): List<CatalogueItem> = latestCatalogueItems

    suspend fun clearCachedHome() = withContext(Dispatchers.IO) {
        detailsCache.clear()
        homeCacheDao.clearAll()
    }

    suspend fun getHome(forceRefresh: Boolean = false): Result<HomeCatalogue> =
        withContext(Dispatchers.IO) {
            try {
                val dto = api.getHome()
                runCatching {
                    val json = homeAdapter.toJson(dto)
                    homeCacheDao.upsertCache(
                        HomeCacheEntity(
                            cacheKey = HOME_CACHE_KEY,
                            payloadJson = json,
                            cachedAt = System.currentTimeMillis()
                        )
                    )
                }
                val mapped = mapHome(dto, fromCache = false)
                updateSnapshot(mapped)
                Result.success(mapped)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Home fetch failed, attempting Room cache fallback", e)
                val cached = runCatching { homeCacheDao.getCache(HOME_CACHE_KEY) }.getOrNull()
                val parsed = cached?.let { runCatching { homeAdapter.fromJson(it.payloadJson) }.getOrNull() }
                if (parsed != null) {
                    val mapped = mapHome(parsed, fromCache = true)
                    updateSnapshot(mapped)
                    Result.success(mapped)
                } else {
                    Result.failure(e)
                }
            }
        }

    suspend fun getOttCatalogue(ottSlug: String): Result<List<CatalogueItem>> =
        withContext(Dispatchers.IO) {
            try {
                val response = api.getOttCatalogue(ottSlug)
                Result.success(response.results.mapNotNull { mapItem(it) }.distinctBy { it.link })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "OTT fetch failed for $ottSlug", e)
                Result.failure(e)
            }
        }

    suspend fun search(query: String): Result<List<CatalogueItem>> =
        withContext(Dispatchers.IO) {
            try {
                val clean = query.trim()
                if (clean.isEmpty()) return@withContext Result.success(emptyList())
                val response = api.search(clean)
                Result.success(response.results.mapNotNull { mapItem(it) }.distinctBy { it.link })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Search failed for $query", e)
                Result.failure(e)
            }
        }

    suspend fun getDetails(url: String, forceRefresh: Boolean = false): Result<MediaDetails> =
        withContext(Dispatchers.IO) {
            if (!forceRefresh) {
                detailsCache[url]?.let { return@withContext Result.success(it) }
            }
            try {
                val dto = api.getDetails(url)
                val baseType = MediaType.fromRaw(dto.type)
                val isSeries = baseType == MediaType.SERIES ||
                    baseType == MediaType.ANIME ||
                    (dto.totalSeasons ?: 0) > 0 ||
                    (dto.totalEpisodes ?: 0) > 1

                val seasons = if (isSeries) {
                    runCatching { api.getEpisodes(url, null) }
                        .map { epResp -> mapSeasons(epResp.seasons, epResp.episodes) }
                        .getOrDefault(emptyList())
                } else {
                    emptyList()
                }

                val mapped = mapDetails(url, dto, seasons)
                detailsCache[url] = mapped
                Result.success(mapped)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Details fetch failed for $url", e)
                Result.failure(e)
            }
        }

    suspend fun getSeasonEpisodes(url: String, season: String?): Result<List<SeasonGroup>> =
        withContext(Dispatchers.IO) {
            try {
                val resp = api.getEpisodes(url, season)
                Result.success(mapSeasons(resp.seasons, resp.episodes))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun getStreams(url: String, episodeId: String? = null): Result<StreamsBundle> =
        withContext(Dispatchers.IO) {
            try {
                val resp = api.getStreams(url, episodeId)
                Result.success(mapStreams(resp))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Streams fetch failed for $url ep=$episodeId", e)
                Result.failure(e)
            }
        }

    suspend fun clearLocalCache() = withContext(Dispatchers.IO) {
        detailsCache.clear()
        homeCacheDao.clearAll()
    }

    private fun updateSnapshot(catalogue: HomeCatalogue) {
        latestCatalogueItems = (catalogue.featured + catalogue.sections.flatMap { it.items })
            .distinctBy { it.link }
            .take(80)
    }

    private fun mapHome(dto: HomeResponseDto, fromCache: Boolean): HomeCatalogue {
        val sections = dto.sections.mapNotNull { sec ->
            val items = sec.items.mapNotNull { mapItem(it) }.distinctBy { it.link }
            if (items.isEmpty()) null else HomeSection(
                id = sec.id.ifBlank { sec.title },
                title = sec.title.ifBlank { "Featured" },
                viewMore = sec.viewMore,
                items = items
            )
        }
        val allItems = sections.flatMap { it.items }
        val pinned = allItems.filter { it.pinned }.distinctBy { it.link }
        val featured = (if (pinned.isNotEmpty()) pinned else allItems.take(6)).take(8)
        return HomeCatalogue(
            featured = featured,
            ottPlatforms = dto.ottPlatforms.map {
                OttPlatform(
                    name = it.name,
                    slug = it.slug,
                    url = it.url,
                    logoUrl = normalizeImageUrl(it.logoUrl)
                )
            },
            sections = sections,
            genres = dto.genres.map { CategoryLink(it.name, it.url) },
            languages = dto.languages.map { CategoryLink(it.name, it.url) },
            fromCache = fromCache
        )
    }

    private fun mapItem(dto: CatalogueItemDto): CatalogueItem? {
        if (dto.title.isBlank() || dto.link.isBlank()) return null
        return CatalogueItem(
            stableId = stableHashId(dto.link),
            title = dto.title.trim(),
            link = dto.link.trim(),
            image = normalizeImageUrl(dto.image),
            mediaType = MediaType.fromRaw(dto.type),
            quality = dto.quality?.takeIf { it.isNotBlank() },
            language = dto.language?.takeIf { it.isNotBlank() },
            views = dto.views?.takeIf { it.isNotBlank() },
            uploadTime = dto.uploadTime?.takeIf { it.isNotBlank() },
            pinned = dto.isPinned == true,
            seasonTag = dto.seasonTag?.takeIf { it.isNotBlank() },
            episodeTag = dto.episodeTag?.takeIf { it.isNotBlank() },
            rating = dto.rating?.takeIf { it.isNotBlank() },
            source = dto.source
        )
    }

    private fun mapDetails(
        requestUrl: String,
        dto: DetailsResponseDto,
        seasons: List<SeasonGroup>
    ): MediaDetails {
        val canonicalUrl = dto.url?.takeIf { it.isNotBlank() } ?: requestUrl
        return MediaDetails(
            stableId = stableHashId(canonicalUrl),
            url = canonicalUrl,
            title = dto.title?.takeIf { it.isNotBlank() } ?: "Untitled",
            subtitle = dto.subtitle?.takeIf { it.isNotBlank() },
            tagline = dto.tagline?.takeIf { it.isNotBlank() },
            mediaType = MediaType.fromRaw(dto.type),
            status = dto.status?.takeIf { it.isNotBlank() },
            poster = normalizeImageUrl(dto.poster),
            backdrop = normalizeImageUrl(dto.backdrop) ?: normalizeImageUrl(dto.poster),
            synopsis = dto.synopsis?.takeIf { it.isNotBlank() },
            rating = dto.rating?.takeIf { it.isNotBlank() },
            tmdbRating = dto.tmdbRating?.takeIf { it.isNotBlank() },
            voteCount = dto.voteCount,
            releaseYear = dto.releaseYear?.takeIf { it.isNotBlank() },
            releaseDate = dto.releaseDate?.takeIf { it.isNotBlank() },
            duration = dto.duration?.takeIf { it.isNotBlank() },
            certification = dto.certification?.takeIf { it.isNotBlank() },
            director = dto.director?.takeIf { it.isNotBlank() },
            studios = dto.studios.filter { it.isNotBlank() },
            quality = dto.quality?.takeIf { it.isNotBlank() },
            resolution = dto.resolution?.takeIf { it.isNotBlank() },
            country = dto.country?.takeIf { it.isNotBlank() },
            totalEpisodes = dto.totalEpisodes,
            totalSeasons = dto.totalSeasons,
            genres = dto.genres.filter { it.isNotBlank() },
            languages = dto.languages.filter { it.isNotBlank() },
            trailerYoutubeId = dto.trailerYoutubeId?.takeIf { it.isNotBlank() },
            trailerUrl = dto.trailerUrl?.takeIf { it.isNotBlank() },
            cast = dto.cast.mapNotNull {
                if (it.name.isBlank()) null else CastMember(
                    name = it.name,
                    role = it.role.orEmpty(),
                    image = normalizeImageUrl(it.image)
                )
            },
            screenshots = dto.screenshots.mapNotNull { normalizeImageUrl(it) },
            related = dto.related.mapNotNull { mapItem(it) }.distinctBy { it.link },
            communityVerdict = dto.communityVerdict?.let {
                CommunityVerdict(
                    score = it.score ?: 0.0,
                    label = it.label.orEmpty(),
                    totalVotes = it.totalVotes ?: 0,
                    mustWatch = it.mustWatch ?: 0,
                    good = it.good ?: 0,
                    average = it.average ?: 0
                )
            },
            seasons = seasons
        )
    }

    private fun mapSeasons(
        seasonsDto: List<com.example.data.remote.SeasonDto>,
        flatEpisodesDto: List<EpisodeDto>
    ): List<SeasonGroup> {
        if (seasonsDto.isNotEmpty()) {
            return seasonsDto.mapIndexed { idx, s ->
                val seasonNum = s.seasonNum.ifBlank { (idx + 1).toString() }
                val eps = s.episodes.ifEmpty {
                    flatEpisodesDto.filter { it.season == seasonNum }
                }.mapNotNull { mapEpisode(it, seasonNum) }
                SeasonGroup(
                    name = s.name.ifBlank { "Season $seasonNum" },
                    seasonNum = seasonNum,
                    episodes = eps
                )
            }.filter { it.episodes.isNotEmpty() }
        }
        if (flatEpisodesDto.isNotEmpty()) {
            return flatEpisodesDto
                .groupBy { it.season.ifBlank { "1" } }
                .entries
                .sortedBy { it.key.toIntOrNull() ?: Int.MAX_VALUE }
                .map { (seasonNum, list) ->
                    SeasonGroup(
                        name = "Season $seasonNum",
                        seasonNum = seasonNum,
                        episodes = list.mapNotNull { mapEpisode(it, seasonNum) }
                    )
                }
        }
        return emptyList()
    }

    private fun mapEpisode(dto: EpisodeDto, fallbackSeason: String): EpisodeItem? {
        if (dto.link.isBlank()) return null
        val epNum = dto.epNum.ifBlank { "1" }
        val season = dto.season.ifBlank { fallbackSeason }
        return EpisodeItem(
            id = dto.id.ifBlank { stableHashId("${dto.link}:$season:$epNum") },
            epNum = epNum,
            season = season,
            title = dto.title.ifBlank { "Episode $epNum" },
            link = dto.link,
            image = normalizeImageUrl(dto.image),
            sourcesCount = dto.sourcesCount ?: 1
        )
    }

    private fun mapStreams(dto: StreamsResponseDto): StreamsBundle {
        val streams = dto.streams.mapNotNull { item ->
            if (item.link.isBlank()) null else StreamSource(
                server = item.server.ifBlank { "Server" },
                language = item.language?.takeIf { it.isNotBlank() },
                quality = item.quality?.takeIf { it.isNotBlank() },
                resolutionHeight = parseResolutionHeight(item.quality),
                type = item.type?.takeIf { it.isNotBlank() },
                fileName = item.fileName?.takeIf { it.isNotBlank() },
                link = item.link.trim(),
                downloadUrl = item.downloadUrl?.takeIf { it.isNotBlank() },
                externalAudio = item.externalAudio.filter { it.url.isNotBlank() }.map {
                    ExternalAudio(
                        label = it.label.ifBlank { it.language ?: "Audio" },
                        language = it.language.orEmpty(),
                        url = it.url
                    )
                },
                subtitles = item.subtitles.filter { it.url.isNotBlank() }.map {
                    ExternalSubtitle(
                        label = it.label.ifBlank { it.language ?: "Subtitle" },
                        language = it.language.orEmpty(),
                        url = it.url,
                        format = it.format
                    )
                },
                bypassed = item.isBypassed == true
            )
        }
        val downloads = dto.downloads.mapNotNull { dl ->
            if (dl.link.isBlank()) null else DownloadOption(
                server = dl.server.ifBlank { "Direct" },
                language = dl.language?.takeIf { it.isNotBlank() },
                quality = dl.quality?.takeIf { it.isNotBlank() },
                fileName = dl.fileName?.takeIf { it.isNotBlank() },
                link = dl.link.trim(),
                direct = dl.isDirect == true
            )
        }
        return StreamsBundle(
            title = dto.title,
            episodeId = dto.episodeId,
            posterImage = normalizeImageUrl(dto.posterImage),
            thumbnailImage = normalizeImageUrl(dto.thumbnailImage),
            streams = streams,
            downloads = downloads
        )
    }

    private fun parseResolutionHeight(quality: String?): Int {
        val q = quality.orEmpty().lowercase()
        return when {
            "2160" in q || "4k" in q -> 2160
            "1440" in q || "2k" in q -> 1440
            "1080" in q || "fhd" in q -> 1080
            "720" in q || "hd" in q -> 720
            "480" in q || "sd" in q -> 480
            "360" in q -> 360
            else -> 720
        }
    }

    private fun normalizeImageUrl(raw: String?): String? {
        val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return when {
            trimmed.startsWith("https://") -> trimmed
            trimmed.startsWith("http://") -> "https://" + trimmed.removePrefix("http://")
            trimmed.startsWith("//") -> "https:$trimmed"
            trimmed.startsWith("/") -> "https://code9xstudio.foxsapp.workers.dev$trimmed"
            else -> trimmed
        }
    }

    private companion object {
        const val TAG = "CatalogueRepo"
        const val HOME_CACHE_KEY = "home_v1"
    }
}
