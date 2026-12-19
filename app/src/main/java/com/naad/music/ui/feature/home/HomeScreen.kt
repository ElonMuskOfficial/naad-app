package com.naad.music.ui.feature.home

import com.naad.music.ui.designsystem.PageTopPadding
import com.naad.music.ui.designsystem.PageBottomPadding
import com.naad.music.ui.designsystem.SectionGap
import com.naad.music.ui.designsystem.CarouselSection
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.naad.music.AppContainer
import com.naad.music.model.Section
import com.naad.music.ui.Destinations
import com.naad.music.ui.common.EmptyMessage
import com.naad.music.ui.common.ResourceContent
import com.naad.music.ui.common.openFromRow
import com.naad.music.ui.common.ResourceViewModel
import com.naad.music.ui.designsystem.NaadHeader

/**
 * JioSaavn's home feed, every section the server sends, with its titles and order: songs, albums, playlists, artists
 * and radio stations. A song plays the rest of its row; a station starts.
 */
@Composable
fun HomeScreen(container: AppContainer, destinations: Destinations) {
    // The feed is in the chosen languages, so a new choice gives a new feed (the view model is keyed by it).
    val languages by container.languages.languages.collectAsStateWithLifecycle(initialValue = null)
    val key = languages?.joinToString(",") ?: return
    val vm = viewModel<ResourceViewModel<List<Section>>>(
        key = "home-$key",
        factory = ResourceViewModel.factory { container.jioSaavn.home() },
    )

    // The Naad heading is the first item of the feed, so it scrolls away with it. While loading or on an error
    // there is no feed, and so no heading.
    ResourceContent(vm) { sections ->
        if (sections.isEmpty()) {
            EmptyMessage("Nothing to show right now.")
            return@ResourceContent
        }
        // The list sets all the spacing: the same gap between the heading and every section, none added by them.
        LazyColumn(
            contentPadding = PaddingValues(top = PageTopPadding, bottom = PageBottomPadding),
            verticalArrangement = Arrangement.spacedBy(SectionGap),
        ) {
            item { NaadHeader(onLanguages = destinations.openLanguages) }
            items(sections) { section ->
                CarouselSection(
                    section.title,
                    section.items,
                    onClick = { entity -> openFromRow(entity, section.items, container.playerConnection, destinations) },
                    onSeeAll = section.more?.let { more -> { destinations.openSeeAll(section.title, more) } },
                )
            }
        }
    }
}
