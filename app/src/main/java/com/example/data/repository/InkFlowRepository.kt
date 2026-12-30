package com.example.data.repository

import android.net.Uri
import com.example.data.local.BookmarkEntity
import com.example.data.local.ChapterEntity
import com.example.data.local.InkFlowDao
import com.example.data.local.LocalComicImporter
import com.example.data.local.PreferencesRepository
import com.example.data.local.SeriesEntity
import com.example.data.model.AppPreferences
import com.example.data.model.CatalogSeries
import com.example.data.model.ChapterSummary
import com.example.data.model.OriginType
import com.example.data.model.ReaderBackground
import com.example.data.model.ReadingMode
import com.example.data.remote.ChapterDataDto
import com.example.data.remote.MangaDataDto
import com.example.data.remote.MangaDexApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class InkFlowRepository(
    private val dao: InkFlowDao,
    private val api: MangaDexApi,
    private val preferencesRepository: PreferencesRepository,
    val localImporter: LocalComicImporter
) {
    val libraryFlow: Flow<List<SeriesEntity>> = dao.observeLibrary()
    val historyFlow: Flow<List<SeriesEntity>> = dao.observeHistory()
    val allBookmarksFlow: Flow<List<BookmarkEntity>> = dao.observeAllBookmarks()
    val preferencesFlow: Flow<AppPreferences> = preferencesRepository.preferencesFlow

    fun observeSeries(seriesId: String): Flow<SeriesEntity?> = dao.observeSeriesById(seriesId)
    fun observeChapters(seriesId: String): Flow<List<ChapterEntity>> = dao.observeChapters(seriesId)
    fun observeBookmarks(seriesId: String): Flow<List<BookmarkEntity>> = dao.observeBookmarksForSeries(seriesId)

    suspend fun getSeriesById(seriesId: String): SeriesEntity? = dao.getSeriesById(seriesId)
    suspend fun getChaptersForSeries(seriesId: String): List<ChapterEntity> = dao.getChaptersForSeries(seriesId)

    suspend fun discoverCatalog(
        query: String,
        originFilter: OriginType?,
        statusFilter: String?,
        includeSuggestive: Boolean,
        offset: Int = 0
    ): Result<List<CatalogSeries>> = withContext(Dispatchers.IO) {
        runCatching {
            val languages = when (originFilter) {
                OriginType.MANGA -> listOf("ja")
                OriginType.MANHWA -> listOf("ko")
                OriginType.MANHUA -> listOf("zh", "zh-hk")
                OriginType.LOCAL, null -> listOf("ja", "ko", "zh", "zh-hk")
            }
            val ratings = buildList {
                add("safe")
                if (includeSuggestive) add("suggestive")
            }
            val statuses = statusFilter?.takeIf { it.isNotBlank() }?.let { listOf(it) }
            val response = api.searchManga(
                title = query.trim().takeIf { it.isNotEmpty() },
                originalLanguages = languages,
                contentRatings = ratings,
                statuses = statuses,
                offset = offset,
                limit = 24
            )
            response.data.map { it.toCatalogSeries() }
        }
    }

    suspend fun fetchAndCacheSeriesDetail(seriesId: String): Result<SeriesEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                val existing = dao.getSeriesById(seriesId)
                if (existing != null && existing.isLocal) {
                    return@runCatching existing
                }
                val dto = api.getMangaById(seriesId).data ?: error("Series not found")
                val catalog = dto.toCatalogSeries()
                val entity = catalog.toSeriesEntity(
                    inLibrary = existing?.inLibrary ?: false,
                    existing = existing
                )
                dao.upsertSeries(entity)
                entity
            }
        }

    suspend fun cacheCatalogSeriesPreview(series: CatalogSeries): SeriesEntity =
        withContext(Dispatchers.IO) {
            val existing = dao.getSeriesById(series.id)
            val entity = series.toSeriesEntity(
                inLibrary = existing?.inLibrary ?: false,
                existing = existing
            )
            dao.upsertSeries(entity)
            entity
        }

    suspend fun refreshChapters(
        seriesId: String,
        includeSuggestive: Boolean
    ): Result<List<ChapterEntity>> = withContext(Dispatchers.IO) {
        runCatching {
            val series = dao.getSeriesById(seriesId)
            if (series?.isLocal == true) {
                return@runCatching dao.getChaptersForSeries(seriesId)
            }
            val existingMap = dao.getChaptersForSeries(seriesId).associateBy { it.id }
            val ratings = buildList {
                add("safe")
                if (includeSuggestive) add("suggestive")
            }
            val feed = api.getChapterFeed(
                id = seriesId,
                contentRatings = ratings,
                limit = 100
            )
            val entities = feed.data
                .filter { dto ->
                    val attrs = dto.attributes
                    attrs != null && attrs.pages > 0 && attrs.externalUrl.isNullOrBlank()
                }
                .map { dto ->
                    val prev = existingMap[dto.id]
                    dto.toChapterEntity(seriesId, prev)
                }
                // Deduplicate identical chapter numbers preferring most pages / latest entry
                .distinctBy { it.chapterNumber.ifBlank { it.id } }
                .sortedByDescending { it.sortOrder }

            if (entities.isNotEmpty()) {
                dao.upsertChapters(entities)
                val readCount = dao.countReadChapters(seriesId)
                dao.updateSeriesChapterCounts(seriesId, entities.size, readCount)
            }
            dao.getChaptersForSeries(seriesId)
        }
    }

    suspend fun loadChapterPages(
        chapter: ChapterEntity,
        dataSaver: Boolean
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            if (chapter.isLocal) {
                val files = localImporter.loadLocalChapterPages(chapter).getOrThrow()
                files.map { it.absolutePath }
            } else {
                val response = api.getChapterPages(chapter.id)
                val ch = response.chapter ?: error("Chapter pages unavailable")
                val files = if (dataSaver && ch.dataSaver.isNotEmpty()) {
                    ch.dataSaver
                } else {
                    ch.data
                }
                val quality = if (dataSaver && ch.dataSaver.isNotEmpty()) "data-saver" else "data"
                if (files.isEmpty()) error("No pages available for this chapter")
                files.map { fileName -> "${response.baseUrl}/$quality/${ch.hash}/$fileName" }
            }
        }
    }

    suspend fun toggleLibraryStatus(series: SeriesEntity): Boolean = withContext(Dispatchers.IO) {
        val next = !series.inLibrary
        dao.updateInLibrary(series.id, next, System.currentTimeMillis())
        next
    }

    suspend fun updatePreferredReadingMode(seriesId: String, mode: ReadingMode?) =
        withContext(Dispatchers.IO) {
            dao.updatePreferredReadingMode(seriesId, mode?.name)
        }

    suspend fun saveReadingProgress(
        seriesId: String,
        chapterId: String,
        chapterLabel: String,
        pageIndex: Int,
        totalPages: Int
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val isCompleted = totalPages > 0 && pageIndex >= totalPages - 1
        val existingChapter = dao.getChapterById(chapterId)
        val alreadyRead = existingChapter?.isRead == true
        dao.updateChapterProgress(
            chapterId = chapterId,
            pageIndex = pageIndex,
            totalPages = totalPages,
            isRead = alreadyRead || isCompleted,
            timestamp = now
        )
        dao.updateSeriesProgress(
            seriesId = seriesId,
            chapterId = chapterId,
            chapterLabel = chapterLabel,
            pageIndex = pageIndex,
            totalPages = totalPages,
            timestamp = now
        )
        val total = dao.countChapters(seriesId)
        val read = dao.countReadChapters(seriesId)
        dao.updateSeriesChapterCounts(seriesId, total, read)
    }

    suspend fun toggleChapterRead(seriesId: String, chapterId: String, isRead: Boolean) =
        withContext(Dispatchers.IO) {
            dao.setChapterRead(chapterId, isRead)
            val total = dao.countChapters(seriesId)
            val read = dao.countReadChapters(seriesId)
            dao.updateSeriesChapterCounts(seriesId, total, read)
        }

    suspend fun markAllRead(seriesId: String) = withContext(Dispatchers.IO) {
        dao.markAllChaptersRead(seriesId)
        val total = dao.countChapters(seriesId)
        dao.updateSeriesChapterCounts(seriesId, total, total)
    }

    suspend fun toggleBookmark(
        seriesId: String,
        seriesTitle: String,
        chapterId: String,
        chapterLabel: String,
        pageIndex: Int,
        totalPages: Int
    ): Boolean = withContext(Dispatchers.IO) {
        val existing = dao.findBookmark(chapterId, pageIndex)
        if (existing != null) {
            dao.deleteBookmarkById(existing.id)
            false
        } else {
            dao.insertBookmark(
                BookmarkEntity(
                    seriesId = seriesId,
                    seriesTitle = seriesTitle,
                    chapterId = chapterId,
                    chapterLabel = chapterLabel,
                    pageIndex = pageIndex,
                    totalPages = totalPages
                )
            )
            true
        }
    }

    suspend fun deleteBookmark(bookmarkId: Long) = withContext(Dispatchers.IO) {
        dao.deleteBookmarkById(bookmarkId)
    }

    suspend fun importLocalCbz(
        uri: Uri,
        title: String? = null,
        originTag: String = OriginType.LOCAL.name
    ): Result<SeriesEntity> = withContext(Dispatchers.IO) {
        localImporter.importCbz(uri, title, originTag).map { imported ->
            dao.upsertSeries(imported.series)
            dao.upsertChapter(imported.chapter)
            imported.series
        }
    }

    suspend fun importLocalImages(
        uris: List<Uri>,
        title: String,
        originTag: String = OriginType.LOCAL.name
    ): Result<SeriesEntity> = withContext(Dispatchers.IO) {
        localImporter.importImagesAsChapter(uris, title, originTag).map { imported ->
            dao.upsertSeries(imported.series)
            dao.upsertChapter(imported.chapter)
            imported.series
        }
    }

    suspend fun addChapterImagesToSeries(
        seriesId: String,
        uris: List<Uri>,
        chapterNumber: String,
        chapterTitle: String
    ): Result<ChapterEntity> = withContext(Dispatchers.IO) {
        localImporter.appendImagesChapterToSeries(seriesId, uris, chapterNumber, chapterTitle)
            .map { chapter ->
                dao.upsertChapter(chapter)
                val total = dao.countChapters(seriesId)
                val read = dao.countReadChapters(seriesId)
                dao.updateSeriesChapterCounts(seriesId, total, read)
                chapter
            }
    }

    suspend fun deleteSeries(seriesId: String) = withContext(Dispatchers.IO) {
        val series = dao.getSeriesById(seriesId) ?: return@withContext
        val chapters = dao.getChaptersForSeries(seriesId)
        localImporter.deleteLocalFilesForSeries(series, chapters)
        dao.deleteSeriesById(seriesId)
    }

    suspend fun clearHistory() = withContext(Dispatchers.IO) {
        dao.clearAllHistory()
    }

    suspend fun setDarkTheme(enabled: Boolean) = preferencesRepository.setDarkTheme(enabled)
    suspend fun setDefaultMangaMode(mode: ReadingMode) = preferencesRepository.setDefaultMangaMode(mode)
    suspend fun setDefaultManhwaMode(mode: ReadingMode) = preferencesRepository.setDefaultManhwaMode(mode)
    suspend fun setDefaultManhuaMode(mode: ReadingMode) = preferencesRepository.setDefaultManhuaMode(mode)
    suspend fun setReaderBackground(bg: ReaderBackground) = preferencesRepository.setReaderBackground(bg)
    suspend fun setKeepScreenOn(enabled: Boolean) = preferencesRepository.setKeepScreenOn(enabled)
    suspend fun setTapNavigation(enabled: Boolean) = preferencesRepository.setTapNavigation(enabled)
    suspend fun setDataSaver(enabled: Boolean) = preferencesRepository.setDataSaver(enabled)
    suspend fun setIncludeSuggestive(enabled: Boolean) = preferencesRepository.setIncludeSuggestive(enabled)

    private fun MangaDataDto.toCatalogSeries(): CatalogSeries {
        val attrs = attributes
        val title = attrs?.title?.get("en")
            ?: attrs?.title?.values?.firstOrNull()
            ?: attrs?.altTitles?.firstNotNullOfOrNull { it["en"] }
            ?: "Untitled"

        val description = attrs?.description?.get("en")
            ?: attrs?.description?.values?.firstOrNull()
            ?: ""

        val coverFileName = relationships.firstOrNull { it.type == "cover_art" }
            ?.attributes?.fileName
        val coverUrl = coverFileName?.let {
            "${MangaDexApi.UPLOADS_BASE_URL}/covers/$id/$it.512.jpg"
        }

        val author = relationships.firstOrNull { it.type == "author" }
            ?.attributes?.name ?: "Unknown Author"
        val artist = relationships.firstOrNull { it.type == "artist" }
            ?.attributes?.name ?: author

        val tags = attrs?.tags
            ?.mapNotNull { it.attributes?.name?.get("en") }
            ?.take(8)
            .orEmpty()

        val status = attrs?.status?.replaceFirstChar { it.uppercase() } ?: "Ongoing"

        return CatalogSeries(
            id = id,
            title = title,
            description = description.replace(Regex("\\[([^]]+)]\\([^)]+\\)"), "$1"),
            author = author,
            artist = artist,
            coverUrl = coverUrl,
            originType = OriginType.fromOriginalLanguage(attrs?.originalLanguage),
            status = status,
            year = attrs?.year,
            contentRating = attrs?.contentRating ?: "safe",
            tags = tags
        )
    }

    private fun CatalogSeries.toSeriesEntity(
        inLibrary: Boolean,
        existing: SeriesEntity?
    ): SeriesEntity = SeriesEntity(
        id = id,
        title = title,
        description = description,
        author = author,
        artist = artist,
        coverSource = coverUrl ?: existing?.coverSource,
        originType = originType.name,
        status = status,
        year = year,
        tagsCsv = tags.joinToString(","),
        isLocal = isLocal,
        inLibrary = inLibrary,
        totalChapters = existing?.totalChapters ?: 0,
        readChapters = existing?.readChapters ?: 0,
        lastReadChapterId = existing?.lastReadChapterId,
        lastReadChapterLabel = existing?.lastReadChapterLabel,
        lastReadPageIndex = existing?.lastReadPageIndex ?: 0,
        lastReadTotalPages = existing?.lastReadTotalPages ?: 0,
        lastReadAt = existing?.lastReadAt ?: 0L,
        addedAt = existing?.addedAt ?: System.currentTimeMillis(),
        preferredReadingMode = existing?.preferredReadingMode
    )

    private fun ChapterDataDto.toChapterEntity(
        seriesId: String,
        existing: ChapterEntity?
    ): ChapterEntity {
        val attrs = attributes
        val chNum = attrs?.chapter?.trim().orEmpty()
        val rawTitle = attrs?.title?.trim().orEmpty()
        val label = when {
            chNum.isNotEmpty() && rawTitle.isNotEmpty() -> "Ch. $chNum — $rawTitle"
            chNum.isNotEmpty() -> "Chapter $chNum"
            rawTitle.isNotEmpty() -> rawTitle
            else -> "Oneshot"
        }
        val scanlator = relationships.firstOrNull { it.type == "scanlation_group" }
            ?.attributes?.name ?: "Community"

        return ChapterEntity(
            id = id,
            seriesId = seriesId,
            title = label,
            chapterNumber = chNum,
            volume = attrs?.volume,
            scanlator = scanlator,
            pageCount = attrs?.pages ?: 0,
            publishedAt = attrs?.publishAt?.take(10),
            isLocal = false,
            localPath = null,
            sortOrder = chNum.toFloatOrNull() ?: 0f,
            isRead = existing?.isRead ?: false,
            lastPageIndex = existing?.lastPageIndex ?: 0,
            lastReadAt = existing?.lastReadAt ?: 0L
        )
    }
}
