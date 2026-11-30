package com.thethinkers.naad.ui.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.thethinkers.naad.model.MAX_ARTWORK_PX
import com.thethinkers.naad.model.sized

/**
 * Square artwork, always loaded at [MAX_ARTWORK_PX], the largest size JioSaavn serves (1000 px and up return 404).
 * Smaller sources looked soft on dense screens: a 128 dp card is about 450 px at 3.5x. Coil scales the image down to
 * the view, so memory use stays in line with what is shown.
 */
@Composable
fun Artwork(
    url: String?,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    shape: Shape = RoundedCornerShape(6.dp),
) {
    AsyncImage(
        model = url?.sized(MAX_ARTWORK_PX),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .then(if (size.isSpecified) Modifier.size(size) else Modifier)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant, shape),
    )
}
