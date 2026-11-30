package com.thethinkers.naad.ui.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.ui.res.painterResource
import com.thethinkers.naad.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Back arrow row shown above every detail screen. */
@Composable
fun BackBar(onBack: () -> Unit, modifier: Modifier = Modifier) {
    // The arrow's glyph starts 12 dp inside its 48 dp button, so this puts the glyph on the screen margin.
    Row(modifier.fillMaxWidth().padding(start = screenMargin() - 12.dp)) {
        IconButton(onClick = onBack) {
            Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back")
        }
    }
}

/** Large artwork (500px source), title, subtitle and optional description; used by all detail screens. */
@Composable
fun DetailHeader(
    imageUrl: String?,
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    description: String? = null,
    circularArtwork: Boolean = false,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = screenMargin(), vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Artwork(
            url = imageUrl,
            size = 220.dp,
            shape = if (circularArtwork) CircleShape else RoundedCornerShape(12.dp),
        )
        Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        subtitle?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        description?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun PlayActions(onPlay: () -> Unit, onShuffle: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Row(
        // Material buttons keep 4 dp of touch area above and below the visible button, so 4 dp here gives 8 dp of
        // visible space on each side: with the header's 8 dp above and the first row's 8 dp below, the buttons sit
        // one section gap (16 dp) from both.
        modifier = modifier.fillMaxWidth().padding(horizontal = screenMargin(), vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
    ) {
        // Material's button with a leading icon: its icon size, icon-label spacing and the padding for an icon.
        Button(onClick = onPlay, enabled = enabled, contentPadding = ButtonDefaults.ButtonWithIconContentPadding) {
            ButtonIcon(R.drawable.ic_play_arrow)
            Text("Play")
        }
        // Material's elevated button has the container grey (surfaceContainerLow), the same as the search bar.
        ElevatedButton(onClick = onShuffle, enabled = enabled, contentPadding = ButtonDefaults.ButtonWithIconContentPadding) {
            ButtonIcon(R.drawable.ic_shuffle)
            Text("Shuffle")
        }
    }
}

/** The leading icon of a labelled button, at Material's button icon size and spacing. */
@Composable
private fun ButtonIcon(@DrawableRes icon: Int) {
    Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
    Spacer(Modifier.size(ButtonDefaults.IconSpacing))
}
