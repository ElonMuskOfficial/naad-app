# Naad

A simple, fast music streaming app for Android. It uses JioSaavn as its only catalog and audio source and is built on official Google/AndroidX libraries: Jetpack Compose, Material 3 Expressive, Media3, Navigation 3 and Room.

## Features

- **Home feed:** every section of JioSaavn's homepage, with its titles and order (trending, charts, new releases, editorial picks, radio stations, artist stations, genres and moods, and more).
- **Radio stations:** tap a station on Home to start it; autoplay keeps it going.
- **Music languages:** pick one or more of JioSaavn's languages (Hindi, Punjabi, Tamil, English, …) in Settings; the feed, charts, new releases and radio follow.
- **Search:** songs, albums, artists, playlists and podcasts, with results as you type and filters for each type. With nothing typed it shows your recent searches, JioSaavn's trending searches and Browse (moods, genres, decades).
- **See all:** rows that JioSaavn offers a full list for (trending, charts, new releases, editorial picks, radio stations) open it in a grid.
- **Album, artist and playlist pages:** artwork, tracklists, Play and Shuffle, plus JioSaavn's rows below them (similar albums, related playlists, an artist's singles, latest releases and playlists). An artist's "See all" lists every song, loading 50 at a time as you scroll.
- **Streaming playback:** background audio, a media notification, lock screen and Bluetooth controls, and audio focus handling. Streams play at up to 320 kbps, with a fallback to lower qualities.
- **Podcasts:** JioSaavn's podcast rows, show pages with seasons and episodes, and Follow.
- **Settings** (the gear on Home): music languages, autoplay, explicit content, and the audio quality on Wi-Fi and on mobile data (320, 160, 96 or 48 kbps).
- **Player:** a mini player plus a full player with seek, like, shuffle, repeat and a sleep timer. On tablets and unfolded foldables Now Playing sits beside the content.
- **Recommended:** the full player shows what JioSaavn relates to the playing song (You Might Like, top songs by the same artists, trending now).
- **Lyrics:** time-synced lyrics in the full player follow the song, and tapping a line jumps there; plain lyrics where JioSaavn has no timing.
- **Queue:** tapping a song plays the rest of its album or list; a song tapped in search plays on its own. Any song can be moved to play next or removed, and the queue, position, shuffle and repeat are restored after a restart.
- **Autoplay:** when the queue is about to end, a JioSaavn radio station made from your queue adds similar songs, and keeps adding as they run out (not with repeat on). The queue lists them under "Autoplay", with a switch to turn it off. Liking an autoplay song, or removing one, tells the radio, so it picks more or fewer like it.
- **Song Radio** from any song's options: the song plays, followed by similar songs.
- **My Library:** liked songs, your own playlists, saved albums and playlists, followed artists and podcasts, and Recently Played. All of it is stored on the device only; there is no account.
- **Song Details:** explicit songs carry an "E" badge, and the player's ⋮ shows a song's credits, label, release date and play count.
- **Artists / Album** from a song's options open their pages.

## Requirements

- Android Studio with Android SDK Platform 37.1 (AGP downloads it automatically)
- JDK 17 or newer
- A device or emulator running Android 7.0 (API 24) or newer

## Build and run

```bash
./gradlew assembleDebug        # app/build/outputs/apk/debug/Naad-v<version>-debug.apk
./gradlew installDebug         # install on a connected device or emulator
```

Or open the project in Android Studio and run the `app` configuration.

### Release builds

Release signing reads a gitignored `keystore.properties`. Copy `keystore.properties.example` to `keystore.properties`, then create a key as described in that file. Without it, `./gradlew assembleRelease` still builds, but the APK is unsigned.

Never commit `keystore.properties` or the keystore, and keep a backup of the key: an app signed with a lost key can't be updated.

## Tests

```bash
./gradlew test                 # unit tests against recorded JioSaavn fixtures
./gradlew connectedCheck       # instrumented tests (needs a device or emulator)
./gradlew lint
```

The fixtures in `app/src/test/resources/jiosaavn/` are recorded API responses, with signed links removed. A live check against the real API is opt-in:

```bash
NAAD_LIVE=1 ./gradlew test --tests '*JioSaavnLiveCheck*'
```

## Project structure

A single `:app` module:

```
com.naad.music
├── model/          Domain models: Track, Album, Artist, Playlist, Section, SearchPage
├── data/           JioSaavn client (HTTP, DTOs, mapper, stream decryption), the library database (Room), settings and queue stores
├── playback/       PlaybackService (Media3 MediaSessionService), queue building, stream resolution
├── ui/             Compose screens (home, search, podcasts, library, album, artist, playlist, player, settings), design system, theme
├── AppContainer.kt Manual dependency injection
└── NaadApplication.kt
```

Screens call `JioSaavnClient` directly from their ViewModels. The library is a Room database on the device; settings and the playback queue are in DataStore. Audio streams straight from the CDN.

## Disclaimer

Naad uses JioSaavn's unofficial, undocumented API. It isn't affiliated with or endorsed by JioSaavn, and the API may change or stop working at any time. All music and metadata belong to their respective owners.
