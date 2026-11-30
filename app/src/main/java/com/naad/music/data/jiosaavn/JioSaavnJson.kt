package com.naad.music.data.jiosaavn

import kotlinx.serialization.json.Json

/** The one `Json` configuration for JioSaavn payloads; the app and the tests both use it. */
val JioSaavnJson: Json = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    isLenient = true
}
