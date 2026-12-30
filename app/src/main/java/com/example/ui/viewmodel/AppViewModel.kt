package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.BookmarkEntity
import com.example.data.local.SeriesEntity
import com.example.data.model.AppPreferences
import com.example.data.model.LibrarySort
import com.example.data.model.OriginType
import com.example.data.model.ReaderBackground
import com.example.data.model.ReadingMode
import com.example.data.repository.InkFlowRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface AppMessage {
    data class Info(val text: String) : AppMessage
    data class Error(val text: String) : AppMessage
}

data class LibraryUiState(
    val allItems: List<SeriesEntity> = emptyList(),
    val filteredItems: List<SeriesEntity> = emptyList(),
    val continueReading: SeriesEntity? = null,
    val selectedOrigin: OriginType? = null,
    val searchQuery: String = "",
    val sort: LibrarySort = LibrarySort.RECENTLY_READ,
    val isImporting: Boolean = false
)

class AppViewModel(private val repository: InkFlowRepository) : ViewModel() {

    private val _selectedOrigin = MutableStateFlow<OriginType?>(null)
    private val _librarySearch = MutableStateFlow("")
    private val _librarySort = MutableStateFlow(LibrarySort.RECENTLY_READ)
    private val _isImporting = MutableStateFlow(false)
    private val _localStorageBytes = MutableStateFlow(0L)
    val localStorageBytes: StateFlow<Long> = _localStorageBytes.asStateFlow()

    private val _messages = MutableSharedFlow<AppMessage>(extraBufferCapacity = 4)
    val messages: SharedFlow<AppMessage> = _messages.asSharedFlow()

    val preferences: StateFlow<AppPreferences> = repository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppPreferences())

    val history: StateFlow<List<SeriesEntity>> = repository.historyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val bookmarks: StateFlow<List<BookmarkEntity>> = repository.allBookmarksFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val libraryState: StateFlow<LibraryUiState> = combine(
        repository.libraryFlow,
        _selectedOrigin,
        _librarySearch,
        _librarySort,
        _isImporting
    ) { items, origin, query, sort, importing ->
        val filtered = items
            .filter { series ->
                origin == null || series.originType == origin.name
            }
            .filter { series ->
                val q = query.trim()
                q.isEmpty() || series.title.contains(q, ignoreCase = true) ||
                    series.author.contains(q, ignoreCase = true) ||
                    series.tagsCsv.contains(q, ignoreCase = true)
            }
            .let { list ->
                when (sort) {
                    LibrarySort.RECENTLY_READ -> list.sortedByDescending {
                        if (it.lastReadAt > 0L) it.lastReadAt else it.addedAt
                    }
                    LibrarySort.TITLE -> list.sortedBy { it.title.lowercase() }
                    LibrarySort.UNREAD -> list.sortedByDescending {
                        (it.totalChapters - it.readChapters).coerceAtLeast(0)
                    }
                    LibrarySort.DATE_ADDED -> list.sortedByDescending { it.addedAt }
                }
            }

        val hero = items
            .filter { it.lastReadAt > 0L && it.lastReadChapterId != null }
            .maxByOrNull { it.lastReadAt }

        LibraryUiState(
            allItems = items,
            filteredItems = filtered,
            continueReading = hero,
            selectedOrigin = origin,
            searchQuery = query,
            sort = sort,
            isImporting = importing
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LibraryUiState())

    init {
        refreshStorageUsage()
    }

    fun selectOriginFilter(origin: OriginType?) {
        _selectedOrigin.value = origin
    }

    fun updateLibrarySearch(query: String) {
        _librarySearch.value = query
    }

    fun updateLibrarySort(sort: LibrarySort) {
        _librarySort.value = sort
    }

    fun importCbz(uri: Uri, customTitle: String?, originType: OriginType, onSuccess: (String) -> Unit = {}) {
        viewModelScope.launch {
            _isImporting.value = true
            repository.importLocalCbz(uri, customTitle, originType.name)
                .onSuccess { series ->
                    refreshStorageUsage()
                    _messages.tryEmit(AppMessage.Info("Imported \"${series.title}\""))
                    onSuccess(series.id)
                }
                .onFailure { err ->
                    _messages.tryEmit(AppMessage.Error(err.message ?: "Failed to import CBZ"))
                }
            _isImporting.value = false
        }
    }

    fun importImages(uris: List<Uri>, title: String, originType: OriginType, onSuccess: (String) -> Unit = {}) {
        viewModelScope.launch {
            _isImporting.value = true
            repository.importLocalImages(uris, title, originType.name)
                .onSuccess { series ->
                    refreshStorageUsage()
                    _messages.tryEmit(AppMessage.Info("Imported \"${series.title}\" (${uris.size} pages)"))
                    onSuccess(series.id)
                }
                .onFailure { err ->
                    _messages.tryEmit(AppMessage.Error(err.message ?: "Failed to import images"))
                }
            _isImporting.value = false
        }
    }

    fun deleteSeries(seriesId: String, title: String) {
        viewModelScope.launch {
            repository.deleteSeries(seriesId)
            refreshStorageUsage()
            _messages.tryEmit(AppMessage.Info("Removed \"$title\""))
        }
    }

    fun deleteBookmark(bookmarkId: Long) {
        viewModelScope.launch {
            repository.deleteBookmark(bookmarkId)
            _messages.tryEmit(AppMessage.Info("Bookmark removed"))
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            _messages.tryEmit(AppMessage.Info("Reading history cleared"))
        }
    }

    fun clearPageCache() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.localImporter.clearPageCache()
            }
            refreshStorageUsage()
            _messages.tryEmit(AppMessage.Info("Extracted page cache cleared"))
        }
    }

    fun refreshStorageUsage() {
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.IO) {
                repository.localImporter.computeLocalStorageBytes()
            }
            _localStorageBytes.value = bytes
        }
    }

    fun setDarkTheme(enabled: Boolean) = viewModelScope.launch { repository.setDarkTheme(enabled) }
    fun setDefaultMangaMode(mode: ReadingMode) = viewModelScope.launch { repository.setDefaultMangaMode(mode) }
    fun setDefaultManhwaMode(mode: ReadingMode) = viewModelScope.launch { repository.setDefaultManhwaMode(mode) }
    fun setDefaultManhuaMode(mode: ReadingMode) = viewModelScope.launch { repository.setDefaultManhuaMode(mode) }
    fun setReaderBackground(bg: ReaderBackground) = viewModelScope.launch { repository.setReaderBackground(bg) }
    fun setKeepScreenOn(enabled: Boolean) = viewModelScope.launch { repository.setKeepScreenOn(enabled) }
    fun setTapNavigation(enabled: Boolean) = viewModelScope.launch { repository.setTapNavigation(enabled) }
    fun setDataSaver(enabled: Boolean) = viewModelScope.launch { repository.setDataSaver(enabled) }
    fun setIncludeSuggestive(enabled: Boolean) = viewModelScope.launch { repository.setIncludeSuggestive(enabled) }

    class Factory(private val repository: InkFlowRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AppViewModel(repository) as T
        }
    }
}
