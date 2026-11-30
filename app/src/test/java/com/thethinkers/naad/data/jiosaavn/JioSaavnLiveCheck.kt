package com.thethinkers.naad.data.jiosaavn

import com.thethinkers.naad.data.SourceResult
import com.thethinkers.naad.model.Playlist
import com.thethinkers.naad.model.SearchType
import com.thethinkers.naad.model.Track
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Manual live check against the real API; skipped unless `NAAD_LIVE=1`. Never part of a normal `check`.
 *
 *     NAAD_LIVE=1 ./gradlew testDebugUnitTest --tests '*JioSaavnLiveCheck*' -i
 *
 * Spaces calls 2 s apart, like the fixture recording.
 */
class JioSaavnLiveCheck {
    private val http = OkHttpClient()
    private val client = JioSaavnClient(http, JioSaavnJson, "Naad/live-check")

    private fun <T> SourceResult<T>.ok(label: String): T = when (this) {
        is SourceResult.Success -> value
        is SourceResult.Failure -> error("$label failed: $error")
    }

    @Test
    fun liveCheck() = runBlocking {
        assumeTrue("set NAAD_LIVE=1 to run", System.getenv("NAAD_LIVE") == "1")

        val search = client.search("kesariya", SearchType.Songs).ok("search")
        println("LIVE search: total=${search.total} items=${search.items.size} first=${search.items.first()}")
        delay(2_000)

        val track = search.items.first() as Track
        val albumId = checkNotNull(track.albumId)
        val album = client.album(albumId).ok("album")
        println("LIVE album: ${album.album.title} tracks=${album.tracks.size}")
        delay(2_000)

        val home = client.home().ok("home")
        println("LIVE home: ${home.map { "${it.title}(${it.items.size})" }}")
        val playlistId = home.flatMap { it.items }.filterIsInstance<Playlist>().first().id
        delay(2_000)

        val playlist = client.playlist(playlistId).ok("playlist")
        println("LIVE playlist: ${playlist.playlist.title} tracks=${playlist.tracks.size}")
        delay(2_000)

        val artist = client.artist("saavn:456323").ok("artist")
        println("LIVE artist: ${artist.artist.name} songs=${artist.topSongs.size} albums=${artist.topAlbums.size}")
        delay(2_000)

        val url = client.resolveStreamUrl(track.id).ok("resolveStream")
        println("LIVE stream url: $url")
        http.newCall(Request.Builder().url(url).header("Range", "bytes=0-1023").build()).execute().use {
            println("LIVE stream fetch: HTTP ${it.code} ${it.header("Content-Type")} ${it.header("Content-Range")}")
            check(it.code == 200 || it.code == 206) { "stream not reachable: ${it.code}" }
        }
    }
}
