package com.naad.music.data.jiosaavn

import com.naad.music.data.SourceError
import com.naad.music.data.SourceResult
import com.naad.music.model.Album
import com.naad.music.model.MoreLink
import com.naad.music.model.Playlist
import com.naad.music.model.PodcastShow
import com.naad.music.model.Track
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Podcasts (`podcast.getAll`, `show.*`) and Browse (`browse_discover`, `channel.getDetails`), against recorded fixtures. */
class PodcastBrowseClientTest {
    private val server = FakeServer.fixtures()
    private val client = server.jioSaavn()

    private fun <T> SourceResult<T>.value(): T = (this as SourceResult.Success).value
    private fun SourceResult<*>.error(): SourceError = (this as SourceResult.Failure).error
    private fun FakeServer.request(call: String) = requests.first { it.url.queryParameter("__call") == call }.url

    /** [name]'s fixture with its `modules` map in reverse key order, so only `position` can give the right order. */
    private fun withModulesReversed(name: String): String {
        val body = JioSaavnJson.parseToJsonElement(fixture(name)).jsonObject
        val modules = body.getValue("modules").jsonObject
        return JsonObject(body + ("modules" to JsonObject(modules.entries.reversed().associate { it.toPair() }))).toString()
    }

    @Test
    fun `podcast home rows follow position, not the order of keys`() = runTest {
        val body = withModulesReversed("podcast_getAll.json")
        val rows = FakeServer { textResponse(it, body) }.jioSaavn().podcastHome().value()

        assertEquals(23, rows.size)
        assertEquals(
            listOf("Trending Podcasts", "Best of Religion & Spirituality Podcasts", "Ishq Wale Podcasts", "Comedy Shots", "You Might Like"),
            rows.take(5).map { it.section.title },
        )
        assertEquals("Popular Health & Fitness Podcasts", rows.last().section.title)
        // Stray spaces in titles are trimmed.
        assertTrue(rows.any { it.section.title == "Kahaniyon Ka Karwaan" })
    }

    @Test
    fun `podcast home cards use the square cover, and keep the banner apart`() = runTest {
        val rows = client.podcastHome().value()
        val shows = rows.flatMap { it.section.items }

        assertTrue(shows.all { it is PodcastShow && it.id.startsWith(ID_PREFIX) })
        assertTrue(shows.all { it.imageUrl!!.startsWith("https://") && it.imageUrl!!.endsWith("-500x500.jpg") })
        val first = shows.first() as PodcastShow
        assertEquals("saavn:63565", first.id)
        assertEquals("Shri Krishna Amritvani", first.title)
        assertEquals("https://c.sop.saavncdn.com/Shri-Krishna-Amritvani-20211001160841-BG.jpg", first.bannerUrl)
        assertTrue(first.description!!.startsWith("The knowledge of Bhagawad Gita"))
        assertEquals("podcast.getAll", server.requests.single().url.queryParameter("__call"))
    }

    @Test
    fun `podcast home rows carry subtitles, scroll types and See all, with empty subtitles as null`() = runTest {
        val rows = client.podcastHome().value()
        val trending = rows.first()

        assertEquals("Most Heard in India", trending.subtitle)
        assertEquals("SS_CONDENSED", trending.scrollType)
        assertEquals("podcast_home_module_190", trending.section.key)
        assertEquals(MoreLink("podcast.getMoreData", "p", "n"), trending.section.more)
        val youMightLike = rows.single { it.section.title == "You Might Like" }
        assertNull(youMightLike.subtitle)
        assertNull(youMightLike.section.more)
        assertNull(rows.single { it.section.title == "JioSaavn Originals & Exclusives" }.subtitle)
    }

    @Test
    fun `podcast See all sends the row's source with its page and size names`() = runTest {
        val body = """{"data":[{"id":"348531","title":"Krishna - The Supreme Soul","type":"show",""" +
            """"image":"https://c.sop.saavncdn.com/k-BG.jpg","more_info":{"square_image":"https://c.sop.saavncdn.com/k-500x500.jpg"}}],"last_page":false}"""
        val more = FakeServer { textResponse(it, body) }
        val row = client.podcastHome().value()[1].section

        val shows = more.jioSaavn().podcastMore(row, page = 2).value()

        assertEquals(listOf("saavn:348531"), shows.map { it.id })
        val url = more.requests.single().url
        assertEquals("podcast.getMoreData", url.queryParameter("__call"))
        assertEquals("podcast_home_module_143", url.queryParameter("source"))
        assertEquals("2", url.queryParameter("p"))
        assertEquals("50", url.queryParameter("n"))
    }

    @Test
    fun `a show's page has its seasons, current season and newest episodes, without the placeholder publisher`() = runTest {
        val details = client.show("saavn:604856").value()
        val show = details.show

        assertEquals("saavn:604856", show.id)
        assertEquals("Saaya: A Cursed Love Story | Pocket FM", show.title)
        assertNull(show.publisher) // label and partner_name are both "Podcaster"
        assertNull(show.subtitle)
        assertEquals(6856L, show.followerCount) // followers_count, not fan_count (6871)
        assertEquals(15, show.episodeCount)
        assertTrue(show.imageUrl!!.endsWith("-500x500.jpg"))
        assertEquals(listOf(1, 2), show.seasons.map { it.number })
        assertEquals(listOf("Season 1", "Season 2"), show.seasons.map { it.title })
        assertEquals(2, details.season)
        assertEquals("Ep 30 - Arnav Is Shocked", details.episodes.first().title)
        assertTrue(details.episodes.all { it.showId == "saavn:604856" && it.showTitle == show.title })

        val url = server.request("show.getHomePage")
        assertEquals("604856", url.queryParameter("show_id"))
        assertNull(url.queryParameter("season_number"))
        assertEquals("20", url.queryParameter("n"))
    }

    @Test
    fun `asking for a season sends its number`() = runTest {
        client.show("saavn:604856", season = 1)

        assertEquals("1", server.request("show.getHomePage").queryParameter("season_number"))
    }

    @Test
    fun `a real label is the publisher`() = runTest {
        val body = """{"show_details":{"id":"210294","title":"Bakwaas Bandh Kar","type":"show",""" +
            """"more_info":{"label":"Omny Studios (OG)","partner_name":"Omny Studios","followers_count":"19195","fan_count":"19216"}},""" +
            """"seasons":[],"episodes":[]}"""
        val show = FakeServer { textResponse(it, body) }.jioSaavn().show("saavn:210294").value().show

        assertEquals("Omny Studios (OG)", show.publisher)
        assertEquals(19195L, show.followerCount)
    }

    @Test
    fun `an episode plays as a track with its own id, the show standing in for the artist`() = runTest {
        val episode = client.show("saavn:604856").value().episodes.first()
        val track = episode.toTrack()

        assertTrue(episode.id.startsWith(ID_PREFIX))
        assertEquals(713, episode.durationSec)
        assertEquals(106790L, episode.playCount)
        assertEquals(2, episode.seasonNumber)
        assertEquals(episode.id, track.id)
        assertEquals("Saaya: A Cursed Love Story | Pocket FM", track.artists)
        assertNull(track.albumId)
        assertEquals(713, track.durationSec)
    }

    @Test
    fun `episode pages send the show, season, page and size and come oldest first`() = runTest {
        val episodes = client.showEpisodes("saavn:604856", season = 1, page = 2).value()

        assertEquals(listOf("Ep 1 - Saaya", "Ep 2 - Bargad Ka Ped"), episodes.take(2).map { it.title })
        assertTrue(episodes.all { it.showId == "saavn:604856" })
        val url = server.request("show.getAllEpisodes")
        assertEquals("604856", url.queryParameter("show_id"))
        assertEquals("1", url.queryParameter("season_number"))
        assertEquals("2", url.queryParameter("p"))
        assertEquals("20", url.queryParameter("n"))
    }

    @Test
    fun `an empty episode page is the end of the list`() = runTest {
        val empty = FakeServer { textResponse(it, "[]") }.jioSaavn()

        assertEquals(emptyList<Any>(), empty.showEpisodes("saavn:604856", season = null, page = 9).value())
    }

    @Test
    fun `browse lists the channels in order, without the JioTunes caller-tune channel`() = runTest {
        val channels = client.browse().value()

        assertEquals(39, channels.size) // 40 tiles in the fixture, one of them Top JioTunes
        assertTrue(channels.none { it.id == "saavn:104" || "JioTunes" in it.title })
        assertEquals("saavn:27", channels.first().id)
        assertEquals("Romance", channels.first().title)
        assertEquals("mood", channels.first().kind)
        assertNull(channels.first().badge)
        assertTrue(channels.first().shareUrl!!.startsWith("https://"))
        assertEquals("app.getLaunchData", server.requests.single().url.queryParameter("__call"))
        assertEquals("www.saavn.com", server.requests.single().url.host)
    }

    @Test
    fun `a channel's rows follow position, with their layout and the editor's note apart`() = runTest {
        val body = withModulesReversed("channel_getDetails.json")
        val fake = FakeServer { textResponse(it, body) }
        val page = fake.jioSaavn().channel("saavn:33").value()

        assertEquals("saavn:33", page.channel.id)
        assertEquals("Alternative", page.channel.title)
        assertEquals("https://www.jiosaavn.com/s/channel/alternative/nmutII8VgGM_", page.channel.shareUrl)
        assertEquals("All About Alternative Music.", page.editorsNote)
        assertEquals(8261L, page.followerCount)
        assertEquals(listOf("What's Hot", "Top Playlists", "Top Songs"), page.rows.map { it.section.title })
        assertEquals(listOf("SS_Basic", "SS_Basic_Double", "SS_Condensed"), page.rows.map { it.scrollType })
        assertTrue(page.rows[0].section.items.all { it is Album })
        assertTrue(page.rows[1].section.items.all { it is Playlist })
        assertTrue(page.rows[2].section.items.all { it is Track })
        assertTrue(page.rows.all { it.section.more == null })
        val url = fake.requests.single().url
        assertEquals("www.jiosaavn.com", url.host)
        assertEquals("web6dot0", url.queryParameter("ctx"))
        assertEquals("33", url.queryParameter("channel_id"))
    }

    @Test
    fun `a podcast channel's row holds shows`() = runTest {
        val page = FakeServer.fixtures(mapOf("channel.getDetails" to "channel_getDetails_shows.json"))
            .jioSaavn().channel("saavn:142").value()

        assertEquals(listOf("Top Shows"), page.rows.map { it.section.title })
        assertEquals("SS_Widescreen", page.rows.single().scrollType)
        assertTrue(page.rows.single().section.items.all { it is PodcastShow })
    }

    @Test
    fun `an unknown channel is a bad payload`() = runTest {
        val c = FakeServer { textResponse(it, """{"available":"0","language":""}""") }.jioSaavn()

        assertEquals(SourceError.BadPayload, c.channel("saavn:999999").error())
    }

    @Test
    fun `api errors surface from every podcast and browse call`() = runTest {
        val c = FakeServer { textResponse(it, """{"status":"failure","message":"season not available"}""") }.jioSaavn()

        assertTrue(c.podcastHome().error() is SourceError.Api)
        assertTrue(c.show("saavn:1").error() is SourceError.Api)
        assertTrue(c.showEpisodes("saavn:1", season = 1, page = 1).error() is SourceError.Api)
        assertTrue(c.browse().error() is SourceError.Api)
        assertTrue(c.channel("saavn:1").error() is SourceError.Api)
    }

    @Test
    fun `answers of the wrong shape are bad payloads`() = runTest {
        val c = FakeServer { textResponse(it, """{"modules":"none"}""") }.jioSaavn()

        assertEquals(SourceError.BadPayload, c.podcastHome().error())
        assertEquals(SourceError.BadPayload, c.show("saavn:1").error())
        assertEquals(SourceError.BadPayload, c.showEpisodes("saavn:1", season = null, page = 1).error())
        assertEquals(SourceError.BadPayload, c.browse().error())
    }
}
