package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.BookmarkEntity
import com.example.data.local.ChapterEntity
import com.example.data.local.SeriesEntity
import com.example.data.model.ReadingMode
import com.example.data.repository.InkFlowRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SeriesDetailViewModel(
    private val seriesId: String,
    private val repository: InkFlowRepository
) : ViewModel() {

    val series: StateFlow<SeriesEntity?> = repository.observeSeries(seriesId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val chapters: StateFlow<List<ChapterEntity>> = repository.observeChapters(seriesId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val bookmarks: StateFlow<List<BookmarkEntity>> = repository.observeBookmarks(seriesId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _sortAscending = MutableStateFlow(false)
    val sortAscending: StateFlow<Boolean> = _sortAscending.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _isRefreshing.value = true
            _errorMessage.value = null
            val current = repository.getSeriesById(seriesId)
            if (current == null || !current.isLocal) {
                repository.fetchAndCacheSeriesDetail(seriesId)
                    .onFailure { err ->
                        if (current == null) {
                            _errorMessage.value = err.message ?: "Failed to load series info"
                        }
                    }
                val prefs = repository.preferencesFlow.first()
                repository.refreshChapters(seriesId, prefs.includeSuggestive)
                    .onFailure { err ->
                        _errorMessage.value = err.message ?: "Could not load chapters"
                    }
            }
            _isRefreshing.value = false
        }
    }

    fun toggleSortOrder() {
        _sortAscending.value = !_sortAscending.value
    }

    fun toggleLibrary() {
        val current = series.value ?: return
        viewModelScope.launch {
            repository.toggleLibraryStatus(current)
        }
    }

    fun setPreferredReadingMode(mode: ReadingMode?) {
        viewModelScope.launch {
            repository.updatePreferredReadingMode(seriesId, mode)
        }
    }

    fun toggleChapterRead(chapter: ChapterEntity) {
        viewModelScope.launch {
            repository.toggleChapterRead(seriesId, chapter.id, !chapter.isRead)
        }
    }

    fun markAllRead() {
        viewModelScope.launch {
            repository.markAllRead(seriesId)
        }
    }

    fun appendLocalChapter(uris: List<Uri>, chapterNumber: String, title: String) {
        viewModelScope.launch {
            _isRefreshing.value = true
            repository.addChapterImagesToSeries(seriesId, uris, chapterNumber, title)
                .onFailure { err ->
                    _errorMessage.value = err.message ?: "Could not add chapter images"
                }
            _isRefreshing.value = false
        }
    }

    fun deleteBookmark(bookmarkId: Long) {
        viewModelScope.launch {
            repository.deleteBookmark(bookmarkId)
        }
    }

    class Factory(
        private val seriesId: String,
        private val repository: InkFlowRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SeriesDetailViewModel(seriesId, repository) as T
        }
    }
}
