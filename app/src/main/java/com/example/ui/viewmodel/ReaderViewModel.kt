package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.ChapterEntity
import com.example.data.local.SeriesEntity
import com.example.data.model.OriginType
import com.example.data.model.ReaderBackground
import com.example.data.model.ReadingMode
import com.example.data.repository.InkFlowRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReaderUiState(
    val series: SeriesEntity? = null,
    val chapter: ChapterEntity? = null,
    val allChaptersAsc: List<ChapterEntity> = emptyList(),
    val pages: List<String> = emptyList(),
    val currentPage: Int = 0,
    val readingMode: ReadingMode = ReadingMode.WEBTOON,
    val background: ReaderBackground = ReaderBackground.OLED_BLACK,
    val keepScreenOn: Boolean = true,
    val tapNavigation: Boolean = true,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val isCurrentPageBookmarked: Boolean = false,
    val hasPrevChapter: Boolean = false,
    val hasNextChapter: Boolean = false
)

class ReaderViewModel(
    private val seriesId: String,
    initialChapterId: String,
    private val initialPage: Int?,
    private val repository: InkFlowRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReaderUiState())
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    private var bookmarkedPagesForChapter: Set<Int> = emptySet()

    init {
        loadChapter(initialChapterId, initialPage)
    }

    fun loadChapter(chapterId: String, jumpToPage: Int? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val prefs = repository.preferencesFlow.first()
            val series = repository.getSeriesById(seriesId)
            val chaptersAsc = repository.getChaptersForSeries(seriesId).sortedBy { it.sortOrder }
            val chapter = chaptersAsc.firstOrNull { it.id == chapterId }
            if (chapter == null) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = "Chapter not found")
                }
                return@launch
            }

            val origin = OriginType.fromStorage(series?.originType)
            val mode = series?.preferredReadingMode?.let { ReadingMode.fromStorage(it) }
                ?: prefs.defaultModeFor(origin)

            val idx = chaptersAsc.indexOfFirst { it.id == chapterId }
            val bookmarks = repository.observeBookmarks(seriesId).first()
                .filter { it.chapterId == chapterId }
                .map { it.pageIndex }
                .toSet()
            bookmarkedPagesForChapter = bookmarks

            repository.loadChapterPages(chapter, prefs.dataSaver)
                .onSuccess { pageList ->
                    val startPage = (jumpToPage ?: chapter.lastPageIndex)
                        .coerceIn(0, (pageList.size - 1).coerceAtLeast(0))
                    _uiState.value = ReaderUiState(
                        series = series,
                        chapter = chapter,
                        allChaptersAsc = chaptersAsc,
                        pages = pageList,
                        currentPage = startPage,
                        readingMode = mode,
                        background = prefs.readerBackground,
                        keepScreenOn = prefs.keepScreenOn,
                        tapNavigation = prefs.tapNavigation,
                        isLoading = false,
                        errorMessage = null,
                        isCurrentPageBookmarked = startPage in bookmarks,
                        hasPrevChapter = idx > 0,
                        hasNextChapter = idx in 0 until chaptersAsc.lastIndex
                    )
                    persistProgress(series, chapter, startPage, pageList.size)
                }
                .onFailure { err ->
                    _uiState.value = ReaderUiState(
                        series = series,
                        chapter = chapter,
                        allChaptersAsc = chaptersAsc,
                        readingMode = mode,
                        background = prefs.readerBackground,
                        keepScreenOn = prefs.keepScreenOn,
                        tapNavigation = prefs.tapNavigation,
                        isLoading = false,
                        errorMessage = err.message ?: "Failed to load chapter pages",
                        hasPrevChapter = idx > 0,
                        hasNextChapter = idx in 0 until chaptersAsc.lastIndex
                    )
                }
        }
    }

    fun onPageChanged(pageIndex: Int) {
        val state = _uiState.value
        val clamped = pageIndex.coerceIn(0, (state.pages.size - 1).coerceAtLeast(0))
        if (clamped == state.currentPage) return
        _uiState.update {
            it.copy(
                currentPage = clamped,
                isCurrentPageBookmarked = clamped in bookmarkedPagesForChapter
            )
        }
        val ch = state.chapter ?: return
        viewModelScope.launch {
            persistProgress(state.series, ch, clamped, state.pages.size)
        }
    }

    fun setReadingMode(mode: ReadingMode) {
        _uiState.update { it.copy(readingMode = mode) }
        viewModelScope.launch {
            repository.updatePreferredReadingMode(seriesId, mode)
        }
    }

    fun setBackground(bg: ReaderBackground) {
        _uiState.update { it.copy(background = bg) }
        viewModelScope.launch {
            repository.setReaderBackground(bg)
        }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        _uiState.update { it.copy(keepScreenOn = enabled) }
        viewModelScope.launch {
            repository.setKeepScreenOn(enabled)
        }
    }

    fun toggleBookmarkCurrentPage() {
        val state = _uiState.value
        val ch = state.chapter ?: return
        val seriesTitle = state.series?.title ?: ch.title
        viewModelScope.launch {
            val isNowBookmarked = repository.toggleBookmark(
                seriesId = seriesId,
                seriesTitle = seriesTitle,
                chapterId = ch.id,
                chapterLabel = ch.title,
                pageIndex = state.currentPage,
                totalPages = state.pages.size
            )
            bookmarkedPagesForChapter = if (isNowBookmarked) {
                bookmarkedPagesForChapter + state.currentPage
            } else {
                bookmarkedPagesForChapter - state.currentPage
            }
            _uiState.update { it.copy(isCurrentPageBookmarked = isNowBookmarked) }
        }
    }

    fun openPrevChapter() {
        val state = _uiState.value
        val ch = state.chapter ?: return
        val idx = state.allChaptersAsc.indexOfFirst { it.id == ch.id }
        if (idx > 0) {
            loadChapter(state.allChaptersAsc[idx - 1].id, 0)
        }
    }

    fun openNextChapter() {
        val state = _uiState.value
        val ch = state.chapter ?: return
        val idx = state.allChaptersAsc.indexOfFirst { it.id == ch.id }
        if (idx in 0 until state.allChaptersAsc.lastIndex) {
            loadChapter(state.allChaptersAsc[idx + 1].id, 0)
        }
    }

    fun retry() {
        val chId = _uiState.value.chapter?.id ?: return
        loadChapter(chId, _uiState.value.currentPage)
    }

    private suspend fun persistProgress(
        series: SeriesEntity?,
        chapter: ChapterEntity,
        pageIndex: Int,
        totalPages: Int
    ) {
        if (series == null) return
        repository.saveReadingProgress(
            seriesId = series.id,
            chapterId = chapter.id,
            chapterLabel = chapter.title,
            pageIndex = pageIndex,
            totalPages = totalPages
        )
    }

    class Factory(
        private val seriesId: String,
        private val chapterId: String,
        private val initialPage: Int?,
        private val repository: InkFlowRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ReaderViewModel(seriesId, chapterId, initialPage, repository) as T
        }
    }
}
