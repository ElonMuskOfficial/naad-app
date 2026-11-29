package com.sahaj.naad.ui.designsystem

import androidx.compose.ui.res.painterResource
import com.sahaj.naad.R
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun LikeButton(liked: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier, buttonSize: Dp = 40.dp) {
    IconButton(onClick = onToggle, modifier = modifier.size(buttonSize)) {
        Icon(
            painter = painterResource(if (liked) R.drawable.ic_favorite_filled else R.drawable.ic_favorite),
            contentDescription = if (liked) "Remove from liked songs" else "Add to liked songs",
            // YouTube Music draws every icon white: liked is the filled heart, not a colour.
            tint = MaterialTheme.colorScheme.onSurface,
        )
    }
}
