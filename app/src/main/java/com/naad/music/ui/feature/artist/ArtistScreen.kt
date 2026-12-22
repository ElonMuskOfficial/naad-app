package com.naad.music.ui.feature.artist

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.naad.music.AppContainer
import com.naad.music.R
import com.naad.music.data.library.SavedItem
import com.naad.music.data.library.SavedKey
import com.naad.music.data.library.SavedKind
import com.naad.music.model.ArtistDetails
import com.naad.music.model.RadioStation
import com.naad.music.ui.Destinations
import com.naad.music.ui.common.EmptyMessage
import com.naad.music.ui.common.LoadState
import com.naad.music.ui.common.ResourceContent
import com.naad.music.ui.common.ResourceViewModel
import com.naad.music.ui.common.followersText
import com.naad.music.ui.common.rememberTrackActions
import com.naad.music.ui.common.sectionRows
import com.naad.music.ui.designsystem.CollectionAction
import com.naad.music.ui.designsystem.CollectionActions
import com.naad.music.ui.designsystem.CollectionHero
import com.naad.music.ui.designsystem.CollectionMenuItem
import com.naad.music.ui.designsystem.CollectionTopBar
import com.naad.music.ui.designsystem.HeroLine
import com.naad.music.ui.designsystem.SectionHeader
import com.naad.music.ui.designsystem.SectionSpacing
import com.naad.music.ui.designsystem.TrackRow
import com.naad.music.ui.designsystem.heroLine
import com.naad.music.ui.designsystem.rememberHeaderScrolledAway
import com.naad.music.ui.designsystem.shareLink
import kotlinx.coroutines.launch

/**
 * An artist (Figma "Artist · Phone"): the top bar; the round photo, the name (with JioSaavn's verified mark) and
 * "Artist · 110.8M Followers"; Follow, Play and Artist Radio; Top Songs (the first [TOP_SONGS_SHOWN], "See all" for the
 * full list); then JioSaavn's rows for the artist in its order (Just *artist*, Featured In, Top Albums, Singles,
 * Latest Releases).
 */
@Composable
fun ArtistScreen(artistId: String, container: AppContainer, destinations: Destinations) {
    val vm = viewModel<ResourceViewModel<ArtistDetails>>(
        factory = ResourceViewModel.factory { container.jioSaavn.artist(artistId) },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val savedKeys by container.library.savedKeys.collectAsStateWithLifecycle()
    val player = container.playerConnection
    val actions = rememberTrackActions(container)
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val loaded = (state as? LoadState.Loaded)?.value
    val following = loaded != null && SavedKey(loaded.artist.id, SavedKind.Artist) in savedKeys
    val toggleFollow: () -> Unit = {
        if (loaded != null) {
            val artist = loaded.artist
            scope.launch { container.library.toggleSaved(SavedItem(artist.id, SavedKind.Artist, artist.name, "Artist", artist.imageUrl)) }
        }
    }

    Column(Modifier.fillMaxSize()) {
        CollectionTopBar(
            title = loaded?.artist?.name.orEmpty(),
            scrolled = rememberHeaderScrolledAway(listState),
            onBack = destinations.back,
            menu = loaded?.let { details ->
                { close ->
                    CollectionMenuItem(if (following) "Unfollow" else "Follow", R.drawable.ic_person) {
                        close()
                        toggleFollow()
                    }
                    details.shareUrl?.let { url ->
                        CollectionMenuItem("Share", R.drawable.ic_share) {
                            close()
                            shareLink(context, details.artist.name, url)
                        }
                    }
                }
            },
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            ResourceContent(vm) { details ->
                val artist = details.artist
                val songs = details.topSongs
                if (songs.isEmpty() && details.sections.isEmpty()) {
                    EmptyMessage("${artist.name} has nothing to show yet.")
                    return@ResourceContent
                }
                val shown = songs.take(TOP_SONGS_SHOWN)
                val station = RadioStation(
                    id = artist.id,
                    title = artist.name,
                    subtitle = null,
                    imageUrl = artist.imageUrl,
                    kind = RadioStation.Kind.Artist,
                    name = artist.name,
                    language = details.language,
                )
                LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = SectionSpacing)) {
                    item(key = "hero") {
                        CollectionHero(
                            imageUrl = artist.imageUrl,
                            title = artist.name,
                            circular = true,
                            verified = details.isVerified,
                            titleStyle = MaterialTheme.typography.headlineLargeEmphasized,
                        ) {
                            HeroLine(heroLine("Artist", details.followerCount?.let(::followersText)) ?: "Artist")
                        }
                    }
                    item(key = "actions") {
                        CollectionActions(
                            onPlay = { player.play(songs, shuffle = false, source = artist.name) },
                            leading = CollectionAction.Follow(following, toggleFollow),
                            trailing = CollectionAction.Tonal(R.drawable.ic_radio, "Artist Radio", enabled = details.hasRadio) {
                                destinations.playStation(station)
                            },
                            playEnabled = songs.isNotEmpty(),
                            modifier = Modifier.padding(top = SectionSpacing),
                        )
                    }
                    if (shown.isNotEmpty()) {
                        item(key = "top-songs") {
                            val hasMore = (details.songCount ?: 0) > shown.size || songs.size > shown.size
                            SectionHeader(
                                "Top Songs",
                                modifier = Modifier.padding(top = SectionSpacing),
                                onSeeAll = if (hasMore) ({ destinations.openArtistSongs(artist.id, artist.name) }) else null,
                            )
                        }
                        itemsIndexed(shown, key = { index, track -> "track-$index-${track.id}" }) { index, track ->
                            TrackRow(track, actions = actions, onClick = { player.play(songs, index, source = artist.name) })
                        }
                    }
                    sectionRows(details.sections, player, destinations)
                }
            }
        }
    }
}

/** Top Songs shown on the page, as in the design; "See all" opens every song. */
private const val TOP_SONGS_SHOWN = 5
