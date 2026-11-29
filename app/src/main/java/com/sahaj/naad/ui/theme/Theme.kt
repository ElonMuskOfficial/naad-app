package com.sahaj.naad.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/**
 * The app is dark only: there is no light scheme and no switching with the system setting. On Android 12 and
 * later the dark scheme takes its colours from the wallpaper (dynamic colour); older phones get Material's
 * baseline dark scheme. Components take their colours from the theme, so none are set anywhere else.
 */
@Composable
fun NaadTheme(content: @Composable () -> Unit) {
    val colorScheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicDarkColorScheme(LocalContext.current)
    } else {
        darkColorScheme()
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content,
    )
}
