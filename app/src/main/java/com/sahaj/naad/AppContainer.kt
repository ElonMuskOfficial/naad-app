package com.sahaj.naad

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import com.sahaj.naad.data.jiosaavn.JioSaavnClient
import com.sahaj.naad.data.jiosaavn.JioSaavnJson
import com.sahaj.naad.playback.PlayerConnection
import com.sahaj.naad.playback.SaavnUriResolver
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient

/**
 * Manual DI container, created once by [NaadApplication].
 *
 * Phase 4 adds LikedSongsStore.
 */
@OptIn(UnstableApi::class)
class AppContainer(context: Context) {
    private val userAgent = "Naad/" + (versionName(context) ?: "1.0")

    /** Shared by API calls and audio streaming, so both use one connection pool. */
    val okHttpClient: OkHttpClient = OkHttpClient()

    val json: Json = JioSaavnJson

    val jioSaavn: JioSaavnClient = JioSaavnClient(
        client = okHttpClient,
        json = json,
        userAgent = userAgent,
    )

    /** What ExoPlayer streams through: `saavn:` URIs are resolved to CDN URLs just in time. No cache layer. */
    val dataSourceFactory: DataSource.Factory = ResolvingDataSource.Factory(
        OkHttpDataSource.Factory(okHttpClient).setUserAgent(userAgent),
        SaavnUriResolver(jioSaavn),
    )

    val playerConnection = PlayerConnection(context)

    private fun versionName(context: Context): String? = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    } catch (_: Exception) {
        null
    }
}
