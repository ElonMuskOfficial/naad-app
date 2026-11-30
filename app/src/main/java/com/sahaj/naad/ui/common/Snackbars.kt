package com.sahaj.naad.ui.common

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Shows messages in the app's one snackbar. It runs in an app-level scope, so a message (and its Undo)
 * survives the screen that raised it closing. [host] is shown by the main screen and by each bottom sheet.
 */
class Snackbars(val host: SnackbarHostState, private val scope: CoroutineScope) {
    fun show(message: String) {
        scope.launch {
            host.currentSnackbarData?.dismiss()
            host.showSnackbar(message)
        }
    }

    /**
     * [onAction] runs if the user taps [actionLabel] before the message goes away. Material's long duration (about
     * 10 s): the short one (4 s) is for messages without an action and left too little time to reach Undo; staying
     * until dismissed would keep it over the bottom of the list. A new message replaces it at once.
     */
    fun showWithAction(message: String, actionLabel: String, onAction: () -> Unit) {
        scope.launch {
            host.currentSnackbarData?.dismiss()
            val result = host.showSnackbar(message, actionLabel, duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) onAction()
        }
    }
}

/** Null where there is no snackbar, such as previews and tests. */
val LocalSnackbars = staticCompositionLocalOf<Snackbars?> { null }
