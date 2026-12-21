package com.naad.music.ui.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.naad.music.model.Track

/**
 * A song row (the design's list item): 56 dp artwork with small corners, the title in Body Large Emphasized and all
 * the main artists in Body Medium, and an optional trailing 48 dp button ([trailing]). At least 72 dp tall, taller when
 * the text is larger.
 *
 * [highlighted] marks the playing song: a Secondary Container background inset 4 dp from both edges, with the padding
 * inside reduced by the same 4 dp so the artwork, text and button stay on the same keylines as the other rows.
 */
@Composable
fun SongListItem(
    track: Track,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    subtitle: String = track.artists,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val margin = screenMargin()
    val inset = if (highlighted) 4.dp else 0.dp
    val titleColor = if (highlighted) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface
    val subtitleColor = if (highlighted) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = inset)
            .then(
                if (highlighted) Modifier.background(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.large) else Modifier,
            )
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 72.dp)
            .padding(
                start = margin - inset,
                // A trailing button is 48 dp around a 24 dp icon: its icon then sits on the margin.
                end = (if (trailing != null) margin - 12.dp else margin) - inset,
                top = 8.dp,
                bottom = 8.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (leading != null) leading() else Artwork(url = track.imageUrl, size = 56.dp, shape = MaterialTheme.shapes.small)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(track.title, style = MaterialTheme.typography.bodyLargeEmphasized, color = titleColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotEmpty()) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = subtitleColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        trailing?.invoke(this)
    }
}

/** A small heading inside a list ("Now Playing", "Up Next"): Title Small Emphasized on the margin, muted. */
@Composable
fun ListSubheader(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmallEmphasized,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.fillMaxWidth().padding(start = screenMargin(), end = screenMargin(), top = 16.dp, bottom = 8.dp),
    )
}
