package com.naad.music.ui.designsystem

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.carousel.CarouselDefaults
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.naad.music.model.Artist
import com.naad.music.model.MAX_ARTWORK_PX
import com.naad.music.model.MediaEntity
import com.naad.music.model.RadioStation
import com.naad.music.model.Section
import com.naad.music.model.sized

/*
 * The building blocks of every content page (Home, Album, Artist, Playlist, Mood, Podcasts), from the approved design:
 * a section header, and three row layouts chosen by JioSaavn's own layout hint ([rowLayout]).
 *
 * Rows that carry text are lazy rows sized by their content, not Material's carousel with a fixed height: text grows
 * with the system font size, and a fixed height would clip it. The image-only hero is Material's
 * [HorizontalMultiBrowseCarousel].
 */

/** Between sections, and between a header and its row (the approved design's rhythm). */
val SectionSpacing = 24.dp
val HeaderToRow = 8.dp

/** How a row of JioSaavn's is laid out. */
enum class RowLayout { Hero, Single, Double }

/**
 * The page's first row is the hero; a row JioSaavn marks as two-row (`SS_Condensed_Double`, `SS_Basic_Double`) is a
 * two-row grid; every other row is a single row.
 */
fun rowLayout(index: Int, scrollType: String?): RowLayout = when {
    index == 0 -> RowLayout.Hero
    scrollType?.contains("Double", ignoreCase = true) == true -> RowLayout.Double
    else -> RowLayout.Single
}

/** Artists and artist radio stations are round (a person); everything else is a rounded square (content). */
fun MediaEntity.isPerson(): Boolean =
    this is Artist || (this is RadioStation && kind == RadioStation.Kind.Artist)

/**
 * A section's title (Headline Small Emphasized, up to two lines) with JioSaavn's subtitle under it, and "See all" when
 * the row has a full list. The title sits on the screen margin; "See all"'s label lines up with the top bar's icons.
 */
@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, subtitle: String? = null, onSeeAll: (() -> Unit)? = null) {
    val margin = screenMargin()
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = margin, end = margin - 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.headlineSmallEmphasized, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (onSeeAll != null) {
            TextButton(onClick = onSeeAll) { Text("See all", style = MaterialTheme.typography.labelLargeEmphasized) }
        }
    }
}

/** A card: artwork, then the title (up to two lines) and the [subtitleText] line. People are round and centred. */
@Composable
fun MediaTile(entity: MediaEntity, width: Dp, shape: Shape, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val person = entity.isPerson()
    val align = if (person) TextAlign.Center else TextAlign.Start
    Column(
        modifier.width(width).clickable(onClick = onClick),
        horizontalAlignment = if (person) Alignment.CenterHorizontally else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Artwork(url = entity.imageUrl, size = width, shape = if (person) CircleShape else shape)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                entity.titleText(),
                style = MaterialTheme.typography.titleSmallEmphasized,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = align,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                entity.subtitleText(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = align,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** A single row of 152 dp cards (112 dp when every item is a person), the next card cut off to show it scrolls. */
@Composable
fun SingleRow(items: List<MediaEntity>, onClick: (MediaEntity) -> Unit, modifier: Modifier = Modifier) {
    val width = if (items.all { it.isPerson() }) 112.dp else 152.dp
    LazyRow(
        modifier,
        contentPadding = PaddingValues(horizontal = screenMargin()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // No keys: JioSaavn can list an item twice in a row, and these rows have no item animations to keep.
        items(items) { entity ->
            MediaTile(entity, width, MaterialTheme.shapes.extraLarge, onClick = { onClick(entity) })
        }
    }
}

/** Two rows of 116 dp cards that scroll together: columns of two, filled down then across, as JioSaavn orders them. */
@Composable
fun DoubleRow(items: List<MediaEntity>, onClick: (MediaEntity) -> Unit, modifier: Modifier = Modifier) {
    LazyRow(
        modifier,
        contentPadding = PaddingValues(horizontal = screenMargin()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(items.chunked(2)) { pair ->
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                pair.forEach { entity -> MediaTile(entity, 116.dp, MaterialTheme.shapes.large, onClick = { onClick(entity) }) }
            }
        }
    }
}

/** The hero's large item on a phone (Figma "Home · Phone"), and the space between its items. */
private val HeroPhoneItemWidth = 236.dp
private val HeroItemSpacing = 8.dp

/**
 * The large-item width to ask Material's multi-browse carousel for, so that a carousel [width] wide (its full width,
 * content padding included: that is the space the carousel fits its keylines to) shows one large, one medium and one
 * small item, as the Home and Podcasts frames draw it on a phone, a foldable and a tablet.
 *
 * Material balances that arrangement with the small item at its minimum and the medium item halfway between the
 * other two, so the three add up to the width exactly: `large + (large + small) / 2 + small + 2 × spacing = width`.
 * This returns that large size, but never less than the phone's approved 236 dp, so a phone (where the balanced size
 * is smaller, 224 dp on a 412 dp screen) lays out exactly as before. With a fixed 236 dp a wide carousel would
 * instead fit two large items and drop the small one.
 *
 * A row with fewer than three items still fits exactly: Material removes the keylines it has no items for and
 * re-fits the rest to the width.
 */
fun heroPreferredItemWidth(
    width: Dp,
    itemSpacing: Dp = HeroItemSpacing,
    minSmallItemWidth: Dp = CarouselDefaults.MinSmallItemSize,
): Dp {
    val balanced = (width - itemSpacing * 2 - minSmallItemWidth * 1.5f) / 1.5f
    return maxOf(HeroPhoneItemWidth, balanced)
}

/**
 * The hero: Material's multi-browse carousel (large, medium and small items, 220 dp tall, extra-large corners), and
 * under it the title and subtitle of the item in focus ([androidx.compose.material3.carousel.CarouselState.currentItem]).
 * The large item grows with the width the page gives it ([heroPreferredItemWidth]).
 */
@Composable
fun HeroCarousel(items: List<MediaEntity>, onClick: (MediaEntity) -> Unit, modifier: Modifier = Modifier) {
    val state = rememberCarouselState { items.size }
    val margin = screenMargin()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            HorizontalMultiBrowseCarousel(
                state = state,
                preferredItemWidth = heroPreferredItemWidth(maxWidth),
                itemSpacing = HeroItemSpacing,
                contentPadding = PaddingValues(horizontal = margin),
                modifier = Modifier.fillMaxWidth().height(220.dp),
            ) { index ->
                val entity = items[index]
                AsyncImage(
                    model = entity.imageUrl?.sized(MAX_ARTWORK_PX),
                    contentDescription = entity.titleText(),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .height(220.dp)
                        .maskClip(MaterialTheme.shapes.extraLarge)
                        .clickable { onClick(entity) },
                )
            }
        }
        val focused = items.getOrNull(state.currentItem)
        if (focused != null) {
            Column(Modifier.padding(horizontal = margin), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(focused.titleText(), style = MaterialTheme.typography.titleSmallEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    focused.subtitleText(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** One of JioSaavn's sections: header, then the row in the layout its position and hint give ([rowLayout]). */
@Composable
fun SectionBlock(
    section: Section,
    index: Int,
    onClick: (MediaEntity) -> Unit,
    onSeeAll: (() -> Unit)?,
    modifier: Modifier = Modifier,
    allowHero: Boolean = true,
) {
    val layout = rowLayout(index, section.scrollType).let { if (!allowHero && it == RowLayout.Hero) rowLayout(1, section.scrollType) else it }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(HeaderToRow)) {
        SectionHeader(section.title, subtitle = section.subtitle, onSeeAll = onSeeAll)
        when (layout) {
            RowLayout.Hero -> HeroCarousel(section.items, onClick)
            RowLayout.Double -> DoubleRow(section.items, onClick)
            RowLayout.Single -> SingleRow(section.items, onClick)
        }
    }
}
