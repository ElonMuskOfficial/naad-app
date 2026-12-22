package com.naad.music.data.jiosaavn

import com.naad.music.data.SourceError
import com.naad.music.data.SourceResult
import com.naad.music.model.Album
import com.naad.music.model.Artist
import com.naad.music.model.MoreLink
import com.naad.music.model.Playlist
import com.naad.music.model.PodcastShow
import com.naad.music.model.RadioStation
import com.naad.music.model.SearchGroupKind
import com.naad.music.model.SearchType
import com.naad.music.model.Track
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** Every v1 call, run through the real HTTP layer against recorded fixtures. */
class JioSaavnClientTest {
    private val server = FakeServer.fixtures()
    private val client = server.jioSaavn()

    private fun <T> SourceResult<T>.value(): T = (this as SourceResult.Success).value
    private fun SourceResult<*>.error(): SourceError = (this as SourceResult.Failure).error

    /** The first request made for [call] (pages now make more calls after their own, for JioSaavn's rows). */
    private fun FakeServer.request(call: String) = requests.first { it.url.queryParameter("__call") == call }.url

    @Test
    fun `home has every section the server lists, in its position order with its titles`() = runTest {
        val sections = client.home().value()

        // The fixture's modules, by position; Trending Podcasts (shows only) is left out because nothing in it can play.
        assertEquals(
            listOf(
                "Trending Now", "Top Charts", "New Releases", "Editorial Picks", "Radio Stations",
                "Recommended Artist Stations", "What's Hot In Ahmedabad", "Fresh Hits", "Top Genres & Moods", "Best Of 90s",
                "New Releases Pop - Hindi",
            ),
            sections.map { it.title },
        )
        assertTrue(sections.all { it.items.isNotEmpty() })
        assertTrue(sections.single { it.title == "Editorial Picks" }.items.all { it is Playlist })
        val webCall = server.request("webapi.getLaunchData")
        assertEquals("www.jiosaavn.com", webCall.host)
        assertEquals("web6dot0", webCall.queryParameter("ctx"))
        assertTrue(server.requests.none { it.url.queryParameter("__call") == "app.getLaunchData" })
        assertTrue(sections.flatMap { it.items }.all { it.id.startsWith(ID_PREFIX) })
        assertTrue(sections.flatMap { it.items }.all { it.imageUrl?.startsWith("https://") != false })
    }

    @Test
    fun `autocomplete keeps the top result and the groups in JioSaavn's position order`() = runTest {
        val top = client.autocomplete("tum").value()

        // topquery is Tum Hi Ho; then artists (1), albums (2), songs (3), playlists (4), shows (5); episodes are empty.
        assertEquals("Tum Hi Ho", (top.top as Track).title)
        assertEquals(
            listOf(SearchGroupKind.Artists, SearchGroupKind.Albums, SearchGroupKind.Songs, SearchGroupKind.Playlists, SearchGroupKind.Podcasts),
            top.groups.map { it.kind },
        )
        val songs = top.groups.single { it.kind == SearchGroupKind.Songs }.items.map { it as Track }
        // The top result is not repeated in its group, and titles are decoded.
        assertEquals(listOf("Tum Hi Ho (From \"Aashiqui 2\")", "Tum Hi Ho (From \"Aashiqui 2\")", "Tum Ho Toh"), songs.take(3).map { it.title })
        assertTrue(songs.none { it.id == top.top?.id })
        // Autocomplete songs name their artists only in `primary_artists`.
        assertEquals("Mithoon, Arijit Singh", songs.first().artists)
        assertTrue(top.groups.single { it.kind == SearchGroupKind.Podcasts }.items.all { it is PodcastShow })
        assertTrue(top.groups.single { it.kind == SearchGroupKind.Artists }.items.single() is Artist)
        assertEquals("autocomplete.get", server.requests.last().url.queryParameter("__call"))
        assertEquals("tum", server.requests.last().url.queryParameter("query"))
    }

    @Test
    fun `autocomplete is not retried when it fails`() = runTest {
        val failing = FakeServer { textResponse(it, "oops", code = 500) }
        assertTrue(failing.jioSaavn().autocomplete("tum") is SourceResult.Failure)
        assertEquals(1, failing.requests.size)

        // The same failure for a call a screen waits on is retried (1 s and 2 s waits, here instant).
        val retried = FakeServer { textResponse(it, "oops", code = 500) }
        retried.jioSaavn().search("tum", SearchType.Songs)
        assertEquals(3, retried.requests.size)
    }

    @Test
    fun `autocomplete with no groups or odd items gives no results, dropping odd items and repeats`() = runTest {
        val empty = FakeServer { textResponse(it, "{}") }.jioSaavn()
        assertTrue(empty.autocomplete("x").value().isEmpty)

        val odd = FakeServer {
            textResponse(it, """{"songs":{"position":1,"data":[{"id":"1","type":"song"},{"id":"2","title":"  ","type":"song"},"text",{"id":"3","title":"Real","type":"song"},{"id":"3","title":"Real","type":"song"}]},"albums":{"data":[]}}""")
        }.jioSaavn()
        val groups = odd.autocomplete("x").value().groups
        assertEquals(listOf(SearchGroupKind.Songs), groups.map { it.kind })
        assertEquals(listOf("Real"), groups.single().items.map { (it as Track).title })
    }

    @Test
    fun `home falls back to the app feed and its fixed order when the web feed has no modules`() = runTest {
        val original = JioSaavnJson.parseToJsonElement(fixture("app_getLaunchData.json")).jsonObject
        val reversed = JsonObject(original.entries.reversed().associate { it.key to it.value })
        val c = FakeServer { textResponse(it, reversed.toString()) }.jioSaavn()

        assertEquals(
            listOf("Trending now", "New releases", "Top playlists", "Charts"),
            c.home().value().map { it.title },
        )
    }

    @Test
    fun `home falls back to the app feed when the web feed has a server error`() = runTest {
        val c = FakeServer { request ->
            if (request.url.host == "www.jiosaavn.com") textResponse(request, "oops", code = 500)
            else textResponse(request, fixture("app_getLaunchData.json"))
        }.jioSaavn()

        assertEquals("Trending now", c.home().value().first().title)
    }

    @Test
    fun `without a connection, home and lyrics fail without trying their fallback call`() = runTest {
        val home = FakeServer { throw IOException("offline") }
        assertEquals(SourceError.Network, home.jioSaavn().home().error())
        assertEquals(setOf("www.jiosaavn.com"), home.requests.map { it.url.host }.toSet())

        val lyrics = FakeServer { throw IOException("offline") }
        assertEquals(SourceError.Network, lyrics.jioSaavn().lyrics("saavn:abc").error())
        assertEquals(setOf("www.saavn.com"), lyrics.requests.map { it.url.host }.toSet())
    }

    @Test
    fun `search songs`() = runTest {
        val page = client.search("kesariya", SearchType.Songs).value()

        assertEquals(SearchType.Songs, page.type)
        assertEquals(1371, page.total)
        assertEquals(20, page.items.size)
        val first = page.items.first() as Track
        assertEquals("saavn:rjkrTnma", first.id)
        assertEquals("Kesariya", first.title)
        assertEquals("Pritam, Arijit Singh, Amitabh Bhattacharya", first.artists)
        assertEquals("Brahmastra", first.album)
        assertEquals(268, first.durationSec)
        assertEquals("search.getResults", server.requests.last().url.queryParameter("__call"))
        assertEquals("20", server.requests.last().url.queryParameter("n"))
    }

    @Test
    fun `search albums, artists and playlists use getMoreResults with the type`() = runTest {
        val albums = client.search("kesariya", SearchType.Albums).value()
        assertTrue(albums.items.isNotEmpty() && albums.items.all { it is Album })
        assertEquals("""{"type":"albums"}""", server.requests.last().url.queryParameter("params"))
        assertEquals("kesariya", server.requests.last().url.queryParameter("query"))

        val artists = client.search("arijit", SearchType.Artists).value()
        assertTrue(artists.items.isNotEmpty() && artists.items.all { it is Artist })
        assertEquals("Arijit Singh", (artists.items.first() as Artist).name)

        val playlists = client.search("love", SearchType.Playlists).value()
        assertTrue(playlists.items.isNotEmpty() && playlists.items.all { it is Playlist })
        assertEquals("""{"type":"playlists"}""", server.requests.last().url.queryParameter("params"))
    }

    @Test
    fun `album`() = runTest {
        val details = client.album("saavn:38845390").value()

        assertEquals("saavn:38845390", details.album.id)
        assertEquals("Brahmastra", details.album.title)
        assertEquals("2022", details.album.year)
        assertEquals(9, details.tracks.size)
        assertTrue(details.tracks.all { it.durationSec > 0 && it.artists.isNotEmpty() })
        // JioSaavn's "(P)" is shown as the phonogram sign.
        assertEquals("\u2117 2022 Sony Music Entertainment India Pvt. Ltd.", details.copyright)
        assertEquals("https://www.jiosaavn.com/p/album/hindi/brahmastra-2022/xq4v9ZFC9iA_", details.shareUrl)
        assertEquals("38845390", server.request("content.getAlbumDetails").queryParameter("albumid"))

        // JioSaavn's rows for the album: the page's modules, each fetched from its source.
        // The Artists module (source "artists") is the album's own row: its songs' main artists, each once, in order.
        assertEquals(
            listOf("You Might Like", "Currently Trending Albums", "Top Albums from Same Year", "Artists"),
            details.sections.map { it.title },
        )
        assertTrue(details.sections.all { it.items.isNotEmpty() })
        val artists = details.sections.last().items
        assertTrue(artists.all { it is Artist })
        assertEquals(listOf("saavn:456323", "saavn:459320", "saavn:458681"), artists.take(3).map { it.id })
        assertEquals(artists.map { it.id }.distinct(), artists.map { it.id })
        val page = server.request("webapi.get")
        assertEquals("xq4v9ZFC9iA_", page.queryParameter("token"))
        assertEquals("album", page.queryParameter("type"))
        assertEquals("38845390", server.request("reco.getAlbumReco").queryParameter("albumid"))
        assertEquals("2022", server.request("search.topAlbumsoftheYear").queryParameter("album_year"))
    }

    @Test
    fun `a page's own album is left out of its rows`() = runTest {
        // Top Albums from Same Year lists the album itself; here every row's call answers with it.
        val server = FakeServer.fixtures(
            mapOf("search.topAlbumsoftheYear" to "row_selfAlbum.json"),
        )
        val details = server.jioSaavn().album("saavn:38845390").value()

        assertTrue(details.sections.flatMap { it.items }.none { it.id == "saavn:38845390" })
        assertTrue(details.sections.none { it.title == "Top Albums from Same Year" })
    }

    @Test
    fun `a page whose rows fail still opens, without them`() = runTest {
        val rowsFail = FakeServer { request ->
            val call = request.url.queryParameter("__call")!!
            if (call == "content.getAlbumDetails") textResponse(request, fixture("content_getAlbumDetails.json"))
            else textResponse(request, "oops", code = 500)
        }
        val details = rowsFail.jioSaavn().album("saavn:38845390").value()

        assertEquals(9, details.tracks.size)
        // Only the album's own Artists row is left.
        assertEquals(listOf("Artists"), details.sections.map { it.title })
        // Rows are a bonus: their calls are not retried.
        assertEquals(1, rowsFail.requests.count { it.url.queryParameter("__call") == "webapi.get" })
    }

    @Test
    fun `artist`() = runTest {
        val details = client.artist("saavn:456323").value()

        assertEquals("saavn:456323", details.artist.id)
        assertEquals("Pritam", details.artist.name)
        assertEquals(10, details.topSongs.size)
        assertEquals(12, details.topAlbums.size)
        assertEquals("456323", server.request("artist.getArtistPageDetails").queryParameter("artistId"))

        // The artist's other rows, by position. Top Songs (source "client") is the page's list; Top Albums takes the
        // artist call's own albums, in its module's place.
        assertEquals(
            listOf("Just Arijit Singh", "Featured In", "Top Albums", "Singles", "Latest Releases"),
            details.sections.map { it.title },
        )
        assertEquals(details.topAlbums, details.sections.single { it.title == "Top Albums" }.items)
        assertEquals(36_512_972L, details.followerCount)
        assertTrue(details.isVerified)
        assertTrue(details.hasRadio)
        assertEquals("hindi", details.language)
        assertEquals("https://www.saavn.com/s/artist/pritam-songs/OaFg9HPZgq8_", details.shareUrl)
        assertTrue(details.sections.single { it.title == "Singles" }.items.all { it is Album })
        // The token comes from the page links, not the numeric id.
        assertEquals("OaFg9HPZgq8_", server.request("webapi.get").queryParameter("token"))
    }

    @Test
    fun `playlist that fits in one page is one request`() = runTest {
        val details = client.playlist("saavn:932189657").value()

        assertEquals("Best Of Dance - Hindi", details.playlist.title)
        assertEquals(50, details.playlist.songCount)
        assertEquals(50, details.tracks.size)
        assertTrue(details.description!!.startsWith("Top dance songs in Hindi."))
        val call = server.request("playlist.getDetails")
        assertEquals("932189657", call.queryParameter("listid"))
        assertEquals("100", call.queryParameter("n"))
        assertEquals("1", call.queryParameter("p"))
        assertEquals(1, server.requests.count { it.url.queryParameter("__call") == "playlist.getDetails" })
        assertEquals(
            listOf("Related Playlist", "Currently Trending Playlists", "Artists"),
            details.sections.map { it.title },
        )
        assertEquals(listOf("saavn:4795470", "saavn:471913"), details.sections.last().items.take(2).map { it.id })
        assertEquals("JioSaavn", details.owner)
        assertEquals(161_585L, details.followerCount)
    }

    /** A playlist of [total] songs served [pageSize] at a time; [pageFor] can override what a page returns. */
    private fun pagedPlaylist(
        total: Int,
        pageSize: Int = 100,
        pageFor: (Int) -> IntRange? = { p -> ((p - 1) * pageSize until minOf(p * pageSize, total)) },
    ) = FakeServer { request ->
        val page = request.url.queryParameter("p")!!.toInt()
        val range = pageFor(page)
        if (range == null) {
            textResponse(request, "", code = 500)
        } else {
            val songs = range.joinToString(",") { """{"id":"s$it","title":"Song $it","type":"song"}""" }
            textResponse(
                request,
                """{"id":"77","title":"Big list","type":"playlist","list_count":"$total","list":[$songs]}""",
            )
        }
    }

    @Test
    fun `playlist over 100 songs loads every page in order`() = runTest {
        val server = pagedPlaylist(total = 250)
        val details = server.jioSaavn().playlist("saavn:77").value()

        assertEquals(250, details.tracks.size)
        assertEquals((0 until 250).map { "saavn:s$it" }, details.tracks.map { it.id })
        assertEquals(false, details.incomplete)
        assertEquals(listOf("1", "2", "3"), server.requests.map { it.url.queryParameter("p") })
    }

    @Test
    fun `playlist paging stops when the api repeats a page`() = runTest {
        // The API ignores p and always sends the first 100: no duplicates, and no endless loop.
        val server = pagedPlaylist(total = 300, pageFor = { 0 until 100 })
        val details = server.jioSaavn().playlist("saavn:77").value()

        assertEquals(100, details.tracks.size)
        assertEquals(false, details.incomplete)
        assertEquals(2, server.requests.size)
    }

    @Test
    fun `playlist paging stops at the page limit`() = runTest {
        val server = pagedPlaylist(total = 5_000)
        val details = server.jioSaavn().playlist("saavn:77").value()

        assertEquals(1_000, details.tracks.size)
        assertEquals(10, server.requests.size)
    }

    @Test
    fun `a later playlist page that fails keeps what loaded and says songs are missing`() = runTest {
        val server = pagedPlaylist(total = 250, pageFor = { p -> if (p == 1) 0 until 100 else null })
        val details = server.jioSaavn().playlist("saavn:77").value()

        assertEquals(100, details.tracks.size)
        assertEquals(true, details.incomplete)
    }

    @Test
    fun `songDetails maps the recorded song with its credits`() = runTest {
        val details = client.songDetails("saavn:rjkrTnma").value()

        assertEquals("saavn:rjkrTnma", details.track.id)
        assertEquals("Kesariya", details.track.title)
        assertEquals("hindi", details.language)
        assertEquals(listOf("Pritam"), details.music)
        assertEquals(listOf("Amitabh Bhattacharya"), details.lyricists)
        assertEquals(listOf("Ranbir Kapoor", "Alia Bhatt", "Amitabh Bachchan"), details.starring)
        assertEquals("\u2117 2022 Sony Music Entertainment India Pvt. Ltd.", details.copyright)
        assertEquals("https://www.jiosaavn.com/s/song/hindi/brahmastra/kesariya/AgIAQyBeWlI", details.shareUrl)
        assertEquals("rjkrTnma", server.requests.last().url.queryParameter("pids"))
    }

    @Test
    fun `resolveStreamUrl decrypts and asks for 320`() = runTest {
        val url = client.resolveStreamUrl("saavn:rjkrTnma").value()

        assertEquals("https://aac.saavncdn.com/871/c2febd353f3a076a406fa37510f31f9f_320.mp4", url)
        assertEquals("rjkrTnma", server.requests.last().url.queryParameter("pids"))
    }

    @Test
    fun `resolveStreamUrl asks for a lower bitrate when told to`() = runTest {
        assertEquals(
            "https://aac.saavncdn.com/871/c2febd353f3a076a406fa37510f31f9f_160.mp4",
            client.resolveStreamUrl("saavn:rjkrTnma", kbps = 160).value(),
        )
    }

    @Test
    fun `resolveStreamUrl fails with BadPayload when the song has no media url`() = runTest {
        val noUrl = """{"abc":{"id":"abc","title":"t","more_info":{}}}"""
        val c = FakeServer { textResponse(it, noUrl) }.jioSaavn()

        assertEquals(SourceError.BadPayload, c.resolveStreamUrl("saavn:abc").error())
    }

    @Test
    fun `resolveStreamUrl accepts the songs array shape`() = runTest {
        val token = Regex("\"encrypted_media_url\":\"([^\"]+)\"").find(fixture("song_getDetails.json"))!!.groupValues[1]
        val body = """{"songs":[{"id":"abc","title":"t","more_info":{"encrypted_media_url":"$token"}}]}"""
        val c = FakeServer { textResponse(it, body) }.jioSaavn()

        assertTrue(c.resolveStreamUrl("saavn:abc").value().endsWith("_320.mp4"))
    }

    @Test
    fun `api errors surface from every call instead of crashing`() = runTest {
        val c = FakeServer { textResponse(it, """{"status":"failure","msg":"down"}""") }.jioSaavn()

        assertTrue(c.home().error() is SourceError.Api)
        assertTrue(c.search("q", SearchType.Songs).error() is SourceError.Api)
        assertTrue(c.album("saavn:1").error() is SourceError.Api)
        assertTrue(c.artist("saavn:1").error() is SourceError.Api)
        assertTrue(c.playlist("saavn:1").error() is SourceError.Api)
        assertTrue(c.resolveStreamUrl("saavn:1").error() is SourceError.Api)
    }

    @Test
    fun `429 becomes Unavailable`() = runTest {
        val c = FakeServer { textResponse(it, "", code = 429) }.jioSaavn()

        assertEquals(SourceError.Unavailable, c.home().error())
    }

    @Test
    fun `a payload of the wrong shape is BadPayload`() = runTest {
        val c = FakeServer { textResponse(it, """{"results":"not a list"}""") }.jioSaavn()

        assertEquals(SourceError.BadPayload, c.search("q", SearchType.Songs).error())
        assertEquals(SourceError.BadPayload, c.home().error())
    }

    @Test
    fun `queueStation sends the songs as a JSON array of raw ids and returns the station id`() = runTest {
        val id = client.queueStation(listOf("saavn:gh3Xg3e1", "saavn:aRZbUYD7")).value()

        assertTrue(id.isNotBlank())
        val url = server.requests.last().url
        assertEquals("webradio.createEntityStation", url.queryParameter("__call"))
        assertEquals("queue", url.queryParameter("entity_type"))
        assertEquals("""["gh3Xg3e1","aRZbUYD7"]""", url.queryParameter("entity_id"))
    }

    @Test
    fun `queueStation for one song asks for that song's own station`() = runTest {
        val one = FakeServer { textResponse(it, """{"stationid":"st1"}""") }
        assertEquals("st1", one.jioSaavn().queueStation(listOf("saavn:gh3Xg3e1")).value())
        val url = one.requests.last().url
        assertEquals("webradio.createStation", url.queryParameter("__call"))
        assertEquals("gh3Xg3e1", url.queryParameter("pid"))
        assertEquals(null, url.queryParameter("entity_id"))
    }

    @Test
    fun `queueStation without a station id is a bad payload`() = runTest {
        val blank = FakeServer { textResponse(it, """{"stationid":""}""") }.jioSaavn()
        assertEquals(SourceError.BadPayload, blank.queueStation(listOf("saavn:a")).error())
    }

    @Test
    fun `radioTracks returns the station's songs in key order as playable tracks`() = runTest {
        val tracks = client.radioTracks("station", first = true).value()

        assertEquals(listOf("Apna Bana Le", "Zara Sa", "Saiyaara", "Sanam Re", "Gehra Hua"), tracks.map { it.title })
        assertEquals("saavn:qZtKBMZ_", tracks.first().id)
        assertTrue(tracks.all { it.durationSec > 0 && it.artists.isNotBlank() })
        val url = server.requests.last().url
        assertEquals("webradio.getSong", url.queryParameter("__call"))
        assertEquals("station", url.queryParameter("stationid"))
        assertEquals("20", url.queryParameter("k"))
        assertEquals("1", url.queryParameter("first_fetch"))

        client.radioTracks("station", first = false)
        assertEquals("0", server.requests.last().url.queryParameter("first_fetch"))
    }

    @Test
    fun `radioTracks reports a station the server no longer knows as an API error`() = runTest {
        val gone = FakeServer {
            textResponse(it, """{"stationid":"","error":"No radio found for current station id."}""")
        }.jioSaavn()
        assertEquals(
            SourceError.Api(code = null, message = "No radio found for current station id."),
            gone.radioTracks("old", first = false).error(),
        )
    }

    @Test
    fun `home radio rows are stations that know how they are created`() = runTest {
        val sections = client.home().value()
        val featured = sections.single { it.title == "Radio Stations" }.items.first() as RadioStation
        val artist = sections.single { it.title == "Recommended Artist Stations" }.items.first() as RadioStation

        assertEquals(RadioStation.Kind.Featured, featured.kind)
        assertEquals(featured.title, featured.name)
        assertEquals("hindi", featured.language)
        assertEquals(RadioStation.Kind.Artist, artist.kind)
        assertEquals("Arijit Singh", artist.name)
        assertEquals("Artist Radio", artist.subtitle)
    }

    @Test
    fun `a featured station is created by name and language, then asked for its first songs`() = runTest {
        val station = RadioStation("saavn:x", "Hindi Musical Covers", "Hindi Radio", null, RadioStation.Kind.Featured, "Hindi Musical Covers", "hindi")
        val start = client.startStation(station).value()

        assertEquals(5, start.tracks.size)
        val create = server.request("webradio.createFeaturedStation")
        assertEquals("Hindi Musical Covers", create.queryParameter("name"))
        assertEquals("hindi", create.queryParameter("language"))
        val getSong = server.request("webradio.getSong")
        assertEquals("1", getSong.queryParameter("first_fetch"))
        // The id comes back, so autoplay can keep asking the same station.
        assertEquals(getSong.queryParameter("stationid"), start.stationId)
    }

    @Test
    fun `an artist station is created from the artist's name`() = runTest {
        val station = RadioStation("saavn:459320", "Arijit Singh", "Artist Radio", null, RadioStation.Kind.Artist, "Arijit Singh", null)
        client.startStation(station).value()

        val create = server.request("webradio.createArtistStation")
        assertEquals("Arijit Singh", create.queryParameter("name"))
        assertEquals("Arijit Singh", create.queryParameter("query"))
        assertEquals(null, create.queryParameter("language"))
        // The station id from the fixture, artist suffix and all, goes to getSong unchanged.
        assertTrue(server.request("webradio.getSong").queryParameter("stationid")!!.endsWith("~^~artist_radio~^~459320"))
    }

    @Test
    fun `page tokens are the last segment of a page link`() {
        assertEquals("LlRWpHzy3Hk_", pageToken("https://www.saavn.com/s/artist/arijit-singh-songs/LlRWpHzy3Hk_"))
        assertEquals("xq4v9ZFC9iA_", pageToken("https://www.jiosaavn.com/p/album/hindi/brahmastra-2022/xq4v9ZFC9iA_/"))
        assertEquals(null, pageToken(""))
        assertEquals(null, pageToken(null))
    }

    @Test
    fun `search asks for the page it is given`() = runTest {
        client.search("kesariya", SearchType.Songs, page = 3)
        assertEquals("3", server.request("search.getResults").queryParameter("p"))
        client.search("kesariya", SearchType.Albums, page = 2)
        assertEquals("2", server.request("search.getMoreResults").queryParameter("p"))
    }

    @Test
    fun `artistSongs pages the numeric id 50 songs at a time`() = runTest {
        val page = client.artistSongs("saavn:456323", page = 2).value()

        assertEquals(10, page.tracks.size)
        assertTrue(page.total >= page.tracks.size)
        val url = server.request("artist.getArtistPageDetails")
        assertEquals("456323", url.queryParameter("artistId"))
        assertEquals("50", url.queryParameter("n_song"))
        assertEquals("2", url.queryParameter("page"))
        // A song list needs no rows.
        assertTrue(server.requests.none { it.url.queryParameter("__call") == "webapi.get" })
    }

    @Test
    fun `artist carries its total song count for See all`() = runTest {
        val details = client.artist("saavn:456323").value()
        assertTrue(details.songCount!! > details.topSongs.size)
    }

    @Test
    fun `languages are JioSaavn's list, in its order`() = runTest {
        val languages = client.languages()
        assertEquals(listOf("hindi", "tamil", "telugu"), languages.take(3))
        assertTrue("punjabi" in languages && "haryanvi" in languages)
    }

    @Test
    fun `languages fall back to the known list when the call fails`() = runTest {
        val failing = FakeServer { textResponse(it, "oops", code = 500) }.jioSaavn()
        assertEquals(KNOWN_LANGUAGES, failing.languages())
    }

    @Test
    fun `the language cookie goes with API calls but not to the CDN`() = runTest {
        val server = FakeServer { request ->
            if (request.url.host == "cdn.test") textResponse(request, "[00:01.00] Line")
            else textResponse(request, """{"lyrics_cdn_uri":"","subtitles_cdn_uri":"https://cdn.test/a.lrc"}""")
        }
        val c = JioSaavnClient(
            JioSaavnHttp(server.client, JioSaavnJson, "Naad/test", languages = { "hindi,punjabi" }),
            JioSaavnJson,
        )
        c.lyrics("saavn:abc")

        assertEquals("L=hindi,punjabi", server.requests.first { it.url.host != "cdn.test" }.header("Cookie"))
        assertEquals(null, server.requests.first { it.url.host == "cdn.test" }.header("Cookie"))
    }

    @Test
    fun `home rows carry their key and, where JioSaavn offers one, their See all call`() = runTest {
        val sections = client.home().value()
        val picks = sections.single { it.key == "top_playlists" }

        assertEquals("Editorial Picks", picks.title)
        assertEquals(MoreLink("content.getFeaturedPlaylists", "p", "n"), picks.more)
        assertEquals(null, sections.single { it.key == "artist_recos" }.more)
    }

    @Test
    fun `See all pages ask the row's call with its own page and size names`() = runTest {
        val items = client.moreItems(MoreLink("content.getFeaturedPlaylists", "p", "n"), page = 1).value()

        assertEquals(5, items.size)
        assertTrue(items.all { it is Playlist })
        val url = server.request("content.getFeaturedPlaylists")
        assertEquals("1", url.queryParameter("p"))
        assertEquals("50", url.queryParameter("n"))
    }

    @Test
    fun `past the first page, an error or null answer is the end of the list, not a failure`() = runTest {
        val link = MoreLink("content.getTrending", "p", "n")
        val empty = FakeServer { textResponse(it, """{"status":"error","message":"empty result"}""") }.jioSaavn()
        assertEquals(emptyList<Any>(), empty.moreItems(link, page = 2).value())
        // A server error is still an error on any page (Retry on the first, "Couldn't load more" after).
        val down = FakeServer { textResponse(it, "oops", code = 500) }.jioSaavn()
        assertTrue(down.moreItems(link, page = 1) is SourceResult.Failure)
        assertTrue(down.moreItems(link, page = 2) is SourceResult.Failure)

        val nullAnswer = FakeServer { textResponse(it, "null") }.jioSaavn()
        assertEquals(emptyList<Any>(), nullAnswer.moreItems(link, page = 2).value())
    }

    @Test
    fun `top searches become playable songs and openable pages`() = runTest {
        val top = client.topSearches().value()

        assertTrue(top.isNotEmpty())
        assertTrue(top.all { it.id.startsWith(ID_PREFIX) })
        assertTrue(top.any { it is Album } && top.any { it is Track })
        assertTrue(top.all { it.imageUrl?.startsWith("https://") != false })
    }

    @Test
    fun `a song's related rows come from its page modules, found through its page link`() = runTest {
        val sections = client.songSections("saavn:rjkrTnma").value()

        assertEquals(
            listOf("You Might Like", "Currently Trending Songs", "Top Songs By Same Artists", "Top Songs By Same Actors"),
            sections.map { it.title },
        )
        assertTrue(sections.single { it.title == "You Might Like" }.items.all { it is Track })
        assertEquals("rjkrTnma", server.request("song.getDetails").queryParameter("pids"))
        val page = server.request("webapi.get")
        assertEquals("AgIAQyBeWlI", page.queryParameter("token"))
        assertEquals("song", page.queryParameter("type"))
        assertEquals("456323,459320", server.request("search.artistOtherTopSongs").queryParameter("artist_ids"))
    }

    @Test
    fun `radio feedback likes or dislikes a station's song`() = runTest {
        val server = FakeServer { textResponse(it, """{"success":1}""") }
        val c = server.jioSaavn()

        assertTrue(c.radioFeedback("st", "saavn:abc", like = true) is SourceResult.Success)
        assertEquals("webradio.likeSong", server.requests.last().url.queryParameter("__call"))
        assertEquals("st", server.requests.last().url.queryParameter("stationid"))
        assertEquals("abc", server.requests.last().url.queryParameter("pid"))

        c.radioFeedback("st", "saavn:abc", like = false)
        assertEquals("webradio.dislikeSong", server.requests.last().url.queryParameter("__call"))
    }

    @Test
    fun `radio feedback for a station the server dropped is an error, and not retried`() = runTest {
        val server = FakeServer { textResponse(it, """{"stationid":"","error":"No radio found for current station id."}""") }
        assertTrue(server.jioSaavn().radioFeedback("old", "saavn:abc", like = false) is SourceResult.Failure)
        assertEquals(1, server.requests.size)
    }

    // --- lyrics fallback (Phase 6.2): android synced -> android plain -> web plain -> none ---

    private val noLyrics = """{"status":"failure","error":{"msg":"Invalid CDN Signature"}}"""

    @Test
    fun `when the android call has no lyrics, the web call's plain lyrics are used`() = runTest {
        val server = FakeServer { request ->
            if (request.url.host == "www.jiosaavn.com") textResponse(request, """{"lyrics":"Line one<br>Line &quot;two&quot;","lyrics_copyright":"Lyrics powered by JioSaavn"}""")
            else textResponse(request, noLyrics)
        }
        val lyrics = server.jioSaavn().lyrics("saavn:K7pHpFNL").value()!!
        assertEquals(listOf("Line one", "Line \"two\""), lyrics.lines.map { it.text })
        assertEquals(false, lyrics.synced)
        assertEquals("Lyrics powered by JioSaavn", lyrics.copyright)
    }

    @Test
    fun `synced lyrics from the android call win, and the web call isn't made`() = runTest {
        val server = FakeServer { request ->
            when (request.url.host) {
                "cdn.test" -> textResponse(request, "[00:01.00] Line")
                "www.jiosaavn.com" -> textResponse(request, """{"lyrics":"should not be used"}""")
                else -> textResponse(request, """{"lyrics_cdn_uri":"","subtitles_cdn_uri":"https://cdn.test/a.lrc"}""")
            }
        }
        val lyrics = server.jioSaavn().lyrics("saavn:abc").value()!!
        assertEquals(true, lyrics.synced)
        assertTrue(server.requests.none { it.url.host == "www.jiosaavn.com" })
    }

    @Test
    fun `no lyrics on either host is no lyrics, not an error`() = runTest {
        val server = FakeServer { textResponse(it, noLyrics) }
        assertEquals(null, server.jioSaavn().lyrics("saavn:abc").value())
    }

    @Test
    fun `a failed android call still shows the web lyrics`() = runTest {
        val server = FakeServer { request ->
            if (request.url.host == "www.jiosaavn.com") textResponse(request, """{"lyrics":"Hello"}""")
            else textResponse(request, "oops", code = 500)
        }
        assertEquals(listOf("Hello"), server.jioSaavn().lyrics("saavn:abc").value()!!.lines.map { it.text })
    }
}
