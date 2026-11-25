package io.github.jlieuw.tripmeter.app.ui.controls

import io.github.jlieuw.tripmeter.engine.Format
import io.github.jlieuw.tripmeter.engine.MIN_AVERAGE_SPEED

/** Result of validating the edit-sheet fields. */
internal sealed interface TripEditInput {
    /** Both fields blank: nothing to apply. */
    data object Empty : TripEditInput

    /** At least one field is malformed or out of range; the sheet stays open and shows the errors. */
    data class Invalid(val distanceError: String?, val averageError: String?) : TripEditInput

    /** Values to apply; a null field was left blank. */
    data class Valid(val distance: Double?, val average: Double?) : TripEditInput
}

internal const val NOT_A_NUMBER = "Not a number"
internal val AVERAGE_TOO_LOW = "Must be at least $MIN_AVERAGE_SPEED"

/**
 * Validates the edit-sheet fields. Blank means "not set"; non-blank text that does not parse is an
 * error (never silently treated as blank). The average must be at least [MIN_AVERAGE_SPEED].
 */
internal fun parseTripEdit(distanceText: String, averageText: String): TripEditInput {
    val distBlank = distanceText.isBlank()
    val avgBlank = averageText.isBlank()
    if (distBlank && avgBlank) return TripEditInput.Empty
    val dist = if (distBlank) null else Format.parseDecimal(distanceText)
    val avg = if (avgBlank) null else Format.parseDecimal(averageText)
    val distError = if (!distBlank && dist == null) NOT_A_NUMBER else null
    val avgError = when {
        avgBlank -> null
        avg == null -> NOT_A_NUMBER
        avg < MIN_AVERAGE_SPEED -> AVERAGE_TOO_LOW
        else -> null
    }
    return if (distError != null || avgError != null) {
        TripEditInput.Invalid(distError, avgError)
    } else {
        TripEditInput.Valid(dist, avg)
    }
}
