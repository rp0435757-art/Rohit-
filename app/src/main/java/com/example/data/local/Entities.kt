package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "series")
data class SeriesEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val author: String,
    val artist: String,
    val coverSource: String?,
    val originType: String,
    val status: String,
    val year: Int?,
    val tagsCsv: String,
    val isLocal: Boolean,
    val inLibrary: Boolean,
    val totalChapters: Int = 0,
    val readChapters: Int = 0,
    val lastReadChapterId: String? = null,
    val lastReadChapterLabel: String? = null,
    val lastReadPageIndex: Int = 0,
    val lastReadTotalPages: Int = 0,
    val lastReadAt: Long = 0L,
    val addedAt: Long = System.currentTimeMillis(),
    val preferredReadingMode: String? = null
)

@Entity(
    tableName = "chapters",
    foreignKeys = [
        ForeignKey(
            entity = SeriesEntity::class,
            parentColumns = ["id"],
            childColumns = ["seriesId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("seriesId")]
)
data class ChapterEntity(
    @PrimaryKey val id: String,
    val seriesId: String,
    val title: String,
    val chapterNumber: String,
    val volume: String?,
    val scanlator: String,
    val pageCount: Int,
    val publishedAt: String?,
    val isLocal: Boolean,
    val localPath: String?,
    val sortOrder: Float,
    val isRead: Boolean = false,
    val lastPageIndex: Int = 0,
    val lastReadAt: Long = 0L
)

@Entity(
    tableName = "bookmarks",
    foreignKeys = [
        ForeignKey(
            entity = SeriesEntity::class,
            parentColumns = ["id"],
            childColumns = ["seriesId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("seriesId")]
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val seriesId: String,
    val seriesTitle: String,
    val chapterId: String,
    val chapterLabel: String,
    val pageIndex: Int,
    val totalPages: Int,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
