package com.naad.music.ui.feature.podcasts

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.dropUnlessResumed
import com.naad.music.AppContainer
import com.naad.music.R
import com.naad.music.data.SourceResult
import com.naad.music.data.jiosaavn.JioSaavnClient
import com.naad.music.data.library.SavedItem
import com.naad.music.data.library.SavedKey
import com.naad.music.data.library.SavedKind
import com.naad.music.model.PodcastEpisode
import com.naad.music.model.PodcastShow
import com.naad.music.ui.Destinations
import com.naad.music.ui.common.EmptyMessage
import com.naad.music.ui.common.ErrorMessage
import com.naad.music.ui.common.LoadMoreEffect
import com.naad.music.ui.common.LoadState
import com.naad.music.ui.common.LoadStateContent
import com.naad.music.ui.common.LoadingMoreRow
import com.naad.music.ui.common.appendPage
import com.naad.music.ui.common.followersText
import com.naad.music.ui.designsystem.Artwork
import com.naad.music.ui.designsystem.LocalNowPlaying
import com.naad.music.ui.designsystem.PageBottomPadding
import com.naad.music.ui.designsystem.SectionHeader
import com.naad.music.ui.designsystem.SectionSpacing
import com.naad.music.ui.designsystem.screenMargin
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * A show's page: the show (from the first load; each season's load refreshes its per-season episode count), the season
 * shown and its episodes, newest first.
 *
 * `show` gives a season's newest [JioSaavnClient.PodcastPaging.SHOW_EPISODES_PAGE] episodes; the rest come from
 * `showEpisodes`, which pages oldest first, so each older page is found with [olderEpisodesPage] and reversed. That needs
 * the season's episode count; without one, only the first page is shown.
 */
class ShowViewModel(private val client: JioSaavnClient, private val showId: String) : ViewModel() {
    var show by mutableStateOf<LoadState<PodcastShow>>(LoadState.Loading)
        private set

    /** The season shown (its number), once known. */
    var season by mutableStateOf<Int?>(null)
        private set
    var episodes by mutableStateOf<LoadState<List<PodcastEpisode>>>(LoadState.Loading)
        private set
    var hasMore by mutableStateOf(false)
        private set
    var loadMoreFailed by mutableStateOf(false)
        private set

    private var loadingMore = false
    private var total: Int? = null
    private var job: Job? = null

    init {
        load(null)
    }

    /** Retry after a failed load (of the page, or of a season's episodes). */
    fun retry() = load(season)

    fun selectSeason(number: Int) {
        if (number != season) load(number)
    }

    private fun load(requested: Int?) {
        job?.cancel()
        episodes = LoadState.Loading
        hasMore = false
        loadMoreFailed = false
        loadingMore = false
        if (requested != null) season = requested
        job = viewModelScope.launch {
            when (val result = client.show(showId, requested)) {
                is SourceResult.Success -> {
                    val details = result.value
                    show = LoadState.Loaded(details.show)
                    season = details.season
                    total = details.show.episodeCount
                        ?: details.show.seasons.firstOrNull { it.number == details.season }?.episodeCount
                    episodes = LoadState.Loaded(details.episodes)
                    hasMore = olderEpisodesPage(total, details.episodes.size, PAGE) != null
                }
                is SourceResult.Failure ->
                    if (show is LoadState.Loaded) episodes = LoadState.Failed(result.error) else show = LoadState.Failed(result.error)
            }
        }
    }

    fun loadMore() {
        if (!hasMore || loadingMore) return
        val loaded = (episodes as? LoadState.Loaded)?.value ?: return
        val page = olderEpisodesPage(total, loaded.size, PAGE) ?: return
        val forSeason = season
        loadingMore = true
        loadMoreFailed = false
        job = viewModelScope.launch {
            when (val result = client.showEpisodes(showId, forSeason, page)) {
                is SourceResult.Success -> {
                    val appended = appendPage(loaded, result.value.asReversed(), total ?: Int.MAX_VALUE) { it.id }
                    episodes = LoadState.Loaded(appended.items)
                    hasMore = !appended.complete && olderEpisodesPage(total, appended.items.size, PAGE) != null
                }
                is SourceResult.Failure -> loadMoreFailed = true
            }
            loadingMore = false
        }
    }

    companion object {
        private const val PAGE = JioSaavnClient.PodcastPaging.SHOW_EPISODES_PAGE

        fun factory(client: JioSaavnClient, showId: String): ViewModelProvider.Factory = viewModelFactory { initializer { ShowViewModel(client, showId) } }
    }
}

/**
 * The Show page (Figma "Show · Phone"):
 * - top bar: back; once the header has scrolled away, the show's title on Surface Container;
 * - the 240 dp cover, the title, followers, "Podcast · 2 seasons · 15 episodes" and the description (3 lines, tap to
 *   read it all);
 * - Follow / Following (saved in the library) and Play (the episodes loaded, newest first);
 * - the seasons as single-select filter chips, when there are several;
 * - the episodes, newest first, more loading as the list nears its end. Each plays with the episodes around it, with
 *   the show's title as "Playing from".
 *
 * Left out of the design: the Share button and the ⋮ menu (the show model has no link to share, and nothing else
 * would go in the menu).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ShowScreen(showId: String, container: AppContainer, destinations: Destinations) {
    val vm = viewModel<ShowViewModel>(key = "show-$showId", factory = ShowViewModel.factory(container.jioSaavn, showId))
    val listState = rememberLazyListState()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val headerGone by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
    val loadedShow = (vm.show as? LoadState.Loaded)?.value

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                if (headerGone && loadedShow != null) {
                    Text(loadedShow.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            navigationIcon = {
                IconButton(onClick = dropUnlessResumed(block = destinations.back)) {
                    Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back")
                }
            },
            // The app scaffold already keeps every screen below the status bar.
            windowInsets = WindowInsets(0),
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
                scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
            scrollBehavior = scrollBehavior,
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LoadStateContent(vm.show, onRetry = vm::retry) { show ->
                ShowContent(show, vm, container, listState, Modifier.nestedScroll(scrollBehavior.nestedScrollConnection))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ShowContent(
    show: PodcastShow,
    vm: ShowViewModel,
    container: AppContainer,
    listState: LazyListState,
    modifier: Modifier = Modifier,
) {
    val player = container.playerConnection
    val connectedPlayer by player.player.collectAsStateWithLifecycle()
    val savedKeys by container.library.savedKeys.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val episodes = (vm.episodes as? LoadState.Loaded)?.value.orEmpty()
    val tracks = remember(episodes) { episodes.map { it.toTrack() } }

    LoadMoreEffect(listState) { vm.loadMore() }

    LazyColumn(modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = PageBottomPadding)) {
        item(key = "header") { ShowHeader(show) }
        item(key = "actions") {
            ShowActions(
                following = SavedKey(show.id, SavedKind.Show) in savedKeys,
                canPlay = tracks.isNotEmpty(),
                onFollow = {
                    scope.launch {
                        container.library.toggleSaved(
                            SavedItem(show.id, SavedKind.Show, show.title, show.publisher ?: show.subtitle, show.imageUrl),
                        )
                    }
                },
                onPlay = { player.play(tracks, shuffle = false, source = show.title) },
            )
        }
        if (show.seasons.size > 1) {
            item(key = "seasons") { SeasonChips(show, selected = vm.season, onSelect = vm::selectSeason) }
        }
        item(key = "episodes-title") {
            SectionHeader("Episodes", Modifier.padding(top = SectionSpacing - 8.dp))
        }
        when (val state = vm.episodes) {
            LoadState.Loading -> item(key = "episodes-loading") {
                Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) { LoadingIndicator() }
            }
            is LoadState.Failed -> item(key = "episodes-failed") { ErrorMessage(state.error, onRetry = vm::retry) }
            is LoadState.Loaded -> {
                if (state.value.isEmpty()) {
                    item(key = "episodes-empty") { EmptyMessage("No episodes yet.") }
                }
                itemsIndexed(state.value, key = { _, episode -> episode.id }) { index, episode ->
                    EpisodeRow(
                        episode = episode,
                        onPlay = { player.play(tracks, index, source = show.title) },
                        onTogglePause = {
                            connectedPlayer?.let { if (it.isPlaying) it.pause() else it.play() }
                        },
                    )
                }
                if (vm.hasMore) {
                    item(key = "episodes-more") { LoadingMoreRow(vm.loadMoreFailed, vm::loadMore) }
                }
            }
        }
    }
}

/** The cover, title, followers, the show's line and its description, centred. */
@Composable
private fun ShowHeader(show: PodcastShow) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = screenMargin()).padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Artwork(url = show.imageUrl, size = 240.dp, shape = MaterialTheme.shapes.extraLarge)
        Spacer(Modifier.size(16.dp))
        Text(
            show.title,
            style = MaterialTheme.typography.headlineMediumEmphasized,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        show.followerCount?.let { count ->
            Spacer(Modifier.size(4.dp))
            Text(followersText(count), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.size(4.dp))
        Text(
            showMetaLine(show.seasons.size, show.episodeCount),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        show.description?.let { description ->
            Spacer(Modifier.size(4.dp))
            Text(
                description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = if (expanded) Int.MAX_VALUE else 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(onClickLabel = if (expanded) "Show less" else "Show more") { expanded = !expanded },
            )
        }
    }
}

/** Follow / Following (tonal, 40 dp) and Play (filled, 56 dp), centred. JioSaavn's labels. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ShowActions(following: Boolean, canPlay: Boolean, onFollow: () -> Unit, onPlay: () -> Unit) {
    val playHeight = ButtonDefaults.MediumContainerHeight
    Row(
        Modifier.fillMaxWidth().padding(horizontal = screenMargin()).padding(top = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilledTonalButton(onClick = onFollow) { Text(if (following) "Following" else "Follow") }
        Button(
            onClick = onPlay,
            enabled = canPlay,
            modifier = Modifier.heightIn(min = playHeight),
            contentPadding = ButtonDefaults.contentPaddingFor(playHeight, hasStartIcon = true),
        ) {
            Icon(
                painterResource(R.drawable.ic_play_arrow),
                contentDescription = null,
                modifier = Modifier.size(ButtonDefaults.iconSizeFor(playHeight)),
            )
            Spacer(Modifier.size(ButtonDefaults.iconSpacingFor(playHeight)))
            Text("Play", style = ButtonDefaults.textStyleFor(playHeight), maxLines = 1, softWrap = false)
        }
    }
}

/** The seasons as single-select filter chips (the selected one with a check), JioSaavn's season titles. */
@Composable
private fun SeasonChips(show: PodcastShow, selected: Int?, onSelect: (Int) -> Unit) {
    val margin = screenMargin()
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = margin).padding(top = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        show.seasons.forEach { season ->
            val isSelected = season.number == selected
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(season.number) },
                label = { Text(season.title) },
                leadingIcon = if (isSelected) {
                    { Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) }
                } else {
                    null
                },
            )
        }
    }
}

/**
 * One episode: title (up to two lines), date and length, and a tonal play button whose icon sits on the margin. No cover: every episode shares the show's. The episode in the player is highlighted (Secondary Container,
 * inset 4 dp, content kept on the same keylines) and its button pauses and resumes it.
 */
@Composable
private fun EpisodeRow(episode: PodcastEpisode, onPlay: () -> Unit, onTogglePause: () -> Unit) {
    val nowPlaying = LocalNowPlaying.current
    val isCurrent = nowPlaying.id == episode.id
    val inset = if (isCurrent) 4.dp else 0.dp
    val contentColor = if (isCurrent) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface
    val supportingColor = if (isCurrent) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    CompositionLocalProvider(LocalContentColor provides contentColor) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = inset)
                .then(
                    if (isCurrent) {
                        Modifier
                            .clip(MaterialTheme.shapes.large)
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .semantics { stateDescription = if (nowPlaying.isPlaying) "Now playing" else "Paused" }
                    } else {
                        Modifier
                    },
                )
                .heightIn(min = 72.dp)
                .clickable(onClick = if (isCurrent) onTogglePause else onPlay)
                .padding(start = screenMargin() - inset, end = screenMargin() - 12.dp - inset, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            // The button's 48 dp target has 4 dp around its 40 dp circle: 12 dp here leaves 16 dp to the circle.
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(episode.title, style = MaterialTheme.typography.bodyLargeEmphasized, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val meta = episodeMetaLine(episode.releaseDate, episode.durationSec)
                if (meta.isNotEmpty()) {
                    Text(
                        meta,
                        style = MaterialTheme.typography.bodyMedium,
                        color = supportingColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (isCurrent) {
                // Tonal would vanish on the Secondary Container row, so the episode in the player gets a filled button.
                FilledIconButton(onClick = onTogglePause) {
                    Icon(
                        painterResource(if (nowPlaying.isPlaying) R.drawable.ic_pause else R.drawable.ic_play_arrow),
                        contentDescription = if (nowPlaying.isPlaying) "Pause ${episode.title}" else "Play ${episode.title}",
                    )
                }
            } else {
                FilledTonalIconButton(onClick = onPlay) {
                    Icon(painterResource(R.drawable.ic_play_arrow), contentDescription = "Play ${episode.title}")
                }
            }
        }
    }
}
