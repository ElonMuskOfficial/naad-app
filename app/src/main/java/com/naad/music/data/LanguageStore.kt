package com.naad.music.data

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

@Serializable
internal data class SavedLanguages(val languages: List<String> = emptyList())

internal object SavedLanguagesSerializer : Serializer<SavedLanguages> {
    private val json = Json { ignoreUnknownKeys = true }
    override val defaultValue = SavedLanguages()

    override suspend fun readFrom(input: InputStream): SavedLanguages = try {
        json.decodeFromString(SavedLanguages.serializer(), input.readBytes().decodeToString())
    } catch (e: SerializationException) {
        throw CorruptionException("Unable to read the music languages", e)
    } catch (e: IllegalArgumentException) {
        throw CorruptionException("Unable to read the music languages", e)
    }

    override suspend fun writeTo(t: SavedLanguages, output: OutputStream) {
        output.write(json.encodeToString(SavedLanguages.serializer(), t).encodeToByteArray())
    }
}

/**
 * The music languages the user chose, as JioSaavn names them (`hindi`, `punjabi`, …). JioSaavn's own app sends them
 * with every API call as the cookie `L=hindi,punjabi`; the content (home, charts, new releases, radio) follows.
 * Nothing chosen yet means [DEFAULT].
 */
class LanguageStore internal constructor(private val dataStore: DataStore<SavedLanguages>, scope: CoroutineScope) {
    private val saved: Flow<SavedLanguages> = dataStore.data
        .catch { e -> if (e is IOException) emit(SavedLanguages()) else throw e }

    private val stored: Flow<List<String>> = saved.map { normalize(it.languages) }

    /**
     * Whether the user has ever saved a choice; false on a first launch, which shows the language picker. Null until
     * the file has been read once.
     */
    val chosen: StateFlow<Boolean?> = saved.map { it.languages.isNotEmpty() }.stateIn(scope, SharingStarted.Eagerly, null)

    /** The chosen languages; null until the file has been read once. */
    private val cached: StateFlow<List<String>?> = stored.stateIn(scope, SharingStarted.Eagerly, null)

    val languages: Flow<List<String>> = cached.filterNotNull()

    /**
     * The `L` cookie value for an API call. Waits for the file only on the very first call after launch (a few
     * milliseconds), so the first screen already comes in the right language.
     */
    suspend fun cookie(): String = cookieValue(cached.value ?: languages.first())

    suspend fun set(languages: List<String>) {
        try {
            dataStore.updateData { SavedLanguages(normalize(languages)) }
        } catch (_: IOException) {
            // Best effort: the choice just doesn't stick.
        }
    }

    companion object {
        /** JioSaavn's default, and what an empty choice falls back to. */
        val DEFAULT = listOf("hindi")
        private const val FILE_NAME = "languages.json"

        /** Lowercase, each once, in the order chosen; never empty. */
        fun normalize(languages: List<String>): List<String> =
            languages.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct().ifEmpty { DEFAULT }

        /** The cookie value JioSaavn expects: the languages joined with commas. */
        fun cookieValue(languages: List<String>): String = normalize(languages).joinToString(",")

        fun create(context: Context, scope: CoroutineScope): LanguageStore = LanguageStore(
            DataStoreFactory.create(
                serializer = SavedLanguagesSerializer,
                corruptionHandler = ReplaceFileCorruptionHandler { SavedLanguages() },
                scope = scope,
                produceFile = { context.dataStoreFile(FILE_NAME) },
            ),
            scope,
        )
    }
}
