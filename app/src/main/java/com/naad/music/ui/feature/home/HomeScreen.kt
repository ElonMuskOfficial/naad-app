package com.naad.music.ui.feature.home

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.naad.music.AppContainer
import com.naad.music.R
import com.naad.music.model.Section
import com.naad.music.model.Track
import com.naad.music.ui.Destinations
import com.naad.music.ui.common.EmptyMessage
import com.naad.music.ui.common.LocalSnackbars
import com.naad.music.ui.common.ErrorMessage
import com.naad.music.ui.common.LoadState
import com.naad.music.ui.common.PullToRefresh
import com.naad.music.ui.common.ResourceViewModel
import com.naad.music.ui.common.openFromRow
import com.naad.music.ui.designsystem.HeaderToRow
import com.naad.music.ui.designsystem.MediaTile
import com.naad.music.ui.designsystem.SectionBlock
import com.naad.music.ui.designsystem.SectionHeader
import com.naad.music.ui.designsystem.SectionSpacing
import com.naad.music.ui.designsystem.screenMargin
import kotlinx.coroutines.launch

/**
 * Home (Figma "Home · Phone"):
 * - the "Naad" title and Settings;
 * - the music languages as chips (tapping one removes it; "Add Languages" opens the list);
 * - Recently Played, from the library, only once something has been played;
 * - every section JioSaavn's home feed sends, in its order and layout: the first is the hero carousel, two-row rows
 *   are a two-row grid, the rest single rows ([SectionBlock]). "See all" only where JioSaavn offers a full list.
 * A song plays with the rest of its row; a radio station starts; anything else opens its page.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(container: AppContainer, destinations: Destinations) {
    // The feed is in the chosen languages, so a new choice gives a new feed (the view model is keyed by it).
    val languages by container.languages.languages.collectAsStateWithLifecycle(initialValue = null)
    val chosen = languages ?: return
    val vm = viewModel<ResourceViewModel<List<Section>>>(
        key = "home-${chosen.joinToString(",")}",
        factory = ResourceViewModel.factory { container.jioSaavn.home() },
    )
    val recent by container.library.recentlyPlayed.collectAsStateWithLifecycle(initialValue = null)
    // Read in a few milliseconds; the page waits for it, so its sections don't move once shown.
    val recentTracks = recent ?: return
    val feed by vm.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbars = LocalSnackbars.current

    // The app scaffold already keeps every screen below the status bar.
    Column {
        // Settings, the languages and Recently Played are always there; only the feed below them loads or fails.
        PullToRefresh(vm) {
            LazyColumn(
                contentPadding = PaddingValues(bottom = SectionSpacing),
                verticalArrangement = Arrangement.spacedBy(SectionSpacing),
            ) {
                item(key = "top") {
                    Column {
                        HomeTopBar(onSettings = destinations.openSettings)
                        LanguageChips(
                            languages = chosen,
                            onRemove = { language ->
                                if (chosen.size == 1) {
                                    // JioSaavn's own message.
                                    snackbars?.show("Please select at least one language")
                                } else {
                                    scope.launch { container.languages.set(chosen - language) }
                                }
                            },
                            onAdd = destinations.openLanguages,
                        )
                    }
                }
                if (recentTracks.isNotEmpty()) {
                    item(key = "recently-played") {
                        RecentlyPlayed(recentTracks.take(RECENT_ON_HOME), onSeeAll = destinations.openRecentlyPlayed) { track ->
                            container.playerConnection.play(recentTracks, recentTracks.indexOf(track), source = "Recently Played")
                        }
                    }
                }
                when (val state = feed) {
                    LoadState.Loading -> item(key = "loading") {
                        Box(Modifier.fillMaxWidth().padding(top = 32.dp), contentAlignment = Alignment.Center) { LoadingIndicator() }
                    }
                    is LoadState.Failed -> item(key = "error") { ErrorMessage(state.error, onRetry = vm::reload) }
                    is LoadState.Loaded -> {
                        val sections = state.value
                        if (sections.isEmpty()) item(key = "empty") { EmptyMessage("Nothing to show right now.") }
                        itemsIndexed(sections, key = { index, s -> "section-$index-${s.key ?: s.title}" }) { index, section ->
                            SectionBlock(
                                section = section,
                                index = index,
                                onClick = { entity ->
                                    openFromRow(entity, section.items, container.playerConnection, destinations, source = section.title)
                                },
                                onSeeAll = section.more?.let { more -> { destinations.openSeeAll(section.title, more) } },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Recently Played songs shown on Home; the full list is in My Library. */
private const val RECENT_ON_HOME = 12

/** "Naad" in Headline Medium Emphasized and the Settings button, 64 dp tall; scrolls away with the feed. */
@Composable
private fun HomeTopBar(onSettings: () -> Unit) {
    val margin = screenMargin()
    Row(
        Modifier.fillMaxWidth().height(64.dp).padding(start = margin, end = margin - 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Naad", style = MaterialTheme.typography.headlineMediumEmphasized, modifier = Modifier.weight(1f))
        IconButton(onClick = onSettings) {
            Icon(painterResource(R.drawable.ic_settings), contentDescription = "Settings", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The chosen languages as selected filter chips, then "Add Languages" (JioSaavn's names). */
@Composable
private fun LanguageChips(languages: List<String>, onRemove: (String) -> Unit, onAdd: () -> Unit) {
    val margin = screenMargin()
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = margin),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        languages.forEach { language ->
            FilterChip(
                selected = true,
                onClick = { onRemove(language) },
                label = { Text(language.replaceFirstChar { it.titlecase() }) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) },
            )
        }
        FilterChip(
            selected = false,
            onClick = onAdd,
            label = { Text("Add Languages") },
            leadingIcon = {
                Icon(
                    painterResource(R.drawable.ic_add),
                    contentDescription = null,
                    Modifier.size(FilterChipDefaults.IconSize),
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
        )
    }
}

/** The songs last played, newest first, as 116 dp cards. */
@Composable
private fun RecentlyPlayed(tracks: List<Track>, onSeeAll: () -> Unit, onPlay: (Track) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(HeaderToRow)) {
        SectionHeader("Recently Played", onSeeAll = onSeeAll)
        LazyRow(contentPadding = PaddingValues(horizontal = screenMargin()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(tracks) { track -> MediaTile(track, 116.dp, MaterialTheme.shapes.large, onClick = { onPlay(track) }) }
        }
    }
}
