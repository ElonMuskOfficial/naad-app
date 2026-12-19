package com.naad.music.ui.feature.search

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.naad.music.data.SourceResult
import com.naad.music.data.jiosaavn.JioSaavnClient
import com.naad.music.model.SearchPage
import com.naad.music.model.SearchType
import com.naad.music.model.Suggestion
import com.naad.music.ui.common.LoadState
import com.naad.music.ui.common.appendPage
import com.naad.music.ui.common.toLoadState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.launch

/**
 * The search page has two states under one text field. While the user types it lists
 * [suggestions] from autocomplete: one call after the typing pauses for [SUGGESTION_DEBOUNCE_MS] (the call itself takes
 * 150-300 ms, so not per keystroke), for two or more characters. Once a query is submitted it shows [results]
 * ([showingResults]); switching the type chip re-runs that query, and editing the text or going [backToSuggestions]
 * returns to the suggestions. [results] is null until something has been submitted.
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class SearchViewModel(private val client: JioSaavnClient) : ViewModel() {
    /** The text in the search bar. Material's search bar edits this directly. */
    val queryState = TextFieldState()

    var type by mutableStateOf(SearchType.Songs)
        private set

    private val _results = MutableStateFlow<LoadState<SearchPage>?>(null)
    val results: StateFlow<LoadState<SearchPage>?> = _results.asStateFlow()

    /** The query the current [results] belong to (the text box may have been edited since). */
    var submittedQuery: String? by mutableStateOf(null)
        private set

    private val _suggestions = MutableStateFlow<List<Suggestion>>(emptyList())
    val suggestions: StateFlow<List<Suggestion>> = _suggestions.asStateFlow()

    /** The last few queries' suggestions, so backspacing or retyping one is instant and costs no call. In memory only. */
    private val suggestionCache = object : LinkedHashMap<String, List<Suggestion>>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<Suggestion>>) = size > SUGGESTION_CACHE_SIZE
    }

    private var resultsRequested by mutableStateOf(false)

    /** What the user had typed before choosing a suggestion; going back to the suggestions puts it back. */
    private var typedQuery: String? = null

    /** True while the page shows the results of [submittedQuery]; editing the text, or going back, ends it. */
    val showingResults: Boolean
        get() = resultsRequested && queryState.text.toString().trim() == submittedQuery

    private var job: Job? = null

    /** True while the next page of [results] loads (see [loadMore]). */
    var loadingMore by mutableStateOf(false)
        private set

    /** True if loading the next page failed; [loadMore] tries it again. */
    var loadMoreFailed by mutableStateOf(false)
        private set

    /** True while [results] has more pages to load. */
    var hasMore by mutableStateOf(false)
        private set

    private var nextPage = 2
    private var moreJob: Job? = null

    init {
        viewModelScope.launch {
            snapshotFlow { queryState.text.toString().trim() to showingResults }
                .debounce(SUGGESTION_DEBOUNCE_MS)
                .distinctUntilChanged()
                .mapLatest { (text, results) ->
                    when {
                        results || text.length < MIN_SUGGESTION_LENGTH -> emptyList()
                        else -> suggestionCache[text.lowercase()] ?: when (val result = client.autocomplete(text)) {
                            is SourceResult.Success -> result.value.also { suggestionCache[text.lowercase()] = it }
                            // Suggestions are a convenience: a failed call just shows none.
                            is SourceResult.Failure -> emptyList()
                        }
                    }
                }
                .collect { _suggestions.value = it }
        }
    }

    /** Searches for what the user picked, on the tab that matches its kind. */
    fun chooseSuggestion(suggestion: Suggestion) {
        val typed = queryState.text.toString()
        queryState.setTextAndPlaceCursorAtEnd(suggestion.title)
        type = suggestion.type
        submit()
        typedQuery = typed
    }

    fun submit() {
        val q = queryState.text.toString().trim()
        if (q.isEmpty()) return
        submittedQuery = q
        resultsRequested = true
        typedQuery = null
        run()
    }

    fun selectType(newType: SearchType) {
        if (newType == type) return
        type = newType
        if (submittedQuery != null) run()
    }

    fun retry() = run()

    /**
     * Back from the results to the suggestions, for what the user had typed (so after choosing
     * "shape of you" from the suggestions for "shape", the field shows "shape" again).
     */
    fun backToSuggestions() {
        resultsRequested = false
        typedQuery?.let { queryState.setTextAndPlaceCursorAtEnd(it) }
        typedQuery = null
    }

    fun clear() {
        job?.cancel()
        moreJob?.cancel()
        hasMore = false
        resultsRequested = false
        _suggestions.value = emptyList()
        queryState.clearText()
        submittedQuery = null
        _results.value = null
    }

    private fun run() {
        val q = submittedQuery ?: return
        val searchType = type
        job?.cancel()
        moreJob?.cancel()
        loadingMore = false
        loadMoreFailed = false
        hasMore = false
        nextPage = 2
        _results.value = LoadState.Loading
        job = viewModelScope.launch {
            val result = client.search(q, searchType).toLoadState()
            _results.value = result
            val page = (result as? LoadState.Loaded)?.value
            hasMore = page != null && page.items.isNotEmpty() && page.items.size < page.total
        }
    }

    /**
     * Adds the next page (20 more) to the results, when the list nears its end. It stops at the search's `total`, or
     * when a page adds nothing new (the song search answers any page number, so an empty page alone can't end it).
     */
    fun loadMore() {
        if (!hasMore || loadingMore) return
        val loaded = (_results.value as? LoadState.Loaded)?.value ?: return
        val q = submittedQuery ?: return
        val page = nextPage
        loadingMore = true
        loadMoreFailed = false
        moreJob = viewModelScope.launch {
            when (val result = client.search(q, loaded.type, page)) {
                is SourceResult.Success -> {
                    val appended = appendPage(loaded.items, result.value.items, loaded.total) { it.id }
                    _results.value = LoadState.Loaded(loaded.copy(items = appended.items))
                    hasMore = !appended.complete
                    nextPage = page + 1
                }
                is SourceResult.Failure -> loadMoreFailed = true
            }
            loadingMore = false
        }
    }

    companion object {
        const val SUGGESTION_DEBOUNCE_MS = 150L
        private const val SUGGESTION_CACHE_SIZE = 30
        const val MIN_SUGGESTION_LENGTH = 2

        fun factory(client: JioSaavnClient): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <V : ViewModel> create(modelClass: Class<V>): V = SearchViewModel(client) as V
        }
    }
}
