package com.thethinkers.naad.ui.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.thethinkers.naad.data.SourceError
import com.thethinkers.naad.data.SourceResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Loads one resource when created and again on [reload]. Home, album, artist and playlist screens
 * are each a single client call, so they share this. The result is held in memory only.
 */
class ResourceViewModel<T>(private val load: suspend () -> SourceResult<T>) : ViewModel() {
    private val _state = MutableStateFlow<LoadState<T>>(LoadState.Loading)
    val state: StateFlow<LoadState<T>> = _state.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)

    /** True while [refresh] is loading again behind content that is still on screen. */
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _refreshFailures = MutableSharedFlow<SourceError>(extraBufferCapacity = 1)

    /** Why a [refresh] failed. The old content stays; the screen decides how to tell the user. */
    val refreshFailures: SharedFlow<SourceError> = _refreshFailures.asSharedFlow()

    private var job: Job? = null

    init {
        reload()
    }

    fun reload() {
        job?.cancel()
        _state.value = LoadState.Loading
        job = viewModelScope.launch { _state.value = load().toLoadState() }
    }

    /**
     * Pull to refresh: loads again but keeps showing what is already there, instead of going back to a spinner,
     * and a failure leaves the content in place and is reported through [refreshFailures]. From a spinner or an
     * error screen there is nothing to keep, so it behaves like [reload]. Ignored while a refresh is running.
     */
    fun refresh() {
        if (_isRefreshing.value) return
        if (_state.value !is LoadState.Loaded) {
            reload()
            return
        }
        job?.cancel()
        _isRefreshing.value = true
        job = viewModelScope.launch {
            try {
                when (val result = load()) {
                    is SourceResult.Success -> _state.value = LoadState.Loaded(result.value)
                    is SourceResult.Failure -> _refreshFailures.tryEmit(result.error)
                }
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    companion object {
        fun <T> factory(load: suspend () -> SourceResult<T>): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <V : ViewModel> create(modelClass: Class<V>): V = ResourceViewModel(load) as V
            }
    }
}
