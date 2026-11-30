package com.sahaj.naad.ui.designsystem

import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.res.painterResource
import com.sahaj.naad.R
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sahaj.naad.model.Track
import com.sahaj.naad.ui.common.TrackActions
import com.sahaj.naad.ui.common.formatDuration
import kotlinx.coroutines.launch

/** One song. Pass [number] for tracklists (album) to show a track number instead of artwork. */
@Composable
fun TrackRow(
    track: Track,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    number: Int? = null,
    actions: TrackActions? = null,
    /** False where the heart lives only in the ⋮ sheet (search results). */
    showLike: Boolean = true,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            // 48 dp artwork plus 8 dp above and below: album rows, which show a number instead, keep the same height.
            .heightIn(min = 64.dp)
            .clickable(onClick = onClick)
            // With the trailing buttons (40 dp, glyph 24 dp) the menu glyph lands on the same screen margin as
            // the search bar and the artwork above, instead of 8 dp inside it.
            .padding(start = screenMargin(), end = if (actions != null) screenMargin() - 16.dp else screenMargin(), top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (number != null) {
            Text(
                text = number.toString(),
                modifier = Modifier.width(48.dp),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        } else {
            Artwork(url = track.imageUrl)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (track.artists.isNotEmpty()) {
                Text(
                    text = track.artists,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (track.durationSec > 0) {
            Text(
                text = formatDuration(track.durationSec),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (actions != null) {
            if (showLike) LikeButton(liked = actions.isLiked(track), onToggle = { actions.toggleLike(track) })
            TrackMenu(track, actions)
        }
    }
}

/**
 * The ⋮ menu on a song row: a modal bottom sheet, as YouTube Music has it, headed by the song and listing what can
 * be done with it. Choosing an action closes the sheet first, with its slide-down, and then runs it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrackMenu(track: Track, actions: TrackActions) {
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = { open = true }, modifier = Modifier.size(40.dp)) {
        Icon(
            painter = painterResource(R.drawable.ic_more_vert),
            contentDescription = "More options for ${track.title}",
            tint = MaterialTheme.colorScheme.onSurface,
        )
    }
    if (!open) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val transparent = ListItemDefaults.colors(containerColor = Color.Transparent)
    fun choose(action: () -> Unit) {
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            open = false
            action()
        }
    }
    ModalBottomSheet(onDismissRequest = { open = false }, sheetState = sheetState, scrimColor = sheetScrim) {
        ListItem(
            leadingContent = { Artwork(url = track.imageUrl) },
            supportingContent = { Text(track.artists, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            colors = transparent,
            content = { Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        )
        HorizontalDivider()
        val liked = actions.isLiked(track)
        ListItem(
            onClick = { choose { actions.toggleLike(track) } },
            leadingContent = {
                Icon(painterResource(if (liked) R.drawable.ic_favorite_filled else R.drawable.ic_favorite), contentDescription = null)
            },
            colors = transparent,
            content = { Text(if (liked) "Remove from liked songs" else "Add to liked songs") },
        )
        ListItem(
            onClick = { choose { actions.playNext(track) } },
            leadingContent = { Icon(painterResource(R.drawable.ic_playlist_play), contentDescription = null) },
            colors = transparent,
            content = { Text("Play next") },
        )
        ListItem(
            onClick = { choose { actions.addToQueue(track) } },
            leadingContent = { Icon(painterResource(R.drawable.ic_playlist_add), contentDescription = null) },
            colors = transparent,
            content = { Text("Add to queue") },
        )
    }
}
