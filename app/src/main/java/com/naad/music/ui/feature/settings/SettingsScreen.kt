package com.naad.music.ui.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.naad.music.AppContainer
import com.naad.music.data.QUALITY_CHOICES
import com.naad.music.ui.Destinations
import com.naad.music.ui.designsystem.BackBar
import com.naad.music.ui.designsystem.PageBottomPadding
import com.naad.music.ui.designsystem.SectionGap
import com.naad.music.ui.designsystem.SectionTitle
import com.naad.music.ui.designsystem.screenMargin
import com.naad.music.ui.feature.languages.languageLabel

/**
 * Settings: music languages (their own page), autoplay, and the streaming quality on Wi-Fi and on mobile data. Every
 * change is saved at once; a new quality applies from the next song.
 */
@Composable
fun SettingsScreen(container: AppContainer, destinations: Destinations) {
    val languages by container.languages.languages.collectAsStateWithLifecycle(initialValue = emptyList())
    val autoplay by container.settings.autoplay.collectAsStateWithLifecycle()
    val quality by container.settings.quality.collectAsStateWithLifecycle()
    val rowColors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface)

    Column(Modifier.fillMaxSize()) {
        BackBar(destinations.back)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = PageBottomPadding)) {
            item {
                Text(
                    "Settings",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(horizontal = screenMargin(), vertical = 8.dp),
                )
            }
            item {
                ListItem(
                    headlineContent = { Text("Music languages") },
                    supportingContent = { Text(languages.joinToString(", ") { languageLabel(it) }) },
                    colors = rowColors,
                    modifier = Modifier.selectable(selected = false, role = Role.Button, onClick = destinations.openLanguages),
                )
            }
            item {
                ListItem(
                    headlineContent = { Text("Autoplay") },
                    supportingContent = { Text("When the queue ends, keep playing similar songs") },
                    trailingContent = { Switch(checked = autoplay, onCheckedChange = null) },
                    colors = rowColors,
                    modifier = Modifier.toggleable(value = autoplay, role = Role.Switch, onValueChange = container.settings::setAutoplay),
                )
            }
            qualityChoices("Audio quality on Wi-Fi", quality.wifiKbps, container.settings::setWifiKbps)
            qualityChoices("Audio quality on mobile data", quality.mobileKbps, container.settings::setMobileKbps)
        }
    }
}

/** A titled group of the bitrates on offer, one selectable row each. */
private fun androidx.compose.foundation.lazy.LazyListScope.qualityChoices(title: String, selected: Int, onSelect: (Int) -> Unit) {
    item { SectionTitle(title, Modifier.padding(top = SectionGap, bottom = 4.dp)) }
    items(QUALITY_CHOICES, key = { "$title-$it" }) { kbps ->
        ListItem(
            headlineContent = { Text(qualityLabel(kbps)) },
            leadingContent = { RadioButton(selected = kbps == selected, onClick = null) },
            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.selectable(selected = kbps == selected, role = Role.RadioButton, onClick = { onSelect(kbps) }),
        )
    }
}

/** `320` -> `Very high · 320 kbps`. */
internal fun qualityLabel(kbps: Int): String = when (kbps) {
    320 -> "Very high · 320 kbps"
    160 -> "High · 160 kbps"
    96 -> "Normal · 96 kbps"
    48 -> "Low · 48 kbps (saves data)"
    else -> "$kbps kbps"
}
