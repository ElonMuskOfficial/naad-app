package com.naad.music.ui.designsystem

import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.naad.music.R

/** The round Naad mark (a red disc with a white sound-wave). */
@Composable
fun NaadLogo(modifier: Modifier = Modifier, size: Dp = 32.dp) {
    Image(
        painter = painterResource(R.drawable.ic_naad_logo),
        contentDescription = null,
        modifier = modifier.size(size),
    )
}

/**
 * The heading at the top of Home: the round mark on the left with a bold wordmark beside it. It is the first
 * item of the feed, so it scrolls away with it.
 */
@Composable
fun NaadHeader(modifier: Modifier = Modifier, onLanguages: (() -> Unit)? = null) {
    Row(
        // The languages button's glyph sits 12 dp inside its 48 dp button, so it lines up with the screen margin.
        modifier = modifier.fillMaxWidth().padding(start = screenMargin(), end = if (onLanguages != null) screenMargin() - 12.dp else screenMargin()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        NaadLogo(size = 32.dp)
        Text(
            text = "Naad",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Bold,
                // Tight tracking gives the heavy, compact look of a wordmark rather than a title.
                letterSpacing = (-1).sp,
            ),
            color = MaterialTheme.colorScheme.onBackground,
        )
        if (onLanguages != null) {
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onLanguages) {
                Icon(painterResource(R.drawable.ic_language), contentDescription = "Music languages")
            }
        }
    }
}
