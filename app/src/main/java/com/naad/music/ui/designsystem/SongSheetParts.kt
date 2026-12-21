package com.naad.music.ui.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.naad.music.R
import com.naad.music.model.Track
import com.naad.music.ui.common.LocalTrackNavigation
import kotlinx.coroutines.launch

/*
 * The parts of the song sheets (Figma "Now Playing · More options"), shared by Now Playing's ⋮ and every song row's ⋮:
 * the song header, the option rows, the artists picker and a sheet heading.
 */

/** The song at the top of the menu: 56 dp artwork, the title and all its main artists. */
@Composable
fun SongHeader(track: Track) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Artwork(track.imageUrl, size = ListArtworkSize, shape = MaterialTheme.shapes.small)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(track.title, style = MaterialTheme.typography.bodyLargeEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (track.artists.isNotEmpty()) {
                Text(
                    track.artists,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun OptionRow(title: String, @DrawableRes icon: Int, subtitle: String? = null, onClick: () -> Unit) {
    ListItem(
        onClick = onClick,
        leadingContent = { Icon(painterResource(icon), contentDescription = null) },
        supportingContent = subtitle?.let { { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) } },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        content = { Text(title) },
    )
}

/** A song with several artists: pick the one to open. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistsSheet(track: Track, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    // Only opened when there is somewhere to go (see the menu).
    val navigation = LocalTrackNavigation.current ?: return
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, scrimColor = sheetScrim) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            SheetTitle("Artists")
            track.artistRefs.forEach { artist ->
                OptionRow(artist.name, R.drawable.ic_person) {
                    scope.launch { sheetState.hide() }.invokeOnCompletion {
                        onDismiss()
                        navigation.openArtist(artist.id)
                    }
                }
            }
        }
    }
}

@Composable
fun SheetTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 8.dp),
    )
}

/** "Tanishk Bagchi, Faheem Abdullah +2": the first two names and how many more. */
fun artistsSummary(names: List<String>): String =
    if (names.size <= 2) names.joinToString(", ") else names.take(2).joinToString(", ") + " +${names.size - 2}"
