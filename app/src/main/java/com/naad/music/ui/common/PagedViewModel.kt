package com.naad.music.ui.common

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.naad.music.data.SourceResult
import com.naad.music.model.MediaEntity
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** One page of a longer list, and how many items the whole list has, when JioSaavn says. */
data class Page<T>(val items: List<T>, val total: Int = Int.MAX_VALUE)

/**
 * A list loaded a page at a time ("See all" pages, an artist's songs): the first page when created, the next on each
 * [loadMore]. [load] takes the page number, from 1. The list ends at the first page's total, or when a page adds
 * nothing new (see [appendPage]).
 */
class PagedViewModel<T : MediaEntity>(private val load: suspend (page: Int) -> SourceResult<Page<T>>) : ViewModel() {
    var items by mutableStateOf<LoadState<List<T>>>(LoadState.Loading)
        private set
    var total by mutableIntStateOf(0)
        private set
    var hasMore by mutableStateOf(false)
        private set
    var loadMoreFailed by mutableStateOf(false)
        private set

    private var loadingMore = false
    private var nextPage = 1
    private var job: Job? = null

    init {
        reload()
    }

    /** Starts again from the first page (Retry after it failed). */
    fun reload() {
        job?.cancel()
        items = LoadState.Loading
        hasMore = false
        loadMoreFailed = false
        loadingMore = false
        job = viewModelScope.launch {
            when (val result = load(1)) {
                is SourceResult.Success -> {
                    total = result.value.total
                    append(emptyList(), result.value.items)
                    nextPage = 2
                }
                is SourceResult.Failure -> items = LoadState.Failed(result.error)
            }
        }
    }

    fun loadMore() {
        if (!hasMore || loadingMore) return
        val loaded = (items as? LoadState.Loaded)?.value ?: return
        loadingMore = true
        loadMoreFailed = false
        job = viewModelScope.launch {
            when (val result = load(nextPage)) {
                is SourceResult.Success -> {
                    append(loaded, result.value.items)
                    nextPage++
                }
                is SourceResult.Failure -> loadMoreFailed = true
            }
            loadingMore = false
        }
    }

    private fun append(loaded: List<T>, page: List<T>) {
        val appended = appendPage(loaded, page, total) { it.id }
        items = LoadState.Loaded(appended.items)
        hasMore = !appended.complete
    }

    companion object {
        fun <T : MediaEntity> factory(load: suspend (page: Int) -> SourceResult<Page<T>>): ViewModelProvider.Factory =
            viewModelFactory { initializer { PagedViewModel(load) } }
    }
}
