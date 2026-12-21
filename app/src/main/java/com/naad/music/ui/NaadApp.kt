package com.naad.music.ui

import androidx.annotation.DrawableRes
import com.naad.music.ui.designsystem.hasNowPlayingPane
import com.naad.music.ui.feature.player.NowPlayingPane
import com.naad.music.ui.feature.player.PlayerPage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.ui.unit.sp
import androidx.compose.material3.LocalTextStyle
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteItem
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.window.core.layout.WindowSizeClass
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.naad.music.AppContainer
import com.naad.music.R
import com.naad.music.ui.common.LocalSnackbars
import com.naad.music.data.SourceResult
import com.naad.music.ui.common.LocalTrackNavigation
import com.naad.music.ui.common.TrackNavigation
import com.naad.music.ui.common.Snackbars
import com.naad.music.ui.designsystem.LocalNowPlaying
import com.naad.music.ui.designsystem.NowPlaying
import com.naad.music.ui.designsystem.LocalScreenMargin
import com.naad.music.ui.designsystem.MiniPlayer
import com.naad.music.ui.designsystem.screenMarginFor
import com.naad.music.ui.feature.album.AlbumScreen
import com.naad.music.ui.feature.artist.ArtistScreen
import com.naad.music.ui.feature.artist.ArtistSongsScreen
import com.naad.music.ui.feature.browse.BrowseScreen
import com.naad.music.ui.feature.browse.ChannelScreen
import com.naad.music.ui.feature.languages.FirstLaunchLanguagesScreen
import com.naad.music.ui.feature.languages.LanguagesScreen
import com.naad.music.ui.feature.settings.SettingsScreen
import com.naad.music.ui.feature.settings.StreamingQualityScreen
import com.naad.music.ui.feature.seeall.SeeAllScreen
import com.naad.music.model.MoreLink
import com.naad.music.ui.feature.home.HomeScreen
import com.naad.music.ui.feature.liked.LikedScreen
import com.naad.music.ui.feature.library.LibraryScreen
import com.naad.music.ui.feature.library.RecentlyPlayedScreen
import com.naad.music.ui.feature.library.UserPlaylistScreen
import com.naad.music.ui.feature.player.FullPlayerScreen
import com.naad.music.ui.feature.playlist.PlaylistScreen
import com.naad.music.ui.feature.podcasts.PodcastSeeAllScreen
import com.naad.music.ui.feature.podcasts.PodcastsScreen
import com.naad.music.ui.feature.podcasts.ShowScreen
import com.naad.music.model.Section
import com.naad.music.ui.feature.search.SearchScreen
import kotlinx.serialization.Serializable
import kotlinx.coroutines.launch

@Serializable
data object HomeKey : NavKey

@Serializable
data object SearchKey : NavKey

@Serializable
data object PodcastsKey : NavKey

@Serializable
data object LibraryKey : NavKey

/** My Library's song pages. */
@Serializable
data object LikedSongsKey : NavKey

@Serializable
data object RecentlyPlayedKey : NavKey

/** One of the user's own playlists, by its id in the library database. */
@Serializable
data class UserPlaylistKey(val id: Long) : NavKey

/** Detail screens. The ids are the prefixed `saavn:<id>` form used everywhere in the app. */
@Serializable
data class AlbumKey(val id: String) : NavKey

@Serializable
data class ArtistKey(val id: String) : NavKey

@Serializable
data class PlaylistKey(val id: String) : NavKey

/** A row's full list: its title and the `view_more` call it comes from. */
@Serializable
data class SeeAllKey(val title: String, val call: String, val pageParam: String, val sizeParam: String) : NavKey

/** Settings: languages, autoplay, audio quality. */
@Serializable
data object SettingsKey : NavKey

/** Music languages. */
@Serializable
data object LanguagesKey : NavKey

/** Settings' Streaming Quality page. */
@Serializable
data object StreamingQualityKey : NavKey

/** A podcast's page (the Show page). Pushed on the current tab, so Podcasts stays selected while browsing shows. */
@Serializable
data class ShowKey(val id: String) : NavKey

/**
 * A Podcasts row's full list: its title, and what `podcastMore` needs (the row's `source` key and its `view_more`).
 */
@Serializable
data class PodcastSeeAllKey(
    val title: String,
    val source: String,
    val call: String,
    val pageParam: String,
    val sizeParam: String,
) : NavKey

/** Browse: JioSaavn's channels (moods, genres, decades). */
@Serializable
data object BrowseKey : NavKey

/** One Browse channel's page, by its prefixed id. */
@Serializable
data class ChannelKey(val id: String) : NavKey

/** An artist's full song list; the name is carried so the page can title itself before anything loads. */
@Serializable
data class ArtistSongsKey(val id: String, val name: String) : NavKey

/** The selected tab is the one with a *filled* icon; the others are outlines. */
private data class TopLevelTab(
    val key: NavKey,
    val label: String,
    @DrawableRes val icon: Int,
    @DrawableRes val selectedIcon: Int,
)

// JioSaavn's own tab names.
private val tabs = listOf(
    TopLevelTab(HomeKey, "Home", R.drawable.ic_home, R.drawable.ic_home_filled),
    TopLevelTab(SearchKey, "Search", R.drawable.ic_search, R.drawable.ic_search),
    TopLevelTab(PodcastsKey, "Podcasts", R.drawable.ic_podcasts, R.drawable.ic_podcasts),
    TopLevelTab(LibraryKey, "My Library", R.drawable.ic_library_music, R.drawable.ic_library_music_filled),
)

/**
 * App shell: bottom tabs plus a Navigation 3 back stack.
 * Selecting a tab resets the stack to that tab (or pops back to its root if it's already selected);
 * album, artist and playlist screens push on top of it. The full player and the queue are Material modal bottom
 * sheets, which bring their own drag handle, drag-to-close and back handling.
 */
@Composable
fun NaadApp(container: AppContainer) {
    // On a first launch (no languages chosen yet) the language picker comes before anything else.
    val languagesChosen by container.languages.chosen.collectAsStateWithLifecycle()
    when (languagesChosen) {
        null -> Unit // the choice is still being read (a few milliseconds)
        false -> FirstLaunchLanguagesScreen(container)
        true -> AppShell(container)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppShell(container: AppContainer) {
    val backStack = rememberNavBackStack(HomeKey)
    val playerState by container.playerConnection.state.collectAsStateWithLifecycle()
    val connectedPlayer by container.playerConnection.player.collectAsStateWithLifecycle()
    val currentTopLevel = backStack.firstOrNull() ?: HomeKey
    var playerExpanded by rememberSaveable { mutableStateOf(false) }
    // The page or tab the full player opens on (from the tablet pane's Lyrics / Queue / Recommended); null = the player.
    var playerPage by rememberSaveable { mutableStateOf<PlayerPage?>(null) }
    // Starting something opens the full player, except where the Now Playing pane already shows it.
    val paneAvailable by rememberUpdatedState(hasNowPlayingPane())
    fun showPlayback() {
        if (!paneAvailable) {
            playerPage = null
            playerExpanded = true
        }
    }
    val snackbarHost = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val snackbars = remember(snackbarHost, scope) { Snackbars(snackbarHost, scope) }
    val destinations = remember(backStack) {
        Destinations(
            openAlbum = { backStack.add(AlbumKey(it)) },
            openArtist = { backStack.add(ArtistKey(it)) },
            openPlaylist = { backStack.add(PlaylistKey(it)) },
            openArtistSongs = { id, name -> backStack.add(ArtistSongsKey(id, name)) },
            openLanguages = { backStack.add(LanguagesKey) },
            openSettings = { backStack.add(SettingsKey) },
            openStreamingQuality = { backStack.add(StreamingQualityKey) },
            openSeeAll = { title, more -> backStack.add(SeeAllKey(title, more.call, more.pageParam, more.sizeParam)) },
            back = { backStack.removeLastOrNull() },
            openPlayer = ::showPlayback,
            goHome = {
                backStack.clear()
                backStack.add(HomeKey)
            },
            openShow = { backStack.add(ShowKey(it)) },
            openPodcastSeeAll = { row ->
                val more = row.more
                val source = row.key
                if (more != null && source != null) {
                    backStack.add(PodcastSeeAllKey(row.title, source, more.call, more.pageParam, more.sizeParam))
                }
            },
            playStation = { station ->
                scope.launch {
                    val start = (container.jioSaavn.startStation(station) as? SourceResult.Success)?.value
                    if (start == null || start.tracks.isEmpty()) {
                        snackbars.show("Couldn't start “${station.title}”. Try again.")
                    } else {
                        container.playerConnection.playStation(start.stationId, start.tracks, station.title)
                        showPlayback()
                    }
                }
            },
            openSearch = {
                backStack.clear()
                backStack.add(SearchKey)
            },
            openLikedSongs = { backStack.add(LikedSongsKey) },
            openRecentlyPlayed = { backStack.add(RecentlyPlayedKey) },
            openUserPlaylist = { backStack.add(UserPlaylistKey(it)) },
            openBrowse = { backStack.add(BrowseKey) },
            openChannel = { backStack.add(ChannelKey(it)) },
        )
    }

    val hasTrack = playerState.track != null
    // Don't let the player or queue pop open on their own the next time something starts playing.
    LaunchedEffect(hasTrack) {
        if (!hasTrack) playerExpanded = false
    }
    val sheetOpen = hasTrack && playerExpanded

    LaunchedEffect(container) {
        container.playerConnection.messages.collect { message ->
            snackbarHost.currentSnackbarData?.dismiss()
            snackbarHost.showSnackbar(message)
        }
    }

    // The navigation follows the window (the approved design): a short bottom bar on compact windows, a navigation
    // rail from medium width (600 dp, foldables and tablets) up. NavigationSuiteScaffold draws and swaps it; the
    // items keep Material's own colours (Secondary Container pill, filled icon when selected).
    val adaptiveInfo = currentWindowAdaptiveInfoV2()
    val navigationSuiteType =
        if (adaptiveInfo.windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)) {
            NavigationSuiteType.WideNavigationRailCollapsed
        } else {
            NavigationSuiteType.ShortNavigationBarCompact
        }
    val onRail = navigationSuiteType == NavigationSuiteType.WideNavigationRailCollapsed
    // On wide, tall-enough windows Now Playing is a pane beside the content instead of the mini player.
    val nowPlayingPane = hasTrack && paneAvailable

    // "Go to artist" / "Go to album" from the song menu or the full player: shrink the player to the mini player and
    // close the queue, then open the page on top of the current screen, so Back returns to where the user was.
    val trackNavigation = remember(destinations) {
        TrackNavigation(
            openArtist = { id ->
                playerExpanded = false
                destinations.openArtist(id)
            },
            openAlbum = { id ->
                playerExpanded = false
                destinations.openAlbum(id)
            },
        )
    }
    CompositionLocalProvider(
        LocalSnackbars provides snackbars,
        LocalScreenMargin provides screenMarginFor(adaptiveInfo),
        LocalNowPlaying provides NowPlaying(playerState.track?.id, playerState.isPlaying),
        LocalTrackNavigation provides trackNavigation,
    ) {
        NavigationSuiteScaffold(
            navigationSuiteType = navigationSuiteType,
            navigationItems = {
                tabs.forEach { tab ->
                    val selected = currentTopLevel == tab.key
                    NavigationSuiteItem(
                        navigationSuiteType = navigationSuiteType,
                        selected = selected,
                        onClick = {
                            if (currentTopLevel != tab.key) {
                                backStack.clear()
                                backStack.add(tab.key)
                            } else {
                                while (backStack.size > 1) backStack.removeLastOrNull()
                            }
                        },
                        icon = {
                            Icon(painterResource(if (selected) tab.selectedIcon else tab.icon), contentDescription = null)
                        },
                        // One line; at very large text sizes the label shrinks just enough to fit instead of breaking
                        // inside a word ("Podcast / s"). Never larger than the bar's own label style.
                        label = {
                            Text(
                                tab.label,
                                maxLines = 1,
                                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = LocalTextStyle.current.fontSize),
                                // A little room on both sides, so neighbouring labels never run into each other.
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        },
                    )
                }
            },
        ) {
        Row(Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            // A modal sheet is a window of its own, above this one, so while one is open its own host shows the
            // messages (below) and this one stays empty.
            snackbarHost = { if (!sheetOpen) SnackbarHost(snackbarHost) },
            // The mini player sits at the bottom of the content, so it is right above the bar on a phone and runs beside
            // the rail on wider windows.
            bottomBar = {
                val mediaPlayer = connectedPlayer
                if (mediaPlayer != null && hasTrack && !nowPlayingPane) {
                    MiniPlayer(
                        player = mediaPlayer,
                        state = playerState,
                        onOpen = {
                            playerPage = null
                            playerExpanded = true
                        },
                        // On top of the bottom bar the strip matches the bar's Surface Container, so they read as one;
                        // beside a rail it sits on the screen's Surface.
                        stripColor = if (onRail) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainer,
                        // Beside a rail it is the bottom-most element and must keep clear of the gesture bar itself. Under
                        // a bottom bar the navigation suite has already used that inset, so this adds nothing there.
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                    )
                }
            },
        ) { innerPadding ->
            // Material's motion patterns, timed by the theme's Expressive motion scheme: opening a page and going back
            // move along the horizontal axis (a short slide with a fade, "shared axis"); switching tabs fades through.
            val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
            val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
            val shift = with(LocalDensity.current) { 30.dp.roundToPx() }
            val forward: AnimatedContentTransitionScope<*>.() -> ContentTransform = {
                (slideInHorizontally(spatial) { shift } + fadeIn(effects)) togetherWith
                    (slideOutHorizontally(spatial) { -shift } + fadeOut(effects))
            }
            val back: AnimatedContentTransitionScope<*>.() -> ContentTransform = {
                (slideInHorizontally(spatial) { -shift } + fadeIn(effects)) togetherWith
                    (slideOutHorizontally(spatial) { shift } + fadeOut(effects))
            }
            val tabMetadata = NavDisplay.transitionSpec { fadeIn(effects) togetherWith fadeOut(effects) } +
                NavDisplay.popTransitionSpec { fadeIn(effects) togetherWith fadeOut(effects) }
            NavDisplay(
                backStack = backStack,
                modifier = Modifier.padding(innerPadding),
                transitionSpec = forward,
                popTransitionSpec = back,
                predictivePopTransitionSpec = { back() },
                entryDecorators = listOf(
                    rememberSaveableStateHolderNavEntryDecorator(),
                    rememberViewModelStoreNavEntryDecorator(),
                ),
                entryProvider = entryProvider {
                    entry<HomeKey>(metadata = tabMetadata) { HomeScreen(container, destinations) }
                    entry<SearchKey>(metadata = tabMetadata) { SearchScreen(container, destinations) }
                    entry<PodcastsKey>(metadata = tabMetadata) { PodcastsScreen(container, destinations) }
                    entry<ShowKey> { ShowScreen(it.id, container, destinations) }
                    entry<PodcastSeeAllKey> {
                        val row = Section(it.title, emptyList(), key = it.source, more = MoreLink(it.call, it.pageParam, it.sizeParam))
                        PodcastSeeAllScreen(row, container, destinations)
                    }
                    entry<LibraryKey>(metadata = tabMetadata) { LibraryScreen(container, destinations) }
                    entry<LikedSongsKey> { LikedScreen(container, destinations) }
                    entry<RecentlyPlayedKey> { RecentlyPlayedScreen(container, destinations) }
                    entry<UserPlaylistKey> { UserPlaylistScreen(it.id, container, destinations) }
                    entry<AlbumKey> { AlbumScreen(it.id, container, destinations) }
                    entry<ArtistKey> { ArtistScreen(it.id, container, destinations) }
                    entry<PlaylistKey> { PlaylistScreen(it.id, container, destinations) }
                    entry<ArtistSongsKey> { ArtistSongsScreen(it.id, it.name, container, destinations) }
                    entry<LanguagesKey> { LanguagesScreen(container, destinations) }
                    entry<SettingsKey> { SettingsScreen(container, destinations) }
                    entry<BrowseKey> { BrowseScreen(container, destinations) }
                    entry<ChannelKey> { ChannelScreen(it.id, container, destinations) }
                    entry<StreamingQualityKey> { StreamingQualityScreen(container, destinations) }
                    entry<SeeAllKey> {
                        SeeAllScreen(it.title, MoreLink(it.call, it.pageParam, it.sizeParam), container, destinations)
                    }
                },
            )
        }
            if (nowPlayingPane) {
                NowPlayingPane(
                    container = container,
                    onOpenFull = { page ->
                        playerPage = page
                        playerExpanded = true
                    },
                    // Clear of the system bars (8 dp from them), 16 dp from the content and from the window's edge (the tablet frames).
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Vertical + WindowInsetsSides.End))
                        .padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 16.dp),
                )
            }
        }
        }

        if (hasTrack && playerExpanded) {
            ModalBottomSheet(
                onDismissRequest = { playerExpanded = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                // A full-screen player: square corners, no drag handle, and no insets applied to the content, so the
                // tinted backdrop runs under the status bar. The player pads its own controls clear of the bars.
                shape = RectangleShape,
                // Sheets stop at 640 dp wide by default; the player covers the whole window at any width.
                sheetMaxWidth = Dp.Unspecified,
                containerColor = MaterialTheme.colorScheme.surface,
                dragHandle = null,
                contentWindowInsets = { WindowInsets(0) },
            ) {
                Box {
                    FullPlayerScreen(
                        container = container,
                        onCollapse = { playerExpanded = false },
                        modifier = Modifier.navigationBarsPadding(),
                        initialPage = playerPage,
                    )
                    SnackbarHost(snackbarHost, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
                }
            }
        }

    }
}
