# Naad — Development Plan

A modern, high-performance music streaming app for Android built with official Google/AndroidX libraries and powered by JioSaavn as its primary audio and catalog source.

**Starting point:** Android Studio "Empty Activity" Compose template (`com.sahaj.naad`, AGP 9.4.1, Gradle 9.6.0, Kotlin 2.2.10, Compose BOM 2026.02.01, minSdk 24, targetSdk/compileSdk 37) running on `Medium_Phone_API_37.0`.

**[docs]** = checked against developer.android.com on 2026-11-28. Library versions live in `gradle/libs.versions.toml`; use stable releases only, and re-check versions (including the Compose BOM) when scaffolding.

**Smoke test** = a one-off manual check on 2026-11-28: `curl` against `https://www.saavn.com/api.php` with `ctx=android`, an honest `User-Agent`, 2 s between calls. A single small pass: it proves the calls marked "200 OK" in §4.4 worked that day, and says nothing about rate limits, region blocking or long-term stability. Facts from it are marked *(smoke test)*. Facts marked *(APK)* come from the archive's `research/API.md` (static analysis, never observed at runtime).

---

## 1. Principles

- **JioSaavn as Primary Source:** All music discovery, search, catalog metadata, and audio streams are powered by the JioSaavn API. `D:\projects\personal\jiosaavn-client-archive` is the reference for request parameters and response fields; the Kotlin implementation follows its own design (§4.4).
- **Official Libraries First:** Jetpack (AndroidX), Media3, Compose, Google Cast. External libraries are limited to justified exceptions: image loading (Coil), JSON serialization (`kotlinx.serialization`), and HTTP client (OkHttp).
- **Unified Playback Engine:** Media3 `MediaLibraryService` manages all playback. The UI communicates strictly through `MediaController`. Lockscreen, notification, Bluetooth, Android Auto, and Wear OS share the same engine.
- **No Caching (for now) & Lightweight Persistence:** Audio streams straight from the CDN with no disk cache; catalog data is not cached either. No database: liked songs, playlists, history, the play queue and settings live in DataStore (§2). Catalog screens (home, search, album, artist, playlist) load from the network each time, held in memory by their `ViewModel`.
- **Pluggable Architecture:** All music operations sit behind a `MusicSource` interface (§3). IDs are namespaced (`saavn:<id>`, `local:<id>`) so one queue can mix sources, and local device files (MediaStore) work without any network source.

---

## 2. Technical Stack

| Area | Choice | Notes |
|---|---|---|
| **Language & UI** | Kotlin 2.2.10, Jetpack Compose, Material 3 | Dynamic color, adaptive layouts, edge-to-edge support (targetSdk 37) |
| **Playback** | Media3 ExoPlayer, `MediaLibraryService`, `MediaSession` | `foregroundServiceType="mediaPlayback"`, Media3 + legacy `MediaBrowserService` actions, `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_MEDIA_PLAYBACK` **[docs]** |
| **Streaming** | Media3 `OkHttpDataSource.Factory` + `ResolvingDataSource.Factory` | No streaming cache for now: audio is fetched from the CDN on every play (ExoPlayer's in-memory buffer only). A `CacheDataSource` can be added later without changing other code |
| **Downloads** (Phase 5) | Media3 `DownloadService` | Explicit offline saves, not caching. Media3 stores downloads in a `SimpleCache` with `NoOpCacheEvictor`, so this is the one place that class appears. Needs `foregroundServiceType="dataSync"` and `FOREGROUND_SERVICE_DATA_SYNC` **[docs]** |
| **Resume & State** | `MediaSession.Callback.onPlaybackResumption` | Restores last queue and playback position from DataStore without network delay **[docs]** |
| **Cast & External** | Media3 `CastPlayer` wrapping ExoPlayer | Unified session supporting seamless Cast handover **[docs]** |
| **Navigation** | Navigation 3 (`navigation3-runtime/ui`) | Current Android recommendation for Compose apps **[docs]** |
| **Architecture** | UI (Compose + ViewModel + StateFlow) → Repositories → Data Sources | Google layered architecture; state collection via `collectAsStateWithLifecycle()` **[docs]** |
| **Dependency Injection** | Hilt (+ KSP) | `@HiltViewModel`. Before scaffolding, confirm the Hilt and KSP versions support AGP 9's built-in Kotlin **[docs]** |
| **Local Storage** | DataStore only (no Room) | Preferences DataStore for settings and source on/off flags. Typed DataStore with a `kotlinx.serialization` `Serializer` for: `LibraryState` (liked tracks, playlists, search history), `HistoryState` (recently played, capped at 500 entries) and `QueueState` (queue + position). Store track **snapshots** (id, title, artists, album, duration, artwork URL) so library screens work offline; never store stream URLs or signed links. DataStore rewrites the whole file on each change, so keep each file small (cap history) |
| **Lists & Work** | Paging 3, WorkManager | `PagingSource` per paged endpoint; background sync and maintenance |
| **Networking** | OkHttp | One shared `OkHttpClient` for API calls and audio (Media3 `media3-datasource-okhttp` / `OkHttpDataSource.Factory`), so both share one connection pool |
| **Serialization** | `kotlinx.serialization` (JSON) + its Gradle plugin | Strongly-typed DTOs with `ignoreUnknownKeys = true` and explicit nullability. Plugin `version.ref = "kotlin"` |
| **Cryptography** | Standard Java `javax.crypto.Cipher` (DES/ECB/PKCS5Padding) | Pure platform crypto (zero third-party dependencies) for decrypting media URLs |
| **Images** | Coil 3 (Compose) + `coil-network-okhttp` | `150x150` for lists, `500x500` for player and headers (`50x50` also available) |
| **Quality & Tests** | JUnit, Turbine, Compose UI tests, Macrobenchmark + Baseline Profiles | Contract tests with recorded fixtures. Baseline Profiles and Macrobenchmark need their own modules (`:baselineprofile`, `:benchmark`), added in Phase 5 |

---

## 3. Architecture

Single `:app` module with clean package separation (plus the test-only `:baselineprofile` / `:benchmark` modules in Phase 5):

```
com.sahaj.naad
├── model/                 Domain models: Track, Album, Artist, Playlist, Section, Lyrics, StreamQuality, RadioSeed
├── data/
│   ├── source/            MusicSource, StreamResolver, SourceResult, SourceError
│   │   ├── jiosaavn/      JioSaavn source (file layout in §4.4 Step 1)
│   │   └── local/         MediaStore local audio source
│   ├── store/             DataStore files + serializers (LibraryState, HistoryState, QueueState, Settings)
│   └── repo/              MusicRepository, LibraryRepository, SettingsRepository
├── playback/              PlaybackService (MediaLibraryService), QueueManager
├── ui/
│   ├── designsystem/      Theme, typography, shared components (MiniPlayer, TrackRow, Artwork)
│   └── feature/           Screens: home, search, album, artist, playlist, player, lyrics, library, settings
└── di/                    Hilt modules (NetworkModule, StorageModule, PlaybackModule)
```

### `MusicSource` Contract
```kotlin
sealed interface SourceError {
    data object Network : SourceError
    data class Http(val code: Int) : SourceError
    data class Api(val code: String?, val message: String?) : SourceError  // error in a 200 body
    data object BadPayload : SourceError
    data object Unavailable : SourceError                                  // refused / switched off
}

sealed interface SourceResult<out T> {
    data class Success<T>(val value: T) : SourceResult<T>
    data class Failure(val error: SourceError) : SourceResult<Nothing>
}

interface StreamResolver {
    /** Called at play time from Media3's ResolvingDataSource (§4.4 Step 7). */
    suspend fun resolve(trackId: String, quality: StreamQuality): SourceResult<Uri>
}

interface MusicSource {
    val id: String                                   // "saavn", "local" — prefix of every item id
    val streamResolver: StreamResolver
    suspend fun home(): SourceResult<List<Section>>
    suspend fun autocomplete(query: String): SourceResult<AutocompleteResult>
    fun search(query: String, type: SearchType): PagingSource<Int, SearchItem>
    suspend fun track(trackId: String): SourceResult<Track>
    suspend fun album(albumId: String): SourceResult<AlbumDetails>
    suspend fun artist(artistId: String): SourceResult<ArtistDetails>
    fun artistSongs(artistId: String): PagingSource<Int, Track>
    suspend fun playlist(playlistId: String): SourceResult<PlaylistDetails>
    suspend fun lyrics(trackId: String): SourceResult<Lyrics?>   // null = no lyrics, not an error
    suspend fun radio(seed: RadioSeed): SourceResult<List<Track>>
}
```
Each source hides its own paging rules (0- vs 1-based, fixed page sizes) inside its `PagingSource`s. A source that doesn't support a capability returns `Failure(Unavailable)`.

---

## 4. Primary Content Source: JioSaavn (`data/source/jiosaavn`)

The archive at `D:\projects\personal\jiosaavn-client-archive` is the reference for which calls exist and what they return. The Kotlin implementation is built step by step in §4.4.

### 4.1 Endpoints to Implement

Host: `https://www.saavn.com/api.php` (worked in the smoke test). `https://www.jiosaavn.com/api.php` is added as a fallback only after a recorded fixture shows it returns the same payloads. Exact parameters and verification status per call are in §4.4 Step 3.

| Capability | JioSaavn `__call` | Archive Example Reference | Description |
|---|---|---|---|
| **Autocomplete** | `autocomplete.get` | `01_autocomplete.js` | Fast global lookup across songs, albums, artists, playlists, top results |
| **Search** | `search.getResults`, `search.getMoreResults` | `02_search_songs.js` | Paginated song search; typed search for albums/artists/playlists |
| **Track Details** | `song.getDetails` | `03_song_details.js` | Track metadata, artwork resolutions, artists map |
| **Album Details** | `content.getAlbumDetails` | `04_album_details.js` | Full album tracklists, primary artists, release metadata |
| **Artist Details** | `artist.getArtistPageDetails`, `artist.getArtistMoreSong`, `artist.getArtistMoreAlbum`, `artist.getSimilarArtists` | `05_artist_details.js` | Artist biography, top tracks, 0-indexed discography, related artists |
| **Playlists** | `playlist.getDetails` | `06_playlist_details.js` | Editorial/public playlist contents |
| **Lyrics** | `lyrics.getLyrics` | `07_lyrics.js` | Lyrics text with copyright metadata (only when `has_lyrics` is true) |
| **Discovery / Home** | `app.getLaunchData`, `content.getCharts`, `content.getFeaturedPlaylists` | `08_content_discovery.js` | Homepage feed modules, top charts, curated editorial sections |
| **Token Resolver** | `content.decodeTokenAndFetchResults` | `09_token_resolver.js` | Resolves JioSaavn perma-urls and share links into entity objects |
| **Radio / Stations** | `webradio.getStation` (the call that returns the next station track is still unknown) | `12_channels_shows_radio.js` | Endless algorithmic radio generated from artist or track seeds |

Optional, add later if needed: `song.getAuxillarySongDetails`, `content.getAlbums`, `playlist.getSuggestedSongs` (all unverified).

### 4.2 Stream Resolution & Media Decryption

JioSaavn songs return an `encrypted_media_url` field. We resolve playable CDN URLs using standard Java crypto:
- **Cipher:** `DES/ECB/PKCS5Padding` via `javax.crypto.Cipher`.
- **Decryption Key:** `"38346591"` (constant).
- **Process:** Base64 decode string → decrypt with DES key → UTF-8 string output.
- **Bitrate Derivation:** The decrypted direct link (e.g. `..._96.mp4`) maps to all available qualities by replacing the suffix:
  - `_12.mp4` (12 kbps, Data Saver)
  - `_48.mp4` (48 kbps, Low)
  - `_96.mp4` (96 kbps, Normal)
  - `_160.mp4` (160 kbps, High)
  - `_320.mp4` (320 kbps, Very High / Extreme)
- **Audio Format:** Direct AAC in MP4 container (`audio/mp4`), played natively by Media3 ExoPlayer with byte-range seek support.

### 4.3 Network Transport & Resilience
- **Direct Connection:** Android calls `www.saavn.com` directly. No intermediate proxy is required.
- **Single host first:** no host rotation until `www.jiosaavn.com` is verified (§4.1). After that, fail over to it only on network errors or timeouts, never on API errors.
- **Standard Parameters:** Every request sends `__call`, `_format=json`, `_marker=0`, `ctx=android`, `api_version=4`. Do not use `ctx=web6dot0`: it returned empty bodies for lyrics *(smoke test)*.
- **Pacing:** at most 1 request/second; up to 2 retries on network errors/5xx (1 s, then 2 s); no retries on API errors; kill switch on 403/429 (§4.4 Step 2).
- **Response Handling:**
  - Single-pass HTML entity decoding (`&quot;` → `"`, `&amp;` → `&`, etc.) for titles and names.
  - JSON sanitizer that clips non-JSON prefixes if any HTML/debug text is prepended.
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
data/source/jiosaavn/
├── JioSaavnApi.kt            one suspend fun per __call (Step 3)
├── JioSaavnHttp.kt           request builder, pacing, retries, error detection (Step 2)
├── dto/                      @Serializable DTOs (Step 4)
├── JioSaavnMapper.kt         DTO → model.*, HTML entity decoding (Step 5)
├── JioSaavnPagingSources.kt  PagingSource per paged endpoint (Step 6)
├── JioSaavnStreamResolver.kt implements StreamResolver, per §4.2 (Step 7)
└── JioSaavnMusicSource.kt    implements MusicSource (Step 8)
```
Add a DataStore flag `jiosaavnEnabled` so the whole source can be switched off without a rebuild.
*Test:* project compiles with empty classes.

**Step 2 — HTTP layer (`JioSaavnHttp`)**
- Base URL `https://www.saavn.com/api.php` *(smoke test: works)*.
- Default query params on every call: `__call`, `_format=json`, `_marker=0`, `ctx=android`, `api_version=4`. Device/network fields (`cc`, `v`, `model`, `network_*`) are optional *(smoke test)*.
- Header: `User-Agent: Naad/<versionName>` (worked; no browser UA needed) *(smoke test)*.
- Method: GET worked for every endpoint tested *(smoke test)*; the APK sends `song.getDetails` as POST *(APK)*. Start with GET and switch per endpoint only if a call fails.
- Body sanitising: if decoding fails, strip anything before the first `{` or `[` and retry once.
- **Error detection — errors arrive as HTTP 200** *(smoke test)*. Parse to `JsonObject` first and fail if it contains `"status":"failure"` or an `error` object (e.g. `{"error":{"code":"INPUT_INVALID","msg":"..."}}`). Map to `SourceError` (§3).
- Pacing: max 1 request/second (a `Mutex` + last-call timestamp). Retry at most twice on network errors/5xx with backoff 1 s → 2 s; never retry `Api` errors.
- Kill switch: HTTP 403/429, or 3 consecutive unexpected `Api` errors → return `Unavailable` for the rest of the session; the UI hides JioSaavn content.

*Test:* unit tests with a fake HTTP response for success, `status: failure`, `error` object, prefixed JSON, 500 then 200 (retry), 429 (kill switch).

**Step 3 — Endpoints (`JioSaavnApi`)** — params from *(APK)*, status from *(smoke test)*:

| Function | `__call` | Params | Status |
|---|---|---|---|
| `autocomplete(q)` | `autocomplete.get` | `query` | 200 OK |
| `searchSongs(q, p, n)` | `search.getResults` | `q`, `p`, `n` | 200 OK |
| `searchMore(q, type, p, n)` | `search.getMoreResults` | `query`, `p`, `n`, `params` = JSON string e.g. `{"type":"albums"}` | unverified |
| `songDetails(ids)` | `song.getDetails` | `pids` (comma-separated) | 200 OK |
| `album(id)` | `content.getAlbumDetails` | `albumid` | 200 OK |
| `artist(id)` | `artist.getArtistPageDetails` | `artistId` | 200 OK |
| `artistSongs(id, page, category)` | `artist.getArtistMoreSong` | `artistId`, `page` (0-based), `category` (`latest`) | 200 OK |
| `artistAlbums(id, page, category)` | `artist.getArtistMoreAlbum` | `artistId`, `page` (0-based), `category` | unverified |
| `similarArtists(id)` | `artist.getSimilarArtists` | `artistId` | unverified |
| `playlist(id, p, n)` | `playlist.getDetails` | `listid`, `p`, `n` | unverified |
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
- Song DTO: `id`, `title`, `subtitle`, `type`, `image`, `perma_url`, `year`, `language`, `more_info { album, album_id, album_url, duration, label, has_lyrics, release_date, copyright_text, artistMap { primary_artists[], featured_artists[], artists[] { id, name, role, image } } }`. Stream-related fields: see §4.2.
- Response wrappers: search → `results[]`, `total`, `start`; album/playlist → `list[]` + header fields; artist → `topSongs[]`, `topAlbums[]`, `similarArtists[]`; artist more-songs → `topSongs { songs[], total, last_page }`; `song.getDetails` → either `songs[]` or an object keyed by id (handle both with a `JsonTransformingSerializer`).
- Lyrics DTO: `snippet`, `lyrics_copyright`, `lyrics_cdn_uri`, `subtitles_cdn_uri` *(smoke test)*.

*Test:* every fixture decodes without exceptions.

**Step 5 — Mapper (`JioSaavnMapper`)**
- Single-pass HTML entity decode on every display string (named, `&#123;`, `&#x1F;`); `&quot;` occurs in real titles *(smoke test)*.
- Image URLs: replace the `NNNxNNN` size token with `150x150` (lists) or `500x500` (player/headers).
- Prefix every id: `saavn:<id>`.
- Lyrics: fetch `lyrics_cdn_uri` **immediately** after the call (signed link, expires ~5 min) *(smoke test)*; never persist the link, only the text shown. `"Invalid CDN Signature"` = no lyrics → `Success(null)`. Show `lyrics_copyright`. `subtitles_cdn_uri` (`.lrc`, possibly timed) is unchecked; verify before promising synced lyrics.

*Test:* mapper unit tests for entities, coercion, image sizes, id prefixes.

**Step 6 — Paging (`JioSaavnPagingSources`)**
- `artist.getArtistMoreSong`: 0-based, fixed page size 10 (`n_song` is ignored); end of list = `last_page == true` or an empty page, not "fewer than requested" *(smoke test)*.
- `search.getResults`: assume 1-based (`p=1` returns `start: 1`); verify page 0 vs page 1 with fixtures before shipping.
- All other paged endpoints: unknown until a fixture exists. Each gets its own `PagingSource` that hides the indexing.

*Test:* `PagingSource` tests for first page, next key, end of list.

**Step 7 — Stream resolution (`JioSaavnStreamResolver`, implementation per §4.2)**
- Implements `StreamResolver` (§3).
- Called at **play time**, not when building the queue: the player's data source is wrapped in Media3 `ResolvingDataSource.Factory`, which resolves `saavn:` URIs through the resolver. Queue items stay valid even if CDN URLs expire.
*Test:* a queue item with a `saavn:` URI plays (Phase 2).

**Step 8 — Wire-up**
- `JioSaavnMusicSource : MusicSource` delegates to Steps 3–7 and returns `SourceResult`.
- Hilt `NetworkModule`: provides the shared `OkHttpClient`, the `Json` instance and `OkHttpDataSource.Factory`; binds `JioSaavnMusicSource` and `LocalMusicSource` into a `Set<MusicSource>` (multibinding).
- Repositories call the source directly; `ViewModel`s hold catalog results in memory (`StateFlow`). Only library, history and queue data are persisted (DataStore, §2).

**Step 9 — Tests**
- Fixtures live in `app/src/test/resources/jiosaavn/`. Before committing, strip signed `*_cdn_uri` links and replace lyrics text with a placeholder (copyrighted).
- Unit tests: error detection (200 + `status: failure`), entity decoding, string→number/bool coercion, both `song.getDetails` shapes, paging end-of-list, id prefixing.
- One live smoke test behind a Gradle property (`-PliveTests`), never run in CI.

**Done when:** search → album → tap song shows correct metadata from fixtures and live; lyrics show for a `has_lyrics` song and are hidden otherwise; turning `jiosaavnEnabled` off removes all JioSaavn content without errors.

---

## 5. Development Phases

```mermaid
flowchart TD
    P0["Phase 0: Foundation & Core Setup"] --> P1["Phase 1: JioSaavn Data Layer & Crypto Engine"]
    P1 --> P2["Phase 2: Playback Engine & Streaming Core"]
    P2 --> P3["Phase 3: Catalog Browsing & Search UI"]
    P3 --> P4["Phase 4: Full Player, Queue & Lyrics"]
    P4 --> P5["Phase 5: Library, Offline Downloads & Integrations"]
```

### Phase 0: Foundation & Core Setup (~1 week)
- [ ] `git init` and commit the template + this plan.
- [ ] Manifest permissions: `INTERNET`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `FOREGROUND_SERVICE_DATA_SYNC` (downloads), `POST_NOTIFICATIONS` (download notifications; runtime request on API 33+), `READ_MEDIA_AUDIO` (API 33+) and `READ_EXTERNAL_STORAGE` with `android:maxSdkVersion="32"`.
- [ ] Replace the template backup rules: back up only the DataStore files; exclude downloads (Phase 5) — or set `allowBackup="false"`.
- [ ] Add to `libs.versions.toml`:
  - Media3: `exoplayer`, `session`, `datasource-okhttp`, `cast` (Phase 5)
  - Hilt + KSP plugins, `hilt-navigation-compose` / Navigation 3 ViewModel add-on
  - `kotlinx-serialization-json` + `org.jetbrains.kotlin.plugin.serialization` (`version.ref = "kotlin"`)
  - OkHttp, Coil 3 (`coil-compose`, `coil-network-okhttp`)
  - Navigation 3 (`navigation3-runtime`, `navigation3-ui`)
  - DataStore (Preferences + typed `datastore`), Paging 3 (runtime, compose), WorkManager
  - Tests: Turbine, kotlinx-coroutines-test
- [ ] Establish package architecture (§3) and Hilt skeleton.
- [ ] Edge-to-edge Material 3 theme and Navigation 3 shell (Home / Search / Library tabs).
- [ ] **Verification:** App opens cleanly to scaffold tabs on `Medium_Phone_API_37.0`; `./gradlew check` passes.

### Phase 1: JioSaavn Data Layer & Crypto Engine (~1–2 weeks)
- [ ] Follow **§4.4 Integration Steps 1–9** in order (HTTP layer, endpoints, DTOs, mapper with HTML entity decoding and image sizes, paging, wire-up, tests).
- [ ] Implement `JioSaavnDesCipher` using standard `javax.crypto.Cipher` (`DES/ECB/PKCS5Padding`, key `"38346591"`).
- [ ] Build stream URL quality generator (12k to 320k).
- [ ] **Verification:** Unit tests verifying decryption against test vectors from `10_media_decryption.js`; fixture-based tests for every endpoint pass in `./gradlew check`; the gated live smoke test (`-PliveTests`) fetches search and metadata successfully.

### Phase 2: Playback Engine & Streaming Core (~2 weeks)
- [ ] Implement `LocalMusicSource` (MediaStore) first, so playback can be built and tested without the network.
- [ ] Implement `PlaybackService` (`MediaLibraryService`) and `MediaSession`.
- [ ] Configure ExoPlayer with `OkHttpDataSource.Factory` → `ResolvingDataSource.Factory` (§4.4 Step 7). No cache layer.
- [ ] Notification controls, lockscreen artwork, Bluetooth media buttons, audio focus.
- [ ] `QueueManager` with persistent playback resumption via `QueueState` in DataStore (`onPlaybackResumption`); save on queue change and every ~10 s of playback, not on every position tick.
- [ ] Compose `MiniPlayer` docked above bottom navigation with play/pause, track info, and scrub preview.
- [ ] **Verification:** A local file and a 320kbps JioSaavn stream both play; audio survives backgrounding and screen lock; after a network drop, buffered audio continues and playback resumes after reconnect.

### Phase 3: Catalog Browsing & Search UI (~2 weeks)
- [ ] **Home Feed Screen:** Dynamic sections parsed from `app.getLaunchData` and `content.getCharts` (Trending, Top Playlists, New Releases, Charts).
- [ ] **Search Screen:** Debounced autocomplete suggestions, instant search with Paging 3, filtering by songs/albums/artists/playlists.
- [ ] **Detail Screens:**
  - `AlbumScreen`: Header artwork, tracklist, release info, quick play/shuffle buttons.
  - `ArtistScreen`: Top songs, full discography (paged via `artistSongs`), similar artists.
  - `PlaylistScreen`: Curated playlist tracks, description, song count.
- [ ] **Verification:** User can search, browse albums/artists, and tap any song to start playback.

### Phase 4: Full Player, Queue & Lyrics (~1–2 weeks)
- [ ] **Full Player Screen:** Expandable from MiniPlayer; large artwork, progress bar with scrubbing, quality indicator (320k/160k).
- [ ] **Queue Management:** Up-next queue with drag-and-drop reordering, swipe-to-dismiss, shuffle, and repeat modes.
- [ ] **Audio Quality Selector:** Default streaming bitrate (320kbps, 160kbps, 96kbps) for Wi-Fi vs mobile data, stored in DataStore.
- [ ] **Lyrics Display:** Static lyrics from `lyrics.getLyrics` with copyright attribution; synced lyrics only if `subtitles_cdn_uri` proves to be timed (§4.4 Step 5).
- [ ] **Verification:** Seamless transition between mini and full player; queue mutations update playback immediately.

### Phase 5: Library, Offline Downloads & Integrations (~2 weeks; Cast, Auto and widget are stretch goals)
- [ ] **User Library:** Liked songs, saved albums/playlists, and playback history in DataStore (`LibraryState`, `HistoryState`).
- [ ] **Offline Downloads:** Media3 `DownloadService` (download store: `SimpleCache` + `NoOpCacheEvictor`) for true offline playback.
- [ ] **System Integrations:**
  - Google Cast via Media3 `CastPlayer` (needs a Cast `OptionsProvider`).
  - Android Auto browse tree (needs `automotive_app_desc` meta-data).
  - Glance homescreen widget.
- [ ] **Polish & Optimization:** `:baselineprofile` + `:benchmark` modules (cold startup < 1 s), gapless playback, R8 optimization.
- [ ] **Verification:** Full offline playback in airplane mode; Google Cast connection works cleanly.

---

## 6. Quality Gates & Testing Strategy

- **Unit Tests:** `JioSaavnDesCipherTest` (validates against known encryption vectors), HTTP error detection, DTO deserialization, mapper, paging, queue logic, repository flows with Turbine.
- **Contract Tests:** Recorded JSON fixtures for every JioSaavn endpoint (§4.4 Step 9), scrubbed of signed links and lyrics text.
- **Live Tests:** Only behind `-PliveTests`; never part of CI or `./gradlew check`.
- **Playback Tests:** Robolectric / instrumented tests ensuring `MediaController` correctly drives `PlaybackService`.
- **Lint & CI:** Clean `./gradlew lint` and `./gradlew check` required before completing each phase.

---

## 7. Risks & Mitigations

| Risk | Mitigation |
|---|---|
| **API parameter or endpoint changes** | All networking isolated in `data/source/jiosaavn`; fixture tests catch schema changes; `jiosaavnEnabled` flag and kill switch let the app keep working (local files) if the API breaks. |
| **Rate limiting / blocking (403, 429)** | 1 request/second pacing, limited backoff retries, debounced search, kill switch for the session (§4.3). |
| **Unofficial API / terms of service** | The API is private and undocumented; it can change, be blocked by region or IP, or be withdrawn at any time. Keep the app fully usable with `LocalMusicSource` alone. |
| **Expiring URLs** | Stream URLs resolved at play time (§4.4 Step 7); signed lyrics links fetched immediately and never stored (§4.4 Step 5). |
| **Network loss during streaming** | Only ExoPlayer's in-memory buffer (tens of seconds) keeps playing; replaying a song re-downloads it. Playback resumes after reconnect. Add a `CacheDataSource` later if data use or gaps become a problem. |
| **Memory pressure from bitmaps** | `150x150` for lists, `500x500` only for the full player. Coil's built-in memory/disk image cache is left at its defaults (turning it off would re-download artwork on every scroll). |
| **Background service termination** | Follow Media3 foreground service guidelines and notification requirements to survive aggressive OEM battery managers. |

---

## 8. Immediate Next Steps

1. `git init` and commit.
2. Phase 0: permissions, backup rules, dependencies in `gradle/libs.versions.toml`, Hilt and Navigation 3 shell.
3. Phase 1: start §4.4 Step 1 (package skeleton) and Step 2 (HTTP layer), then record fixtures for the "200 OK" endpoints.
