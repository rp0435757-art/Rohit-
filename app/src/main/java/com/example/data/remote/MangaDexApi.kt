package com.example.data.remote

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface MangaDexApi {
    @GET("manga")
    suspend fun searchManga(
        @Query("title") title: String? = null,
        @Query("originalLanguage[]") originalLanguages: List<String>? = null,
        @Query("contentRating[]") contentRatings: List<String> = listOf("safe"),
        @Query("status[]") statuses: List<String>? = null,
        @Query("availableTranslatedLanguage[]") availableLanguages: List<String> = listOf("en"),
        @Query("includes[]") includes: List<String> = listOf("cover_art", "author", "artist"),
        @Query("order[followedCount]") orderFollowedCount: String = "desc",
        @Query("limit") limit: Int = 24,
        @Query("offset") offset: Int = 0
    ): MangaListResponse

    @GET("manga/{id}")
    suspend fun getMangaById(
        @Path("id") id: String,
        @Query("includes[]") includes: List<String> = listOf("cover_art", "author", "artist")
    ): SingleMangaResponse

    @GET("manga/{id}/feed")
    suspend fun getChapterFeed(
        @Path("id") id: String,
        @Query("translatedLanguage[]") translatedLanguages: List<String> = listOf("en"),
        @Query("contentRating[]") contentRatings: List<String> = listOf("safe", "suggestive"),
        @Query("includes[]") includes: List<String> = listOf("scanlation_group"),
        @Query("order[chapter]") orderChapter: String = "desc",
        @Query("limit") limit: Int = 100,
        @Query("offset") offset: Int = 0
    ): ChapterFeedResponse

    @GET("at-home/server/{chapterId}")
    suspend fun getChapterPages(
        @Path("chapterId") chapterId: String
    ): AtHomeResponse

    companion object {
        const val BASE_URL = "https://api.mangadex.org/"
        const val UPLOADS_BASE_URL = "https://uploads.mangadex.org"
        const val USER_AGENT = "InkFlowReader/1.0 (Android)"
    }
}
