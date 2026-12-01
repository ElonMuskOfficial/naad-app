# Naad

A simple, fast music streaming app for Android. It uses JioSaavn as its only catalog and audio source and is built on official Google/AndroidX libraries: Jetpack Compose, Material 3, Media3 and Navigation 3.

## Features

- **Home feed:** JioSaavn's homepage sections (charts, trending, new releases, top playlists).
- **Search:** songs, albums, artists and playlists, with autocomplete suggestions.
- **Album, artist and playlist pages:** artwork, tracklists, Play and Shuffle.
- **Streaming playback:** background audio, a media notification, lock screen and Bluetooth controls, and audio focus handling. Streams play at up to 320 kbps, with a fallback to lower qualities.
- **Player:** a mini player plus a full player with seek, like, shuffle and repeat.
- **Queue:** tapping a song plays the rest of its album or list. Up next can be reordered, and the queue and position are restored after a restart.
- **Liked songs:** like and unlike from any list or the player. Liked songs are stored on the device and open offline.
- **Go to artist / Go to album** from a track's options sheet.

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
├── data/           JioSaavn client (HTTP, DTOs, mapper, stream decryption), Liked songs and queue stores
├── playback/       PlaybackService (Media3 MediaSessionService), queue building, stream resolution
├── ui/             Compose screens (home, search, album, artist, playlist, player, liked), design system, theme
├── AppContainer.kt Manual dependency injection
└── NaadApplication.kt
```

Screens call `JioSaavnClient` directly from their ViewModels. Nothing is cached on disk except the Liked songs list and the playback queue (both in DataStore). Audio streams straight from the CDN.

[PLAN.md](PLAN.md) holds the full design: architecture, API notes, phases and design decisions.

## Disclaimer

Naad uses JioSaavn's unofficial, undocumented API. It isn't affiliated with or endorsed by JioSaavn, and the API may change or stop working at any time. All music and metadata belong to their respective owners.
