package com.naad.music.ui.feature.player

import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import com.naad.music.ui.designsystem.isExpandedWidth
import androidx.media3.ui.compose.state.PreviousButtonState
import androidx.media3.ui.compose.state.NextButtonState
import androidx.media3.ui.compose.state.PlayPauseButtonState
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ButtonGroupScope
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.ui.compose.indicators.TimeText
import androidx.media3.ui.compose.material3.indicator.ProgressSlider
import androidx.media3.ui.compose.state.rememberNextButtonState
import androidx.media3.ui.compose.state.rememberPlayPauseButtonState
import androidx.media3.ui.compose.state.rememberPreviousButtonState
import androidx.media3.ui.compose.state.rememberRepeatButtonState
import androidx.media3.ui.compose.state.rememberShuffleButtonState
import com.naad.music.AppContainer
import com.naad.music.R
import com.naad.music.model.ArtistRef
import com.naad.music.model.Track
import com.naad.music.ui.common.LocalTrackNavigation
import com.naad.music.ui.common.rememberTrackActions
import com.naad.music.ui.designsystem.Artwork

/** Now Playing's side margin (the approved design): wider than lists' 16 dp, for a calmer full-screen layout. */
private val PlayerMargin = 24.dp

/**
 * Now Playing (Figma "Now Playing · Phone / Foldable / Tablet" and its states), Material 3 Expressive:
 * - top bar: collapse, "Playing from" with the queue's source, and More options (⋮, [NowPlayingOptionsSheet]);
 * - the cover (extra-large-increased corners), the title (scrolls when long), the artists (each a link) and Like;
 * - Media3's [ProgressSlider] (Material's slider) and the times;
 * - Shuffle and Repeat as toggle buttons, Previous and Next as 56 dp tonal buttons, and Play / Pause as the large wide
 *   filled toggle button: round when paused, a rounded square while playing (its checked shape);
 * - Lyrics (disabled when JioSaavn says the song has none), Queue and Recommended.
 *
 * Below the expanded width the player is one column, at most [PlayerColumnMaxWidth] wide (the foldable frame: cover as
 * wide as the controls), and Lyrics / Queue / Recommended open in its place. From the expanded width up it has two
 * columns: the player, and those three as tabs beside it. [initialPage] is the page or tab to show first.
 * Spare height is shared above the cover and below the controls, so the screen stays balanced on any window. The
 * controls' logic is Media3's own button states.
 */
@OptIn(UnstableApi::class)
@Composable
fun FullPlayerScreen(
    container: AppContainer,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier,
    initialPage: PlayerPage? = null,
) {
    val state by container.playerConnection.state.collectAsStateWithLifecycle()
    val player by container.playerConnection.player.collectAsStateWithLifecycle()
    val likedIds by container.likedSongs.likedIds.collectAsStateWithLifecycle()
    val actions = rememberTrackActions(container)
    val expanded = isExpandedWidth()
    var optionsOpen by remember { mutableStateOf(false) }
    // Lyrics, Queue or Recommended: in place of the player on narrower windows (Back, the arrow or the mini player
    // returns), or the selected tab on expanded ones.
    var page by rememberSaveable { mutableStateOf(initialPage) }
    BackHandler(enabled = !expanded && page != null) { page = null }

    val track = state.track
    if (track == null) {
        // Nothing left to show (the queue ended or the service stopped): close ourselves.
        LaunchedEffect(Unit) { onCollapse() }
        return
    }
    val liked = track.id in likedIds
    val onLike = { actions.toggleLike(track) }

    if (expanded) {
        Column(
            Modifier.fillMaxSize().then(modifier).windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
        ) {
            PlayerTopBar(source = state.source, onCollapse = onCollapse, onMore = { optionsOpen = true })
            ExpandedPlayer(
                track = track,
                liked = liked,
                onLike = onLike,
                player = player,
                tab = page ?: PlayerPage.Queue,
                onTab = { page = it },
                container = container,
            )
        }
    } else {
        page?.let { open ->
            PlayerSubPage(open, container, onBack = { page = null }) { PageContent(open, track, container, player) }
            return
        }
        Column(
            Modifier
                .fillMaxSize()
                .then(modifier)
                // In landscape a camera cutout can sit on either side.
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PlayerTopBar(source = state.source, onCollapse = onCollapse, onMore = { optionsOpen = true })
            Column(
                Modifier.weight(1f).padding(horizontal = PlayerMargin).widthIn(max = PlayerColumnMaxWidth).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PlayerBody(track, liked, onLike, player)
            }
            BottomActions(
                track = track,
                onOpen = { page = it },
                modifier = Modifier.widthIn(max = PlayerColumnMaxWidth + PlayerMargin * 2),
            )
        }
    }

    if (optionsOpen) NowPlayingOptionsSheet(track, container, actions, onDismiss = { optionsOpen = false })
}

/** Below this the cover isn't worth its space, and the player shows without it. */
private val MinCoverSize = 96.dp

/** The widest the player column gets (the foldable frame): the cover is as wide as the controls. */
private val PlayerColumnMaxWidth = 420.dp

/** Lyrics, Queue or Recommended: the page itself, without a frame (a sub-page, a tab). */
@Composable
internal fun PageContent(
    page: PlayerPage,
    track: Track,
    container: AppContainer,
    player: Player?,
    containerColor: Color = MaterialTheme.colorScheme.surface,
) {
    when (page) {
        PlayerPage.Lyrics -> LyricsPage(track, container.jioSaavn, player)
        PlayerPage.Queue -> QueuePage(container, containerColor = containerColor)
        PlayerPage.Recommended -> RecommendedPage(track, container)
    }
}

/**
 * The player itself, for a column whose width the caller sets: spare height above the cover and below the controls,
 * and the cover as wide as the column, shrinking on a short window so the controls always fit. On a window too short
 * for a useful cover (a phone in landscape) the cover gives way entirely; the title and controls never do.
 */
@Composable
internal fun ColumnScope.PlayerBody(track: Track, liked: Boolean, onLike: () -> Unit, player: Player?) {
    Spacer(Modifier.weight(1f))
    // The cover is the largest square the space left over allows: the space decides its size, never the other way.
    BoxWithConstraints(Modifier.weight(10f, fill = false), contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth, maxHeight)
        if (side >= MinCoverSize) {
            Artwork(url = track.imageUrl, size = side, shape = MaterialTheme.shapes.extraLargeIncreased)
        }
    }
    Spacer(Modifier.height(24.dp))
    TitleRow(track, liked = liked, onLike = onLike)
    Spacer(Modifier.height(16.dp))
    Seek(player)
    Spacer(Modifier.height(8.dp))
    Controls(player)
    Spacer(Modifier.weight(1f))
}

/**
 * The expanded full player (Figma "Now Playing · Tablet"): the player column on the left (at most 424 dp, from the
 * 48 dp margin) and, 48 dp beside it, Queue / Lyrics / Recommended as tabs in a Surface Container Low pane with
 * extra-large corners.
 */
@Composable
private fun ExpandedPlayer(
    track: Track,
    liked: Boolean,
    onLike: () -> Unit,
    player: Player?,
    tab: PlayerPage,
    onTab: (PlayerPage) -> Unit,
    container: AppContainer,
) {
    BoxWithConstraints(Modifier.fillMaxSize().padding(start = 48.dp, end = 24.dp, bottom = 16.dp)) {
        // The player keeps 424 dp while the tabs keep at least the rest; on a narrower expanded window both shrink.
        val playerWidth = minOf(424.dp, (maxWidth - 48.dp) * 0.45f)
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(48.dp)) {
            Column(Modifier.width(playerWidth).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                PlayerBody(track, liked, onLike, player)
            }
            Surface(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column {
                    PrimaryTabRow(selectedTabIndex = ExpandedTabs.indexOf(tab), containerColor = Color.Transparent) {
                        ExpandedTabs.forEach { page ->
                            Tab(
                                selected = page == tab,
                                onClick = { onTab(page) },
                                enabled = page != PlayerPage.Lyrics || track.hasLyrics != false,
                                text = { Text(page.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            )
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        // A song without lyrics can't stay on the Lyrics tab.
                        val shown = if (tab == PlayerPage.Lyrics && track.hasLyrics == false) PlayerPage.Queue else tab
                        PageContent(shown, track, container, player, MaterialTheme.colorScheme.surfaceContainerLow)
                    }
                }
            }
        }
    }
}

/** The tabs' order in the expanded player (the tablet frame): the queue first, as it is what the pane opens on. */
private val ExpandedTabs = listOf(PlayerPage.Queue, PlayerPage.Lyrics, PlayerPage.Recommended)

/**
 * The top bar: [leadingIcon] (collapse in the full player, open-in-full in the side pane), "Playing from <source>" in
 * the middle, and ⋮. The full player runs under the status bar, so it pads itself below it; the pane doesn't.
 */
@Composable
internal fun PlayerTopBar(
    source: String?,
    onCollapse: () -> Unit,
    onMore: () -> Unit,
    leadingIcon: Int = R.drawable.ic_keyboard_arrow_down,
    leadingDescription: String = "Collapse",
    belowStatusBar: Boolean = true,
) {
    Row(
        Modifier.fillMaxWidth().then(if (belowStatusBar) Modifier.statusBarsPadding() else Modifier).height(64.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onCollapse) { Icon(painterResource(leadingIcon), contentDescription = leadingDescription) }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            if (source != null) {
                Text("Playing from", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    source,
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
        IconButton(onClick = onMore) {
            Icon(painterResource(R.drawable.ic_more_vert), contentDescription = "More options", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The title (Headline Small Emphasized, scrolls when long), the artists, and Like (filled, in Primary, when liked). */
@Composable
private fun TitleRow(track: Track, liked: Boolean, onLike: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(track.title, style = MaterialTheme.typography.headlineSmallEmphasized, maxLines = 1, modifier = Modifier.basicMarquee())
            ArtistLine(track.artists, track.artistRefs)
        }
        // Its 48 dp touch target reaches 12 dp past the column, so the icon itself sits on the margin, in line with
        // the times and Repeat below (the keyline rule for icon buttons).
        IconToggleButton(checked = liked, onCheckedChange = { onLike() }, modifier = Modifier.offset(x = 12.dp)) {
            Icon(
                painterResource(if (liked) R.drawable.ic_favorite_filled else R.drawable.ic_favorite),
                contentDescription = if (liked) "Unlike" else "Like",
                tint = if (liked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Media3's progress slider (Material's slider: 16 dp track, thin handle, stop dot) and the position / length. */
@OptIn(UnstableApi::class)
@Composable
private fun Seek(player: Player?) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ProgressSlider(player, Modifier.fillMaxWidth())
        TimeText(player) {
            val style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
            val color = MaterialTheme.colorScheme.onSurfaceVariant
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(Util.getStringForTime(currentPositionMs), style = style, color = color, maxLines = 1)
                Text(Util.getStringForTime(durationMs), style = style, color = color, maxLines = 1)
            }
        }
    }
}

/**
 * Shuffle · Previous · Play / Pause · Next · Repeat. Toggles show their on state the Material way (a Secondary Container
 * pill); Repeat cycles off → all → one, with the "1" icon for one.
 */
@OptIn(UnstableApi::class)
@Composable
private fun Controls(player: Player?) {
    val shuffle = rememberShuffleButtonState(player)
    val repeat = rememberRepeatButtonState(player)
    val previous = rememberPreviousButtonState(player)
    val next = rememberNextButtonState(player)
    val playPause = rememberPlayPauseButtonState(player)
    val toggleColors = IconButtonDefaults.iconToggleButtonColors(
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
        checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    )
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Shuffle and Repeat are bare icons: their 48 dp touch targets reach 12 dp past the column, so the icons
        // themselves sit on its edges (the keyline rule for icon buttons). requiredWidth centres the wider row.
        Row(
            Modifier.requiredWidth(maxWidth + 24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconToggleButton(
                checked = shuffle.shuffleOn,
                onCheckedChange = { shuffle.onClick() },
                enabled = shuffle.isEnabled,
                shapes = IconButtonDefaults.toggleableShapes(),
                colors = toggleColors,
            ) { Icon(painterResource(R.drawable.ic_shuffle), contentDescription = "Shuffle") }
            TransportGroup(
                previous = previous,
                playPause = playPause,
                next = next,
                // Fluid: as wide as the space between Shuffle and Repeat allows, up to the design's width.
                modifier = Modifier.weight(1f, fill = false).widthIn(max = TransportGroupMaxWidth),
            )
            IconToggleButton(
                checked = repeat.repeatModeState != Player.REPEAT_MODE_OFF,
                onCheckedChange = { repeat.onClick() },
                enabled = repeat.isEnabled,
                shapes = IconButtonDefaults.toggleableShapes(),
                colors = toggleColors,
            ) {
                val one = repeat.repeatModeState == Player.REPEAT_MODE_ONE
                Icon(painterResource(if (one) R.drawable.ic_repeat_one else R.drawable.ic_repeat), contentDescription = if (one) "Repeat one" else "Repeat")
            }
        }
    }
}

/** The design's widest transport group: Previous and Next (56 dp), Play / Pause (Wide, 128 dp), 12 dp apart. */
private val TransportGroupMaxWidth = 56.dp + 12.dp + 128.dp + 12.dp + 56.dp

/**
 * Previous, Play / Pause and Next as a Material [ButtonGroup] (12 dp apart): Previous and Next keep Material's medium
 * size (56 dp) and Play / Pause, 96 dp tall, takes the rest of the group's width ([ButtonGroupScope.weight]), so it is
 * as wide as the window allows: 128 dp on a 412 dp phone, narrower on smaller ones. A pressed button grows and its
 * neighbours give way ([ButtonGroupScope.animateWidth]). On a window too narrow for them (split screen), the group's
 * overflow menu holds the controls.
 */
@OptIn(UnstableApi::class)
@Composable
private fun TransportGroup(
    previous: PreviousButtonState,
    playPause: PlayPauseButtonState,
    next: NextButtonState,
    modifier: Modifier = Modifier,
) {
    val previousSource = remember { MutableInteractionSource() }
    val playSource = remember { MutableInteractionSource() }
    val nextSource = remember { MutableInteractionSource() }
    val playLabel = if (playPause.showPlay) "Play" else "Pause"
    ButtonGroup(
        overflowIndicator = { menu ->
            IconButton(onClick = { menu.show() }) { Icon(painterResource(R.drawable.ic_more_vert), contentDescription = "More controls") }
        },
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        customItem(
            buttonGroupContent = {
                FilledTonalIconButton(
                    onClick = previous::onClick,
                    enabled = previous.isEnabled,
                    interactionSource = previousSource,
                    modifier = Modifier.size(IconButtonDefaults.mediumContainerSize()).animateWidth(previousSource),
                ) { Icon(painterResource(R.drawable.ic_skip_previous), contentDescription = "Previous") }
            },
            menuContent = { menu -> ControlMenuItem("Previous", previous.isEnabled) { menu.dismiss(); previous.onClick() } },
        )
        customItem(
            buttonGroupContent = {
                FilledIconToggleButton(
                    checked = !playPause.showPlay,
                    onCheckedChange = { playPause.onClick() },
                    enabled = playPause.isEnabled,
                    shapes = IconButtonDefaults.toggleableShapes(),
                    // Primary in both states (the design): only the shape tells playing (rounded square) from paused (round).
                    colors = IconButtonDefaults.filledIconToggleButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        checkedContainerColor = MaterialTheme.colorScheme.primary,
                        checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    interactionSource = playSource,
                    modifier = Modifier
                        .weight(1f)
                        .height(IconButtonDefaults.largeContainerSize().height)
                        .animateWidth(playSource),
                ) {
                    Icon(
                        painterResource(if (playPause.showPlay) R.drawable.ic_play_arrow else R.drawable.ic_pause),
                        contentDescription = playLabel,
                        modifier = Modifier.size(IconButtonDefaults.largeIconSize),
                    )
                }
            },
            menuContent = { menu -> ControlMenuItem(playLabel, playPause.isEnabled) { menu.dismiss(); playPause.onClick() } },
        )
        customItem(
            buttonGroupContent = {
                FilledTonalIconButton(
                    onClick = next::onClick,
                    enabled = next.isEnabled,
                    interactionSource = nextSource,
                    modifier = Modifier.size(IconButtonDefaults.mediumContainerSize()).animateWidth(nextSource),
                ) { Icon(painterResource(R.drawable.ic_skip_next), contentDescription = "Next") }
            },
            menuContent = { menu -> ControlMenuItem("Next", next.isEnabled) { menu.dismiss(); next.onClick() } },
        )
    }
}

/** A control in the transport group's overflow menu. */
@Composable
private fun ControlMenuItem(label: String, enabled: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(label) }, onClick = onClick, enabled = enabled)
}

/**
 * Lyrics (off when JioSaavn says the song has none), Queue and Recommended (JioSaavn's names), along the bottom: each
 * label beside its icon when all three fit that way in the current text size (the phone frame), otherwise under it (the
 * tablet pane's frame, and narrow phones). A label never breaks inside a word; at extreme text sizes it ends in "…".
 */
@Composable
internal fun BottomActions(track: Track, onOpen: (PlayerPage) -> Unit, modifier: Modifier = Modifier) {
    val actions = listOf(
        PlayerAction("Lyrics", R.drawable.ic_lyrics, if (track.hasLyrics == false) null else ({ onOpen(PlayerPage.Lyrics) })),
        PlayerAction("Queue", R.drawable.ic_queue_music) { onOpen(PlayerPage.Queue) },
        PlayerAction("Recommended", R.drawable.ic_recommend) { onOpen(PlayerPage.Recommended) },
    )
    val style = MaterialTheme.typography.labelLarge
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxWidth().padding(horizontal = 8.dp).padding(bottom = 8.dp)) {
        // Beside: each text button is its padding (12 + 16 dp), the 20 dp icon, an 8 dp gap and the label.
        val labelsWidth = with(density) { actions.sumOf { measurer.measure(it.label, style).size.width }.toDp() }
        val beside = labelsWidth + (12.dp + 20.dp + 8.dp + 16.dp) * actions.size <= maxWidth
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            actions.forEach { action -> ActionButton(action, beside) }
        }
    }
}

private class PlayerAction(val label: String, val icon: Int, val onClick: (() -> Unit)?)

@Composable
private fun ActionButton(action: PlayerAction, beside: Boolean) {
    TextButton(
        onClick = { action.onClick?.invoke() },
        enabled = action.onClick != null,
        contentPadding = if (beside) ButtonDefaults.TextButtonWithIconContentPadding else ButtonDefaults.TextButtonContentPadding,
    ) {
        val label = @Composable { Text(action.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        if (beside) {
            Icon(painterResource(action.icon), contentDescription = null, Modifier.size(20.dp))
            Spacer(Modifier.size(8.dp))
            label()
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(painterResource(action.icon), contentDescription = null, Modifier.size(20.dp))
                label()
            }
        }
    }
}

/**
 * The artists under the title, each name a link to that artist's page (which shrinks the player). Songs without artist
 * ids show the plain text.
 */
@Composable
internal fun ArtistLine(artists: String, refs: List<ArtistRef>) {
    val style = MaterialTheme.typography.bodyMedium
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    val navigation = LocalTrackNavigation.current
    if (navigation == null || refs.isEmpty()) {
        Text(artists, style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        return
    }
    val text = remember(refs, navigation, color) {
        val linkStyles = TextLinkStyles(
            style = SpanStyle(color = color),
            pressedStyle = SpanStyle(color = color, textDecoration = TextDecoration.Underline),
        )
        buildAnnotatedString {
            refs.forEachIndexed { i, ref ->
                if (i > 0) append(", ")
                withLink(LinkAnnotation.Clickable(tag = ref.id, styles = linkStyles) { navigation.openArtist(ref.id) }) { append(ref.name) }
            }
        }
    }
    Text(text, style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
}
