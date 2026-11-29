package com.sahaj.naad.ui.designsystem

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
import com.sahaj.naad.R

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
 * The bar pinned to the top of Home, laid out like YouTube Music's: the round mark on the left with a
 * bold wordmark beside it. (The name is read by screen readers as one heading.)
 */
@Composable
fun NaadHeader(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        NaadLogo(size = 34.dp)
        Text(
            text = "Naad",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Bold,
                // Tight tracking gives the heavy, compact look of a wordmark rather than a title.
                letterSpacing = (-1).sp,
            ),
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}
