package com.sahaj.naad.ui.designsystem

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.sahaj.naad.R
import com.sahaj.naad.model.Track
import com.sahaj.naad.ui.common.TrackActions
import com.sahaj.naad.ui.common.formatDuration
import kotlinx.coroutines.launch

/**
 * A song's options, as YouTube Music's song menu (observed on its app): a Material modal bottom sheet headed by the
 * song's title (up to two lines), all its artists and its length ("Artist, Artist • 3:45"), with the like toggle and a
 * close button beside it, then a divider and the actions. Opened from a song row's ⋮ and from the full player's ⋮.
 * Choosing an action closes the sheet first, with its slide-down, and then runs it; the like toggle keeps it open.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackOptionsSheet(track: Track, actions: TrackActions, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val transparent = ListItemDefaults.colors(containerColor = Color.Transparent)
    fun close(then: () -> Unit = {}) {
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            onDismiss()
            then()
        }
    }
    // No drag handle: the header's close button closes it, as in YouTube Music (dragging down still works).
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, scrimColor = sheetScrim, dragHandle = null) {
        val liked = actions.isLiked(track)
        ListItem(
            content = {
                Text(
                    track.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            supportingContent = { Text(listOfNotNull(track.artists.ifEmpty { null }, track.lengthText()).joinToString(" • ")) },
            trailingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconToggleButton(checked = liked, onCheckedChange = { actions.toggleLike(track) }) {
                        Icon(
                            painterResource(if (liked) R.drawable.ic_favorite_filled else R.drawable.ic_favorite),
                            contentDescription = if (liked) "Remove from liked songs" else "Add to liked songs",
                        )
                    }
                    IconButton(onClick = { close() }) {
                        Icon(painterResource(R.drawable.ic_close), contentDescription = "Close")
                    }
                }
            },
            colors = transparent,
        )
        HorizontalDivider()
        ListItem(
            onClick = { close { actions.playNext(track) } },
            leadingContent = { Icon(painterResource(R.drawable.ic_playlist_play), contentDescription = null) },
            colors = transparent,
            content = { Text("Play next") },
        )
        ListItem(
            onClick = { close { actions.addToQueue(track) } },
            leadingContent = { Icon(painterResource(R.drawable.ic_playlist_add), contentDescription = null) },
            colors = transparent,
            content = { Text("Add to queue") },
        )
    }
}

private fun Track.lengthText(): String? = if (durationSec > 0) formatDuration(durationSec) else null
