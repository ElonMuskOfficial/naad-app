package com.naad.music.ui.feature.search

import com.naad.music.data.SourceResult
import com.naad.music.model.Channel
import com.naad.music.model.MediaEntity

/** What Search shows below Recent Searches with nothing typed: JioSaavn's trending searches and its Browse channels. */
data class SearchHome(val trending: List<MediaEntity>, val channels: List<Channel>)

/**
 * Joins the two calls behind [SearchHome]. Either one alone is enough to show (the other's section is left out); only
 * when both fail is the page an error, with the trending call's reason.
 */
fun searchHome(trending: SourceResult<List<MediaEntity>>, channels: SourceResult<List<Channel>>): SourceResult<SearchHome> =
    if (trending is SourceResult.Failure && channels is SourceResult.Failure) {
        trending
    } else {
        SourceResult.Success(
            SearchHome(
                trending = (trending as? SourceResult.Success)?.value.orEmpty(),
                channels = (channels as? SourceResult.Success)?.value.orEmpty(),
            ),
        )
    }
