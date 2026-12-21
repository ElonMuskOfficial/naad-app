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
import com.naad.music.model.TopResults
import com.naad.music.ui.common.LoadState
import com.naad.music.ui.common.appendPage
import com.naad.music.ui.common.toLoadState
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Search under one text field, in three states:
 * - **idle** (nothing typed): Recent Searches ([recentSearches]), and the screen's own trending and browse rows;
 * - **typing**: JioSaavn's top results for the text ([suggestions]), one autocomplete call after typing pauses for
 *   [SUGGESTION_DEBOUNCE_MS] (the call takes 150-300 ms), for [MIN_SUGGESTION_LENGTH] or more characters;
 * - **results** ([showingResults]), once a query is submitted: the filter chips, with "All" ([filter] null) showing the
 *   top results ([topResults]) and a type showing that search a page at a time ([results]). Editing the text goes back
 *   to typing.
 *
 * A search goes into Recent Searches when it is submitted, and when one of its results is opened ([recordOpened]); see
 * [recentSearchUpdate] for how.
 */
@OptIn(FlowPreview::class)
class SearchViewModel(private val client: JioSaavnClient, private val history: SearchHistory) : ViewModel() {
    /** The text in the search field. Material's input field edits this directly. */
    val queryState = TextFieldState()

    /** The chip selected under the field; null is "All". */
    var filter: SearchType? by mutableStateOf(null)
        private set

    val recentSearches: StateFlow<List<String>> =
        history.searches.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _suggestions = MutableStateFlow<TopResults?>(null)

    /** The top results for what is being typed; null when there is nothing to show (too short, or the call failed). */
    val suggestions: StateFlow<TopResults?> = _suggestions.asStateFlow()

    private val _topResults = MutableStateFlow<LoadState<TopResults>?>(null)

    /** "All" for [submittedQuery]; null until something has been submitted with "All". */
    val topResults: StateFlow<LoadState<TopResults>?> = _topResults.asStateFlow()

    private val _results = MutableStateFlow<LoadState<SearchPage>?>(null)

    /** One type's results for [submittedQuery]; null until a type is selected. */
    val results: StateFlow<LoadState<SearchPage>?> = _results.asStateFlow()

    /** The query the results belong to (the field may have been edited since). */
    var submittedQuery: String? by mutableStateOf(null)
        private set

    private var resultsRequested by mutableStateOf(false)

    /** True while the page shows the results of [submittedQuery]; editing the text, or [clear], ends it. */
    val showingResults: Boolean
        get() = resultsRequested && queryState.text.toString().trim() == submittedQuery

    /** The last few queries' top results, so backspacing, retyping or submitting one costs no call. In memory only. */
    private val cache = object : LinkedHashMap<String, TopResults>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, TopResults>) = size > CACHE_SIZE
    }

    private var job: Job? = null
    private var moreJob: Job? = null
    private var nextPage = 2

    /** True while the next page of [results] loads (see [loadMore]). */
    var loadingMore by mutableStateOf(false)
        private set

    /** True if loading the next page failed; [loadMore] tries it again. */
    var loadMoreFailed by mutableStateOf(false)
        private set

    /** True while [results] has more pages to load. */
    var hasMore by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch {
            snapshotFlow { queryState.text.toString().trim() to showingResults }
                .debounce(SUGGESTION_DEBOUNCE_MS)
                .distinctUntilChanged()
                .collectLatest { (text, results) ->
                    // The results page has its own content; the suggestions come back when the text is edited.
                    if (results) return@collectLatest
                    _suggestions.value = if (text.length < MIN_SUGGESTION_LENGTH) {
                        null
                    } else {
                        // Suggestions are a convenience: a failed call just shows none.
                        (topResultsFor(text) as? SourceResult.Success)?.value
                    }
                }
        }
    }

    /** Searches what is in the field, showing [filter] (null: "All"), and records it in Recent Searches. */
    fun submit(filter: SearchType? = null) {
        val q = queryState.text.toString().trim()
        if (q.isEmpty()) return
        record(q)
        submittedQuery = q
        resultsRequested = true
        this.filter = filter
        run()
    }

    /** Runs a search from Recent Searches again. */
    fun searchAgain(query: String) {
        queryState.setTextAndPlaceCursorAtEnd(query)
        submit()
    }

    fun selectFilter(newFilter: SearchType?) {
        if (newFilter == filter) return
        filter = newFilter
        if (submittedQuery != null) run()
    }

    fun retry() = run()

    /** Called when a result is opened or played: the search that found it goes into Recent Searches. */
    fun recordOpened() {
        record(if (showingResults) submittedQuery.orEmpty() else queryState.text.toString())
    }

    fun removeRecent(query: String) {
        viewModelScope.launch { history.remove(query) }
    }

    fun clearRecent() {
        viewModelScope.launch { history.clear() }
    }

    /** Back to idle: no text, no results. */
    fun clear() {
        job?.cancel()
        moreJob?.cancel()
        hasMore = false
        loadingMore = false
        resultsRequested = false
        filter = null
        _suggestions.value = null
        queryState.clearText()
        submittedQuery = null
        _results.value = null
        _topResults.value = null
    }

    private fun record(query: String) {
        val update = recentSearchUpdate(recentSearches.value, query)
        val clean = update.query ?: return
        viewModelScope.launch {
            update.replaced.forEach { history.remove(it) }
            history.record(clean)
        }
    }

    private suspend fun topResultsFor(query: String): SourceResult<TopResults> {
        val key = query.lowercase()
        cache[key]?.let { return SourceResult.Success(it) }
        return client.autocomplete(query).also { result ->
            if (result is SourceResult.Success) cache[key] = result.value
        }
    }

    private fun run() {
        val q = submittedQuery ?: return
        val type = filter
        job?.cancel()
        moreJob?.cancel()
        loadingMore = false
        loadMoreFailed = false
        hasMore = false
        nextPage = 2
        if (type == null) {
            _results.value = null
            val cached = cache[q.lowercase()]
            _topResults.value = cached?.let { LoadState.Loaded(it) } ?: LoadState.Loading
            if (cached != null) return
            job = viewModelScope.launch { _topResults.value = topResultsFor(q).toLoadState() }
        } else {
            _topResults.value = null
            _results.value = LoadState.Loading
            job = viewModelScope.launch {
                val result = client.search(q, type).toLoadState()
                _results.value = result
                val page = (result as? LoadState.Loaded)?.value
                hasMore = page != null && page.items.isNotEmpty() && page.items.size < page.total
            }
        }
    }

    /**
     * Adds the next page (20 more) to [results], when the list nears its end. It stops at the search's `total`, or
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
        const val MIN_SUGGESTION_LENGTH = 2
        private const val CACHE_SIZE = 30

        fun factory(client: JioSaavnClient, history: SearchHistory): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <V : ViewModel> create(modelClass: Class<V>): V = SearchViewModel(client, history) as V
        }
    }
}
