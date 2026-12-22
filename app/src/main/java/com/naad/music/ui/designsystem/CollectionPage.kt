package com.naad.music.ui.designsystem

import android.content.Context
import android.content.Intent
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass
import com.naad.music.R
import com.naad.music.ui.common.formatCount

/*
 * The parts of an album, playlist or artist page (Figma "Album · Phone", "Playlist · Phone", "Artist · Phone"): the top
 * bar, the hero (cover, title, lines about it), the action row, and the line texts. The artist's song list and
 * "See all" pages use the same top bar.
 *
 * At expanded width (Figma "Album · Tablet") an album or playlist page has two columns: the hero and actions in a
 * 320 dp column on the left, start-aligned, and the song list beside it ([CollectionScaffold], [CollectionList]).
 */

/**
 * The header column's width on a page [pageWidth] wide, or null for one column. A page at least Material's medium
 * width (600 dp; the breakpoint applied to the page itself, since the rail and the Now Playing pane take their share
 * of the window) has two columns: a tablet beside its pane, a phone in landscape, an unfolded foldable. The song list
 * keeps at least a phone's width (360 dp) and the header column gets the rest, between 240 dp and the design's 320 dp
 * (Figma "Album · Tablet").
 */
fun sideHeaderWidth(pageWidth: Dp): Dp? =
    if (pageWidth >= TwoColumnMinWidth) (pageWidth - 360.dp).coerceIn(240.dp, 320.dp) else null

/** Whether a collection page has two columns; see [sideHeaderWidth]. */
fun collectionHasTwoColumns(pageWidth: Dp): Boolean = sideHeaderWidth(pageWidth) != null

private val TwoColumnMinWidth = 600.dp

/** Set inside [CollectionScaffold]: the header column's width on a two-column page, null on a one-column page. */
private val LocalSideHeaderWidth = staticCompositionLocalOf<Dp?> { null }

/** Set inside the header column of a two-column page: the hero and actions are start-aligned. */
private val LocalSideHeader = staticCompositionLocalOf { false }

/**
 * An album or playlist page: the [topBar] above the page's content. The top bar is told when the hero has scrolled
 * away ([rememberHeaderScrolledAway]); on a two-column page the hero stays in its own column, so never.
 *
 * Two columns or one is decided by the window's width class and the width the page actually gets
 * ([collectionHasTwoColumns]), which depends on the app shell's rail and pane, hence the [BoxWithConstraints].
 */
@Composable
fun CollectionScaffold(
    listState: LazyListState,
    topBar: @Composable (heroScrolledAway: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val headerWidth = sideHeaderWidth(maxWidth)
        val twoColumns = headerWidth != null
        val heroAway = rememberHeaderScrolledAway(listState)
        Column(Modifier.fillMaxSize()) {
            topBar(heroAway && !twoColumns)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                CompositionLocalProvider(LocalSideHeaderWidth provides headerWidth, content = content)
            }
        }
    }
}

/**
 * The page's content inside a [CollectionScaffold]. One column: [hero], [actions] and then [content], all in one list
 * ([listState]). Two columns: [hero] and [actions] in the 320 dp header column (scrolling on its own if large text
 * needs it), [content] in the list beside it.
 */
@Composable
fun CollectionList(
    listState: LazyListState,
    hero: @Composable () -> Unit,
    actions: @Composable () -> Unit,
    content: LazyListScope.() -> Unit,
) {
    val listPadding = PaddingValues(bottom = SectionSpacing)
    val headerWidth = LocalSideHeaderWidth.current
    if (headerWidth != null) {
        Row(Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .width(headerWidth)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = SectionSpacing),
            ) {
                CompositionLocalProvider(LocalSideHeader provides true) {
                    hero()
                    actions()
                }
            }
            LazyColumn(Modifier.weight(1f).fillMaxHeight(), state = listState, contentPadding = listPadding, content = content)
        }
    } else {
        LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = listPadding) {
            item(key = "hero") { hero() }
            item(key = "actions") { actions() }
            content()
        }
    }
}

/** True once the list's first item (the page's hero) has scrolled out of sight: the top bar then shows the title. */
@Composable
fun rememberHeaderScrolledAway(listState: LazyListState): Boolean {
    val away by remember(listState) { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
    return away
}

/**
 * The page's 64 dp top bar: Back, and ⋮ when there is a [menu]. Transparent over the page while the hero shows; once
 * it has scrolled away ([scrolled]) the bar turns Surface Container and shows [title], so the user still knows where
 * they are. A page without a hero (an artist's songs, "See all") shows its title all along ([showTitle]).
 *
 * Material's pinned scroll behaviour can't be used for this: it switches colour as soon as anything scrolls under the
 * bar (`overlappedFraction > 0.01`), while the design keeps the bar clear until the hero is gone. So the page says
 * when, and the colour change animates the way the bar's own does.
 */
@Composable
fun CollectionTopBar(
    title: String,
    scrolled: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    showTitle: Boolean = scrolled,
    menu: (@Composable ColumnScope.(close: () -> Unit) -> Unit)? = null,
) {
    val container by animateColorAsState(
        if (scrolled) MaterialTheme.colorScheme.surfaceContainer else Color.Transparent,
        label = "topBarContainer",
    )
    TopAppBar(
        title = {
            AnimatedVisibility(showTitle, enter = fadeIn(), exit = fadeOut()) {
                Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        modifier = modifier,
        navigationIcon = {
            IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back") }
        },
        actions = {
            if (menu != null) {
                var open by remember { mutableStateOf(false) }
                Box {
                    IconButton(onClick = { open = true }) {
                        Icon(painterResource(R.drawable.ic_more_vert), contentDescription = "More options")
                    }
                    DropdownMenu(expanded = open, onDismissRequest = { open = false }) { menu { open = false } }
                }
            }
        },
        // The app's scaffold already keeps every screen below the status bar.
        windowInsets = WindowInsets(0),
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = container,
            scrolledContainerColor = container,
            navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    )
}

/** One item of the top bar's ⋮ menu. */
@Composable
fun CollectionMenuItem(label: String, @DrawableRes icon: Int, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        onClick = onClick,
        leadingIcon = { Icon(painterResource(icon), contentDescription = null) },
    )
}

/**
 * The hero: the cover centred (240 dp with extra-large corners, or a 200 dp circle for an artist, smaller on short
 * windows), the title
 * ([titleStyle], with the verified mark for a verified artist) and the [lines] under it. In a two-column page's header
 * column the cover fills the column between its margins, its top level with the list's first row, and everything is
 * start-aligned (Figma "Album · Tablet").
 */
@Composable
fun CollectionHero(
    imageUrl: String?,
    title: String,
    modifier: Modifier = Modifier,
    circular: Boolean = false,
    verified: Boolean = false,
    titleStyle: TextStyle = MaterialTheme.typography.headlineMediumEmphasized,
    lines: @Composable ColumnScope.() -> Unit = {},
) {
    val side = LocalSideHeader.current
    val margin = screenMargin()
    val align = if (side) Alignment.Start else Alignment.CenterHorizontally
    Column(
        modifier.fillMaxWidth().padding(horizontal = margin).padding(top = if (side) 0.dp else 8.dp),
        horizontalAlignment = align,
    ) {
        Artwork(
            url = imageUrl,
            // At most 45% of the window's height, so a short window (a phone in landscape) still shows the title and
            // buttons near the top; a portrait phone and a tablet always get the design's size.
            size = minOf(
                when {
                    side -> (LocalSideHeaderWidth.current ?: 320.dp) - margin * 2
                    circular -> 200.dp
                    else -> 240.dp
                },
                LocalWindowInfo.current.containerDpSize.height * 0.45f,
            ),
            shape = if (circular) CircleShape else MaterialTheme.shapes.extraLarge,
        )
        Spacer(Modifier.size(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                title,
                style = titleStyle,
                textAlign = heroTextAlign(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (verified) {
                Icon(
                    painterResource(R.drawable.ic_verified),
                    contentDescription = "Verified",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Column(
            Modifier.padding(top = 4.dp),
            horizontalAlignment = align,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            content = lines,
        )
    }
}

/** Hero text is centred under the cover, or start-aligned in a two-column page's header column. */
@Composable
private fun heroTextAlign(): TextAlign = if (LocalSideHeader.current) TextAlign.Start else TextAlign.Center

/** The hero's first line (who made it, followers): Title Medium Emphasized. */
@Composable
fun HeroLeadLine(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMediumEmphasized,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = heroTextAlign(),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * A plain hero line (what it is, a description): Body Medium. Up to two lines, so facts like "· 47 min" wrap rather than
 * being cut off at large text sizes; [maxLines] for a description.
 */
@Composable
fun HeroLine(text: String, maxLines: Int = 2) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = heroTextAlign(),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * The action row, a Material button group (the pressed button grows, its neighbours give way): [leading] (Save to
 * Library or Follow, if any), the filled 56 dp Play button with its label, and [trailing] (Shuffle or Artist Radio).
 * In a two-column page's header column the row is start-aligned and Play comes first: Play, [trailing], [leading]
 * (Figma "Album · Tablet").
 */
@Composable
fun CollectionActions(
    onPlay: () -> Unit,
    leading: CollectionAction?,
    trailing: CollectionAction,
    modifier: Modifier = Modifier,
    playEnabled: Boolean = true,
) {
    val leadingSource = remember { MutableInteractionSource() }
    val playSource = remember { MutableInteractionSource() }
    val trailingSource = remember { MutableInteractionSource() }
    val side = LocalSideHeader.current
    Box(
        modifier.fillMaxWidth().padding(horizontal = screenMargin()),
        contentAlignment = if (side) Alignment.CenterStart else Alignment.Center,
    ) {
        ButtonGroup(
            overflowIndicator = {},
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null && !side) {
                customItem(
                    buttonGroupContent = { leading.Button(Modifier.animateWidth(leadingSource), leadingSource) },
                    menuContent = { leading.MenuItem() },
                )
            }
            customItem(
                buttonGroupContent = {
                    val height = ButtonDefaults.MediumContainerHeight
                    Button(
                        onClick = onPlay,
                        shapes = ButtonDefaults.shapesFor(height),
                        enabled = playEnabled,
                        contentPadding = ButtonDefaults.contentPaddingFor(height, hasStartIcon = true),
                        interactionSource = playSource,
                        modifier = Modifier.heightIn(min = height).animateWidth(playSource),
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_play_arrow),
                            contentDescription = null,
                            modifier = Modifier.size(ButtonDefaults.iconSizeFor(height)),
                        )
                        Spacer(Modifier.size(ButtonDefaults.iconSpacingFor(height)))
                        // One line, like the labels of Material's own group items: the press animation briefly narrows it.
                        Text("Play", style = ButtonDefaults.textStyleFor(height), maxLines = 1, softWrap = false)
                    }
                },
                menuContent = { CollectionMenuItem("Play", R.drawable.ic_play_arrow, onPlay) },
            )
            customItem(
                buttonGroupContent = { trailing.Button(Modifier.animateWidth(trailingSource), trailingSource) },
                menuContent = { trailing.MenuItem() },
            )
            if (leading != null && side) {
                customItem(
                    buttonGroupContent = { leading.Button(Modifier.animateWidth(leadingSource), leadingSource) },
                    menuContent = { leading.MenuItem() },
                )
            }
        }
    }
}

/** A button beside Play. */
sealed interface CollectionAction {
    @Composable fun Button(modifier: Modifier, interactionSource: MutableInteractionSource)

    @Composable fun MenuItem()

    /** Save to Library: an icon toggle, outlined `library_add`, filled in Primary once saved. */
    class Save(private val saved: Boolean, private val onToggle: () -> Unit) : CollectionAction {
        private val label get() = if (saved) "Remove from Library" else "Save to Library"

        @Composable
        override fun Button(modifier: Modifier, interactionSource: MutableInteractionSource) {
            IconToggleButton(
                checked = saved,
                onCheckedChange = { onToggle() },
                shapes = IconButtonDefaults.toggleableShapes(),
                colors = IconButtonDefaults.iconToggleButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    checkedContentColor = MaterialTheme.colorScheme.primary,
                ),
                interactionSource = interactionSource,
                modifier = modifier,
            ) {
                Icon(
                    painterResource(if (saved) R.drawable.ic_library_add_filled else R.drawable.ic_library_add),
                    contentDescription = label,
                )
            }
        }

        @Composable
        override fun MenuItem() = CollectionMenuItem(label, R.drawable.ic_library_add, onToggle)
    }

    /** Follow / Following: a 40 dp tonal button. */
    class Follow(private val following: Boolean, private val onToggle: () -> Unit) : CollectionAction {
        private val label get() = if (following) "Following" else "Follow"

        @Composable
        override fun Button(modifier: Modifier, interactionSource: MutableInteractionSource) {
            FilledTonalButton(
                onClick = onToggle,
                shapes = ButtonDefaults.shapes(),
                interactionSource = interactionSource,
                modifier = modifier.heightIn(min = ButtonDefaults.MinHeight),
            ) { Text(label) }
        }

        @Composable
        override fun MenuItem() = CollectionMenuItem(label, R.drawable.ic_person, onToggle)
    }

    /** A 56 dp tonal icon button (Shuffle, Artist Radio). */
    class Tonal(
        @param:DrawableRes private val icon: Int,
        private val label: String,
        private val enabled: Boolean = true,
        private val onClick: () -> Unit,
    ) : CollectionAction {
        @Composable
        override fun Button(modifier: Modifier, interactionSource: MutableInteractionSource) {
            FilledTonalIconButton(
                onClick = onClick,
                shapes = IconButtonDefaults.shapes(),
                enabled = enabled,
                interactionSource = interactionSource,
                modifier = modifier.size(IconButtonDefaults.mediumContainerSize()),
            ) { Icon(painterResource(icon), contentDescription = label) }
        }

        @Composable
        override fun MenuItem() = CollectionMenuItem(label, icon, onClick)
    }
}

/** Opens Android's share sheet with a JioSaavn page link. */
fun shareLink(context: Context, title: String, url: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, url)
    }
    context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

// --- The hero's line texts (pure, unit-tested) ---

/** "7 songs", "1 song". */
fun songCountText(count: Int): String = if (count == 1) "1 song" else "$count songs"

/**
 * A list's total length as the design writes it, to the nearest minute: "33 min", "4 hr 10 min", "2 hr". Null for
 * nothing (no lengths known).
 */
fun totalLengthText(totalSec: Int): String? {
    if (totalSec <= 0) return null
    val minutes = ((totalSec + 30) / 60).coerceAtLeast(1)
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        hours == 0 -> "$minutes min"
        rest == 0 -> "$hours hr"
        else -> "$hours hr $rest min"
    }
}

/** "110.8M Followers", "1 Follower" (JioSaavn's word). */
fun followersText(count: Long): String = if (count == 1L) "1 Follower" else "${formatCount(count)} Followers"

/** The line saying what the page is: "Album · 2025 · 7 songs · 33 min", leaving out what isn't known. */
fun collectionInfoText(kind: String, year: String?, songCount: Int, totalSec: Int): String =
    listOfNotNull(
        kind,
        year?.takeIf { it.isNotBlank() },
        songCount.takeIf { it > 0 }?.let(::songCountText),
        totalLengthText(totalSec),
    )
        // Each part keeps its words together ("47 min" never splits); the line wraps only at the dots.
        .joinToString(" · ") { it.replace(' ', NO_BREAK_SPACE) }

private const val NO_BREAK_SPACE = '\u00A0'

/** Joins the parts of a hero line that are known with " · " ("JioSaavn · 266.9K Followers"); null if none are. */
fun heroLine(vararg parts: String?): String? = parts.filterNot { it.isNullOrBlank() }.joinToString(" · ").ifEmpty { null }
