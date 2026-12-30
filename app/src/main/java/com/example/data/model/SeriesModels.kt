package com.example.data.model

enum class OriginType(val label: String, val badgeCode: String) {
    MANGA("Manga", "JP"),
    MANHWA("Manhwa", "KR"),
    MANHUA("Manhua", "CN"),
    LOCAL("Local", "CBZ");

    companion object {
        fun fromOriginalLanguage(lang: String?): OriginType = when (lang?.lowercase()) {
            "ko", "ko-ro" -> MANHWA
            "zh", "zh-hk", "zh-ro" -> MANHUA
            else -> MANGA
        }

        fun fromStorage(raw: String?): OriginType =
            entries.firstOrNull { it.name == raw } ?: MANGA
    }
}

enum class ReadingMode(val label: String, val shortLabel: String) {
    WEBTOON("Webtoon Scroll", "Webtoon"),
    PAGED_RTL("Paged · Right to Left", "RTL"),
    PAGED_LTR("Paged · Left to Right", "LTR");

    companion object {
        fun fromStorage(raw: String?): ReadingMode =
            entries.firstOrNull { it.name == raw } ?: WEBTOON
    }
}

enum class ReaderBackground(val label: String) {
    OLED_BLACK("True Black"),
    CHARCOAL("Charcoal"),
    WARM_PAPER("Warm Paper");

    companion object {
        fun fromStorage(raw: String?): ReaderBackground =
            entries.firstOrNull { it.name == raw } ?: OLED_BLACK
    }
}

enum class LibrarySort(val label: String) {
    RECENTLY_READ("Recently Read"),
    TITLE("Title A–Z"),
    UNREAD("Unread Count"),
    DATE_ADDED("Date Added")
}

data class CatalogSeries(
    val id: String,
    val title: String,
    val description: String,
    val author: String,
    val artist: String,
    val coverUrl: String?,
    val originType: OriginType,
    val status: String,
    val year: Int?,
    val contentRating: String,
    val tags: List<String>,
    val isLocal: Boolean = false
)

data class ChapterSummary(
    val id: String,
    val seriesId: String,
    val title: String,
    val chapterNumber: String,
    val volume: String?,
    val scanlator: String,
    val pageCount: Int,
    val publishedAt: String?,
    val isLocal: Boolean,
    val localPath: String? = null,
    val isRead: Boolean = false,
    val lastPageIndex: Int = 0
)

data class AppPreferences(
    val darkTheme: Boolean = true,
    val defaultMangaMode: ReadingMode = ReadingMode.PAGED_RTL,
    val defaultManhwaMode: ReadingMode = ReadingMode.WEBTOON,
    val defaultManhuaMode: ReadingMode = ReadingMode.WEBTOON,
    val readerBackground: ReaderBackground = ReaderBackground.OLED_BLACK,
    val keepScreenOn: Boolean = true,
    val tapNavigation: Boolean = true,
    val dataSaver: Boolean = false,
    val includeSuggestive: Boolean = false
) {
    fun defaultModeFor(originType: OriginType): ReadingMode = when (originType) {
        OriginType.MANGA -> defaultMangaMode
        OriginType.MANHWA -> defaultManhwaMode
        OriginType.MANHUA -> defaultManhuaMode
        OriginType.LOCAL -> defaultManhwaMode
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
