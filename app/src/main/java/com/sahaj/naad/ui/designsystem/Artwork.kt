package com.sahaj.naad.ui.designsystem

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
import com.sahaj.naad.model.sized

/** Square artwork. Lists use 150px source images; headers and the full player pass a larger [sourcePx]. */
@Composable
fun Artwork(
    url: String?,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    sourcePx: Int = 150,
    shape: Shape = RoundedCornerShape(6.dp),
) {
    AsyncImage(
        model = url?.sized(sourcePx),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .then(if (size.isSpecified) Modifier.size(size) else Modifier)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant, shape),
    )
}
