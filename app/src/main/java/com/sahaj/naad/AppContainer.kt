package com.sahaj.naad

import android.content.Context
import com.sahaj.naad.data.jiosaavn.JioSaavnClient
import com.sahaj.naad.data.jiosaavn.JioSaavnJson
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient

/**
 * Manual DI container, created once by [NaadApplication].
 *
 * Phase 2 adds the Media3 data source factory (sharing [okHttpClient]); Phase 4 adds LikedSongsStore.
 */
class AppContainer(context: Context) {
    /** Shared by API calls and, from Phase 2, audio streaming, so both use one connection pool. */
    val okHttpClient: OkHttpClient = OkHttpClient()

    val json: Json = JioSaavnJson

    val jioSaavn: JioSaavnClient = JioSaavnClient(
        client = okHttpClient,
        json = json,
        userAgent = "Naad/" + (versionName(context) ?: "1.0"),
    )

    private fun versionName(context: Context): String? = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    } catch (_: Exception) {
        null
    }
}
