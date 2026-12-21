package com.naad.music.ui.feature.player

import android.os.SystemClock
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.naad.music.AppContainer
import com.naad.music.R
import com.naad.music.data.SourceResult
import com.naad.music.model.SongDetails
import com.naad.music.model.Track
import com.naad.music.playback.SLEEP_TIMER_CHOICES
import com.naad.music.playback.SleepTimerState
import com.naad.music.playback.sleepTimerLabel
import com.naad.music.playback.sleepTimerRemainingText
import com.naad.music.ui.common.LoadState
import com.naad.music.ui.common.LocalSnackbars
import com.naad.music.ui.common.LocalTrackNavigation
import com.naad.music.ui.common.TrackActions
import com.naad.music.ui.common.formatCount
import com.naad.music.ui.common.formatDate
import com.naad.music.ui.common.formatDuration
import com.naad.music.ui.common.toLoadState
import com.naad.music.ui.common.userMessage
import com.naad.music.ui.designsystem.AddToPlaylistSheet
import com.naad.music.ui.designsystem.Artwork
import com.naad.music.ui.designsystem.ListArtworkSize
import com.naad.music.ui.designsystem.RadioRow
import com.naad.music.ui.designsystem.sheetScrim
import com.naad.music.ui.designsystem.shareLink
import com.naad.music.ui.feature.languages.languageLabel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Which sheet the Now Playing ⋮ is showing: its menu, or one of the sheets the menu opens in its place. */
private enum class OptionsPage { Menu, AddToPlaylist, Artists, SleepTimer, SongDetails }

/** The side margin of the Sleep Timer and Song Details sheets' headings and details (the design's 24 dp). */
private val SheetMargin = 24.dp

/**
 * Now Playing's ⋮ (Figma "Now Playing · More options"): a Material modal bottom sheet headed by the song (artwork, title,
 * all its artists), then JioSaavn's actions: Add to Playlist, Song Radio, Album, Artists, Share, Sleep Timer and Song
 * Details. Choosing one slides the menu away first; Add to Playlist, Sleep Timer, Song Details and (for a song with
 * several artists) Artists open their own sheet in its place. The song actions are [TrackActions]', as in the song menu
 * of every list ([com.naad.music.ui.designsystem.TrackOptionsSheet]).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingOptionsSheet(track: Track, container: AppContainer, actions: TrackActions, onDismiss: () -> Unit) {
    var page by rememberSaveable { mutableStateOf(OptionsPage.Menu) }
    val library = actions.library
    when (page) {
        OptionsPage.Menu -> Unit
        OptionsPage.AddToPlaylist -> if (library != null) return AddToPlaylistSheet(track, library, onDismiss)
        OptionsPage.Artists -> return ArtistsSheet(track, onDismiss)
        OptionsPage.SleepTimer -> return SleepTimerSheet(container, onDismiss)
        OptionsPage.SongDetails -> return SongDetailsSheet(track, container, onDismiss)
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val snackbars = LocalSnackbars.current
    val navigation = LocalTrackNavigation.current
    val sleepTimer by container.playerConnection.sleepTimer.collectAsStateWithLifecycle()
    var sharing by remember { mutableStateOf(false) }
    fun close(then: () -> Unit = {}) {
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            onDismiss()
            then()
        }
    }
    fun open(next: OptionsPage) {
        scope.launch { sheetState.hide() }.invokeOnCompletion { page = next }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, scrimColor = sheetScrim) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            SongHeader(track)
            HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            if (library != null) {
                OptionRow("Add to Playlist", R.drawable.ic_playlist_add) { open(OptionsPage.AddToPlaylist) }
            }
            OptionRow("Song Radio", R.drawable.ic_radio) { close { actions.startRadio(track) } }
            val albumId = track.albumId
            if (navigation != null && albumId != null) {
                OptionRow("Album", R.drawable.ic_album, subtitle = track.album) { close { navigation.openAlbum(albumId) } }
            }
            val artists = track.artistRefs
            if (navigation != null && artists.isNotEmpty()) {
                OptionRow("Artists", R.drawable.ic_person, subtitle = artistsSummary(artists.map { it.name })) {
                    if (artists.size == 1) close { navigation.openArtist(artists.single().id) } else open(OptionsPage.Artists)
                }
            }
            OptionRow("Share", R.drawable.ic_share) {
                if (sharing) return@OptionRow
                sharing = true
                // The song's JioSaavn page link comes with its details.
                scope.launch {
                    when (val result = container.jioSaavn.songDetails(track.id)) {
                        is SourceResult.Success -> {
                            val url = result.value.shareUrl
                            if (url != null) shareLink(context, track.title, url) else snackbars?.show("Couldn't share this song.")
                        }
                        is SourceResult.Failure -> snackbars?.show(result.error.userMessage())
                    }
                    sheetState.hide()
                }.invokeOnCompletion { onDismiss() }
            }
            OptionRow(
                "Sleep Timer",
                R.drawable.ic_bedtime,
                subtitle = sleepTimer?.let { rememberRemainingText(it) },
            ) { open(OptionsPage.SleepTimer) }
            OptionRow("Song Details", R.drawable.ic_info) { open(OptionsPage.SongDetails) }
        }
    }
}

/** The song at the top of the menu: 56 dp artwork, the title and all its main artists. */
@Composable
private fun SongHeader(track: Track) {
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
private fun OptionRow(title: String, @DrawableRes icon: Int, subtitle: String? = null, onClick: () -> Unit) {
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
private fun ArtistsSheet(track: Track, onDismiss: () -> Unit) {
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

/**
 * The Sleep Timer (Figma "Sleep Timer · Sheet"): JioSaavn's heading and line, then Off and the times as radio choices.
 * The timer runs in the playback service, so it carries on with the app closed; when it runs out the music pauses.
 * While one is set, its choice is selected and shows the time left; Off cancels it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SleepTimerSheet(container: AppContainer, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val snackbars = LocalSnackbars.current
    val timer by container.playerConnection.sleepTimer.collectAsStateWithLifecycle()
    fun choose(minutes: Int) {
        container.playerConnection.setSleepTimer(minutes)
        snackbars?.show(if (minutes > 0) "Sleep timer set for ${sleepTimerLabel(minutes)}" else "Sleep timer is off")
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, scrimColor = sheetScrim) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            SheetTitle("Sleep Timer")
            Text(
                "Set your sleep timer and we'll stop playing music when it ends. Sweet dreams!",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = SheetMargin, end = SheetMargin, bottom = 8.dp),
            )
            val current = timer
            RadioRow("Off", selected = current == null, onClick = { choose(0) })
            SLEEP_TIMER_CHOICES.forEach { minutes ->
                val running = current?.takeIf { it.minutes == minutes }
                RadioRow(
                    sleepTimerLabel(minutes),
                    selected = running != null,
                    subtitle = running?.let { rememberRemainingText(it) },
                    onClick = { choose(minutes) },
                )
            }
        }
    }
}

/** The time left on a running timer ("29:59 left"), updated every second. */
@Composable
private fun rememberRemainingText(timer: SleepTimerState): String {
    val remaining by produceState(timer.remainingMs(SystemClock.elapsedRealtime()), timer) {
        while (true) {
            value = timer.remainingMs(SystemClock.elapsedRealtime())
            if (value == 0L) break
            delay(value % 1000 + 1)
        }
    }
    return sleepTimerRemainingText(remaining)
}

/**
 * Song Details (Figma "Song Details · Sheet", JioSaavn's "Song Details"): the song, then its facts and credits as
 * label / value rows. What the queue knows shows at once; the credits (language, lyricist, singers, starring,
 * copyright) come from `song.getDetails` and fill in when it answers. Rows JioSaavn has nothing for are left out.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SongDetailsSheet(track: Track, container: AppContainer, onDismiss: () -> Unit) {
    val load by produceState<LoadState<SongDetails>>(LoadState.Loading, track.id) {
        value = container.jioSaavn.songDetails(track.id).toLoadState()
    }
    val details = (load as? LoadState.Loaded)?.value
    val sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, scrimColor = sheetScrim) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = SheetMargin, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Artwork(track.imageUrl, size = ListArtworkSize, shape = MaterialTheme.shapes.small)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(track.title, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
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
            HorizontalDivider(Modifier.padding(horizontal = SheetMargin, vertical = 8.dp))
            songDetailRows(details?.track ?: track, details).forEach { (label, value) -> DetailRow(label, value) }
            if (load is LoadState.Loading) {
                Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) { LoadingIndicator() }
            }
        }
    }
}

/** A fixed-width label column (it grows with the text size only by wrapping) and the value beside it. */
@Composable
private fun DetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = SheetMargin, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(104.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun SheetTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.fillMaxWidth().padding(start = SheetMargin, end = SheetMargin, top = 8.dp, bottom = 8.dp),
    )
}

/** "Tanishk Bagchi, Faheem Abdullah +2": the first two names and how many more. */
internal fun artistsSummary(names: List<String>): String =
    if (names.size <= 2) names.joinToString(", ") else names.take(2).joinToString(", ") + " +${names.size - 2}"

/**
 * The Song Details rows that have a value, in the design's order, with JioSaavn's labels where it has them (Album,
 * Release Date, Language, Label, Plays, Music, Starring). [details] adds the credits once loaded.
 */
internal fun songDetailRows(track: Track, details: SongDetails?): List<Pair<String, String>> = listOfNotNull(
    track.album?.let { "Album" to it },
    track.releaseDate?.let { "Release Date" to formatDate(it) },
    details?.language?.let { "Language" to languageLabel(it) },
    track.durationSec.takeIf { it > 0 }?.let { "Duration" to formatDuration(it) },
    track.label?.let { "Label" to it },
    track.playCount?.let { "Plays" to formatCount(it) },
    (details?.music?.takeIf { it.isNotEmpty() }?.joinToString(", ") ?: track.composer)?.let { "Music" to it },
    details?.lyricists?.takeIf { it.isNotEmpty() }?.let { "Lyricist" to it.joinToString(", ") },
    details?.singers?.takeIf { it.isNotEmpty() }?.let { "Singer" to it.joinToString(", ") },
    details?.starring?.takeIf { it.isNotEmpty() }?.let { "Starring" to it.joinToString(", ") },
    details?.copyright?.let { "Copyright" to it },
)
