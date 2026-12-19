package com.naad.music.data.jiosaavn

import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody

/** Reads a recorded response from `src/test/resources/jiosaavn/`. */
fun fixture(name: String): String =
    checkNotNull(object {}.javaClass.getResourceAsStream("/jiosaavn/$name")) { "missing fixture $name" }
        .bufferedReader().use { it.readText() }

fun textResponse(request: Request, body: String, code: Int = 200): Response =
    Response.Builder()
        .request(request)
        .protocol(Protocol.HTTP_1_1)
        .code(code)
        .message("test")
        .body(body.toResponseBody("application/json".toMediaType()))
        .build()

/** An [OkHttpClient] whose responses come from [handler]; no network is touched. Records each request. */
class FakeServer(private val handler: (Request) -> Response) {
    val requests = mutableListOf<Request>()
    val client: OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(Interceptor { chain ->
            requests += chain.request()
            handler(chain.request())
        })
        .build()

    /** Builds a [JioSaavnHttp] with no retry waiting. */
    fun http(retryDelaysMs: List<Long> = listOf(1_000L, 2_000L), sleeps: MutableList<Long>? = null) =
        JioSaavnHttp(client, JioSaavnJson, "Naad/test", retryDelaysMs = retryDelaysMs, sleep = { sleeps?.add(it) })

    fun jioSaavn() = JioSaavnClient(http(), JioSaavnJson)

    companion object {
        /** Serves the fixture matching the request's `__call`, e.g. `search.getResults` -> `search_getResults.json`. */
        fun fixtures(overrides: Map<String, String> = emptyMap()) = FakeServer { request ->
            val call = request.url.queryParameter("__call")!!
            val type = request.url.queryParameter("params")?.let { Regex("\"type\":\"(\\w+)\"").find(it)?.groupValues?.get(1) }
            val name = overrides[call] ?: buildString {
                append(call.replace('.', '_'))
                if (call == "search.getMoreResults" && type != null) append("_$type")
                if (call == "webapi.get") append("_" + request.url.queryParameter("type"))
                append(".json")
            }
            textResponse(request, fixture(name))
        }
    }
}
