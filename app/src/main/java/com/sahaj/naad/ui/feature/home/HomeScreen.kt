package com.sahaj.naad.ui.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sahaj.naad.AppContainer
import com.sahaj.naad.data.SourceResult
import kotlinx.coroutines.launch

/**
 * Placeholder until the real home feed (Phase 3). The button is a Phase 2 test hook: it plays a
 * hard-coded album so playback can be checked before any browse screen exists. Remove in Phase 3.
 */
@Composable
fun HomeScreen(container: AppContainer) {
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Home")
        Button(onClick = {
            scope.launch {
                status = "Loading…"
                when (val result = container.jioSaavn.album(TEST_ALBUM_ID)) {
                    is SourceResult.Success -> {
                        container.playerConnection.play(result.value.tracks)
                        status = null
                    }
                    is SourceResult.Failure -> status = "Failed: ${result.error}"
                }
            }
        }) { Text("Play test album") }
        status?.let { Text(it) }
    }
}

private const val TEST_ALBUM_ID = "saavn:38845390" // Brahmastra, the album recorded as a fixture
