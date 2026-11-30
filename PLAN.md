# Naad — Development Plan

A simple, fast music streaming app for Android built with official Google/AndroidX libraries and powered by JioSaavn as its only audio and catalog source.

## v1 Scope (9 features)

| # | Feature | Phase |
|---|---|---|
| 1 | **Home feed:** JioSaavn's homepage sections (charts, trending, new releases, top playlists) | 3 |
| 2 | **Search:** songs, albums, artists, playlists (first page of results; autocomplete suggestions added after v1) | 3 |
| 3 | **Album page:** artwork, tracklist, play / shuffle | 3 |
| 4 | **Artist page:** top songs and albums | 3 |
| 5 | **Playlist page:** tracks and description | 3 |
| 6 | **Streaming playback:** background audio, notification, lock screen, Bluetooth buttons, audio focus | 2 |
| 7 | **Player:** mini player, then a full player (artwork, seek, play/pause, next/previous) | 2, 4 |
| 8 | **Basic queue:** tapping a song plays the rest of its album/playlist/list; next/previous, shuffle, repeat | 2 |
| 9 | **Liked songs:** like/unlike, a Liked songs screen | 4 |

Everything else is listed under **Future** at the end of §5.

**Starting point:** Android Studio "Empty Activity" Compose template (`com.thethinkers.naad`, AGP 9.4.1, Gradle 9.6.0, Kotlin 2.4.10, Compose BOM 2026.11.01, minSdk 24, targetSdk 37, compileSdk 37.1) running on `Medium_Phone_API_37.0`.

**Version notes (Phase 0):** Kotlin was bumped from the template's 2.2.10 to 2.4.10 because current Coil and kotlinx-serialization are built with Kotlin 2.4. The Compose BOM was first pinned to 2026.09.00 (Compose 1.12.1) because BOM 2026.11.01 (Compose 1.13.0) needs `compileSdk` 37.1. **Done 2026-11-29:** `compileSdk` is now `release(37) { minorApiLevel = 1 }` (AGP downloaded SDK Platform 37.1 itself, the licence being accepted already) and the BOM is 2026.11.01; `targetSdk` stays 37. The one fallout was Material 3's `Slider(value, ...)` being deprecated: the full player now uses the `SliderState` overload, and the player's position must be pushed into the state explicitly (the documented one-line replacement via `rememberSliderState(value, …)` only uses the value at creation and left the thumb stuck).

**[docs]** = checked against developer.android.com on 2026-11-28. Library versions live in `gradle/libs.versions.toml`; use stable releases only, and re-check versions (including the Compose BOM) when scaffolding.

**Smoke test** = a one-off manual check on 2026-11-28: `curl` against `https://www.saavn.com/api.php` with `ctx=android`, an honest `User-Agent`, 2 s between calls. A single small pass: it proves the calls marked "200 OK" in §4.4 worked that day, and says nothing about rate limits, region blocking or long-term stability. Facts from it are marked *(smoke test)*. Facts marked *(APK)* come from the archive's `research/API.md` (static analysis, never observed at runtime).

---

## 1. Principles

- **JioSaavn as Primary Source:** All music discovery, search, catalog metadata, and audio streams are powered by the JioSaavn API. `D:\projects\personal\jiosaavn-client-archive` is the reference for request parameters and response fields; the Kotlin implementation follows its own design (§4.4).
- **Official Libraries First:** Jetpack (AndroidX), Media3, Compose. External libraries are limited to justified exceptions: image loading (Coil), JSON serialization (`kotlinx.serialization`), and HTTP client (OkHttp).
- **Unified Playback Engine:** Media3 `MediaSessionService` manages all playback. The UI communicates strictly through `MediaController`. Lockscreen, notification and Bluetooth controls share the same engine.
- **No Caching & Minimal Persistence:** Audio streams straight from the CDN with no disk cache; catalog data is not cached either. No database: the only stored data is the Liked songs list and the playback queue with its position (both DataStore, §2). Catalog screens load from the network each time, held in memory by their `ViewModel`.
- **One Source, No Extra Layers:** JioSaavn is the only source. ViewModels call `JioSaavnClient` directly (§3); DTOs stay inside `data/jiosaavn`, so screens only see the domain models. Track ids use the `saavn:<id>` form, which is also the URI scheme the player resolves at play time.

---

## 2. Technical Stack

| Area | Choice | Notes |
|---|---|---|
| **Language & UI** | Kotlin 2.4.10, Jetpack Compose, Material 3 | A dark-only Material 3 theme in black, white and grey, one custom `darkColorScheme` (the colours of YouTube Music's dark mode) with no light scheme, no follow-the-system option and no dynamic colour, so no colour is set anywhere but the theme; edge-to-edge (targetSdk 37) with light system bar icons; icons are Google's Material Symbols as vector drawables in `res/drawable` (taken from `google/material-design-icons`); phone layout only |
| **Playback** | Media3 ExoPlayer, `MediaSessionService`, `MediaSession` | Service declared with `foregroundServiceType="mediaPlayback"` and the `androidx.media3.session.MediaSessionService` intent action; `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_MEDIA_PLAYBACK` permissions **[docs]** |
| **Streaming** | Media3 `OkHttpDataSource.Factory` + `ResolvingDataSource.Factory` | No streaming cache for now: audio is fetched from the CDN on every play (ExoPlayer's in-memory buffer only). A `CacheDataSource` can be added later without changing other code |
| **Navigation** | Navigation 3 (`navigation3-runtime/ui`) | Current Android recommendation for Compose apps **[docs]** |
| **Architecture** | UI (Compose + ViewModel + StateFlow) → `JioSaavnClient` / `LikedSongsStore` | Google's UI layer + data layer; the optional domain and repository layers are skipped while there is one source. State collection via `collectAsStateWithLifecycle()` **[docs]** |
| **Dependency Injection** | Manual (`AppContainer`) | Google's manual DI pattern; fine for an app this size. No Hilt, no KSP **[docs]** |
| **Local Storage** | DataStore only (no Room) | One typed DataStore file, `LikedSongs`, with a `kotlinx.serialization` `Serializer`: a list of track **snapshots** (id, title, artists, album, duration, artwork URL) so the Liked songs screen opens without the network. Never store stream URLs or signed links |
| **Networking** | OkHttp | One shared `OkHttpClient` for API calls and audio (Media3 `media3-datasource-okhttp` / `OkHttpDataSource.Factory`), so both share one connection pool |
| **Serialization** | `kotlinx.serialization` (JSON) + its Gradle plugin | Strongly-typed DTOs with `ignoreUnknownKeys = true` and explicit nullability. Plugin `version.ref = "kotlin"` |
| **Cryptography** | Standard Java `javax.crypto.Cipher` (DES/ECB/PKCS5Padding) | Pure platform crypto (zero third-party dependencies) for decrypting media URLs |
| **Images** | Coil 3 (Compose) + `coil-network-okhttp` | `150x150` for lists, `500x500` for player and headers (`50x50` also available) |
| **Quality & Tests** | JUnit, Turbine, kotlinx-coroutines-test | Unit tests against recorded fixtures; UI and playback checked manually on the emulator. Baseline Profiles / Macrobenchmark are Future |

---

## 3. Architecture

Single `:app` module with clean package separation:

```
com.thethinkers.naad
├── model/                 Domain models: Track, Album, Artist, Playlist, Section, SearchPage
├── data/
│   ├── SourceResult.kt    SourceResult, SourceError
│   ├── jiosaavn/          JioSaavnClient and helpers (file layout in §4.4 Step 1)
│   └── LikedSongsStore.kt LikedSongs DataStore file + serializer
├── playback/              PlaybackService (MediaSessionService), QueueBuilder
├── ui/
│   ├── common/            LoadState, ResourceViewModel, LoadStateContent (loading / error + Retry / empty)
│   ├── designsystem/      Theme, typography, shared components (MiniPlayer, a thin wrapper around Media3's `MiniController`; TrackRow, EntityCard, Artwork, DetailHeader)
│   └── feature/           Screens: home, search, album, artist, playlist, player, liked
├── AppContainer.kt        Manual DI: creates OkHttpClient, Json, JioSaavnClient, LikedSongsStore once
└── NaadApplication.kt     Holds the AppContainer
```

**Layers:** Compose screen → `ViewModel` → `JioSaavnClient` / `LikedSongsStore`. No repository layer and no source interface: with one source they would only pass calls through. Add them if a second source arrives.

**Dependency injection:** manual. `NaadApplication` creates one `AppContainer`; ViewModels get it through a `ViewModelProvider.Factory` (`viewModelFactory { initializer { … } }`), and `PlaybackService` reads it from `application`. No Hilt, no KSP.

### Data API
```kotlin
sealed interface SourceError {
    data object Network : SourceError
    data class Http(val code: Int) : SourceError
    data class Api(val code: String?, val message: String?) : SourceError  // error in a 200 body
    data object BadPayload : SourceError
    data object Unavailable : SourceError                                  // HTTP 403/429
}

sealed interface SourceResult<out T> {
    data class Success<T>(val value: T) : SourceResult<T>
    data class Failure(val error: SourceError) : SourceResult<Nothing>
}

class JioSaavnClient(/* OkHttpClient, Json */) {
    /** Called at play time from Media3's ResolvingDataSource (§4.4 Step 7). */
    suspend fun resolveStream(trackId: String): SourceResult<Uri>  // always the 320 kbps URL in v1
    suspend fun home(): SourceResult<List<Section>>
    suspend fun search(query: String, type: SearchType): SourceResult<SearchPage>  // first page only
    suspend fun album(albumId: String): SourceResult<AlbumDetails>
    suspend fun artist(artistId: String): SourceResult<ArtistDetails>
    suspend fun playlist(playlistId: String): SourceResult<PlaylistDetails>
}
```
No paging in v1: search returns one page (`n=20`), artist pages show what `artist.getArtistPageDetails` returns. Autocomplete, lyrics, radio, paging and a quality setting are Future. `song.getDetails` is used only inside `resolveStream` (no screen needs a single-track call).

---

## 4. Primary Content Source: JioSaavn (`data/jiosaavn`)

The archive at `D:\projects\personal\jiosaavn-client-archive` is the reference for which calls exist and what they return. The Kotlin implementation is built step by step in §4.4.

### 4.1 Endpoints to Implement

Host: `https://www.saavn.com/api.php` (worked in the smoke test). One host only; no fallback host. Exact parameters and verification status per call are in §4.4 Step 3.

| Capability | JioSaavn `__call` | Archive Example Reference | Description |
|---|---|---|---|
| **Home** | `app.getLaunchData` | `08_content_discovery.js` | Homepage feed modules |
| **Search** | `search.getResults`, `search.getMoreResults` | `02_search_songs.js` | First page of songs; typed search for albums/artists/playlists |
| **Track Details** | `song.getDetails` | `03_song_details.js` | Track metadata, artwork resolutions, artists map |
| **Album Details** | `content.getAlbumDetails` | `04_album_details.js` | Full album tracklists, primary artists, release metadata |
| **Artist Details** | `artist.getArtistPageDetails` | `05_artist_details.js` | Top tracks and albums |
| **Playlists** | `playlist.getDetails` | `06_playlist_details.js` | Editorial/public playlist contents |

Future (not in v1): `autocomplete.get`, `artist.getArtistMoreSong` / `getArtistMoreAlbum` / `getSimilarArtists`, `lyrics.getLyrics`, `content.getCharts`, `content.getFeaturedPlaylists`, `content.decodeTokenAndFetchResults`, radio (`webradio.*`), `song.getAuxillarySongDetails`, `content.getAlbums`, `playlist.getSuggestedSongs`.

### 4.2 Stream Resolution & Media Decryption

JioSaavn songs return an `encrypted_media_url` field. We resolve playable CDN URLs using standard Java crypto:
- **Cipher:** `DES/ECB/PKCS5Padding` via `javax.crypto.Cipher`.
- **Decryption Key:** `"38346591"` (constant).
- **Process:** Base64 decode string → decrypt with DES key → UTF-8 string output.
- **Bitrate Derivation:** The decrypted direct link (e.g. `..._96.mp4`) maps to other qualities by replacing the suffix. **v1 always swaps in `_320.mp4`**; the other values are reference for the Future quality setting:
  - `_12.mp4` (12 kbps, Data Saver)
  - `_48.mp4` (48 kbps, Low)
  - `_96.mp4` (96 kbps, Normal)
  - `_160.mp4` (160 kbps, High)
  - `_320.mp4` (320 kbps, Very High / Extreme)
- **Audio Format:** Direct AAC in MP4 container (`audio/mp4`), played natively by Media3 ExoPlayer with byte-range seek support.

### 4.3 Network Transport & Resilience
- **Direct Connection:** Android calls `www.saavn.com` directly. No intermediate proxy is required.
- **Standard Parameters:** Every request sends `__call`, `_format=json`, `_marker=0`, `ctx=android`, `api_version=4`. Do not use `ctx=web6dot0`: it returned empty bodies for lyrics *(smoke test)*.
- **Request volume:** calls are user-driven (one per screen open, search on submit, one per track played), so there is no client-side rate limiter. Up to 2 retries on network errors/5xx (1 s, then 2 s); no retries on API errors; 403/429 → `Unavailable` (§4.4 Step 2).
- **Response Handling:**
  - Single-pass HTML entity decoding (`&quot;` → `"`, `&amp;` → `&`, etc.) for titles and names.
  - Error mapping to `SourceError` without crashing. Failures arrive as **HTTP 200** with `"status":"failure"` or an `error` object in the body, so check the body before decoding.

### 4.4 Integration Steps (manual implementation guide)

Follow in order; each step ends with something you can test. Treat anything not marked *(smoke test)* or *(APK)* as a design choice.

**Example request** (use this shape for every call and for recording fixtures):
```bash
curl -s -A "Naad/1.0" \
  "https://www.saavn.com/api.php?__call=search.getResults&_format=json&_marker=0&ctx=android&api_version=4&q=kesariya&p=1&n=10" \
  -o app/src/test/resources/jiosaavn/search_getResults.json
```

**Step 1 — Package skeleton**
```
data/jiosaavn/
├── JioSaavnHttp.kt           request builder, retries, error detection (Step 2)
├── dto/                      @Serializable DTOs (Step 4)
├── JioSaavnMapper.kt         DTO → model.*, HTML entity decoding (Step 5)
├── JioSaavnStreamResolver.kt DES decryption + `_320` URL, per §4.2 (Step 7)
└── JioSaavnClient.kt         public API (§3); each function makes its __call (Step 3) and maps the result (Step 8)
```
No separate `JioSaavnApi` class: with 7 calls, the client calls `JioSaavnHttp` directly.
*Test:* project compiles with empty classes.

**Step 2 — HTTP layer (`JioSaavnHttp`)**
- Base URL `https://www.saavn.com/api.php` *(smoke test: works)*.
- Default query params on every call: `__call`, `_format=json`, `_marker=0`, `ctx=android`, `api_version=4`. Device/network fields (`cc`, `v`, `model`, `network_*`) are optional *(smoke test)*.
- Header: `User-Agent: Naad/<versionName>` (worked; no browser UA needed) *(smoke test)*.
- Method: GET worked for every endpoint tested *(smoke test)*; the APK sends `song.getDetails` as POST *(APK)*. Start with GET and switch per endpoint only if a call fails.
- **Error detection — errors arrive as HTTP 200** *(smoke test)*. Parse to `JsonObject` first and fail if it contains `"status":"failure"` or an `error` object (e.g. `{"error":{"code":"INPUT_INVALID","msg":"..."}}`). Map to `SourceError` (§3).
- Retry at most twice on network errors/5xx with backoff 1 s → 2 s; never retry `Api` errors.
- HTTP 403/429 → `Unavailable` (no retry); screens show a "JioSaavn is unavailable right now" error state with Retry. No session-wide latch: the next user action tries again.

*Test:* unit tests with a fake HTTP response for success, `status: failure`, `error` object, 500 then 200 (retry), 429 (`Unavailable`).

**Step 3 — Endpoints (inside `JioSaavnClient`)** — params from *(APK)*, status from *(smoke test)*.
**v1 implements only:** `launchData`, `searchSongs`, `searchMore`, `songDetails`, `album`, `artist`, `playlist`. The other rows are kept as reference for Future features.

| Function | `__call` | Params | Status |
|---|---|---|---|
| `autocomplete(q)` | `autocomplete.get` | `query` | 200 OK |
| `searchSongs(q, p, n)` | `search.getResults` | `q`, `p`, `n` | 200 OK |
| `searchMore(q, type, p, n)` | `search.getMoreResults` | `query`, `p`, `n`, `params` = JSON string e.g. `{"type":"albums"}` (`albums`, `artists`, `playlists` verified) | 200 OK |
| `songDetails(ids)` | `song.getDetails` | `pids` (comma-separated) | 200 OK |
| `album(id)` | `content.getAlbumDetails` | `albumid` | 200 OK |
| `artist(id)` | `artist.getArtistPageDetails` | `artistId` | 200 OK |
| `artistSongs(id, page, category)` | `artist.getArtistMoreSong` | `artistId`, `page` (0-based), `category` (`latest`) | 200 OK |
| `artistAlbums(id, page, category)` | `artist.getArtistMoreAlbum` | `artistId`, `page` (0-based), `category` | unverified |
| `similarArtists(id)` | `artist.getSimilarArtists` | `artistId` | unverified |
| `playlist(id, p, n)` | `playlist.getDetails` | `listid`, `p`, `n` (`n=20` truncates a 50-song list; `n=100` returns all 50, so v1 sends `n=100`) | 200 OK |
| `charts(p, n)` | `content.getCharts` | `p`, `n` | 200 OK |
| `featuredPlaylists(p, n)` | `content.getFeaturedPlaylists` | `p`, `n` | 200 OK |
| `launchData()` | `app.getLaunchData` | `user_stage=0`, `p=1`, `n=10` | 200 OK (~136 KB) |
| `radioStation(lang, name, type)` | `webradio.getStation` | `language`, `stationName`, `stationType` (`artist`) | unverified |
| `decodeToken(token, type)` | `content.decodeTokenAndFetchResults` | `token`, `type` (`song`/`album`/`playlist`/`artist`) | unverified |
| `lyrics(songId)` | `lyrics.getLyrics` | `lyrics_id` = song id | 200 OK when `has_lyrics` |

- Radio: find and verify the call that returns the next station track before building radio UI.
- Lyrics: `lyrics.get` does not exist (`"get operation is not supported"`) *(smoke test)*; don't add it as a fallback.
- Before trusting an "unverified" row, record its fixture with the example request above.

*Test:* record one fixture per row.

**Step 4 — DTOs (`dto/`)**
- `Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true }`; every field nullable with a default.
- Numbers often arrive as strings (`duration`, `year`, `play_count`): declare `String?`, convert in the mapper.
- Booleans arrive as `"true"`/`"false"`/`"1"`/`"0"`: declare `String?`, convert in the mapper.
- **Implemented shape (Phase 1):** one lenient `ItemDto` covers every song/album/playlist/artist row (artist rows use `name`, not `title`); `ListDetailsDto` (album/playlist), `ArtistPageDto`, `SearchResponseDto`. `song.getDetails` returns an object keyed by id (the `songs[]` shape is also accepted). `artist.getArtistPageDetails` returns `topSongs` and `topAlbums` as **objects** (`{songs, total}` / `{albums, total}`), not arrays. Image URLs can be `http://` (e.g. `top_searches`); the mapper upgrades them to `https://`.
- Song DTO: `id`, `title`, `subtitle`, `type`, `image`, `perma_url`, `year`, `language`, `more_info { album, album_id, album_url, duration, label, has_lyrics, release_date, copyright_text, artistMap { primary_artists[], featured_artists[], artists[] { id, name, role, image } } }`. Stream-related fields: see §4.2.
- Response wrappers: search → `results[]`, `total`, `start`; album/playlist → `list[]` + header fields; artist → `topSongs{songs[]}`, `topAlbums{albums[]}`, `similarArtists[]`; artist more-songs → `topSongs { songs[], total, last_page }`; `song.getDetails` → the APK suggests either `songs[]` or an object keyed by id; v1 always sends one `pids` value, so record the fixture and decode only the shape it shows.
- *(Future)* Lyrics DTO: `snippet`, `lyrics_copyright`, `lyrics_cdn_uri`, `subtitles_cdn_uri` *(smoke test)*.

*Test:* every fixture decodes without exceptions.

**Step 5 — Mapper (`JioSaavnMapper`)**
- Single-pass HTML entity decode on every display string (named, `&#123;`, `&#x1F;`); `&quot;` occurs in real titles *(smoke test)*.
- Image URLs: replace the `NNNxNNN` size token with `150x150` (lists) or `500x500` (player/headers).
- Prefix every id: `saavn:<id>`.
- *(Future)* Lyrics: fetch `lyrics_cdn_uri` **immediately** after the call (signed link, expires ~5 min) *(smoke test)*; never persist the link, only the text shown. `"Invalid CDN Signature"` = no lyrics → `Success(null)`. Show `lyrics_copyright`. `subtitles_cdn_uri` (`.lrc`, possibly timed) is unchecked; verify before promising synced lyrics.

*Test:* mapper unit tests for entities, coercion, image sizes, id prefixes.

**Step 6 — Paging: not in v1**
- v1 requests one page only: search with `p=1`, `n=20`.
- Notes for Future paging: `artist.getArtistMoreSong` is 0-based with a fixed page size of 10 (`n_song` is ignored); end of list = `last_page == true` or an empty page *(smoke test)*. `search.getResults` is assumed 1-based (`p=1` returns `start: 1`), unverified.

**Step 7 — Stream resolution (`JioSaavnStreamResolver`, implementation per §4.2)**
- Exposed as `JioSaavnClient.resolveStream` (§3).
- Called at **play time**, not when building the queue: the player's data source is wrapped in Media3 `ResolvingDataSource.Factory`, which resolves `saavn:` URIs through `resolveStream`. Queue items stay valid even if CDN URLs expire.
*Test:* a queue item with a `saavn:` URI plays (Phase 2).

**Step 8 — Wire-up**
- `JioSaavnClient` combines Steps 2–7 and returns `SourceResult` with domain models (never DTOs).
- `AppContainer` creates the shared `OkHttpClient`, the `Json` instance, `OkHttpDataSource.Factory`, `JioSaavnClient` and `LikedSongsStore` once, in `NaadApplication.onCreate`.
- ViewModels call `JioSaavnClient` directly and hold catalog results in memory (`StateFlow`). Only Liked songs are persisted (DataStore, §2).

**Step 9 — Tests**
- Fixtures live in `app/src/test/resources/jiosaavn/`. Before committing, strip signed `*_cdn_uri` links and replace lyrics text with a placeholder (copyrighted).
- Unit tests: error detection (200 + `status: failure`), entity decoding, string→number/bool coercion, id prefixing, DES decryption.
- Live check: re-run the example `curl` requests (or an `@Ignore`d test run by hand from the IDE). Nothing live runs in `./gradlew check`.

**Done when:** home, search, album, artist and playlist calls return correct models from fixtures and live; an API failure or 403/429 shows an error state instead of crashing.

---

## 5. Development Phases

```mermaid
flowchart TD
    P0["Phase 0: Foundation & Core Setup"] --> P1["Phase 1: JioSaavn Data Layer & Crypto Engine"]
    P1 --> P2["Phase 2: Playback Engine & Streaming Core"]
    P2 --> P3["Phase 3: Catalog Browsing & Search UI"]
    P3 --> P4["Phase 4: Full Player, Liked Songs & Polish"]
```
Total: roughly 5–6 weeks.

### Phase 0: Foundation & Core Setup (~3–4 days)
- [x] `git init` and commit the template + this plan.
- [x] Manifest permissions: `INTERNET`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`.
- [x] Keep the template's default backup rules: the only app data is the `LikedSongs` DataStore, which is worth backing up. (No `POST_NOTIFICATIONS` needed: the media playback notification is exempt.)
- [x] Add to `libs.versions.toml`:
  - Media3: `exoplayer`, `session`, `datasource-okhttp`
  - `lifecycle-viewmodel-compose`, `lifecycle-runtime-compose`, Navigation 3 ViewModel add-on
  - `kotlinx-serialization-json` + `org.jetbrains.kotlin.plugin.serialization` (`version.ref = "kotlin"`)
  - OkHttp, Coil 3 (`coil-compose`, `coil-network-okhttp`)
  - Navigation 3 (`navigation3-runtime`, `navigation3-ui`)
  - DataStore (typed `datastore`)
  - Tests: Turbine, kotlinx-coroutines-test
- [x] Establish package architecture (§3): `NaadApplication` (registered in the manifest) and an empty `AppContainer`.
- [x] Edge-to-edge Material 3 theme and Navigation 3 shell (Home / Search / Liked tabs).
- [x] **Verification:** App opens cleanly to scaffold tabs on `Medium_Phone_API_37.0`; `./gradlew check` passes.

### Phase 1: JioSaavn Data Layer & Crypto Engine (~1–2 weeks)
- [x] Follow **§4.4 Integration Steps 1–9** in order (HTTP layer, endpoints, DTOs, mapper with HTML entity decoding and image sizes, stream resolver with DES decryption and the `_320` URL, wire-up, tests).
- [x] **Verification:** Unit tests verifying decryption against test vectors from `10_media_decryption.js`; fixture-based tests for every v1 endpoint pass in `./gradlew check`; a manual live check fetches search and metadata successfully.
  - Done 2026-11-28: 42 unit tests pass in `./gradlew check`; `JioSaavnLiveCheck` (`NAAD_LIVE=1 ./gradlew testDebugUnitTest --tests '*JioSaavnLiveCheck*' -i`, skipped by default) fetched search, album, home, playlist and artist through the Kotlin client, and a range request on the resolved `_320.mp4` URL returned HTTP 206 `audio/mp4`.
  - `AppContainer` has the shared `OkHttpClient`, `Json` and `JioSaavnClient`; the Media3 `OkHttpDataSource.Factory` is added in Phase 2, where it is first used.

### Phase 2: Playback Engine & Streaming Core (~2 weeks)
- [x] Implement `PlaybackService` (`MediaSessionService`) and `MediaSession`. The session overrides `onAddMediaItems` to rebuild each item's URI from its `mediaId`, because Media3 strips the URI when a `MediaController` sends items to the session.
- [x] Configure ExoPlayer with `OkHttpDataSource.Factory` → `ResolvingDataSource.Factory` (§4.4 Step 7). No cache layer. Two additions: resolved URLs are kept in memory for 5 minutes (`ExpiringCache`, never persisted) so seeks and retries don't each call `song.getDetails`; and the player uses `DefaultLoadErrorHandlingPolicy(Int.MAX_VALUE)` so a network drop shows as buffering and resumes by itself (the default policy ended in an `ERROR` state that never recovered). Permanent resolve failures (API error, bad payload, 4xx) are thrown as `FileNotFoundException`, which that policy does not retry.
- [x] Notification controls, lockscreen artwork, Bluetooth media buttons, audio focus (all from `MediaSession` + `setAudioAttributes(..., handleAudioFocus = true)`, `setHandleAudioBecomingNoisy(true)`, `WAKE_MODE_NETWORK`).
- [x] `QueueBuilder`: turns a tapped song plus its list (album, playlist, search results) into `MediaItem`s with `saavn:<id>` URIs and metadata, then `setMediaItems(items, startIndex)`. Next/previous, shuffle and repeat come from ExoPlayer. No queue saving.
- [x] Until Phase 3 screens exist, test with a debug button that plays a hard-coded album id (`HomeScreen`, **remove in Phase 3**).
- [x] Compose `MiniPlayer` docked above bottom navigation with play/pause, track info, and next. The UI reaches the player only through `PlayerConnection` (a `MediaController` plus a `StateFlow`), connected in `MainActivity.onStart` and released in `onStop`.
  - Queue editing (added after Phase 4, from Future): the full player's **Up next** button opens the queue (`QueueScreen`, a bottom sheet like the player; back closes the queue sheet, then the player sheet, then screens). Tap a song to jump to it, press the cross to remove it, drag the handle to reorder (`moveMediaItem` / `removeMediaItem`; drag maths in `dragTargetIndex`, list keys in `queueKeys` so the same song queued twice is fine). Every song row has a ⋮ button that opens a `ModalBottomSheet` (changed after Phase 4, replacing a `DropdownMenu`; it shows the song, then **Play next** and **Add to queue** as `ListItem`s, closing with the sheet's slide-down before the action runs) (`TrackActions`, which also carries the like button), confirmed by a snackbar (`PlayerConnection.messages`). Checked on the emulator: jump, remove, drag two places, Play next, Add to queue, and the real playback order follows the edited list. Known limits: with shuffle on, the list shows queue order (a note says so) and Play next just joins the queue (ExoPlayer inserts into the shuffle order at random); dragging does not auto-scroll the list; the queue is not saved across restarts.
  - Queue resume (added after Phase 4, from Future): `QueueStateStore` (`queue_state.json`, a DataStore file of track snapshots plus the current index and position, like the Liked songs file) is written by `PlaybackService` through a player listener on queue edits, song changes, pauses, seeks and the end of the queue, and read back when the service starts: if the player is empty it gets the saved queue, paused on the saved song and position, and **not prepared**, so nothing is fetched until Play (checked: Play on an idle player prepares it and continues from the saved position). A song that is playing is not saved every second, so a kill mid-song resumes from the last event (a pause, a seek or the song start). The service saves once more on destroy, but only when the queue is not empty: an emptied queue is saved by its own change event, and an empty player at that point may just not be restored yet, which must not wipe the file. Shuffle and repeat are not saved. Checked on the emulator: play, pause, kill the app, relaunch, and the same song and queue are there; Play continues from the saved position.
  - Mini player (changed after Phase 4): the custom card is replaced by Media3's own `MiniController` (`media3-ui-compose-material3`, added in Media3 1.11), because the app should not maintain its own mini player. `PlayerConnection.player` exposes the `MediaController` as a `Player` for it, `AppContainer.bitmapLoader` (`DataSourceBitmapLoader`) loads the artwork from the song's metadata, and `MiniPlayer` is a few lines that attach it to the navigation bar as a full-width strip (the card takes the theme's medium shape and surfaceContainerHighest colour, so a square shape and the navigation bar's own container colour, `NavigationBarDefaults.containerColor`, are set for this component only through a nested `MaterialTheme`, and there are no margins; its progress bar runs edge to edge) and keep the `@UnstableApi` opt-in in one place. It takes Material's look: the `Card` colour and shape from the theme, a bold title, a full-width progress bar and previous / play-pause / next buttons. Gone with the custom code: the YouTube Music card colour, the 1 dp inset progress line, the title that scrolls forever, and the swipes on the mini player (tapping it still opens the full player). The player and queue sheets keep their drag gestures.
  - Full player controls (changed after Phase 4): the seek bar, the times and the previous / play-pause / next / shuffle / repeat buttons are Media3's own (`ProgressSlider`, `PositionText`, `DurationText`, `PlayPauseButton`, `PreviousButton`, `NextButton`, `ShuffleButton`, `RepeatButton` from `media3-ui-compose-material3`), which read and drive the `Player` themselves. Removed with the custom code: our seek bar, the shuffle / repeat dot, `PlayerConnection`'s transport functions and position polling, `PlaybackPosition` and its test, and the transport icon files (the official buttons bring their own icons, and show shuffle / repeat state with a filled icon). `ProgressSlider` is Material's standard slider, so the thumb is the large Material one again, not the small dot. Media3's `Player` composable was not used: it is a video player (a video surface with controls over it), not a now-playing screen. Still ours because there is no official equivalent: the artwork and title layout, the like button, the artwork-tinted backdrop, the Up next handle, and (nothing else: the sheets, drag handle and gestures are Material's, see the next note).
  - Main player on official components (changed after Phase 4): the full player and the queue are `ModalBottomSheet`s (`skipPartiallyExpanded`), replacing the `AnimatedVisibility` + `Surface` overlays with the hand-written `sheetSwipe` drag handling (deleted), the custom back handling (`closeOverlay`, `BackHandler` and the `NavDisplay` back hook) and the snackbar height arithmetic. The sheet gives drag-to-close, the back gesture and nested scrolling with the queue list, so the collapse and close chevrons went too (the queue uses the sheet's own drag handle; the player turns it off and draws Material's `BottomSheetDefaults.DragHandle()` inside its tinted backdrop, so the tint covers it), and "Up next" under the player is a `TextButton`. The artwork colour for the backdrop comes from AndroidX Palette (`androidx.palette`) instead of our own pixel averaging. Still app logic, built on official gesture APIs: the queue's drag-to-reorder (Compose has no reorderable list component). The full player is now a full-screen sheet like YouTube Music's (checked against its installed app, findings in `D:\projects\personal\ytm-research`): `ModalBottomSheet` with `shape = RectangleShape`, `dragHandle = null` and `contentWindowInsets = { WindowInsets(0) }`, so the tinted backdrop runs under the status bar and the player pads its own top row with `statusBarsPadding()`; a collapse chevron replaces the handle, and dragging down and Back still close it. The like toggle sits in the player's top bar opposite the collapse chevron (a plain `IconToggleButton`, the way a top app bar has an action), which leaves the title and artist the full width. The queue sheet keeps the offset below. The queue sheet is kept out of the status bar's safe area: a full-height `ModalBottomSheet` otherwise reaches the top of the window with only its content inset, so `Modifier.sheetBelowStatusBar()` (`statusBarsPadding()` plus 8 dp, passed as the sheet's `modifier`) moves the whole sheet down and its rounded top corners show over the dimmed app. Lost with the old overlays: swiping up on the player to open Up next. The artwork-tinted backdrop was removed afterwards (see the next note).
  - No player backdrop (changed after Phase 4): the full player's background is the sheet's plain theme surface. The artwork-tinted gradient (`ArtworkTint.kt`, AndroidX Palette and a second Coil fetch of the cover) is deleted, along with the `androidx.palette` dependency, because it was custom code with no official component behind it.
  - Search flow modelled on YouTube Music's (changed after Phase 4; observed step by step on its installed app, notes and screenshots in `D:\projects\personal\ytm-researchindings\search-flow.md`): Search is an ordinary page with one text field at the top, focused when the page opens. The field is `SearchBarDefaults.InputField` in a rounded `Surface` (its state fixed to Expanded); neither the `SearchBar` nor the modal search view is used, because that view holds suggestions and results in a window of its own. While you type the page lists autocomplete suggestions; a suggestion row searches and its ↖ button only copies the text into the field. Searching (the keyboard's search key or a suggestion) swaps them for the results, under the type chips, on the same page, and the keyboard goes. `SearchViewModel.showingResults` is that state; it ends when the text is edited, on `backToSuggestions()` (Back, the field's arrow, or tapping the field) and on clear, and then the suggestions for the same text come back (cached, no extra call). Tapping a song starts it and opens the full player (`Destinations.openPlayer`). Back and the field's arrow (rechecked case by case against YouTube Music, screenshots in `ytm-research\search-flow-2` and `naad-flow-2`): from results they return to the suggestions for what was *typed* (choosing "Tum Hi Ho" from the suggestions for "tum" and going back shows "tum"), with the keyboard up; from the suggestions or the empty page they leave Search for the Home tab (`Destinations.goHome`), keyboard up or not; the keyboard itself takes the first system Back. Two searches in a row do not stack: results B, suggestions, Home. With nothing typed the page shows browse rows (New releases, Charts and Top playlists from the home feed, the same call as Home). Not copied: YouTube Music's browse tiles (Moods & genres, Podcasts; the home feed rows stand in for them), the top-result card, the ✕ chip that clears a selected filter (a type is always selected here because the API needs one), the playing-row highlight. Liking a result is in its ⋮ sheet (the first action, "Add to liked songs" / "Remove from liked songs"), as in YouTube Music, so result rows have no heart (`TrackRow(showLike = false)`); the album, artist, playlist and Liked lists still show the heart on the row.
  - (Superseded by the next note: this one describes the Material search bar and its modal search view, which was not how YouTube Music's search works.) Search on Material's search bar (changed after Phase 4): `SearchScreen` follows the official sample: a collapsed `SearchBar` (full width with the 16 dp margin, so it lines up with the chips and rows under it) that expands to an `ExpandedFullScreenContainedSearchBar` to type in, in Material's **contained** style (a persistent filled container with expressive motion and a rounded shape that stays when it expands: `rememberContainedSearchBarState()` and `SearchBarDefaults.containedColors(...)`, whose input-field colours go to the input field) rather than the divided (baseline) style that puts a divider between the bar and its suggestions, and collapses again on Search so the results show on the screen below, with `FilterChip`s above them. The query is a `TextFieldState` held in `SearchViewModel` (`queryState`), which is what `SearchBarDefaults.InputField` takes; the old `query` string and `onQueryChange` are gone and the tests set `queryState` directly. The expanded bar is where suggestions go, as Material's docs describe the search view (history when first expanded, suggestions while typing, results once submitted): `SearchViewModel.suggestions` comes from `JioSaavnClient.autocomplete` (`autocomplete.get`, whose answer is grouped songs, artists, albums and playlists; `autocompleteSuggestions` flattens it to at most three per group, decodes entities and drops repeats), debounced 150 ms (measured on the emulator: about 300 ms from the last keystroke to the list, of which the call is 150-300 ms; it was 600 ms with a 300 ms debounce), only for two or more characters and never for the query that was just searched. The last 30 queries are kept in memory (a `LinkedHashMap`, nothing persisted), so backspacing or retyping one shows its list after the debounce alone; and `JioSaavnHttp.get(retry = false)` stops the shared 1 s and 2 s retry waits applying to it. A suggestion carries its kind, so choosing one fills the bar, switches to that tab and searches it. With nothing typed, the bar shows a one-line hint (there is no search history). `AppBarWithSearch` was tried first and not used: its pill stayed 10 dp wider-inset than the content below whatever `contentPadding` was set to, and the screen needs neither its navigation icon nor its actions. The inner `Scaffold` uses `contentWindowInsets = WindowInsets(0)` because the app's own Scaffold already pads for the bottom bar.
  - Gestures and messages (added after Phase 4): the player and the queue are Material bottom sheets that close on a drag down or back. A queue row is removed with the cross, and a message offers **Undo** (`PlayerConnection.insertQueueItem`). Swipe-to-remove was tried and dropped: it duplicated the cross and needed a workaround so an Undone song was not dismissed again at once. Home, album, artist and playlist screens refresh on a pull (`ResourceContent`, `ResourceViewModel.refresh`): the content stays on screen while it reloads and a failure shows a message instead of an error screen. All messages go through one snackbar (`Snackbars`, `LocalSnackbars`) shown by the main screen and by each bottom sheet (a modal sheet is a window of its own, above the screen, so it needs its own host); before, errors raised while the player was open were not visible. Checked on the emulator, including a refresh with the network off. Not done: the player as a Material bottom sheet, and Media3's Compose state holders (the existing `PlayerConnection` state does the same job).
  - Dark only (changed after Phase 4): `NaadTheme` has one scheme, a custom `darkColorScheme` in black, white and grey (`Color.kt` holds the palette, `Theme.kt` gives each colour its Material 3 role: white primary, black surfaces, greys for the containers); there is no light scheme, no `isSystemInDarkTheme` check and no dynamic (wallpaper) colour, so the app looks the same on every phone. A custom scheme is the supported way to give a Material app its own colours; what stays avoided is setting colours on individual components. The window and splash use `android:Theme.DeviceDefault.NoActionBar` with a black background (`values`, plus the splash background in `values-v31`; there is no `values-night`), and `MainActivity` calls `enableEdgeToEdge` with `SystemBarStyle.dark(Color.TRANSPARENT)` for both bars so their icons stay light when the phone is in light mode.
  - (The light, follow-the-system and dynamic-colour parts of this note are superseded by the dark-only note below.) Standard Material 3 theme (changed after Phase 4): `NaadTheme` follows the system light/dark setting and uses dynamic colour on Android 12+, with Material's baseline `lightColorScheme()` / `darkColorScheme()` below that. The window and splash backgrounds are `android:Theme.DeviceDefault` (light in `values`, dark in `values-night`), and `enableEdgeToEdge()` picks the system bar icons. Every component now takes its colours from the theme: the navigation bar has Material's selected indicator (the filled icon for the selected tab stays), the search field is a plain `OutlinedTextField` (the expanding `SearchBar` overlay doesn't fit results listed right below the field), the filter chips and the Shuffle button (`FilledTonalButton`) are Material's defaults, the like button is a `FilledTonalIconToggleButton` and the Up next handle is `BottomSheetDefaults.DragHandle()`. The player backdrop is the theme's surface with a 30% wash of the cover's dominant colour at the top, so it reads in light and dark. Gone: the YouTube Music palette and its red-logo-only rule (the logo is its own drawable), `Color.kt`, `BackdropOverlay` and the colour notes in `docs`.
  - (Superseded: the app now uses the standard Material 3 theme, see the note below. This describes the earlier fixed dark theme built from YouTube Music's measured colours; the measurements are in the git history, `docs/colour-scheme.md` at commit 566e31b.) Theme (added after Phase 4): palette in `ui/theme/Color.kt`, scheme in `Theme.kt`. The window and Android 12 splash backgrounds are black (`themes.xml`, `values-v31/themes.xml`) so there is no white flash, `MainActivity` forces dark system bars, and the nav bar has no selection pill: every icon and label is white and the selected tab is the filled icon. Colour usage follows YouTube Music as measured in `docs/colour-scheme.md`: white is the primary colour (Play button, seek and progress bars, selected filter chip with dark text, Shuffle is a `#393939` button beside it), every icon is white (a liked song is the filled heart, not a colour), the playing row in Up next is a lighter row rather than coloured text, the search bar is a `#1A1A1A` pill, empty-state text is `#909090`. Red `#FF0033` is used only by the logo and launcher icon. Not matched: YouTube Music's artwork-tinted gradient backgrounds and its floating rounded mini player. the Home screen starts with the Naad logo heading (`NaadHeader`, the first item of the feed, so it scrolls away with it; the mark is `res/drawable/ic_naad_logo.xml`). **Logo (since replaced by the "silence to sound" mark: a red disc holding a white disc that is solid on its left and breaks into five lines on its right, the stillness turning into sound; chosen from abstract concepts built the way popular music marks are, after the record and object pictograms were turned down; same mark in `ic_naad_logo`, the launcher foreground, the themed icon and the regenerated PNG fallbacks): previously a vinyl record** (chosen from a researched shortlist; the options page is no longer kept in the repo. Why this one: the logo had to carry a stated meaning, avoid the stock note/mic/wave, stay legible at 20 px, and not resemble YouTube Music, Spotify or JioSaavn. Ideas rejected on the way: letters (asked for none), a tanpura silhouette (reads as a magnifying glass), a ring of beat dots (loading spinner), overlapping circles (Venn/Mastercard), ripples from a point (bullseye), and any wave-based mark (JioSaavn's identity is a wave, and this app plays its catalogue): a red disc whose grooves, highlights and white label sit inside the rim with a clear red margin (outer groove at 67% of the disc radius in the app logo; about 74% of the *visible* launcher circle in the launcher icon, since Android masks the 108 dp layer to a 72 dp circle). Meaning: a record is sound kept as a physical trace of vibration (naad = sound as vibration). It is also the launcher icon: `ic_launcher_background` (solid red), `ic_launcher_foreground` (the record details kept inside Android's 66 dp safe zone) and `ic_launcher_monochrome` (themed icons, Android 13+), plus generated PNG fallbacks in `mipmap-*dpi` for API 24-25. Checked on the emulator: the Home header and the app-drawer icon. Not checked: the themed (monochrome) icon.
  - (Superseded by the Media3 `MiniController` note below; this describes the earlier custom mini player.) Added after Phase 4, modelled on YouTube Music's mini player: a 2dp progress line along the bottom edge (re-read every display frame while playing, twice a second while paused, only while the app is on screen, drawn without recomposing) and a title that scrolls with `basicMarquee` when it doesn't fit. Checked on the emulator: the line advances while playing, holds still when paused, and follows a seek made in the full player.
- [x] **Verification:** A 320kbps JioSaavn stream plays; audio survives backgrounding and screen lock; after a network drop, buffered audio continues and playback resumes after reconnect.
  - Done 2026-11-28 on `Medium_Phone_API_37.0`, checked with `adb shell dumpsys media_session`: playback reached `PLAYING` with a buffer ahead; next, pause and resume work; position kept advancing with the app backgrounded and with the screen off; a `MediaStyle` foreground-service notification (transport category, public lock-screen visibility) was posted.
  - Network drop: with airplane mode on, buffered audio played for about 90 s, then the player showed `BUFFERING` (not an error) and resumed from the same position 8 s after reconnect.
  - Hardware media keys (`MEDIA_PLAY`, `MEDIA_PAUSE`, `MEDIA_PLAY_PAUSE`, `MEDIA_NEXT`, `MEDIA_PREVIOUS`) all drive the session. Audio focus: the app holds `GAIN` focus for `USAGE_MEDIA`. Not tested: another app taking focus away, and real Bluetooth hardware (both are standard Media3 behaviour).
  - Media3 1.11.1 works with OkHttp 5.5.1 (confirmed by playback).

### Phase 3: Catalog Browsing & Search UI (~1–2 weeks)
- [x] **Home Feed Screen:** sections from `JioSaavnClient.home()`. `app.getLaunchData` is a flat object with no titles, and the server returns its keys in a *different order on every call*, so the client uses a fixed order and fixed titles (Trending now, New releases, Top playlists, Charts); channels, radio and shows are dropped. Rows mix songs, albums and playlists, so a card opens the right screen and a song plays the rest of its row.
- [x] **Search Screen:** search box (runs on submit), chips for Songs / Albums / Artists / Playlists, first page of results (`n=20`). Changing the chip re-runs the last *submitted* query.
- [x] **Detail Screens:**
  - `AlbumScreen`: header artwork, tracklist, release year, Play and Shuffle buttons.
  - `ArtistScreen`: top songs and albums from `artist.getArtistPageDetails`.
  - `PlaylistScreen`: tracks, description, song count.
- [x] Every screen has loading, error (with Retry) and empty states (shared `LoadState` / `ResourceViewModel` / `LoadStateContent` in `ui/common`; search has its own ViewModel).
- [x] **Verification:** User can search, browse albums/artists/playlists, and tap any song to start playback.
  - Done 2026-11-28 on `Medium_Phone_API_37.0` with live data: home rows load; an album, an artist and a playlist open from home/search and show header, description, tracks and (artist) albums; tapping a track plays it with the rest of the list as the queue; Play/Shuffle buttons are in place; system back returns to the previous results; re-tapping the selected tab pops to its root.
  - Error state: with airplane mode on, Home showed "No connection…" with Retry, and Retry loaded the feed after reconnect.
  - Not verified live: the "No results" state. JioSaavn search is fuzzy enough that every query I tried returned results, so that branch is only covered by reading the code.
  - Tests added: 63 unit tests pass in total (`ResourceViewModel`, `SearchViewModel` with the fixture-backed fake server, `formatDuration`, entity text, home order independent of key order).

### Phase 4: Full Player, Liked Songs & Polish (~1 week)
- [x] **Full Player Screen:** expands from the MiniPlayer; large artwork, seek bar, play/pause, next/previous, shuffle and repeat toggles, like button. It is an overlay in `NaadApp` (slides up over the tabs), not a navigation destination. `NavDisplay`'s back handler outranks any other, so its `onBack` closes the player first; a plain `BackHandler` alone popped the screen hidden underneath.
- [x] **Liked Songs:** heart on track rows and in the player; `LikedSongs` DataStore file (`liked_songs.json`, a snapshot per track, newest first, separate storage model from `Track`, corrupt file replaced by an empty list); Liked tab lists them (tap plays the list; Play and Shuffle buttons). `albumId` travels in `MediaMetadata` extras so a like made from the player stores the same snapshot as one made from a list.
- [x] **Polish:** R8 release build, error message when a song can't play (skip to next). The service skips to the next song on a playback error (works with the screen off) and reports it to the UI through the session extras with a sequence number, because the controller never sees the error state: the service skips inside the same callback. The UI shows a snackbar.
- [x] **Verification:** Mini ↔ full player transition works; liked songs survive an app restart and the Liked tab opens in airplane mode.
  - Done 2026-11-29 on `Medium_Phone_API_37.0`: tapping the mini player slides the full player up; seek, like, shuffle, repeat and play/pause work; back closes the player first, then pops screens. Liked songs (liked from a list and from the player) listed newest first, survived killing and relaunching the app, and the Liked tab opened with airplane mode on. Unlike works from the Liked tab and is persisted.
  - Unplayable song: a fake `saavn:ZZZZZZZZ` entry placed first in `liked_songs.json` (via `adb run-as`, removed afterwards by unliking it) failed to resolve, the player moved on to the next song, and the snackbar named the song.
  - R8: `./gradlew assembleRelease` builds with no warnings (4.4 MB, no extra keep rules needed). Signed with the local debug key for testing only, the release build browsed, played, seeked and restored its screen state after the activity was destroyed ("Don't keep activities"), with no crashes or class/serialization errors in logcat. A true process kill was not reproduced: the media service keeps the process alive.
  - 74 unit tests pass in `./gradlew check` (1 skipped live check); `QueueBuilderTest` (6 instrumented tests) passes with `./gradlew connectedDebugAndroidTest`. Note that task uninstalls the app from the emulator when it finishes.

### Future (not scheduled)
Design notes for each item are kept here so nothing has to be rediscovered.
- ~~**Autocomplete**~~ done after v1 (see the Search note in Phase 4): `autocomplete.get` with `query`, debounced 150 ms.
- **Search & artist paging:** "Load more" via Paging 3 (notes in §4.4 Step 6); similar artists via `artist.getSimilarArtists`.
- ~~**Queue editing**~~ done (see the Phase 4 notes).
- ~~**Queue resume after restart**~~ done (see the Phase 4 notes). Not done from the original note: saving every ~10 s while a song plays (it saves on events instead), and `onPlaybackResumption` (the service restores the queue itself when it starts).
- **Audio quality setting:** pick bitrate per Wi-Fi / mobile data, stored in DataStore.
- **Lyrics:** `lyrics.getLyrics` (notes in §4.4 Steps 4–5), or LRCLIB for time-synced lyrics.
- **Radio:** JioSaavn stations (`content.getBrowseModules` → `webradio.createFeaturedStation` → `webradio.getSong`, as used in `D:\projects\personal\naad`); refill when fewer than 3 songs remain.
- **Play history, saved albums/playlists, own playlists:** more DataStore files, same snapshot approach as Liked songs.
- **Local music files:** a `LocalMusicSource` via MediaStore (`READ_MEDIA_AUDIO`, `READ_EXTERNAL_STORAGE` ≤ API 32), ids `local:<id>`. This is the point to introduce a shared source interface next to `JioSaavnClient`.
- **Google Cast:** Media3 `CastPlayer` + Cast `OptionsProvider`.
- **Home-screen widget:** Glance.
- **Android Auto:** switch `PlaybackService` to `MediaLibraryService` and add a browse tree (`onGetChildren`), `automotive_app_desc` meta-data, test with the Desktop Head Unit.
- **Performance:** `:baselineprofile` + `:benchmark` modules (cold start < 1 s).
- **Not planned:** audio caching, offline downloads, Room.

---

## 6. Quality Gates & Testing Strategy

- **Unit Tests:** `JioSaavnStreamResolverTest` (decryption against known vectors), HTTP error detection, DTO deserialization, mapper, `ExpiringCache`, stream-failure classification, `LikedSongsStore` flows with Turbine. `QueueBuilderTest` is an instrumented test (`./gradlew connectedDebugAndroidTest`, needs the emulator) because `MediaItem` needs the real `Uri`.
- **Fixtures:** Recorded JSON for every v1 JioSaavn endpoint (§4.4 Step 9), scrubbed of signed links.
- **Live checks:** Manual only (§4.4 Step 9); never part of `./gradlew check`.
- **Playback:** Checked manually on the emulator against each phase's Verification list; no Robolectric or instrumented playback tests in v1.
- **Lint & CI:** Clean `./gradlew lint` and `./gradlew check` required before completing each phase.

---

## 7. Risks & Mitigations

| Risk | Mitigation |
|---|---|
| **API parameter or endpoint changes** | All networking isolated in `data/jiosaavn`; fixture tests catch schema changes; failures map to `SourceError` and show an error state instead of crashing. |
| **Rate limiting / blocking (403, 429)** | Only user-driven calls (no prefetching); search results load only on submit, and autocomplete (added after v1) makes one call per typing pause of 150 ms for two or more characters, never for the query just searched or one of the last 30 (kept in memory only), is never retried, and a failed call just shows no suggestions; limited backoff retries, 403/429 shown as "unavailable" (§4.3). Add a rate limiter only if 429s are actually seen. |
| **Unofficial API / terms of service** | The API is private and undocumented; it can change, be blocked by region or IP, or be withdrawn at any time. JioSaavn is the only source, so if it stops working the app has no music until it is fixed; Liked songs still open. A second source (e.g. local files) is listed under Future. |
| **Expiring URLs** | Stream URLs resolved at play time (§4.4 Step 7); only held in memory for 5 minutes, never persisted. |
| **Network loss during streaming** | Only ExoPlayer's in-memory buffer (tens of seconds) keeps playing; replaying a song streams it again. There is no offline playback of JioSaavn tracks (no cache, no downloads). Playback resumes after reconnect. Add a `CacheDataSource` later if data use or gaps become a problem. |
| **Memory pressure from bitmaps** | `150x150` for lists, `500x500` only for the full player. Coil's built-in memory/disk image cache is left at its defaults (turning it off would re-download artwork on every scroll). |
| **Background service termination** | Follow Media3 foreground service guidelines and notification requirements to survive aggressive OEM battery managers. |

---

## 8. Immediate Next Steps

v1 is feature-complete (all four phases done). Full check of the release build on 2026-11-30, after the changes made after Phase 4: `./gradlew check lint assembleRelease` clean (4.8 MB). The R8 build, signed with the local debug key for testing only, passed on `Medium_Phone_API_37.0`:
- album shuffle; full player (seek, next, pause, repeat); queue (remove and Undo)
- the search flow (focus, suggestions, results, Back to the typed text, then Home); the song sheet (like, play next, add to queue); Liked
- the artist and playlist pages
- killing and relaunching (queue resumed at the saved position, liked songs kept); airplane mode (Home shows the error, Liked opens)
- screen off (still playing, notification shown); rotation
No crashes or R8 errors in logcat. A hardware Enter key sent by adb does not submit a search; the keyboard's search key does.

Layout pass on the real phone (2026-11-30, OnePlus CPH2487, 1240 x 2772 at 560 dpi):
- Search had the status bar gap twice: the app's Scaffold already pads every screen below the status bar, and the search bar added `statusBarsPadding()` on top. That padding is removed.
- Home: the Naad heading sits right above the first section (sections are 16 dp apart; no gap after the heading).
- Player: the artwork starts 8 dp below the top bar. The free height now sits above Up next, instead of being split above and below, which pushed the artwork far down on tall phones.
- Queue sheet: no top padding on the "Up next" title; the drag handle already has space below it.
- Search:
  - YouTube Music's hint, "Type to search", on one line. The old hint wrapped in the narrow field.
  - Suggestions have only the search icon (the ↖ fill button is gone).
  - Suggestion rows are about 60 dp instead of Material's 72 dp two-line minimum: a caller-set minimum height of 56 dp plus 8 dp vertical `contentPadding`. ListItem keeps a minimum height set by the caller.
- Bottom bar: Material 3's `ShortNavigationBar` (64 dp, stable) in place of `NavigationBar` (80 dp).
- Icons: every app icon is the official Material Symbols **Rounded** version (fonts.gstatic.com `materialsymbolsrounded`), filled where the app shows a filled icon. Media3's player buttons are overridden the standard Android way, with same-named `media3_icon_*` drawables in the app.
- Artwork: everything loads at 500 px (`MAX_ARTWORK_PX`), the largest size JioSaavn serves (1000 px and up return 404). Lists used 150 px, which looked soft at 3.5x density (a 128 dp card is about 450 px). The full player is about 1100 px wide on this phone, so its 500 px artwork is still scaled up; nothing larger exists.

Adaptive layout, from Material's layout and spacing guidelines (2026-11-30):
- **Navigation:** `NavigationSuiteScaffold` (material3-adaptive-navigation-suite, from the Compose BOM) holds the tabs. Compact windows (phone portrait) get the library's default, the 64 dp short bottom bar. Expanded windows (840 dp and wider, which includes a phone in landscape) get a collapsed navigation rail at the side, as in Material's breakpoint table. The library default kept a bottom bar on short windows, which left a landscape phone about half its height. The mini player is the inner Scaffold's bottom bar: above the bar on a phone, beside the rail on wider windows, where it pads for the gesture bar itself.
- **Margins:** 16 dp on compact windows, 24 dp from the medium breakpoint (600 dp) up (`ScreenMargin.kt`, provided once from the window size class). Rows whose trailing icon sits in a 40 or 48 dp button keep the glyph on the margin by subtracting the button's inner space.
- **Player:**
  - The sheet is not capped at Material's 640 dp sheet width (`sheetMaxWidth = Dp.Unspecified`). In landscape the capped sheet was a strip with Home showing either side, and its controls were off-screen.
  - Two panes (artwork | controls) from the expanded width, or when the window is shorter than 480 dp. One pane otherwise, where the artwork shrinks to fit (`weight(fill = false)` with `aspectRatio(matchHeightConstraintsFirst = true)`), so the controls always fit.
  - The player keeps clear of a side camera cutout.
  - Margins come from the shared screen margin (it was 20 dp, out of line with the rest of the app); the 28 dp gap is now 24 dp (Material's spacing scale).
- **Logo:** 32 dp (was 34, off the scale).
- **Not done:** two panes for album, artist and playlist pages on wide windows (header beside the list). The queue stays a 640 dp sheet, which is Material's sheet width.

Spacing set by parents (2026-11-30, from Material's spacing guidance: "define padding and gaps on the parent container"; measured on the phone afterwards):
- **Shared values in `Spacing.kt`:**
  - `SectionGap` 16 dp between the blocks of a page.
  - `TitleGap` 8 dp from a section title to its content.
  - `PageTopPadding` 8 dp below the status bar or top bar.
  - `PageBottomPadding` 16 dp above the mini player.
- **No padding of their own:** the Naad heading and `SectionTitle` set only a horizontal margin. Before, the visible gaps were sums of child paddings (12, 24 and 8 dp on Home).
- **`CarouselSection`** (title, `TitleGap`, a row of cards) is shared by Home, Search's browse rows and the artist page's albums.
- **Cards always reserve the subtitle line,** so every card, and every row of cards, is the same height. Before, a row was as tall as its tallest visible card and could change height while scrolling sideways.
- **Detail pages:**
  - The header and the Play / Shuffle buttons use the screen margin (the header was 24 dp).
  - The back arrow's glyph sits on the margin.
  - The buttons' vertical padding is 4 dp, because Material buttons keep 4 dp of touch area, so they are a visible 16 dp from the header and from the first row.
- **Song rows** are at least 64 dp, so album rows (a track number instead of artwork) match every other list.
- **Every list ends 16 dp above the mini player:** album, playlist, artist, Liked, search results. The artist page's spacer box is gone.
- **Left as is:** Media3's `MiniController` insets its artwork 8 dp, not 16 dp; it has no padding parameter, and changing it would mean our own mini player.

One container grey (2026-11-30): the search bar's grey, #212121, is now the colour of every container role below the highest:
- `surfaceContainerLow`: the song menu sheet (was #1A1A1A).
- `surfaceContainer`: the bottom bar and the mini player (was #1D1D1D).
- `surfaceContainerHigh`: the search bar and the queue sheet (already #212121).

Set in the theme, not per component, so anything using those roles follows. `surfaceContainerHighest` stays #2B2B2B for the playing song's row, which sits on the queue sheet. Checked on the phone by sampling each element's pixels. The search result pills and the Shuffle button joined them by switching to Material's elevated variants, `ElevatedFilterChip` and `ElevatedButton`, whose default container is `surfaceContainerLow`. That replaced the outlined `FilterChip` and the tonal `FilledTonalButton` (#4A4A4A), with no colours set by hand. The selected pill uses the theme's primary role, white with dark text, through `elevatedFilterChipColors(selectedContainerColor = primary, selectedLabelColor = onPrimary)`. That matches the app's other selected states and main action, and YouTube Music's selected chip. Material's tonal grey (#4A4A4A) was too close to the unselected #212121.

For reference, YouTube Music's own greys measured on the emulator and in the research screenshots are close but not identical: the search input and pills #1A1A1A, the bottom bar #1D1D1D, the mini player #232323 (or tinted by the artwork). Naad first used one value, #212121, for all of them, then switched to YouTube Music's search input and chip value, #1A1A1A (`Grey1A`), for every container role below the highest.

Mini player and sheets like YouTube Music (2026-11-30):
- **Mini player:** built from official parts instead of Media3's `MiniController`, which has no setting for its progress bar or its 8 dp inner edges. The user chose this knowing it is code to maintain. The parts:
  - a Material `Surface` in the container grey;
  - Media3's `rememberCurrentMediaItemState` (title, artist, artwork URI, shown with the app's Coil `Artwork`);
  - Media3's previous / play-pause / next buttons;
  - Media3's `ProgressIndicator` state feeding Material's `LinearProgressIndicator`.

  The progress line is YouTube Music's, measured from it: 1 dp on the bottom edge between the 16 dp margins, white played and white at 20% unplayed, square ends, with Material's gap and end dot turned off. The artwork and text start at the screen margin. The Media3 `DataSourceBitmapLoader` in `AppContainer`, used only by `MiniController`, is gone.
- **Sheets:** YouTube Music's song menu is #1D1D1D with #343434 dividers and tiles, and its queue is tinted by the artwork (#1A1833 for a purple cover). Naad keeps the one container grey, #1A1A1A, for both sheets and no artwork tint, as for the player. The divider is already #343434 (`outlineVariant`), and the text and icons match (onSurface white, onSurfaceVariant grey).
- **Scrim:** the dimming behind the song menu and the queue now matches YouTube Music's (`sheetScrim`, the scrim colour at 45%, not Material's 32%). Measured: the #1A1A1A search bar shows as #0E0E0E behind the sheet in both apps.

Rows and tabs like YouTube Music (2026-11-30):
- **No heart on any song row** (album, playlist, artist, Liked, search). Liking is in the row's ⋮ sheet and in the full player, so `TrackRow`'s `showLike` and `LikeButton.kt` are gone. The Liked page's empty message points to the ⋮ menu and the player.
- **The selected tab has no highlight pill:** its icon turns filled, and its icon and label turn white while the others stay grey. This uses Material's own item colours with the indicator made transparent (`ShortNavigationBarItemDefaults.colors` / `WideNavigationRailItemDefaults.colors(selectedIndicatorColor = Color.Transparent)`), on the bar and the rail.

Play and Shuffle with icons (2026-11-30): both buttons on album, playlist, artist and Liked pages have a leading icon and keep their label. The icons are the Rounded `play_arrow` (filled) and `shuffle` (`ic_play_arrow`, `ic_shuffle`). Material's button-with-icon values are used: `ButtonDefaults.IconSize`, `IconSpacing` and `ButtonWithIconContentPadding`. YouTube Music's icon-only round buttons belong to a different header layout, so they were not copied.

No duration on song rows (2026-11-30): song rows end with only the ⋮ button in every list (playlist, search results, album, artist, Liked), as in YouTube Music. The length still shows in the full player. `formatDuration` and its test are gone, since nothing else used them.

Mini player gestures like YouTube Music (2026-11-30). First observed on YouTube Music in the emulator: its artwork and title area is a pager (`mini_player_view_pager_container`). That corrects the earlier note saying swipes did nothing. What it does:
- Swipe left: next song. Swipe right: previous song.
- The content follows the finger, and letting go before halfway snaps back.
- Swiping right on the first song does nothing, and the song is not restarted.
- Landing on a song plays it, even when paused.
- Swipes on the buttons do nothing.
- Swipe up or tap opens the player. Swipe down does nothing.

Naad now does the same:
- Only Media3's play / pause button; previous and next are in the full player, the notification and the lock screen.
- Compose's `HorizontalPager` holds one page (artwork, title, artist) per song in playback order. `PlayerState.playOrder` comes from Media3's timeline (`getFirstWindowIndex` / `getNextWindowIndex` with the shuffle flag) and is rebuilt on timeline or shuffle changes.
- A settled swipe calls `skipTo` (seek and play). A song change made elsewhere scrolls the pager to it.
- Swipe up uses Compose's `draggable`: past 24 dp, or a fling over 1000 px/s, opens the player sheet.

Checked on the emulator: left, right, the first-song edge, a partial drag snapping back, a swipe while paused starting playback, swipe up, tap, swipe down, and the pager following a Next pressed in the full player. With shuffle on, a left swipe lands on the same song the full player's Next picks.

Song options sheet and still artist lines (2026-11-30), from YouTube Music observed in the emulator:
- **Artist lines:** YouTube Music scrolls long titles but keeps the artist line still and cut off, in the mini player and the full player. Naad's mini player artist line no longer scrolls (`TextOverflow.Ellipsis`); titles still do.
- **Full player:** the like heart in the top bar is now a ⋮ that opens the song's options.
- **`TrackOptionsSheet`** is shared by the row ⋮ and the player ⋮, laid out as YouTube Music's song menu. It is a Material `ModalBottomSheet` (no drag handle, a close button, dimmed scrim) with:
  - a `ListItem` header: the title in bold on up to two lines, then all artists and the length ("Artist, Artist • 3:20", wrapping);
  - a heart `IconToggleButton` and a close `IconButton`;
  - a divider, then Play next and Add to queue.

  Like lives in the header, so the "Add to liked songs" row is gone. The like toggle keeps the sheet open; the actions close it first.
- **`formatDuration`** is back for the length.

Rounded player controls, really (2026-11-30): the Rounded `media3_icon_*` overrides in `res/drawable` only reached three icons (the highlighted shuffle and repeat). `media3-session` also ships play, pause, next, previous, repeat (all, one, off) and shuffle (on, off) in `drawable-anydpi`, and Android picks the more specific folder, so those stayed sharp. Those nine Rounded copies now live in `res/drawable-anydpi`, the same folder, where the app's resource wins. The notification's buttons use them too. Checked on screen: the transport buttons are rounded.

The player's collapse chevron uses Material's large icon size (`IconButtonDefaults.largeIconSize`, 32 dp) in its 48 dp button. At 24 dp its glyph was about 11 x 6.5 dp; YouTube Music's is about 14 x 8.5 dp, and it is now 14.5 x 8.4 dp.

Queue like YouTube Music (2026-11-30). First observed on YouTube Music in the emulator:
- A song is removed by swiping it left or right. The row follows the finger and uncovers a darker strip with a white trash icon on the uncovered side; there is no Undo.
- The playing song can't be swiped.
- The queue opens half-way below the player and drags up to full height.
- Rows wrap the title to two lines with "artist • length".

Naad now:
- **Swipe to remove:** Material's `SwipeToDismissBox` in both directions. The background is `surfaceContainerLowest` with the Rounded `delete` icon at the uncovered edge, and the ✕ button is gone. Swiping is off for the playing row, and tapping the playing row does nothing (a swipe on it would otherwise count as a tap and restart it). Rows not being swiped take the sheet colour, so the strip stays hidden until uncovered.
- **Undo kept:** the "Removed … Undo" message stays, against YouTube Music, because swipes are easy to trigger by accident.
- **Swipe state is a plain `remember(item.key)`,** not the saved `rememberSwipeToDismissBoxState`: the list keeps saved state by song key, so a song put back by Undo came back swiped away and was removed again at once.
- **Rows** are a fixed 72 dp (drag-to-reorder counts rows by height), with titles up to two lines and "artists • length".
- **The sheet** allows its half-expanded state (`skipPartiallyExpanded = false`), so it opens half-way and drags up to full height. Half-open, the sheet's bottom, and the Undo message aligned to it, was below the screen; the message is now lifted by however much of the sheet's box is below the window's edge (`onGloballyPositioned` and `LocalWindowInfo`).
- **Not copied:** the compact player bar YouTube Music shows above an expanded queue (would need `BottomSheetScaffold`), the mood pills, save to playlist, and the artwork tint.

Checked on the emulator: the half-open view, a partial drag snapping back, left and right swipes each showing the trash on the correct side, Undo on screen half-open and restoring the song, the playing row staying and keeping its position, reorder by handle, and expanding to full height.

Swipe the player's artwork (2026-11-30). Observed on YouTube Music: swiping the full player's artwork left or right goes to the next or previous song. The cover follows the finger with the next one peeking in, a partial drag snaps back, a swipe while paused plays, and the title does not swipe.

Naad now does the same. The mini player's pager logic moved into a shared `QueuePager`: `HorizontalPager` over `PlayerState.playOrder`, a settled page calls `skipTo`, song changes elsewhere scroll it, one page per fling. Both the mini player and the full player's artwork use it, the artwork pages 16 dp apart, in the one-pane and the two-pane layout. The sheet's drag-down still closes the player, because the pager only takes horizontal drags.

Checked on the emulator: left, right, a partial drag, the title not swiping, drag down closing, and the mini player following.

Two fixes found on the phone (2026-11-30):
- **Song jitter:** the mini player and the full player each have a `QueuePager`, and both are composed at once. A follow animation cut short by another song change left a pager resting on an in-between song, whose settle then changed the song again. The two pagers kept correcting each other, and one swipe skipped three songs. Now only a page the user dragged to (`interactionSource.collectIsDraggedAsState`) changes the song, and a pager doesn't follow the player while the user is dragging it. Checked on the emulator and the phone: three quick Next taps move exactly three songs and stay, three quick Previous taps come back, and quick swipes move one song each.
- **00:00 length after a restart:** the restored queue was set but not prepared, so Media3 didn't know the length (the slider at 0, "01:11 / 00:00"). The service now prepares it without playing (`playWhenReady = false`, `prepare()`, Media3's resumption pattern). This fetches the stream address and a small buffer at start. Checked on the phone: "01:26 / 03:00" after the update restarted the app.

Artwork swipe removed (2026-11-30): the user still saw jitter on the phone after the two-pager fix, so the full player's artwork is a single image again, as before the artwork swipe. The mini player keeps its swipe through `QueuePager`, the only pager now, with the drag-only rule. The restored queue is still prepared, so its length shows.

Swipe up to open the queue (2026-11-30). Observed on YouTube Music: a quick swipe up from the handle above its queue name opens the queue (half or full, by swipe length); swipes on the controls don't. Naad's player now has Material's `BottomSheetDefaults.DragHandle` (experimental, opted in like the sheets) above "Up next". A swipe up on that area opens the queue sheet (Compose `draggable`: 24 dp or a 1000 px/s fling), and so does a tap on the label. The queue opens half-way as before; a finger-following open would need `BottomSheetScaffold`. Checked on the emulator and the phone: a swipe up from the handle opens it, a swipe up on the controls doesn't, the tap works, and a drag down still closes the player.

Up next spacing (2026-11-30): `BottomSheetDefaults.DragHandle` builds in 22 dp of space above and below, meant for the top of a sheet and not adjustable, which left about 44 dp between the handle and the label. The handle is now drawn from the same Material tokens (32 x 4 dp, the extra-large shape, onSurfaceVariant) with 8 dp above it, so the gap is about 18 dp. The Up next area also keeps one section gap (16 dp) clear of the bottom edge. The experimental opt-in is gone with `DragHandle`.

Before calling it shippable:
1. ~~**Create your release key**~~ done 2026-11-30: `D:\projects\personal\naad-release.jks` (PKCS12, RSA 4096, alias `naad`, `CN=Naad`, valid 10,000 days), its random password only in the gitignored `keystore.properties`. Certificate SHA-256 `3a6e510fae1acbb2fe3ec54dc392683a6dcc61f204a67567c3e911ae544b1c8f`. `./gradlew assembleRelease` now gives a signed `app-release.apk` (v2 verifies), which installed and played on the emulator. **Back up both files together**; without them the installed app can't be updated (only uninstalled and reinstalled, losing liked songs). Original note: The build is already wired: `app/build.gradle.kts` signs the release build with the key described in a gitignored `keystore.properties` (copy `keystore.properties.example`, which also has the `keytool` command) and leaves it unsigned if that file is absent. Checked with a throwaway key: unsigned without the file, signed (v2 scheme verifies) with it. `*.jks`, `*.keystore` and `keystore.properties` are gitignored. Back the keystore up somewhere safe; losing it means the app can't be updated. The release APK tested earlier was signed with the debug key for local testing only.
2. Pick items from **Future** (queue editing and resume, lyrics, quality setting and autocomplete are the likeliest next).
