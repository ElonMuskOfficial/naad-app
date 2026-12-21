package com.naad.music.ui.feature.player

import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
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
import com.naad.music.ui.designsystem.TrackOptionsSheet

/** Now Playing's side margin (the approved design): wider than lists' 16 dp, for a calmer full-screen layout. */
private val PlayerMargin = 24.dp

/**
 * Now Playing (Figma "Now Playing · Phone" and its states), Material 3 Expressive:
 * - top bar: collapse, "Playing from" with the queue's source, and the song's options (⋮);
 * - the cover (extra-large-increased corners), the title (scrolls when long), the artists (each a link) and Like;
 * - Media3's [ProgressSlider] (Material's slider) and the times;
 * - Shuffle and Repeat as toggle buttons, Previous and Next as 56 dp tonal buttons, and Play / Pause as the large wide
 *   filled toggle button: round when paused, a rounded square while playing (its checked shape);
 * - Lyrics (disabled when JioSaavn says the song has none), Queue and Recommended.
 * Spare height is shared above the cover and below the controls, so the screen stays balanced on any phone. The
 * controls' logic is Media3's own button states.
 */
@OptIn(UnstableApi::class)
@Composable
fun FullPlayerScreen(
    container: AppContainer,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by container.playerConnection.state.collectAsStateWithLifecycle()
    val player by container.playerConnection.player.collectAsStateWithLifecycle()
    val likedIds by container.likedSongs.likedIds.collectAsStateWithLifecycle()
    val actions = rememberTrackActions(container)
    var optionsOpen by remember { mutableStateOf(false) }
    // Lyrics, Queue or Recommended, shown in place of the player; Back (or the arrow, or the mini player) returns.
    var page by rememberSaveable { mutableStateOf<PlayerPage?>(null) }
    BackHandler(enabled = page != null) { page = null }

    val track = state.track
    if (track == null) {
        // Nothing left to show (the queue ended or the service stopped): close ourselves.
        LaunchedEffect(Unit) { onCollapse() }
        return
    }

    page?.let { open ->
        PlayerSubPage(open, container, onBack = { page = null }) {
            when (open) {
                PlayerPage.Lyrics -> LyricsPage(track, container.jioSaavn, player)
                PlayerPage.Queue -> QueuePage(container)
                PlayerPage.Recommended -> RecommendedPage(track, container)
            }
        }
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
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = PlayerMargin),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))
            // As wide as the margins allow, but it shrinks on a short window so the controls always fit.
            Artwork(
                url = track.imageUrl,
                size = Dp.Unspecified,
                shape = MaterialTheme.shapes.extraLargeIncreased,
                modifier = Modifier.weight(10f, fill = false).aspectRatio(1f, matchHeightConstraintsFirst = true),
            )
            Spacer(Modifier.height(24.dp))
            TitleRow(track, liked = track.id in likedIds, onLike = { actions.toggleLike(track) })
            Spacer(Modifier.height(16.dp))
            Seek(player)
            Spacer(Modifier.height(8.dp))
            Controls(player)
            Spacer(Modifier.weight(1f))
        }
        BottomActions(
            onLyrics = if (track.hasLyrics == false) null else ({ page = PlayerPage.Lyrics }),
            onQueue = { page = PlayerPage.Queue },
            onRecommended = { page = PlayerPage.Recommended },
        )
    }

    if (optionsOpen) TrackOptionsSheet(track, actions, onDismiss = { optionsOpen = false })
}

/** Collapse, "Playing from <source>" in the middle, and ⋮; below the status bar (the sheet runs under it). */
@Composable
private fun PlayerTopBar(source: String?, onCollapse: () -> Unit, onMore: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().height(64.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onCollapse) { Icon(painterResource(R.drawable.ic_keyboard_arrow_down), contentDescription = "Collapse") }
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
        IconToggleButton(checked = liked, onCheckedChange = { onLike() }) {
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
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        IconToggleButton(
            checked = shuffle.shuffleOn,
            onCheckedChange = { shuffle.onClick() },
            enabled = shuffle.isEnabled,
            shapes = IconButtonDefaults.toggleableShapes(),
            colors = toggleColors,
        ) { Icon(painterResource(R.drawable.ic_shuffle), contentDescription = "Shuffle") }
        FilledTonalIconButton(
            onClick = previous::onClick,
            enabled = previous.isEnabled,
            modifier = Modifier.size(IconButtonDefaults.mediumContainerSize()),
        ) { Icon(painterResource(R.drawable.ic_skip_previous), contentDescription = "Previous") }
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
            modifier = Modifier.size(IconButtonDefaults.largeContainerSize(IconButtonDefaults.IconButtonWidthOption.Wide)),
        ) {
            Icon(
                painterResource(if (playPause.showPlay) R.drawable.ic_play_arrow else R.drawable.ic_pause),
                contentDescription = if (playPause.showPlay) "Play" else "Pause",
                modifier = Modifier.size(IconButtonDefaults.largeIconSize),
            )
        }
        FilledTonalIconButton(
            onClick = next::onClick,
            enabled = next.isEnabled,
            modifier = Modifier.size(IconButtonDefaults.mediumContainerSize()),
        ) { Icon(painterResource(R.drawable.ic_skip_next), contentDescription = "Next") }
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

/** Lyrics, Queue and Recommended (JioSaavn's names), as text buttons with icons along the bottom. */
@Composable
private fun BottomActions(onLyrics: (() -> Unit)?, onQueue: () -> Unit, onRecommended: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = PlayerMargin - 16.dp, end = PlayerMargin - 16.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        ActionButton("Lyrics", R.drawable.ic_lyrics, onLyrics)
        ActionButton("Queue", R.drawable.ic_queue_music, onQueue)
        ActionButton("Recommended", R.drawable.ic_recommend, onRecommended)
    }
}

@Composable
private fun ActionButton(label: String, icon: Int, onClick: (() -> Unit)?) {
    TextButton(onClick = { onClick?.invoke() }, enabled = onClick != null) {
        Icon(painterResource(icon), contentDescription = null, Modifier.size(20.dp))
        Spacer(Modifier.size(8.dp))
        Text(label)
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
