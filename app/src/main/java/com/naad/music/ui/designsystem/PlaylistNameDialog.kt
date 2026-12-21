package com.naad.music.ui.designsystem

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.naad.music.data.library.PlaylistNameException
import kotlinx.coroutines.launch

/** The supporting line under the name field (the approved design's wording of JioSaavn's two rules). */
private const val NameRule = "Playlist names can't be blank or “Liked Songs”."

/**
 * Asks for a playlist name (Figma "My Library · New Playlist dialog"): a Material [AlertDialog] with an outlined
 * "Playlist Name" field (JioSaavn's label) and the naming rule under it. [onSubmit] does the work and returns its
 * result; a [PlaylistNameException] shows JioSaavn's message in place of the rule and keeps the dialog open, success
 * closes it. Used for New Playlist and Rename Playlist.
 */
@Composable
fun PlaylistNameDialog(
    title: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onSubmit: suspend (String) -> Result<*>,
    initialName: String = "",
) {
    val name = rememberTextFieldState(initialName)
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    fun submit() {
        if (busy) return
        busy = true
        scope.launch {
            val result = onSubmit(name.text.toString())
            busy = false
            result
                .onSuccess { onDismiss() }
                .onFailure { error = (it as? PlaylistNameException)?.error?.message ?: it.message }
        }
    }
    LaunchedEffect(Unit) {
        name.setTextAndPlaceCursorAtEnd(name.text.toString())
        focus.requestFocus()
    }
    // Editing the name takes the error away again.
    LaunchedEffect(name) {
        var first = true
        snapshotFlow { name.text.toString() }.collect {
            if (!first) error = null
            first = false
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                state = name,
                label = { Text("Playlist Name") },
                supportingText = { Text(error ?: NameRule) },
                isError = error != null,
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                onKeyboardAction = { submit() },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        },
        confirmButton = { TextButton(onClick = ::submit, enabled = !busy) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
