package com.naad.music.ui.feature.settings

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.SingletonImageLoader
import androidx.lifecycle.compose.dropUnlessResumed
import com.naad.music.AppContainer
import com.naad.music.R
import com.naad.music.data.QUALITY_CHOICES
import com.naad.music.ui.Destinations
import com.naad.music.ui.common.LocalSnackbars
import com.naad.music.ui.designsystem.ListSubheader
import com.naad.music.ui.designsystem.PageBottomPadding
import com.naad.music.ui.designsystem.RadioRow
import com.naad.music.ui.designsystem.SettingRow
import com.naad.music.ui.designsystem.SwitchRow
import com.naad.music.ui.designsystem.screenMargin
import com.naad.music.ui.feature.languages.languageLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The clear actions under "Storage & history", each confirmed in a dialog first. */
private enum class ClearAction(val question: String, val done: String) {
    // JioSaavn's questions and messages; it has no "cleared" message for the cache, nor a question for history.
    Cache("Do you want to clear cache?", "Cache cleared"),
    RecentSearches("Do you want to clear recent searches?", "Recent Searches is cleared!!"),
    RecentHistory("Do you want to clear recent history?", "History is cleared!"),
}

/**
 * Settings (Figma "Settings · Phone"), in JioSaavn's words:
 * - Playback: Autoplay, and Streaming Quality (its own page) showing the Wi-Fi and mobile-data choices;
 * - Content: Music Languages (its own page) and Explicit content (on skips explicit songs everywhere);
 * - Storage & history: Clear Cache (the saved artwork), Clear Recent Searches, Clear Recent History (Recently Played);
 * - the app's version.
 * Every change is saved at once.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(container: AppContainer, destinations: Destinations) {
    val languages by container.languages.languages.collectAsStateWithLifecycle(initialValue = emptyList())
    val autoplay by container.settings.autoplay.collectAsStateWithLifecycle()
    val quality by container.settings.quality.collectAsStateWithLifecycle()
    val skipExplicit by container.settings.skipExplicit.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbars = LocalSnackbars.current
    val scope = rememberCoroutineScope()
    var confirming by rememberSaveable { mutableStateOf<ClearAction?>(null) }
    val version = remember(context) { versionName(context) }

    Column(Modifier.fillMaxSize()) {
        SettingsTopBar("Settings", destinations.back)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = PageBottomPadding)) {
            item { ListSubheader("Playback") }
            item {
                SwitchRow(
                    title = "Autoplay",
                    subtitle = "Non-stop tunes! Continue playing similar songs when your queue ends.",
                    checked = autoplay,
                    onCheckedChange = container.settings::setAutoplay,
                )
            }
            item {
                SettingRow(
                    title = "Streaming Quality",
                    subtitle = "Wi-Fi: ${qualityName(quality.wifiKbps)} · Mobile data: ${qualityName(quality.mobileKbps)}",
                    onClick = destinations.openStreamingQuality,
                )
            }
            item { SectionDivider() }
            item { ListSubheader("Content") }
            item {
                SettingRow(
                    title = "Music Languages",
                    subtitle = languages.joinToString(", ") { languageLabel(it) },
                    onClick = destinations.openLanguages,
                )
            }
            item {
                SwitchRow(
                    title = "Explicit content",
                    subtitle = "Turn this ON to skip Explicit Content. Explicit Content is labeled with the E tag.",
                    checked = skipExplicit,
                    onCheckedChange = container.settings::setSkipExplicit,
                )
            }
            item { SectionDivider() }
            item { ListSubheader("Storage & history") }
            item {
                SettingRow("Clear Cache", subtitle = "Frees space used by saved images", onClick = { confirming = ClearAction.Cache })
            }
            item { SettingRow("Clear Recent Searches", onClick = { confirming = ClearAction.RecentSearches }) }
            item { SettingRow("Clear Recent History", onClick = { confirming = ClearAction.RecentHistory }) }
            if (version != null) {
                item {
                    Text(
                        "Version $version",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = screenMargin(), vertical = 16.dp),
                    )
                }
            }
        }
    }

    confirming?.let { action ->
        AlertDialog(
            onDismissRequest = { confirming = null },
            text = { Text(action.question) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirming = null
                        scope.launch {
                            when (action) {
                                ClearAction.Cache -> clearImageCache(context)
                                ClearAction.RecentSearches -> container.library.clearRecentSearches()
                                ClearAction.RecentHistory -> container.library.clearRecentlyPlayed()
                            }
                            snackbars?.show(action.done)
                        }
                    },
                ) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { confirming = null }) { Text("Cancel") } },
        )
    }
}

/**
 * Streaming Quality (Figma "Settings · Streaming Quality"): JioSaavn's four bitrates for Wi-Fi and for mobile data, one
 * radio group each. A new choice applies from the next song.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StreamingQualityScreen(container: AppContainer, destinations: Destinations) {
    val quality by container.settings.quality.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        SettingsTopBar("Streaming Quality", destinations.back)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = PageBottomPadding)) {
            qualityGroup("Wi-Fi", quality.wifiKbps, container.settings::setWifiKbps)
            qualityGroup("Mobile data", quality.mobileKbps, container.settings::setMobileKbps)
            item {
                Text(
                    "A new choice applies from the next song.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = screenMargin(), vertical = 16.dp),
                )
            }
        }
    }
}

private fun LazyListScope.qualityGroup(title: String, selected: Int, onSelect: (Int) -> Unit) {
    item(key = title) { ListSubheader(title) }
    items(QUALITY_CHOICES, key = { "$title-$it" }) { kbps ->
        RadioRow(
            title = qualityName(kbps),
            subtitle = qualityDetail(kbps),
            selected = kbps == selected,
            onClick = { onSelect(kbps) },
        )
    }
}

/** A plain top bar: back and the page's title. The app's scaffold already keeps the screen below the status bar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsTopBar(title: String, onBack: () -> Unit) {
    TopAppBar(
        title = { Text(title) },
        navigationIcon = {
            IconButton(onClick = dropUnlessResumed(block = onBack)) { Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back") }
        },
        windowInsets = WindowInsets(0),
    )
}

@Composable
private fun SectionDivider() {
    HorizontalDivider(Modifier.padding(horizontal = screenMargin(), vertical = 8.dp))
}

/** JioSaavn's names for its bitrates ("Super Duper High is approximately 320kbps, Really High is about 160kbps, …"). */
internal fun qualityName(kbps: Int): String = when (kbps) {
    320 -> "Super Duper High"
    160 -> "Really High"
    96 -> "Pretty High"
    48 -> "Low"
    else -> "$kbps kbps"
}

/** `320` -> `320 kbps`; the lowest says it saves data. */
internal fun qualityDetail(kbps: Int): String = if (kbps == QUALITY_CHOICES.last()) "$kbps kbps · saves data" else "$kbps kbps"

/** Empties Coil's memory and disk caches: the artwork saved while browsing. */
private suspend fun clearImageCache(context: Context) {
    val loader = SingletonImageLoader.get(context)
    loader.memoryCache?.clear()
    withContext(Dispatchers.IO) { loader.diskCache?.clear() }
}

private fun versionName(context: Context): String? = try {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName
} catch (_: Exception) {
    null
}
