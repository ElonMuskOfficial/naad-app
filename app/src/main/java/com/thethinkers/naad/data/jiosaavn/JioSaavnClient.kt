package com.thethinkers.naad.data.jiosaavn

import android.net.Uri
import androidx.core.net.toUri
import com.thethinkers.naad.data.SourceError
import com.thethinkers.naad.data.SourceResult
import com.thethinkers.naad.data.flatMap
import com.thethinkers.naad.data.jiosaavn.dto.ArtistPageDto
import com.thethinkers.naad.data.jiosaavn.dto.ItemDto
import com.thethinkers.naad.data.jiosaavn.dto.ListDetailsDto
import com.thethinkers.naad.data.jiosaavn.dto.SearchResponseDto
import com.thethinkers.naad.data.map
import com.thethinkers.naad.model.AlbumDetails
import com.thethinkers.naad.model.ArtistDetails
import com.thethinkers.naad.model.PlaylistDetails
import com.thethinkers.naad.model.SearchPage
import com.thethinkers.naad.model.SearchType
import com.thethinkers.naad.model.Suggestion
import com.thethinkers.naad.model.Section
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import okhttp3.OkHttpClient

/** The one JioSaavn source; returns domain models, never DTOs. */
class JioSaavnClient internal constructor(
    private val http: JioSaavnHttp,
    private val json: Json,
) {
    constructor(client: OkHttpClient, json: Json, userAgent: String) :
        this(JioSaavnHttp(client, json, userAgent), json)

    /**
     * Called at play time from Media3's ResolvingDataSource. Always the 320 kbps URL.
     */
    suspend fun resolveStream(trackId: String): SourceResult<Uri> =
        resolveStreamUrl(trackId).map { it.toUri() }

    internal suspend fun resolveStreamUrl(trackId: String): SourceResult<String> {
        val rawId = stripIdPrefix(trackId)
        return http.get("song.getDetails", mapOf("pids" to rawId)).flatMap { body ->
            val song = findSong(body, rawId) ?: return@flatMap bad()
            val encrypted = song.more_info?.encrypted_media_url?.takeIf { it.isNotBlank() }
                ?: return@flatMap bad()
            val direct = JioSaavnStreamResolver.decrypt(encrypted) ?: return@flatMap bad()
            SourceResult.Success(JioSaavnStreamResolver.to320(direct))
        }
    }

    suspend fun home(): SourceResult<List<Section>> =
        http.get("app.getLaunchData", mapOf("user_stage" to "0", "p" to "1", "n" to "10")).flatMap { body ->
            val sections = launchSections(body)
            if (sections.isEmpty()) bad() else SourceResult.Success(sections)
        }

    /** First page only (`p=1`, `n=20`). */
    suspend fun search(query: String, type: SearchType): SourceResult<SearchPage> {
        val response = when (type) {
            SearchType.Songs -> http.get(
                "search.getResults",
                mapOf("q" to query, "p" to "1", "n" to PAGE_SIZE),
            )
            else -> http.get(
                "search.getMoreResults",
                mapOf(
                    "query" to query,
                    "p" to "1",
                    "n" to PAGE_SIZE,
                    "params" to """{"type":"${type.name.lowercase()}"}""",
                ),
            )
        }
        return response.flatMap { body ->
            decode<SearchResponseDto>(body).map { dto ->
                val items = dto.results.mapNotNull { it.toEntity() }
                SearchPage(type, total = dto.total?.toIntOrNull() ?: items.size, items = items)
            }
        }
    }

    /** Autocomplete for the search bar: songs, artists, albums and playlists that match [query]. */
    suspend fun autocomplete(query: String): SourceResult<List<Suggestion>> =
        http.get("autocomplete.get", mapOf("query" to query), retry = false).map { autocompleteSuggestions(it) }

    suspend fun album(albumId: String): SourceResult<AlbumDetails> =
        http.get("content.getAlbumDetails", mapOf("albumid" to stripIdPrefix(albumId))).flatMap { body ->
            decode<ListDetailsDto>(body).flatMap { dto ->
                val album = dto.asItem().toAlbum() ?: return@flatMap bad()
                SourceResult.Success(
                    AlbumDetails(
                        album = album,
                        copyright = dto.more_info?.copyright_text?.let(::decodeHtmlEntities)?.trim()
                            ?.takeIf { it.isNotEmpty() },
                        tracks = dto.list.mapNotNull { it.toTrack() },
                    ),
                )
            }
        }

    suspend fun artist(artistId: String): SourceResult<ArtistDetails> =
        http.get("artist.getArtistPageDetails", mapOf("artistId" to stripIdPrefix(artistId))).flatMap { body ->
            decode<ArtistPageDto>(body).flatMap { dto ->
                val artist = ItemDto(id = dto.artistId, name = dto.name, image = dto.image).toArtist()
                    ?: return@flatMap bad()
                SourceResult.Success(
                    ArtistDetails(
                        artist = artist,
                        subtitle = dto.subtitle?.takeIf { it.isNotBlank() },
                        topSongs = dto.topSongs?.songs.orEmpty().mapNotNull { it.toTrack() },
                        topAlbums = dto.topAlbums?.albums.orEmpty().mapNotNull { it.toAlbum() },
                    ),
                )
            }
        }

    /** One request with `n=100`: the API returns the whole list for playlists up to that size. */
    suspend fun playlist(playlistId: String): SourceResult<PlaylistDetails> =
        http.get(
            "playlist.getDetails",
            mapOf("listid" to stripIdPrefix(playlistId), "p" to "1", "n" to "100"),
        ).flatMap { body ->
            decode<ListDetailsDto>(body).flatMap { dto ->
                val item = dto.asItem()
                val playlist = item.toPlaylist() ?: return@flatMap bad()
                SourceResult.Success(
                    PlaylistDetails(
                        playlist = playlist.copy(
                            songCount = playlist.songCount ?: dto.list_count?.toIntOrNull(),
                        ),
                        description = cleanDescription(dto.header_desc),
                        tracks = dto.list.mapNotNull { it.toTrack() },
                    ),
                )
            }
        }

    // --- helpers -------------------------------------------------------------------------

    private inline fun <reified T> decode(body: JsonObject): SourceResult<T> = try {
        SourceResult.Success(json.decodeFromJsonElement<T>(body))
    } catch (_: SerializationException) {
        bad()
    } catch (_: IllegalArgumentException) {
        bad()
    }

    private fun bad(): SourceResult.Failure = SourceResult.Failure(SourceError.BadPayload)

    private fun ListDetailsDto.asItem() = ItemDto(
        id = id, title = title, subtitle = subtitle, header_desc = header_desc,
        type = type, image = image, year = year, more_info = more_info,
    )

    /** `song.getDetails` returns either an object keyed by id or `{ "songs": [...] }`. */
    private fun findSong(body: JsonObject, rawId: String): ItemDto? {
        val element: JsonElement? = body[rawId]
            ?: (body["songs"] as? JsonArray)?.firstOrNull()
            ?: body.values.firstOrNull { it is JsonObject && (it["id"] as? JsonPrimitive)?.contentOrNull != null }
        return try {
            element?.let { json.decodeFromJsonElement(ItemDto.serializer(), it) }
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    /**
     * `app.getLaunchData` is a flat object of rows with no titles, and the server returns its keys in a
     * different order from one call to the next. So the order and titles are fixed here
     * ([HOME_SECTIONS]); keys without an entry (channels, radio, shows, config) are dropped.
     */
    private fun launchSections(body: JsonObject): List<Section> = HOME_SECTIONS.mapNotNull { (key, title) ->
        val value = body[key] ?: return@mapNotNull null
        val items = try {
            json.decodeFromJsonElement(ListSerializer(ItemDto.serializer()), value)
        } catch (_: SerializationException) {
            return@mapNotNull null
        } catch (_: IllegalArgumentException) {
            return@mapNotNull null
        }.mapNotNull { it.toEntity() }
        if (items.isEmpty()) null else Section(title, items)
    }

    private companion object {
        const val PAGE_SIZE = "20"
        val HOME_SECTIONS = listOf(
            "new_trending" to "Trending now",
            "new_albums" to "New releases",
            "top_playlists" to "Top playlists",
            "charts" to "Charts",
        )
    }
}
