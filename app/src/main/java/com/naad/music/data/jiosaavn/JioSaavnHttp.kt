package com.naad.music.data.jiosaavn

import com.naad.music.data.SourceError
import com.naad.music.data.SourceResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import kotlin.coroutines.resume

/**
 * One GET against `api.php` that returns the decoded body as a [JsonObject], or a [SourceError].
 *
 * - Every call sends `__call`, `_format=json`, `_marker=0`, `ctx=android`, `api_version=4`. A `web` call goes to
 *   `www.jiosaavn.com` with `ctx=web6dot0` instead: some data (home `modules`, page modules) only comes back there.
 * - Errors arrive as HTTP 200, so the body is inspected before anything decodes it.
 * - Network errors and 5xx are retried (1 s, then 2 s); API errors and 4xx never are;
 *   403/429 map to [SourceError.Unavailable].
 * - Bodies are read and parsed on [Dispatchers.IO], so callers can be on the main thread.
 */
class JioSaavnHttp(
    private val client: OkHttpClient,
    private val json: Json,
    private val userAgent: String,
    private val baseUrl: HttpUrl = DEFAULT_BASE_URL.toHttpUrl(),
    private val webBaseUrl: HttpUrl = WEB_BASE_URL.toHttpUrl(),
    private val retryDelaysMs: List<Long> = listOf(1_000L, 2_000L),
    private val sleep: suspend (Long) -> Unit = { delay(it) },
    /** The `L` cookie value (music languages) sent with every API call, or null for none. Not sent to the CDN. */
    private val languages: (suspend () -> String?)? = null,
) {
    /**
     * [retry] is on for calls that a screen waits on. Turn it off for ones that are only a convenience and go stale
     * within a second (autocomplete): a failure is reported at once instead of after the 1 s and 2 s waits.
     */
    suspend fun get(
        call: String,
        params: Map<String, String> = emptyMap(),
        retry: Boolean = true,
        web: Boolean = false,
    ): SourceResult<JsonObject> = when (val result = getElement(call, params, retry, web)) {
        is SourceResult.Success -> (result.value as? JsonObject)?.let { SourceResult.Success(it) }
            ?: SourceResult.Failure(SourceError.BadPayload)
        is SourceResult.Failure -> result
    }

    /** Like [get], for calls whose answer can be a JSON array (recommendation lists). */
    suspend fun getElement(
        call: String,
        params: Map<String, String> = emptyMap(),
        retry: Boolean = true,
        web: Boolean = false,
    ): SourceResult<JsonElement> {
        val request = buildRequest(call, params, web, languages?.invoke())
        var attempt = 0
        while (true) {
            val result = execute(request)
            val retryable = result is SourceResult.Failure && result.error.isRetryable()
            if (!retry || !retryable || attempt >= retryDelaysMs.size) return result
            sleep(retryDelaysMs[attempt])
            attempt++
        }
    }

    /**
     * A plain-text file from JioSaavn's CDN (the lyrics files a `lyrics.getLyrics` answer links to). Signed links expire
     * within minutes, so callers fetch them right after the call that returned them. Not retried.
     */
    suspend fun fetchText(url: String): SourceResult<String> = withContext(Dispatchers.IO) {
        val request = try {
            Request.Builder().url(url).header("User-Agent", userAgent).get().build()
        } catch (_: IllegalArgumentException) {
            return@withContext SourceResult.Failure(SourceError.BadPayload)
        }
        val response = try {
            client.newCall(request).await()
        } catch (_: IOException) {
            return@withContext SourceResult.Failure(SourceError.Network)
        }
        response.use {
            if (!it.isSuccessful) return@use SourceResult.Failure(SourceError.Http(it.code))
            try {
                SourceResult.Success(it.body.string())
            } catch (_: IOException) {
                SourceResult.Failure(SourceError.Network)
            }
        }
    }

    private fun buildRequest(call: String, params: Map<String, String>, web: Boolean, languages: String?): Request {
        val url = (if (web) webBaseUrl else baseUrl).newBuilder().apply {
            addQueryParameter("__call", call)
            addQueryParameter("_format", "json")
            addQueryParameter("_marker", "0")
            addQueryParameter("ctx", if (web) "web6dot0" else "android")
            addQueryParameter("api_version", "4")
            params.forEach { (k, v) -> addQueryParameter(k, v) }
        }.build()
        return Request.Builder().url(url).header("User-Agent", userAgent).apply {
            if (!languages.isNullOrBlank()) header("Cookie", "L=$languages")
        }.get().build()
    }

    private suspend fun execute(request: Request): SourceResult<JsonElement> = withContext(Dispatchers.IO) {
        val response = try {
            client.newCall(request).await()
        } catch (_: IOException) {
            return@withContext SourceResult.Failure(SourceError.Network)
        }
        response.use { parse(it) }
    }

    private fun parse(response: Response): SourceResult<JsonElement> {
        val code = response.code
        if (code == 403 || code == 429) return SourceResult.Failure(SourceError.Unavailable)
        if (!response.isSuccessful) return SourceResult.Failure(SourceError.Http(code))

        val text = try {
            response.body.string()
        } catch (_: IOException) {
            return SourceResult.Failure(SourceError.Network)
        }
        val element = parseBody(text) ?: return SourceResult.Failure(SourceError.BadPayload)
        if (element is JsonObject) detectApiError(element)?.let { return SourceResult.Failure(it) }
        return SourceResult.Success(element)
    }

    /** Parses [text] as a JSON object or array; tolerates junk before the first `{` or `[`. */
    private fun parseBody(text: String): JsonElement? {
        val start = text.indexOfFirst { it == '{' || it == '[' }
        if (start < 0) return null
        return try {
            json.parseToJsonElement(text.substring(start)).takeIf { it is JsonObject || it is JsonArray }
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun detectApiError(obj: JsonObject): SourceError.Api? {
        val status = (obj["status"] as? JsonPrimitive)?.contentOrNull
        val error = obj["error"] as? JsonObject
        if (status != "failure" && error == null) return null
        fun field(vararg names: String): String? = names.firstNotNullOfOrNull { name ->
            ((error?.get(name) ?: obj[name]) as? JsonPrimitive)?.contentOrNull
        }
        return SourceError.Api(code = field("code"), message = field("msg", "message"))
    }

    private fun SourceError.isRetryable() =
        this is SourceError.Network || (this is SourceError.Http && code >= 500)

    companion object {
        const val DEFAULT_BASE_URL = "https://www.saavn.com/api.php"
        const val WEB_BASE_URL = "https://www.jiosaavn.com/api.php"
    }
}

private suspend fun Call.await(): Response = suspendCancellableCoroutine { cont ->
    cont.invokeOnCancellation { cancel() }
    enqueue(object : Callback {
        // If the caller was cancelled as the response arrived, nobody will read it: close it so the connection
        // goes back to the pool.
        override fun onResponse(call: Call, response: Response) =
            cont.resume(response) { _, value, _ -> value.close() }
        override fun onFailure(call: Call, e: IOException) = cont.resumeWith(Result.failure(e))
    })
}
