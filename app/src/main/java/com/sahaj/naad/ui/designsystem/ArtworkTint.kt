package com.sahaj.naad.ui.designsystem

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.sahaj.naad.model.sized
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The artwork's main colour, for tinting the player backdrop, found with AndroidX Palette (the standard way to
 * take colours from an image). Animates when the song changes, and is the caller's [neutral] colour (no tint)
 * until the artwork has loaded or if it can't be read.
 */
@Composable
fun rememberArtworkTint(url: String?, neutral: Color): Color {
    val context = LocalContext.current
    var tint by remember { mutableStateOf(neutral) }
    LaunchedEffect(url, neutral) {
        tint = if (url == null) {
            neutral
        } else {
            val request = ImageRequest.Builder(context)
                .data(url.sized(SAMPLE_SOURCE_PX))
                .size(SAMPLE_PX)
                // Palette reads pixels, which needs a software bitmap.
                .allowHardware(false)
                .build()
            val result = SingletonImageLoader.get(context).execute(request)
            val bitmap = (result as? SuccessResult)?.image?.toBitmap()
            if (bitmap == null) neutral else withContext(Dispatchers.Default) { dominantColour(bitmap, neutral) }
        }
    }
    return animateColorAsState(tint, tween(durationMillis = 500), label = "artworkTint").value
}

/**
 * The player backdrop: the theme's [surface] with a wash of [tint] at the top that fades out towards the bottom.
 * Only a part of the tint is mixed in, so the theme's text and icon colours stay readable.
 */
fun backdropBrush(tint: Color, surface: Color): Brush = Brush.verticalGradient(
    listOf(lerp(surface, tint, TINT_STRENGTH), surface),
)

/** The vibrant swatch if the cover has one, otherwise its most common colour. */
private fun dominantColour(bitmap: Bitmap, neutral: Color): Color {
    val palette = Palette.from(bitmap).generate()
    val rgb = palette.vibrantSwatch?.rgb ?: palette.dominantSwatch?.rgb ?: return neutral
    return Color(rgb)
}

private const val SAMPLE_PX = 96
private const val SAMPLE_SOURCE_PX = 150
private const val TINT_STRENGTH = 0.30f
