package com.sahaj.naad.ui.feature.search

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
import com.sahaj.naad.data.SourceResult
import com.sahaj.naad.data.jiosaavn.JioSaavnClient
import com.sahaj.naad.model.SearchPage
import com.sahaj.naad.model.SearchType
import com.sahaj.naad.model.Suggestion
import com.sahaj.naad.ui.common.LoadState
import com.sahaj.naad.ui.common.toLoadState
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
 * Results load only on submit, and switching the type chip re-runs the last submitted query; [results] is null
 * until something has been submitted. While the user types, [suggestions] come from autocomplete: one call after
 * the typing pauses for [SUGGESTION_DEBOUNCE_MS] (the call itself takes 150-300 ms) (so not per keystroke), for two or more characters, and never for
 * the query that was just searched.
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

    private var job: Job? = null

    init {
        viewModelScope.launch {
            snapshotFlow { queryState.text.toString().trim() }
                .debounce(SUGGESTION_DEBOUNCE_MS)
                .distinctUntilChanged()
                .mapLatest { text ->
                    when {
                        text.length < MIN_SUGGESTION_LENGTH || text == submittedQuery -> emptyList()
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
        queryState.setTextAndPlaceCursorAtEnd(suggestion.title)
        type = suggestion.type
        submit()
    }

    fun submit() {
        val q = queryState.text.toString().trim()
        if (q.isEmpty()) return
        submittedQuery = q
        run()
    }

    fun selectType(newType: SearchType) {
        if (newType == type) return
        type = newType
        if (submittedQuery != null) run()
    }

    fun retry() = run()

    fun clear() {
        job?.cancel()
        _suggestions.value = emptyList()
        queryState.clearText()
        submittedQuery = null
        _results.value = null
    }

    private fun run() {
        val q = submittedQuery ?: return
        val searchType = type
        job?.cancel()
        _results.value = LoadState.Loading
        job = viewModelScope.launch { _results.value = client.search(q, searchType).toLoadState() }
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
