package com.naad.music.ui.feature.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.naad.music.AppContainer
import com.naad.music.R
import com.naad.music.data.library.SavedItem
import com.naad.music.data.library.SavedKind
import com.naad.music.data.library.UserPlaylist
import com.naad.music.model.Track
import com.naad.music.ui.Destinations
import com.naad.music.ui.designsystem.Artwork
import com.naad.music.ui.designsystem.IconTile
import com.naad.music.ui.designsystem.ListArtworkSize
import com.naad.music.ui.designsystem.ListRow
import com.naad.music.ui.designsystem.PlaylistMosaic
import com.naad.music.ui.designsystem.PlaylistNameDialog
import com.naad.music.ui.designsystem.screenMargin

/**
 * My Library (Figma "My Library · Phone", "· Filter Albums", "· Empty (first launch)", "· New Playlist dialog"):
 * - "My Library" and Search, which turns the title into a field that narrows the list by title as you type;
 * - the filter chips Playlists · Albums · Artists · Podcasts (one at a time; tapping the selected one clears it);
 * - Liked Songs, Recently Played (once something has been played) and New Playlist, only with no filter selected;
 * - the user's playlists, then what they saved from JioSaavn, newest first ([libraryEntries]);
 * - on first launch, with nothing liked or saved, "Nothing saved yet" and Browse, which opens the Search tab.
 * Everything is read from the phone.
 */
@Composable
fun LibraryScreen(container: AppContainer, destinations: Destinations) {
    val library = container.library
    val playlists by library.playlists.collectAsStateWithLifecycle<List<UserPlaylist>?>(initialValue = null)
    val saved by library.saved.collectAsStateWithLifecycle<List<SavedItem>?>(initialValue = null)
    val recent by library.recentlyPlayed.collectAsStateWithLifecycle<List<Track>>(initialValue = emptyList())
    val likedIds by container.likedSongs.likedIds.collectAsStateWithLifecycle()

    var filter by rememberSaveable { mutableStateOf<LibraryFilter?>(null) }
    var searching by rememberSaveable { mutableStateOf(false) }
    val query = rememberTextFieldState()
    var creating by rememberSaveable { mutableStateOf(false) }

    fun closeSearch() {
        searching = false
        query.clearText()
    }
    BackHandler(enabled = searching) { closeSearch() }

    Column(Modifier.fillMaxSize()) {
        if (searching) LibrarySearchField(query, onClose = ::closeSearch) else LibraryTopBar(onSearch = { searching = true })
        FilterChips(selected = filter, onSelect = { filter = if (filter == it) null else it })

        val ownPlaylists = playlists
        val savedItems = saved
        // Both lists come from the database within milliseconds; wait for them so the empty state doesn't flash.
        if (ownPlaylists == null || savedItems == null) return@Column

        val text = query.text.toString()
        val builtIns = builtInRows(filter, text, hasRecentlyPlayed = recent.isNotEmpty())
        val entries = libraryEntries(ownPlaylists, savedItems, filter, text)
        val firstLaunch = likedIds.isEmpty() && ownPlaylists.isEmpty() && savedItems.isEmpty() && recent.isEmpty()

        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp)) {
            items(builtIns, key = { "builtin-${it.name}" }) { row ->
                when (row) {
                    BuiltInRow.LikedSongs -> ListRow(
                        title = row.title,
                        subtitle = playlistSubtitle(likedIds.size),
                        onClick = destinations.openLikedSongs,
                        leading = {
                            IconTile(
                                R.drawable.ic_favorite_filled,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        },
                    )
                    BuiltInRow.RecentlyPlayed -> ListRow(
                        title = row.title,
                        subtitle = "Songs you played lately",
                        onClick = destinations.openRecentlyPlayed,
                        leading = {
                            IconTile(
                                R.drawable.ic_history,
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        },
                    )
                    BuiltInRow.NewPlaylist -> ListRow(
                        title = row.title,
                        onClick = { creating = true },
                        leading = {
                            IconTile(
                                R.drawable.ic_add,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            )
                        },
                    )
                }
            }
            items(entries, key = { it.key }) { entry ->
                when (entry) {
                    is LibraryEntry.Own -> ListRow(
                        title = entry.playlist.name,
                        subtitle = playlistSubtitle(entry.playlist.songCount),
                        onClick = { destinations.openUserPlaylist(entry.playlist.id) },
                        leading = { PlaylistMosaic(entry.playlist.covers) },
                    )
                    is LibraryEntry.Saved -> SavedRow(entry.item, onClick = { open(entry.item, destinations) })
                }
            }
            when {
                firstLaunch && filter == null && text.isBlank() -> item(key = "first-launch") {
                    NothingSaved(onBrowse = destinations.openSearch)
                }
                entries.isEmpty() && builtIns.isEmpty() -> item(key = "no-results") {
                    Message(if (text.isNotBlank()) "No results found for “${text.trim()}”" else "Nothing saved here yet.")
                }
            }
        }
    }

    if (creating) {
        PlaylistNameDialog(
            title = "New Playlist",
            confirmLabel = "Create",
            onDismiss = { creating = false },
            onSubmit = { name -> library.createPlaylist(name).onSuccess(destinations.openUserPlaylist) },
        )
    }
}

private val LibraryEntry.key: String
    get() = when (this) {
        is LibraryEntry.Own -> "own-${playlist.id}"
        is LibraryEntry.Saved -> "saved-${item.kind}-${item.id}"
    }

/** Opens a saved item's page (album, playlist, artist, or a followed podcast's Show page). */
private fun open(item: SavedItem, destinations: Destinations) {
    when (item.kind) {
        SavedKind.Album -> destinations.openAlbum(item.id)
        SavedKind.Playlist -> destinations.openPlaylist(item.id)
        SavedKind.Artist -> destinations.openArtist(item.id)
        SavedKind.Show -> destinations.openShow(item.id)
    }
}

/** "My Library" in Headline Medium Emphasized and Search, 64 dp tall; Search's icon lines up with the top bars' icons. */
@Composable
private fun LibraryTopBar(onSearch: () -> Unit) {
    val margin = screenMargin()
    Row(
        Modifier.fillMaxWidth().height(64.dp).padding(start = margin, end = margin - 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "My Library",
            style = MaterialTheme.typography.headlineMediumEmphasized,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onSearch) {
            Icon(painterResource(R.drawable.ic_search), contentDescription = "Search My Library", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * Search inside the library: Material's search input field in place of the title, as on the Search tab, focused when
 * it opens. The list below narrows as you type, so there is no separate results view. Back (the arrow or the system's)
 * closes it and shows everything again.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LibrarySearchField(query: TextFieldState, onClose: () -> Unit) {
    val focus = remember { FocusRequester() }
    val searchBarState = rememberSearchBarState(initialValue = SearchBarValue.Expanded)
    LaunchedEffect(Unit) { focus.requestFocus() }
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = screenMargin(), vertical = 4.dp),
        shape = SearchBarDefaults.inputFieldShape,
        color = SearchBarDefaults.colors().containerColor,
    ) {
        SearchBarDefaults.InputField(
            textFieldState = query,
            searchBarState = searchBarState,
            onSearch = {},
            modifier = Modifier.focusRequester(focus),
            placeholder = { Text("Search My Library", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = {
                IconButton(onClick = onClose) { Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back") }
            },
            trailingIcon = {
                if (query.text.isNotEmpty()) {
                    IconButton(onClick = { query.clearText() }) { Icon(painterResource(R.drawable.ic_close), contentDescription = "Clear") }
                }
            },
        )
    }
}

/** Playlists · Albums · Artists · Podcasts; the selected one shows a check, as Material's filter chips do. */
@Composable
private fun FilterChips(selected: LibraryFilter?, onSelect: (LibraryFilter) -> Unit) {
    val margin = screenMargin()
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = margin, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LibraryFilter.entries.forEach { option ->
            val isSelected = option == selected
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(option) },
                label = { Text(option.label) },
                leadingIcon = if (isSelected) {
                    { Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) }
                } else {
                    null
                },
            )
        }
    }
}

/** A saved album, JioSaavn playlist, artist (round) or show. */
@Composable
private fun SavedRow(item: SavedItem, onClick: () -> Unit) {
    ListRow(
        title = item.title,
        subtitle = item.subtitleText(),
        onClick = onClick,
        leading = {
            Artwork(
                item.imageUrl,
                size = ListArtworkSize,
                shape = if (item.kind == SavedKind.Artist) CircleShape else MaterialTheme.shapes.small,
            )
        },
    )
}

/** The first-launch message (the approved design's wording) and Browse, which opens the Search tab. */
@Composable
private fun NothingSaved(onBrowse: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painterResource(R.drawable.ic_library_music),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.height(16.dp))
        Text("Nothing saved yet", style = MaterialTheme.typography.headlineSmallEmphasized, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            "Like songs, and save albums, playlists and podcasts or follow artists. They’ll appear here.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        FilledTonalButton(onClick = onBrowse, contentPadding = ButtonDefaults.ButtonWithIconContentPadding) {
            Icon(painterResource(R.drawable.ic_search), contentDescription = null, Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.size(ButtonDefaults.IconSpacing))
            Text("Browse")
        }
    }
}

@Composable
private fun Message(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 32.dp),
    )
}
