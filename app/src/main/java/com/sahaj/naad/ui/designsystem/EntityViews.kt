package com.sahaj.naad.ui.designsystem

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import com.sahaj.naad.model.Artist
import com.sahaj.naad.model.MediaEntity
import com.sahaj.naad.model.Track
import com.sahaj.naad.ui.common.TrackActions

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
            shape = if (entity is Artist) CircleShape else RoundedCornerShape(8.dp),
        )
        Text(
            text = entity.titleText(),
            style = MaterialTheme.typography.bodyMedium,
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

/** A list row for any entity (search results). Songs use [TrackRow]. */
@Composable
fun EntityRow(
    entity: MediaEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    actions: TrackActions? = null,
    showLike: Boolean = true,
) {
    if (entity is Track) {
        TrackRow(entity, onClick, modifier, actions = actions, showLike = showLike)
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
            shape = if (entity is Artist) CircleShape else RoundedCornerShape(6.dp),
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
