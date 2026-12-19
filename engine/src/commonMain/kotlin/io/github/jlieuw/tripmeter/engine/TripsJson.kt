package io.github.jlieuw.tripmeter.engine

import kotlinx.serialization.json.Json

/** The `trips.json` format shared by Android and iOS. Keep the settings: existing files must keep loading. */
object TripsJson {
    private val json = Json { ignoreUnknownKeys = true }

    fun encode(s: TripsSnapshot): String = json.encodeToString(TripsSnapshot.serializer(), s)

    /** Returns null when [text] is not a valid snapshot. */
    fun decode(text: String): TripsSnapshot? = try {
        json.decodeFromString(TripsSnapshot.serializer(), text)
    } catch (e: Exception) {
        null
    }
}
