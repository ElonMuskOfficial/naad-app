package com.naad.music.ui.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The small "E" square before a song's artists when JioSaavn marks it explicit, as YouTube Music and JioSaavn show it. */
@Composable
fun ExplicitBadge(modifier: Modifier = Modifier) {
    Box(
        modifier
            .padding(end = 4.dp)
            .size(14.dp)
            .background(MaterialTheme.colorScheme.onSurfaceVariant, RoundedCornerShape(2.dp))
            .semantics { contentDescription = "Explicit" },
        contentAlignment = Alignment.Center,
    ) {
        Text("E", color = MaterialTheme.colorScheme.surface, fontSize = 10.sp, lineHeight = 10.sp, fontWeight = FontWeight.Bold)
    }
}
