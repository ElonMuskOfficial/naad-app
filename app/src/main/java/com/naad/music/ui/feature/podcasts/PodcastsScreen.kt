package com.naad.music.ui.feature.podcasts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Temporary: the Podcasts tab exists from Phase 6.1 (the four-tab shell), and its real screen (podcast home with
 * JioSaavn's modules) is built in Phase 6.3. Nothing is released before that.
 */
@Composable
fun PodcastsScreen(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Podcasts", style = MaterialTheme.typography.headlineMediumEmphasized)
        Text(
            "Podcasts arrive in a later step of this update.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
