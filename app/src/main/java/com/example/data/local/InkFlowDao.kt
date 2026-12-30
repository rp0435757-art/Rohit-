package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface InkFlowDao {
    @Query("SELECT * FROM series WHERE inLibrary = 1 ORDER BY CASE WHEN lastReadAt > 0 THEN lastReadAt ELSE addedAt END DESC")
    fun observeLibrary(): Flow<List<SeriesEntity>>

    @Query("SELECT * FROM series WHERE lastReadAt > 0 ORDER BY lastReadAt DESC LIMIT 50")
    fun observeHistory(): Flow<List<SeriesEntity>>

    @Query("SELECT * FROM series WHERE id = :seriesId LIMIT 1")
    fun observeSeriesById(seriesId: String): Flow<SeriesEntity?>

    @Query("SELECT * FROM series WHERE id = :seriesId LIMIT 1")
    suspend fun getSeriesById(seriesId: String): SeriesEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSeries(series: SeriesEntity)

    @Query("UPDATE series SET inLibrary = :inLibrary, addedAt = :addedAt WHERE id = :seriesId")
    suspend fun updateInLibrary(seriesId: String, inLibrary: Boolean, addedAt: Long)

    @Query("UPDATE series SET preferredReadingMode = :mode WHERE id = :seriesId")
    suspend fun updatePreferredReadingMode(seriesId: String, mode: String?)

    @Query(
        """
        UPDATE series
        SET lastReadChapterId = :chapterId,
            lastReadChapterLabel = :chapterLabel,
            lastReadPageIndex = :pageIndex,
            lastReadTotalPages = :totalPages,
            lastReadAt = :timestamp
        WHERE id = :seriesId
        """
    )
    suspend fun updateSeriesProgress(
        seriesId: String,
        chapterId: String,
        chapterLabel: String,
        pageIndex: Int,
        totalPages: Int,
        timestamp: Long
    )

    @Query("UPDATE series SET totalChapters = :total, readChapters = :read WHERE id = :seriesId")
    suspend fun updateSeriesChapterCounts(seriesId: String, total: Int, read: Int)

    @Query("DELETE FROM series WHERE id = :seriesId")
    suspend fun deleteSeriesById(seriesId: String)

    @Query("SELECT * FROM chapters WHERE seriesId = :seriesId ORDER BY sortOrder DESC")
    fun observeChapters(seriesId: String): Flow<List<ChapterEntity>>

    @Query("SELECT * FROM chapters WHERE seriesId = :seriesId ORDER BY sortOrder DESC")
    suspend fun getChaptersForSeries(seriesId: String): List<ChapterEntity>

    @Query("SELECT * FROM chapters WHERE id = :chapterId LIMIT 1")
    suspend fun getChapterById(chapterId: String): ChapterEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChapters(chapters: List<ChapterEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChapter(chapter: ChapterEntity)

    @Query("UPDATE chapters SET lastPageIndex = :pageIndex, pageCount = CASE WHEN :totalPages > 0 THEN :totalPages ELSE pageCount END, isRead = :isRead, lastReadAt = :timestamp WHERE id = :chapterId")
    suspend fun updateChapterProgress(
        chapterId: String,
        pageIndex: Int,
        totalPages: Int,
        isRead: Boolean,
        timestamp: Long
    )

    @Query("UPDATE chapters SET isRead = :isRead WHERE id = :chapterId")
    suspend fun setChapterRead(chapterId: String, isRead: Boolean)

    @Query("UPDATE chapters SET isRead = 1 WHERE seriesId = :seriesId")
    suspend fun markAllChaptersRead(seriesId: String)

    @Query("SELECT COUNT(*) FROM chapters WHERE seriesId = :seriesId")
    suspend fun countChapters(seriesId: String): Int

    @Query("SELECT COUNT(*) FROM chapters WHERE seriesId = :seriesId AND isRead = 1")
    suspend fun countReadChapters(seriesId: String): Int

    @Query("UPDATE series SET lastReadAt = 0, lastReadChapterId = NULL, lastReadChapterLabel = NULL, lastReadPageIndex = 0, lastReadTotalPages = 0")
    suspend fun clearAllHistory()

    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    fun observeAllBookmarks(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE seriesId = :seriesId ORDER BY createdAt DESC")
    fun observeBookmarksForSeries(seriesId: String): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE chapterId = :chapterId AND pageIndex = :pageIndex LIMIT 1")
    suspend fun findBookmark(chapterId: String, pageIndex: Int): BookmarkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity): Long

    @Query("DELETE FROM bookmarks WHERE id = :bookmarkId")
    suspend fun deleteBookmarkById(bookmarkId: Long)
}
