package com.naad.music.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.text.LinkAnnotation
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.naad.music.model.ArtistRef
import com.naad.music.model.Track
import com.naad.music.ui.common.LocalTrackNavigation
import com.naad.music.ui.common.TrackActions
import com.naad.music.ui.common.TrackNavigation
import com.naad.music.ui.designsystem.TrackOptionsSheet
import com.naad.music.ui.feature.player.ArtistLine
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Artists and Album in the song menu, and the full player's per-artist links. */
@RunWith(AndroidJUnit4::class)
class GoToArtistTest {
    @get:Rule
    val compose = createComposeRule()

    private val opened = mutableListOf<String>()
    private val navigation = TrackNavigation(
        openArtist = { opened += "artist:$it" },
        openAlbum = { opened += "album:$it" },
    )
    private val actions = TrackActions(emptySet(), {}, {}, {}, {})

    private val song = Track(
        id = "saavn:song",
        title = "Dil Hi Toh Hai",
        artists = "Pritam, Arijit Singh, Antara Mitra",
        album = "The Sky Is Pink",
        albumId = "saavn:album",
        durationSec = 281,
        imageUrl = null,
        artistRefs = listOf(
            ArtistRef("saavn:pritam", "Pritam"),
            ArtistRef("saavn:arijit", "Arijit Singh"),
            ArtistRef("saavn:antara", "Antara Mitra"),
        ),
    )

    private fun showSheet(track: Track) = compose.setContent {
        CompositionLocalProvider(LocalTrackNavigation provides navigation) {
            TrackOptionsSheet(track, actions, onDismiss = {})
        }
    }

    @Test
    fun menuArtistsLetsTheUserPickOne() {
        showSheet(song)
        compose.onNodeWithText("Artists").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Arijit Singh").performClick()
        compose.waitForIdle()
        assertEquals(listOf("artist:saavn:arijit"), opened)
    }

    @Test
    fun menuArtistsOpensTheOnlyArtist() {
        showSheet(song.copy(artistRefs = song.artistRefs.take(1)))
        compose.onNodeWithText("Artists").performClick()
        compose.waitForIdle()
        assertEquals(listOf("artist:saavn:pritam"), opened)
    }

    @Test
    fun menuAlbumOpensTheAlbum() {
        showSheet(song)
        compose.onNodeWithText("Album").performClick()
        compose.waitForIdle()
        assertEquals(listOf("album:saavn:album"), opened)
    }

    @Test
    fun menuHidesTheOptionsASongCannotUse() {
        // A song saved before artist ids were kept, with no album either.
        showSheet(song.copy(artistRefs = emptyList(), albumId = null))
        compose.onAllNodesWithText("Artists").assertCountEquals(0)
        compose.onAllNodesWithText("Album").assertCountEquals(0)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun eachNameInThePlayerOpensThatArtist() {
        compose.setContent {
            CompositionLocalProvider(LocalTrackNavigation provides navigation) {
                ArtistLine(song.artists, song.artistRefs)
            }
        }
        val line = compose.onNodeWithText("Pritam, Arijit Singh, Antara Mitra")
        line.performFirstLinkClick { (it.item as? LinkAnnotation.Clickable)?.tag == "saavn:arijit" }
        line.performFirstLinkClick { (it.item as? LinkAnnotation.Clickable)?.tag == "saavn:antara" }
        compose.waitForIdle()
        assertEquals(listOf("artist:saavn:arijit", "artist:saavn:antara"), opened)
    }
}
