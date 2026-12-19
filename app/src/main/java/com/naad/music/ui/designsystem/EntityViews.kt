package com.naad.music.ui.designsystem

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.naad.music.model.Artist
import com.naad.music.model.MediaEntity
import androidx.compose.material3.TextButton
import com.naad.music.model.RadioStation
import com.naad.music.model.Track
import com.naad.music.ui.common.TrackActions

private val CardSize = 128.dp

/** A square card for horizontal rows (home sections, artist albums). Artists are round. */
@Composable
fun EntityCard(entity: MediaEntity, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .width(CardSize)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Artwork(
            url = entity.imageUrl,
            size = CardSize,
            shape = if (entity.isRound()) CircleShape else RoundedCornerShape(8.dp),
        )
        Text(
            text = entity.titleText(),
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        // Always present, empty when there is nothing to say, so cards with and without a subtitle are the same
        // height and a row of cards doesn't change height as it scrolls.
        Text(
            text = entity.subtitleText().orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Artists, and artist radio stations, show round artwork, as in JioSaavn. */
private fun MediaEntity.isRound(): Boolean =
    this is Artist || (this is RadioStation && kind == RadioStation.Kind.Artist)

/**
 * A titled row of cards (home sections, the browse rows on Search, an artist's albums): the title, [TitleGap], then
 * the cards, scrolling sideways between the screen margins.
 */
@Composable
fun CarouselSection(
    title: String,
    entities: List<MediaEntity>,
    onClick: (MediaEntity) -> Unit,
    modifier: Modifier = Modifier,
    /** Opens the row's full list; null when JioSaavn offers none. */
    onSeeAll: (() -> Unit)? = null,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(TitleGap)) {
        if (onSeeAll == null) {
            SectionTitle(title)
        } else {
            // The button's label sits 12 dp inside it, so this keeps the label's end on the screen margin.
            Row(
                Modifier.fillMaxWidth().padding(end = screenMargin() - 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionTitle(title, Modifier.weight(1f))
                TextButton(onClick = onSeeAll) { Text("See all") }
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = screenMargin()),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(entities) { entity -> EntityCard(entity, onClick = { onClick(entity) }) }
        }
    }
}

/** A list row for any entity (search results). Songs use [TrackRow]. */
@Composable
fun EntityRow(
    entity: MediaEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    actions: TrackActions? = null,
) {
    if (entity is Track) {
        TrackRow(entity, onClick, modifier, actions = actions)
        return
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = screenMargin(), vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Artwork(
            url = entity.imageUrl,
            shape = if (entity.isRound()) CircleShape else RoundedCornerShape(6.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entity.titleText(),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            entity.subtitleText()?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
