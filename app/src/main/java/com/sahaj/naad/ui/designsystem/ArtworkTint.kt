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
import androidx.compose.ui.platform.LocalContext
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.sahaj.naad.model.sized
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The colour behind YouTube Music's player: a dark version of the artwork's dominant colour (measured: a purple
 * cover gives #260B3F at the top, fading to 42% of that at the bottom). Animates when the song changes, and is
 * the caller's [neutral] colour until the artwork has loaded or if it can't be read.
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
                // Reading pixels needs a software bitmap.
                .allowHardware(false)
                .build()
            val result = SingletonImageLoader.get(context).execute(request)
            val bitmap = (result as? SuccessResult)?.image?.toBitmap()
            if (bitmap == null) neutral else withContext(Dispatchers.Default) { dominantTint(bitmap, neutral) }
        }
    }
    return animateColorAsState(tint, tween(durationMillis = 500), label = "artworkTint").value
}

/** The player backdrop: [tint] at the top, dimmed to 42% at the bottom. */
fun backdropBrush(tint: Color): Brush = Brush.verticalGradient(
    listOf(tint, Color(tint.red * BOTTOM_DIM, tint.green * BOTTOM_DIM, tint.blue * BOTTOM_DIM)),
)

/** Averages the pixels weighted by vividness (saturation x brightness), so a dull border doesn't win. */
private fun dominantTint(bitmap: Bitmap, neutral: Color): Color {
    val pixels = IntArray(bitmap.width * bitmap.height)
    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
    val hsv = FloatArray(3)
    var r = 0.0
    var g = 0.0
    var b = 0.0
    var total = 0.0
    for (pixel in pixels) {
        android.graphics.Color.colorToHSV(pixel, hsv)
        val weight = hsv[1] * hsv[2] + 0.01
        r += android.graphics.Color.red(pixel) * weight
        g += android.graphics.Color.green(pixel) * weight
        b += android.graphics.Color.blue(pixel) * weight
        total += weight
    }
    if (total == 0.0) return neutral
    android.graphics.Color.RGBToHSV((r / total).toInt(), (g / total).toInt(), (b / total).toInt(), hsv)
    val saturation = hsv[1].coerceAtMost(MAX_SATURATION)
    // Brightness stays low so white text and controls stay readable; greyer covers get a darker backdrop.
    val value = 0.15f + 0.10f * (hsv[1] / 0.5f).coerceAtMost(1f)
    return Color.hsv(hsv[0], saturation, value)
}

private const val SAMPLE_PX = 32
private const val SAMPLE_SOURCE_PX = 150
private const val MAX_SATURATION = 0.85f
private const val BOTTOM_DIM = 0.42f
