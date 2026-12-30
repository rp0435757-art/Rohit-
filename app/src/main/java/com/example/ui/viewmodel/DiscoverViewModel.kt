package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.CatalogSeries
import com.example.data.model.OriginType
import com.example.data.repository.InkFlowRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DiscoverUiState(
    val query: String = "",
    val originFilter: OriginType? = null,
    val statusFilter: String? = null,
    val items: List<CatalogSeries> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val canLoadMore: Boolean = true,
    val errorMessage: String? = null
)

class DiscoverViewModel(private val repository: InkFlowRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(DiscoverUiState())
    val uiState: StateFlow<DiscoverUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null

    init {
        loadCatalog(reset = true)
    }

    fun onQueryChange(newQuery: String) {
        _uiState.update { it.copy(query = newQuery) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(400)
            loadCatalog(reset = true)
        }
    }

    fun submitSearch() {
        searchJob?.cancel()
        loadCatalog(reset = true)
    }

    fun selectOrigin(origin: OriginType?) {
        if (_uiState.value.originFilter == origin) return
        _uiState.update { it.copy(originFilter = origin) }
        loadCatalog(reset = true)
    }

    fun selectStatus(status: String?) {
        val next = if (_uiState.value.statusFilter == status) null else status
        _uiState.update { it.copy(statusFilter = next) }
        loadCatalog(reset = true)
    }

    fun retry() = loadCatalog(reset = true)

    fun loadMore() {
        val state = _uiState.value
        if (state.isLoading || state.isLoadingMore || !state.canLoadMore) return
        loadCatalog(reset = false)
    }

    suspend fun cacheForNavigation(series: CatalogSeries): String {
        repository.cacheCatalogSeriesPreview(series)
        return series.id
    }

    private fun loadCatalog(reset: Boolean) {
        viewModelScope.launch {
            val current = _uiState.value
            val offset = if (reset) 0 else current.items.size
            _uiState.update {
                if (reset) it.copy(isLoading = true, errorMessage = null)
                else it.copy(isLoadingMore = true, errorMessage = null)
            }
            val prefs = repository.preferencesFlow.first()
            repository.discoverCatalog(
                query = current.query,
                originFilter = current.originFilter,
                statusFilter = current.statusFilter,
                includeSuggestive = prefs.includeSuggestive,
                offset = offset
            ).onSuccess { fetched ->
                _uiState.update { state ->
                    val merged = if (reset) fetched else (state.items + fetched).distinctBy { it.id }
                    state.copy(
                        items = merged,
                        isLoading = false,
                        isLoadingMore = false,
                        canLoadMore = fetched.size >= 20,
                        errorMessage = null
                    )
                }
            }.onFailure { err ->
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = err.message ?: "Unable to reach MangaDex catalog. Check your connection."
                    )
                }
            }
        }
    }

    class Factory(private val repository: InkFlowRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DiscoverViewModel(repository) as T
        }
    }
}
