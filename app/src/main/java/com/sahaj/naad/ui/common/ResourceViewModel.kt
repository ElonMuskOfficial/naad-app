package com.sahaj.naad.ui.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sahaj.naad.data.SourceResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Loads one resource when created and again on [reload]. Home, album, artist and playlist screens
 * are each a single client call, so they share this. The result is held in memory only.
 */
class ResourceViewModel<T>(private val load: suspend () -> SourceResult<T>) : ViewModel() {
    private val _state = MutableStateFlow<LoadState<T>>(LoadState.Loading)
    val state: StateFlow<LoadState<T>> = _state.asStateFlow()

    private var job: Job? = null

    init {
        reload()
    }

    fun reload() {
        job?.cancel()
        _state.value = LoadState.Loading
        job = viewModelScope.launch { _state.value = load().toLoadState() }
    }

    companion object {
        fun <T> factory(load: suspend () -> SourceResult<T>): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <V : ViewModel> create(modelClass: Class<V>): V = ResourceViewModel(load) as V
            }
    }
}
