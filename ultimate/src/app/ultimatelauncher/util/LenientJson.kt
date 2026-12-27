package app.ultimatelauncher.util

import kotlinx.serialization.json.Json

/** Also reads what a newer version of the launcher has saved. */
val LenientJson = Json { ignoreUnknownKeys = true }
