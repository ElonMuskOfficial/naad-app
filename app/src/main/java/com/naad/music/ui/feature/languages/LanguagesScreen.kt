package com.naad.music.ui.feature.languages

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import com.naad.music.AppContainer
import com.naad.music.data.LanguageStore
import com.naad.music.ui.Destinations
import com.naad.music.ui.designsystem.BackBar
import com.naad.music.ui.designsystem.PageBottomPadding
import com.naad.music.ui.designsystem.screenMargin
import kotlinx.coroutines.launch

/**
 * Music languages, as in JioSaavn: pick one or more, and home, charts, new releases and radio follow. The list of
 * languages comes from JioSaavn; the choice is saved at once. The last one left can't be unticked.
 */
@Composable
fun LanguagesScreen(container: AppContainer, destinations: Destinations) {
    val chosen by remember(container) { container.languages.languages }.collectAsStateWithLifecycle(initialValue = null)
    val offered by produceState<List<String>?>(null, container) { value = container.jioSaavn.languages() }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize()) {
        BackBar(destinations.back)
        val selected = chosen ?: return@Column
        // Anything chosen that JioSaavn no longer lists stays visible, so it can be unticked.
        val all = (offered ?: LanguageStore.DEFAULT).let { list -> list + selected.filterNot { it in list } }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = PageBottomPadding)) {
            item {
                Column(Modifier.padding(horizontal = screenMargin(), vertical = 8.dp)) {
                    Text("Music languages", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Home, charts, new releases and radio follow the languages you pick.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(all, key = { it }) { language ->
                val isOn = language in selected
                val toggle = {
                    val next = if (isOn) selected - language else selected + language
                    if (next.isNotEmpty()) scope.launch { container.languages.set(next) }
                }
                ListItem(
                    headlineContent = { Text(languageLabel(language)) },
                    trailingContent = { Checkbox(checked = isOn, onCheckedChange = null) },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.toggleable(value = isOn, role = Role.Checkbox, onValueChange = { toggle() }),
                )
            }
        }
    }
}

/** `hindi` -> `Hindi`. */
fun languageLabel(language: String): String = language.replaceFirstChar { it.titlecase() }
