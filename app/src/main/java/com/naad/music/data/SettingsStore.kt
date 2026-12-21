package com.naad.music.data

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/** The bitrates offered for streaming, best first, as JioSaavn's CDN serves them. */
val QUALITY_CHOICES = listOf(320, 160, 96, 48)

/** Streaming quality on an unmetered network (Wi-Fi) and on a metered one (mobile data), in kbps. */
data class AudioQuality(val wifiKbps: Int = 320, val mobileKbps: Int = 320)

@Serializable
internal data class SavedSettings(
    val autoplay: Boolean = true,
    val wifiKbps: Int = 320,
    val mobileKbps: Int = 320,
    /** JioSaavn's "Explicit content" switch: on skips songs JioSaavn marks explicit. Off by default, as in JioSaavn. */
    val skipExplicit: Boolean = false,
)

internal object SavedSettingsSerializer : Serializer<SavedSettings> {
    private val json = Json { ignoreUnknownKeys = true }
    override val defaultValue = SavedSettings()

    override suspend fun readFrom(input: InputStream): SavedSettings = try {
        json.decodeFromString(SavedSettings.serializer(), input.readBytes().decodeToString())
    } catch (e: SerializationException) {
        throw CorruptionException("Unable to read the settings", e)
    } catch (e: IllegalArgumentException) {
        throw CorruptionException("Unable to read the settings", e)
    }

    override suspend fun writeTo(t: SavedSettings, output: OutputStream) {
        output.write(json.encodeToString(SavedSettings.serializer(), t).encodeToByteArray())
    }
}

/**
 * The app's playback settings: whether autoplay adds similar songs when the queue runs low (on by default), and the
 * streaming quality on Wi-Fi and on mobile data (320 kbps by default, as before there was a choice), and whether explicit
 * songs are skipped (off by default). The flows hold the defaults until the file has been read.
 */
class SettingsStore internal constructor(private val dataStore: DataStore<SavedSettings>, private val scope: CoroutineScope) {
    private val saved: StateFlow<SavedSettings> = dataStore.data
        .catch { e -> if (e is IOException) emit(SavedSettings()) else throw e }
        .stateIn(scope, SharingStarted.Eagerly, SavedSettings())

    val autoplay: StateFlow<Boolean> = saved.map { it.autoplay }.stateIn(scope, SharingStarted.Eagerly, true)

    val quality: StateFlow<AudioQuality> = saved
        .map { AudioQuality(validKbps(it.wifiKbps), validKbps(it.mobileKbps)) }
        .stateIn(scope, SharingStarted.Eagerly, AudioQuality())

    /** True when songs JioSaavn marks explicit are skipped: they aren't queued or played (see `ExplicitFilter`). */
    val skipExplicit: StateFlow<Boolean> = saved.map { it.skipExplicit }.stateIn(scope, SharingStarted.Eagerly, false)

    fun setAutoplay(enabled: Boolean) = update { it.copy(autoplay = enabled) }

    fun setSkipExplicit(skip: Boolean) = update { it.copy(skipExplicit = skip) }

    fun setWifiKbps(kbps: Int) = update { it.copy(wifiKbps = validKbps(kbps)) }

    fun setMobileKbps(kbps: Int) = update { it.copy(mobileKbps = validKbps(kbps)) }

    /** Fire and forget. */
    private fun update(change: (SavedSettings) -> SavedSettings) {
        scope.launch {
            try {
                dataStore.updateData(change)
            } catch (_: IOException) {
                // Best effort: the setting just doesn't stick.
            }
        }
    }

    companion object {
        private const val FILE_NAME = "settings.json"

        /** A saved value the app no longer offers falls back to the best quality. */
        fun validKbps(kbps: Int): Int = if (kbps in QUALITY_CHOICES) kbps else QUALITY_CHOICES.first()

        fun create(context: Context, scope: CoroutineScope): SettingsStore = SettingsStore(
            DataStoreFactory.create(
                serializer = SavedSettingsSerializer,
                corruptionHandler = ReplaceFileCorruptionHandler { SavedSettings() },
                scope = scope,
                produceFile = { context.dataStoreFile(FILE_NAME) },
            ),
            scope,
        )
    }
}
