package com.naad.music

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import com.naad.music.data.LanguageStore
import com.naad.music.data.LikedSongsStore
import com.naad.music.data.QueueStateStore
import com.naad.music.data.jiosaavn.JioSaavnClient
import com.naad.music.data.jiosaavn.JioSaavnJson
import com.naad.music.model.Track
import com.naad.music.playback.PlayerConnection
import com.naad.music.playback.SaavnUriResolver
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

    /** Lives as long as the process; owns the DataStore files and fire-and-forget writes to them. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** The music languages, sent to JioSaavn with every API call. */
    val languages: LanguageStore = LanguageStore.create(context, appScope)

    val jioSaavn: JioSaavnClient = JioSaavnClient(
        client = okHttpClient,
        json = json,
        userAgent = userAgent,
        languages = languages::cookie,
    )

    /** Resolves `saavn:` URIs to CDN URLs; the playback service's load-error policy evicts URLs the CDN refuses. */
    val uriResolver = SaavnUriResolver(jioSaavn)

    /** What ExoPlayer streams through: `saavn:` URIs are resolved to CDN URLs just in time. No cache layer. */
    val dataSourceFactory: DataSource.Factory = ResolvingDataSource.Factory(
        OkHttpDataSource.Factory(okHttpClient).setUserAgent(userAgent),
        uriResolver,
    )

    val playerConnection = PlayerConnection(context)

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
