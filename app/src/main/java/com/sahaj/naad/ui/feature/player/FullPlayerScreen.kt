package com.sahaj.naad.ui.feature.player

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
import com.sahaj.naad.ui.designsystem.screenMargin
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
import com.sahaj.naad.ui.designsystem.TrackOptionsSheet
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.material3.buttons.NextButton
import androidx.media3.ui.compose.material3.buttons.PlayPauseButton
import androidx.media3.ui.compose.material3.buttons.PreviousButton
import androidx.media3.ui.compose.material3.buttons.RepeatButton
import androidx.media3.ui.compose.material3.buttons.ShuffleButton
import androidx.media3.ui.compose.material3.indicator.DurationText
import androidx.media3.ui.compose.material3.indicator.PositionText
import androidx.media3.ui.compose.material3.indicator.ProgressSlider
import com.sahaj.naad.AppContainer
import com.sahaj.naad.R
import com.sahaj.naad.ui.common.rememberTrackActions
import com.sahaj.naad.ui.designsystem.Artwork
import com.sahaj.naad.ui.designsystem.SectionGap

/**
 * The content of the full player's bottom sheet: artwork, title, a like button, and Media3's own controls
 * (progress slider, times, previous / play-pause / next, shuffle and repeat). Those controls read and drive the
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
    // The ⋮ in the top bar opens the song's options sheet (like, play next, add to queue), as in YouTube Music.
    var optionsOpen by remember { mutableStateOf(false) }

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

    Column(
        // The sheet's own surface is the background, and it runs under the system bars. In landscape a camera cutout
        // can sit on either side, so keep clear of it horizontally.
        modifier = Modifier
            .fillMaxSize()
            .then(modifier)
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PlayerTopBar(
            onMore = { optionsOpen = true },
            onCollapse = onCollapse,
            margin = margin,
        )
        if (twoPane) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    PlayerArtwork(
                        track.imageUrl,
                        Modifier
                            .padding(start = margin, end = margin, bottom = margin)
                            .aspectRatio(1f, matchHeightConstraintsFirst = true),
                    )
                }
                Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.weight(1f))
                    PlayerControls(track.title, track.artists, mediaPlayer, margin)
                    Spacer(Modifier.weight(1f))
                    UpNextButton(nextTitle, onOpenQueue, margin)
                }
            }
        } else {
            Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                // The artwork starts just below the top bar, as in YouTube Music. It is as wide as the window allows
                // but shrinks when the window is too short, so the controls below always fit; spare height goes below
                // the controls, above Up next.
                Spacer(Modifier.height(8.dp))
                PlayerArtwork(
                    track.imageUrl,
                    Modifier
                        .weight(1f, fill = false)
                        .padding(horizontal = margin)
                        .aspectRatio(1f, matchHeightConstraintsFirst = true),
                )
                Spacer(Modifier.height(24.dp))
                PlayerControls(track.title, track.artists, mediaPlayer, margin)
            }
            UpNextButton(nextTitle, onOpenQueue, margin)
        }
    }

    if (optionsOpen) TrackOptionsSheet(track, actions, onDismiss = { optionsOpen = false })
}

/**
 * Collapse on the left (the sheet is full screen with no drag handle, so this is how the player is closed besides
 * dragging down and Back) and the ⋮ for the song's options on the right, as a top app bar has its navigation icon
 * and an action.
 * Padded below the status bar; the sheet's surface still runs under it.
 */
@Composable
private fun PlayerTopBar(onMore: () -> Unit, onCollapse: () -> Unit, margin: Dp) {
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
            // Material's large icon size (32 dp): at the standard 24 dp the chevron's glyph is only about 11 dp wide,
            // noticeably smaller than YouTube Music's (about 14 dp); at 32 dp it matches.
            Icon(
                painterResource(R.drawable.ic_keyboard_arrow_down),
                contentDescription = "Collapse player",
                modifier = Modifier.size(IconButtonDefaults.largeIconSize),
            )
        }
        IconButton(onClick = onMore) {
            Icon(painterResource(R.drawable.ic_more_vert), contentDescription = "More options")
        }
    }
}

@Composable
private fun PlayerArtwork(url: String?, modifier: Modifier) {
    Artwork(url = url, modifier = modifier, size = Dp.Unspecified, shape = RoundedCornerShape(12.dp))
}

/** Title and artist, Media3's progress slider and times, and its transport buttons. */
@OptIn(UnstableApi::class)
@Composable
private fun PlayerControls(title: String, artists: String, mediaPlayer: Player?, margin: Dp) {
    Column(Modifier.fillMaxWidth().padding(horizontal = margin)) {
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
        Text(
            artists,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }

    Spacer(Modifier.height(24.dp))

    // The slider's track starts about 2 dp inside the slider, so this puts the track itself on the margin.
    ProgressSlider(mediaPlayer, Modifier.padding(horizontal = margin - SliderTrackInset))
    Row(
        Modifier.fillMaxWidth().padding(horizontal = margin),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        val timeColor = MaterialTheme.colorScheme.onSurfaceVariant
        PositionText(mediaPlayer, color = timeColor)
        DurationText(mediaPlayer, color = timeColor)
    }

    Spacer(Modifier.height(8.dp))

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
 * The way into Up next, as YouTube Music's player has it (observed on its app): a drag handle just above the "Up next"
 * label, a little up from the bottom edge. Swiping up on this area, or tapping the label, opens the queue. With shuffle on the list
 * order isn't the play order, so the label stays generic. The upward swipe uses Compose's draggable, as the mini
 * player's does; swipes on the artwork and controls don't open the queue.
 */
@Composable
private fun UpNextButton(nextTitle: String?, onOpenQueue: () -> Unit, margin: Dp) {
    val openThresholdPx = with(LocalDensity.current) { QueueOpenDrag.toPx() }
    var dragTotal by remember { mutableFloatStateOf(0f) }
    Column(
        Modifier
            .fillMaxWidth()
            // Keeps the label one section gap clear of the bottom edge instead of sitting right on it.
            .padding(bottom = SectionGap)
            .draggable(
                state = rememberDraggableState { delta -> dragTotal += delta },
                orientation = Orientation.Vertical,
                onDragStarted = { dragTotal = 0f },
                onDragStopped = { velocity -> if (dragTotal < -openThresholdPx || velocity < -QueueOpenFling) onOpenQueue() },
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Material's drag handle as its tokens define it (32 x 4 dp, the extra-large shape, onSurfaceVariant), drawn
        // here without the 22 dp of space above and below that BottomSheetDefaults.DragHandle builds in for the top of
        // a sheet: that left a wide gap above the label. The text button below keeps its own touch area.
        Surface(
            modifier = Modifier.padding(top = 8.dp).size(width = 32.dp, height = 4.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        ) {}
        TextButton(onClick = onOpenQueue, modifier = Modifier.padding(horizontal = margin)) {
            Text(
                if (nextTitle != null) "Up next: $nextTitle" else "Up next",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** How far up the Up next area must be dragged, or how fast flung (px/s), to open the queue. */
private val QueueOpenDrag = 24.dp
private const val QueueOpenFling = 1000f


private val SliderTrackInset = 2.dp
