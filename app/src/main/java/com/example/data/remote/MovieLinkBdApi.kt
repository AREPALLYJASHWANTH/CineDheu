package com.example.data.remote

import retrofit2.http.GET
import retrofit2.http.Query

interface MovieLinkBdApi {
    @GET("home")
    suspend fun getHome(): HomeResponseDto

    @GET("home")
    suspend fun getOttCatalogue(@Query("ott") ott: String): OttResponseDto

    @GET("details")
    suspend fun getDetails(@Query("url") url: String): DetailsResponseDto

    @GET("episodes")
    suspend fun getEpisodes(
        @Query("url") url: String,
        @Query("season") season: String? = null
    ): EpisodesResponseDto

    @GET("streams")
    suspend fun getStreams(
        @Query("url") url: String,
        @Query("ep") ep: String? = null
    ): StreamsResponseDto

    @GET("search")
    suspend fun search(@Query("q") query: String): SearchResponseDto
}
