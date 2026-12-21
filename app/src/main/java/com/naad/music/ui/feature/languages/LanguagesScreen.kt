package com.naad.music.ui.feature.languages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.naad.music.AppContainer
import com.naad.music.R
import com.naad.music.data.LanguageStore
import com.naad.music.ui.Destinations
import com.naad.music.ui.designsystem.PageBottomPadding
import com.naad.music.ui.designsystem.screenMargin
import kotlinx.coroutines.launch

/** JioSaavn's line under the heading. */
private const val LanguagesHint = "Home, charts, new releases and radio follow the languages you pick."

/**
 * The first-launch language picker (Figma "Languages · First launch"): JioSaavn's question, its languages as filter
 * chips, and Continue, which saves the choice and opens the app. Hindi (JioSaavn's default) starts selected, and the
 * last language left can't be unselected, so Continue always has a choice to save.
 */
@Composable
fun FirstLaunchLanguagesScreen(container: AppContainer) {
    var selected by rememberSaveable { mutableStateOf(LanguageStore.DEFAULT) }
    val offered = rememberOfferedLanguages(container)
    val scope = rememberCoroutineScope()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = screenMargin()).padding(top = 48.dp),
            ) {
                Text("What languages do you listen to?", style = MaterialTheme.typography.headlineMedium)
                Hint(Modifier.padding(top = 8.dp, bottom = 16.dp))
                LanguageChips(offered, selected, onChange = { selected = it })
            }
            Row(Modifier.fillMaxWidth().padding(screenMargin()), horizontalArrangement = Arrangement.End) {
                Button(
                    onClick = { scope.launch { container.languages.set(selected) } },
                    modifier = Modifier.heightIn(min = ButtonDefaults.MediumContainerHeight),
                    contentPadding = ButtonDefaults.MediumContentPadding,
                ) { Text("Continue", style = MaterialTheme.typography.titleMedium) }
            }
        }
    }
}

/**
 * Music Languages, from Settings: the same chips under a back bar. A change is saved at once, and home, charts, new
 * releases and radio follow; the last language left can't be unselected.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguagesScreen(container: AppContainer, destinations: Destinations) {
    val chosen by remember(container) { container.languages.languages }.collectAsStateWithLifecycle(initialValue = null)
    val offered = rememberOfferedLanguages(container)
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize()) {
        // The app's scaffold already keeps the screen below the status bar.
        TopAppBar(
            title = { Text("Music Languages") },
            navigationIcon = {
                IconButton(onClick = destinations.back) { Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back") }
            },
            windowInsets = WindowInsets(0),
        )
        val selected = chosen ?: return@Column
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(start = screenMargin(), end = screenMargin(), bottom = PageBottomPadding),
        ) {
            Hint(Modifier.padding(bottom = 16.dp))
            LanguageChips(offered, selected, onChange = { scope.launch { container.languages.set(it) } })
        }
    }
}

@Composable
private fun Hint(modifier: Modifier = Modifier) {
    Text(LanguagesHint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)
}

/** JioSaavn's list of languages, or null while it loads (it falls back to a known list if the call fails). */
@Composable
private fun rememberOfferedLanguages(container: AppContainer): List<String>? =
    produceState<List<String>?>(null, container) { value = container.jioSaavn.languages() }.value

/**
 * One [FilterChip] per language, wrapping onto as many lines as needed. Anything selected that JioSaavn no longer lists
 * is shown too, so it can be unselected. [onChange] gets the new choice; unselecting the last one does nothing.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LanguageChips(offered: List<String>?, selected: List<String>, onChange: (List<String>) -> Unit) {
    if (offered == null) {
        Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) { LoadingIndicator() }
        return
    }
    val all = offered + selected.filterNot { it in offered }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        all.forEach { language ->
            val isOn = language in selected
            FilterChip(
                selected = isOn,
                onClick = { toggleLanguage(selected, language)?.let(onChange) },
                label = { Text(languageLabel(language)) },
                leadingIcon = if (isOn) {
                    { Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) }
                } else {
                    null
                },
            )
        }
    }
}

/** The choice with [language] added or removed; null when that would leave no language at all. */
internal fun toggleLanguage(selected: List<String>, language: String): List<String>? {
    val next = if (language in selected) selected - language else selected + language
    return next.ifEmpty { null }
}

/** `hindi` -> `Hindi`. */
fun languageLabel(language: String): String = language.replaceFirstChar { it.titlecase() }
