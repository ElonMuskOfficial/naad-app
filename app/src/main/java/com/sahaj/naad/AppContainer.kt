package com.sahaj.naad

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.BitmapLoader
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSourceBitmapLoader
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import com.sahaj.naad.data.LikedSongsStore
import com.sahaj.naad.data.QueueStateStore
import com.sahaj.naad.data.jiosaavn.JioSaavnClient
import com.sahaj.naad.data.jiosaavn.JioSaavnJson
import com.sahaj.naad.model.Track
import com.sahaj.naad.playback.PlayerConnection
import com.sahaj.naad.playback.SaavnUriResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient

/**
 * Manual DI container, created once by [NaadApplication].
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

    /** Loads the artwork Media3's mini controller shows (it takes the artwork URI from the song's metadata). */
    val bitmapLoader: BitmapLoader = DataSourceBitmapLoader.Builder(context).build()

    /** Lives as long as the process; owns the liked-songs DataStore and fire-and-forget writes to it. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val likedSongs: LikedSongsStore = LikedSongsStore.create(context, appScope)

    /** The queue and playing position, written by the playback service and read back when it starts. */
    val queueState: QueueStateStore = QueueStateStore.create(context, appScope)

    fun toggleLike(track: Track) {
        appScope.launch { likedSongs.toggle(track) }
    }

    private fun versionName(context: Context): String? = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    } catch (_: Exception) {
        null
    }
}
