package com.example.data.remote

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class MangaListResponse(
    val result: String = "",
    val data: List<MangaDataDto> = emptyList(),
    val limit: Int = 0,
    val offset: Int = 0,
    val total: Int = 0
)

@JsonClass(generateAdapter = true)
data class SingleMangaResponse(
    val result: String = "",
    val data: MangaDataDto? = null
)

@JsonClass(generateAdapter = true)
data class MangaDataDto(
    val id: String,
    val type: String = "manga",
    val attributes: MangaAttributesDto? = null,
    val relationships: List<RelationshipDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class MangaAttributesDto(
    val title: Map<String, String> = emptyMap(),
    val altTitles: List<Map<String, String>> = emptyList(),
    val description: Map<String, String> = emptyMap(),
    val originalLanguage: String? = null,
    val status: String? = null,
    val year: Int? = null,
    val contentRating: String? = null,
    val tags: List<TagDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TagDto(
    val id: String = "",
    val attributes: TagAttributesDto? = null
)

@JsonClass(generateAdapter = true)
data class TagAttributesDto(
    val name: Map<String, String> = emptyMap(),
    val group: String? = null
)

@JsonClass(generateAdapter = true)
data class RelationshipDto(
    val id: String = "",
    val type: String = "",
    val attributes: RelationshipAttributesDto? = null
)

@JsonClass(generateAdapter = true)
data class RelationshipAttributesDto(
    val fileName: String? = null,
    val name: String? = null
)

@JsonClass(generateAdapter = true)
data class ChapterFeedResponse(
    val result: String = "",
    val data: List<ChapterDataDto> = emptyList(),
    val limit: Int = 0,
    val offset: Int = 0,
    val total: Int = 0
)

@JsonClass(generateAdapter = true)
data class ChapterDataDto(
    val id: String,
    val attributes: ChapterAttributesDto? = null,
    val relationships: List<RelationshipDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ChapterAttributesDto(
    val volume: String? = null,
    val chapter: String? = null,
    val title: String? = null,
    val translatedLanguage: String? = null,
    val pages: Int = 0,
    val externalUrl: String? = null,
    val publishAt: String? = null
)

@JsonClass(generateAdapter = true)
data class AtHomeResponse(
    val result: String = "",
    val baseUrl: String = "",
    val chapter: AtHomeChapterDto? = null
)

@JsonClass(generateAdapter = true)
data class AtHomeChapterDto(
    val hash: String = "",
    val data: List<String> = emptyList(),
    val dataSaver: List<String> = emptyList()
)
