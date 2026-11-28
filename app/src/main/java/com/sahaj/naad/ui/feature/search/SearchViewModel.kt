package com.sahaj.naad.ui.feature.search

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sahaj.naad.data.jiosaavn.JioSaavnClient
import com.sahaj.naad.model.SearchPage
import com.sahaj.naad.model.SearchType
import com.sahaj.naad.ui.common.LoadState
import com.sahaj.naad.ui.common.toLoadState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Search runs only on submit (no autocomplete, no per-keystroke calls). Switching the type chip
 * re-runs the last submitted query. [results] is null until something has been submitted.
 */
class SearchViewModel(private val client: JioSaavnClient) : ViewModel() {
    var query by mutableStateOf("")
        private set

    var type by mutableStateOf(SearchType.Songs)
        private set

    private val _results = MutableStateFlow<LoadState<SearchPage>?>(null)
    val results: StateFlow<LoadState<SearchPage>?> = _results.asStateFlow()

    /** The query the current [results] belong to (the text box may have been edited since). */
    var submittedQuery: String? by mutableStateOf(null)
        private set

    private var job: Job? = null

    fun onQueryChange(text: String) {
        query = text
    }

    fun submit() {
        val q = query.trim()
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
        query = ""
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
        fun factory(client: JioSaavnClient): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <V : ViewModel> create(modelClass: Class<V>): V = SearchViewModel(client) as V
        }
    }
}
