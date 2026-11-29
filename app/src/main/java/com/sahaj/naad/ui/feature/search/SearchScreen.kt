package com.sahaj.naad.ui.feature.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sahaj.naad.AppContainer
import com.sahaj.naad.model.SearchType
import com.sahaj.naad.model.Track
import com.sahaj.naad.ui.Destinations
import com.sahaj.naad.ui.common.EmptyMessage
import com.sahaj.naad.ui.common.LoadStateContent
import com.sahaj.naad.ui.common.rememberTrackActions
import com.sahaj.naad.ui.designsystem.EntityRow

@Composable
fun SearchScreen(container: AppContainer, destinations: Destinations) {
    val vm = viewModel<SearchViewModel>(factory = SearchViewModel.factory(container.jioSaavn))
    val results by vm.results.collectAsStateWithLifecycle()
    val keyboard = LocalSoftwareKeyboardController.current
    val actions = rememberTrackActions(container)

    Column(Modifier.fillMaxSize()) {
        // YouTube Music's search bar: a #1A1A1A pill with no outline or underline.
        TextField(
            value = vm.query,
            onValueChange = vm::onQueryChange,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            placeholder = { Text("Songs, albums, artists, playlists") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (vm.query.isNotEmpty()) {
                    IconButton(onClick = vm::clear) { Icon(Icons.Filled.Close, contentDescription = "Clear") }
                }
            },
            singleLine = true,
            shape = CircleShape,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
                cursorColor = MaterialTheme.colorScheme.onSurface,
                focusedPlaceholderColor = Color(0xFFBBBBBB),
                unfocusedPlaceholderColor = Color(0xFFBBBBBB),
                focusedLeadingIconColor = MaterialTheme.colorScheme.onSurface,
                unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurface,
                focusedTrailingIconColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTrailingIconColor = MaterialTheme.colorScheme.onSurface,
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {
                keyboard?.hide()
                vm.submit()
            }),
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(SearchType.entries) { _, type ->
                FilterChip(
                    selected = vm.type == type,
                    onClick = { vm.selectType(type) },
                    label = { Text(type.label()) },
                    // YouTube Music: a grey chip, and the selected one is white with black text.
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        labelColor = MaterialTheme.colorScheme.onSurface,
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    border = null,
                )
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            val current = results
            if (current == null) {
                EmptyMessage("Search for songs, albums, artists and playlists.")
            } else {
                LoadStateContent(current, onRetry = vm::retry) { page ->
                    if (page.items.isEmpty()) {
                        EmptyMessage("No results for “${vm.submittedQuery.orEmpty()}”.")
                        return@LoadStateContent
                    }
                    val tracks = page.items.filterIsInstance<Track>()
                    LazyColumn(Modifier.fillMaxSize()) {
                        itemsIndexed(page.items) { _, entity ->
                            EntityRow(entity, actions = actions, onClick = {
                                if (entity is Track) {
                                    container.playerConnection.play(tracks, tracks.indexOf(entity))
                                } else {
                                    destinations.open(entity)
                                }
                            })
                        }
                    }
                }
            }
        }
    }
}

private fun SearchType.label() = when (this) {
    SearchType.Songs -> "Songs"
    SearchType.Albums -> "Albums"
    SearchType.Artists -> "Artists"
    SearchType.Playlists -> "Playlists"
}
