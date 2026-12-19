package com.naad.music.ui.feature.player

import androidx.annotation.OptIn
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.media3.common.Player
import androidx.window.core.layout.WindowSizeClass
import com.naad.music.ui.designsystem.screenMargin
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.naad.music.ui.designsystem.TrackOptionsSheet
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import com.naad.music.model.ArtistRef
import com.naad.music.model.Track
import com.naad.music.ui.common.LocalTrackNavigation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.ui.compose.indicators.TimeText
import androidx.media3.ui.compose.material3.buttons.NextButton
import androidx.media3.ui.compose.material3.buttons.PlayPauseButton
import androidx.media3.ui.compose.material3.buttons.PreviousButton
import androidx.media3.ui.compose.material3.buttons.RepeatButton
import androidx.media3.ui.compose.material3.buttons.ShuffleButton
import com.naad.music.AppContainer
import com.naad.music.R
import com.naad.music.ui.common.rememberTrackActions
import com.naad.music.ui.designsystem.Artwork
import com.naad.music.ui.designsystem.SectionGap

/**
 * The content of the full player's bottom sheet: artwork, title, a like button, and Media3's own controls
 * (seek bar, times, previous / play-pause / next, shuffle and repeat). Those controls read and drive the
 * player themselves, so there is no seek or button state to keep here. The sheet around it is full screen and
 * supplies dragging down to close and the back gesture.
 */
@OptIn(UnstableApi::class)
@Composable
fun FullPlayerScreen(
    container: AppContainer,
    onCollapse: () -> Unit,
    onOpenQueue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by container.playerConnection.state.collectAsStateWithLifecycle()
    val mediaPlayer by container.playerConnection.player.collectAsStateWithLifecycle()
    val actions = rememberTrackActions(container)
    // The ⋮ in the top bar opens the song's options sheet (like, play next, add to queue).
    var optionsOpen by remember { mutableStateOf(false) }
    var lyricsOpen by remember { mutableStateOf(false) }
    var relatedOpen by remember { mutableStateOf(false) }

    val track = state.track
    if (track == null) {
        // Nothing left to show (the queue ended or the service stopped): close ourselves.
        LaunchedEffect(Unit) { onCollapse() }
        return
    }

    val margin = screenMargin()
    // Material's breakpoints: one pane on compact and medium windows, two from the expanded width (840 dp) up. A window
    // too short for artwork above the controls (a phone in landscape) also gets two panes, artwork beside controls.
    val sizeClass = currentWindowAdaptiveInfoV2().windowSizeClass
    val twoPane = sizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND) ||
        !sizeClass.isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND)
    val nextTitle = if (state.shuffle) null else state.queue.getOrNull(state.currentIndex + 1)?.track?.title

    // The sheet's own surface is the background, and it runs under the system bars. In landscape a camera cutout can
    // sit on either side, so keep clear of it horizontally.
    val frame = Modifier
        .fillMaxSize()
        .then(modifier)
        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))

    if (twoPane) {
        // A phone in landscape is only about 350 dp tall, too short for a full-width top bar above the controls plus
        // the Up next area below them. So the bar is split: the collapse chevron sits above the artwork, and the ⋮
        // moves onto the title row, which gives the controls' pane the whole height below the status bar.
        Row(frame) {
            Column(Modifier.weight(1f).fillMaxHeight()) {
                PlayerTopBar(onMore = null, onCollapse = onCollapse, margin = margin)
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    PlayerArtwork(
                        track.imageUrl,
                        Modifier
                            .padding(start = margin, end = margin, bottom = margin)
                            .aspectRatio(1f, matchHeightConstraintsFirst = true),
                    )
                }
            }
            Column(
                Modifier.weight(1f).fillMaxHeight().statusBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.weight(1f))
                PlayerControls(
                    track.title,
                    track.artists,
                    track.artistRefs,
                    mediaPlayer,
                    margin,
                    onMore = { optionsOpen = true },
                    titleGap = 16.dp,
                )
                Spacer(Modifier.weight(1f))
                UpNextButton(nextTitle, onOpenQueue, lyricsAction(track) { lyricsOpen = true }, { relatedOpen = true }, margin, bottomGap = 8.dp)
            }
        }
    } else {
        Column(frame, horizontalAlignment = Alignment.CenterHorizontally) {
            PlayerTopBar(
                onMore = { optionsOpen = true },
                onCollapse = onCollapse,
                margin = margin,
            )
            Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                // The artwork starts just below the top bar. It is as wide as the window allows but shrinks when the
                // window is too short, so the controls below always fit; spare height goes below the controls.
                Spacer(Modifier.height(8.dp))
                PlayerArtwork(
                    track.imageUrl,
                    Modifier
                        .weight(1f, fill = false)
                        .padding(horizontal = margin)
                        .aspectRatio(1f, matchHeightConstraintsFirst = true),
                )
                Spacer(Modifier.height(24.dp))
                PlayerControls(track.title, track.artists, track.artistRefs, mediaPlayer, margin)
            }
            UpNextButton(nextTitle, onOpenQueue, lyricsAction(track) { lyricsOpen = true }, { relatedOpen = true }, margin)
        }
    }

    if (optionsOpen) TrackOptionsSheet(track, actions, onDismiss = { optionsOpen = false })
    if (lyricsOpen) LyricsSheet(track, container.jioSaavn, mediaPlayer, onDismiss = { lyricsOpen = false })
    if (relatedOpen) RelatedSheet(track, container, onDismiss = { relatedOpen = false })
}

/**
 * Collapse on the left (the sheet is full screen with no drag handle, so this is how the player is closed besides
 * dragging down and Back) and the ⋮ for the song's options on the right, as a top app bar has its navigation icon
 * and an action.
 * Padded below the status bar; the sheet's surface still runs under it. With [onMore] null (the two-pane layout,
 * where the ⋮ is on the title row) only the chevron is shown.
 */
@Composable
private fun PlayerTopBar(onMore: (() -> Unit)?, onCollapse: () -> Unit, margin: Dp) {
    Row(
        // Each icon sits in a 48 dp button. The chevron, at Material's large icon size, starts about 17 dp inside its
        // button and the ⋮'s dots about 22 dp, so these paddings bring the glyphs as close to the screen margin as
        // the buttons allow.
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = (margin - 17.dp).coerceAtLeast(0.dp), end = (margin - 22.dp).coerceAtLeast(0.dp)),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onCollapse) {
            // Material's large icon size (32 dp): the chevron's glyph is narrow, and too small at 24 dp.
            Icon(
                painterResource(R.drawable.ic_keyboard_arrow_down),
                contentDescription = "Collapse player",
                modifier = Modifier.size(IconButtonDefaults.largeIconSize),
            )
        }
        if (onMore != null) MoreButton(onMore)
    }
}

@Composable
private fun MoreButton(onMore: () -> Unit) {
    IconButton(onClick = onMore) {
        Icon(painterResource(R.drawable.ic_more_vert), contentDescription = "More options")
    }
}

@Composable
private fun PlayerArtwork(url: String?, modifier: Modifier) {
    Artwork(url = url, modifier = modifier, size = Dp.Unspecified, shape = RoundedCornerShape(12.dp))
}

/**
 * Title and artist, the seek bar ([PlayerProgressBar]) and times, and its transport buttons. With [onMore] set, the song's ⋮
 * sits at the end of the title row (the two-pane layout has no top bar over the controls). [titleGap] is the space
 * between the title and the slider.
 */
@OptIn(UnstableApi::class)
@Composable
private fun PlayerControls(
    title: String,
    artists: String,
    artistRefs: List<ArtistRef>,
    mediaPlayer: Player?,
    margin: Dp,
    onMore: (() -> Unit)? = null,
    titleGap: Dp = 24.dp,
) {
    Row(
        Modifier
            .fillMaxWidth()
            // The ⋮'s dots sit about 22 dp inside its 48 dp button, as in the top bar.
            .padding(start = margin, end = if (onMore != null) (margin - 22.dp).coerceAtLeast(0.dp) else margin),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            // A long title scrolls instead of being cut off.
            Text(
                title,
                modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE),
                style = MaterialTheme.typography.titleLarge,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
            )
            ArtistLine(artists, artistRefs)
        }
        if (onMore != null) MoreButton(onMore)
    }

    Spacer(Modifier.height(titleGap))

    // Spacing and sizes measured from YouTube Music's player: about 12 dp from the line to the times, 12 sp times,
    // and about 5 dp from the times to the buttons.
    PlayerProgressBar(mediaPlayer, Modifier.padding(horizontal = margin))
    PlayerTimes(mediaPlayer, Modifier.fillMaxWidth().padding(horizontal = margin))

    Spacer(Modifier.height(1.dp))

    Row(
        // Shuffle and repeat are 48 dp buttons whose icons start about 16 dp inside, so this puts the icons' edges on
        // the margin.
        Modifier.fillMaxWidth().padding(horizontal = (margin - 16.dp).coerceAtLeast(0.dp)),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ShuffleButton(mediaPlayer)
        PreviousButton(mediaPlayer, Modifier.size(56.dp), iconSize = 36.dp)
        PlayPauseButton(
            mediaPlayer,
            Modifier.size(72.dp),
            iconSize = 40.dp,
            colors = IconButtonDefaults.filledIconButtonColors(),
        )
        NextButton(mediaPlayer, Modifier.size(56.dp), iconSize = 36.dp)
        RepeatButton(mediaPlayer)
    }
}

/**
 * The way into Up next: a drag handle just above the "Up next" label, a little up from the bottom edge. Swiping up on
 * this area, or tapping the label, opens the queue; swipes on the artwork and controls don't. With shuffle on the list
 * order isn't the play order, so the label stays generic. Lyrics and Related sit beside it, as YouTube Music's tabs do.
 */
@Composable
private fun UpNextButton(
    nextTitle: String?,
    onOpenQueue: () -> Unit,
    /** Null hides Lyrics, for a song JioSaavn says has none. */
    onOpenLyrics: (() -> Unit)?,
    onOpenRelated: () -> Unit,
    margin: Dp,
    bottomGap: Dp = SectionGap,
) {
    val openThresholdPx = with(LocalDensity.current) { QueueOpenDrag.toPx() }
    var dragTotal by remember { mutableFloatStateOf(0f) }
    Column(
        Modifier
            .fillMaxWidth()
            // Keeps the label clear of the bottom edge (one section gap, less in the short two-pane layout).
            .padding(bottom = bottomGap)
            .draggable(
                state = rememberDraggableState { delta -> dragTotal += delta },
                orientation = Orientation.Vertical,
                onDragStarted = { dragTotal = 0f },
                onDragStopped = { velocity -> if (dragTotal < -openThresholdPx || velocity < -QueueOpenFling) onOpenQueue() },
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Material's drag handle as its tokens define it (32 x 4 dp, the extra-large shape, onSurfaceVariant), without
        // the 22 dp of space above and below that BottomSheetDefaults.DragHandle builds in for the top of a sheet.
        Surface(
            modifier = Modifier.padding(top = 8.dp).size(width = 32.dp, height = 4.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        ) {}
        Row(Modifier.padding(horizontal = margin), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onOpenQueue, modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    if (nextTitle != null) "Up next: $nextTitle" else "Up next",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onOpenLyrics != null) TextButton(onClick = onOpenLyrics) { Text("Lyrics") }
            TextButton(onClick = onOpenRelated) { Text("Related") }
        }
    }
}

/**
 * Lyrics is offered unless JioSaavn says the song has none (`has_lyrics` false has meant no lyrics every time it was
 * checked); when it says yes, or isn't known, the sheet may still say "No lyrics".
 */
private fun lyricsAction(track: Track, open: () -> Unit): (() -> Unit)? = if (track.hasLyrics == false) null else open

/** How far up the Up next area must be dragged, or how fast flung (px/s), to open the queue. */
private val QueueOpenDrag = 24.dp
private const val QueueOpenFling = 1000f

/**
 * Position on the left, length on the right, under the seek bar. Media3's own `PositionText`/`DurationText` fix their
 * text style, so this draws the same two strings (Media3's formatter, its once-a-second updates) at 12 sp, the size
 * YouTube Music uses. Tabular digits keep the numbers from shifting as they change.
 */
@OptIn(UnstableApi::class)
@Composable
private fun PlayerTimes(mediaPlayer: Player?, modifier: Modifier = Modifier) {
    TimeText(mediaPlayer) {
        val style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")
        val color = MaterialTheme.colorScheme.onSurfaceVariant
        Row(modifier, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(Util.getStringForTime(currentPositionMs), style = style, color = color, maxLines = 1)
            Text(Util.getStringForTime(durationMs), style = style, color = color, maxLines = 1)
        }
    }
}

/**
 * The artists under the title. As in YouTube Music, each name is its own link to that artist's page (which shrinks
 * the player). Songs without artist ids (the API gave none, or saved before ids were kept) show the plain text.
 */
@Composable
internal fun ArtistLine(artists: String, refs: List<ArtistRef>) {
    val style = MaterialTheme.typography.bodyLarge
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
                withLink(LinkAnnotation.Clickable(tag = ref.id, styles = linkStyles) { navigation.openArtist(ref.id) }) {
                    append(ref.name)
                }
            }
        }
    }
    Text(text, style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
}
