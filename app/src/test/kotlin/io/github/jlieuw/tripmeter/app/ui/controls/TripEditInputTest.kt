package io.github.jlieuw.tripmeter.app.ui.controls

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class TripEditInputTest {
    @Test fun both_blank_is_empty() = assertEquals(TripEditInput.Empty, parseTripEdit(" ", ""))

    @Test fun valid_values_with_comma_and_minus() =
        assertEquals(TripEditInput.Valid(-1.5, 42.0), parseTripEdit("-1,5", "42"))

    @Test fun blank_field_is_null() {
        assertEquals(TripEditInput.Valid(null, 60.0), parseTripEdit("", "60"))
        assertEquals(TripEditInput.Valid(2.0, null), parseTripEdit("2", ""))
    }

    @Test fun malformed_distance_is_an_error_not_blank() =
        assertEquals(TripEditInput.Invalid(NOT_A_NUMBER, null), parseTripEdit("1.2.3", "60"))

    @Test fun malformed_lone_minus_is_an_error() =
        assertEquals(TripEditInput.Invalid(NOT_A_NUMBER, null), parseTripEdit("-", ""))

    @Test fun malformed_average_is_an_error() =
        assertEquals(TripEditInput.Invalid(null, NOT_A_NUMBER), parseTripEdit("", ".."))

    @Test fun average_below_minimum_is_an_error() {
        assertEquals(TripEditInput.Invalid(null, AVERAGE_TOO_LOW), parseTripEdit("5", "0"))
        assertEquals(TripEditInput.Invalid(null, AVERAGE_TOO_LOW), parseTripEdit("5", "0,09"))
        assertEquals(TripEditInput.Valid(5.0, 0.1), parseTripEdit("5", "0.1"))
    }

    @Test fun both_errors_reported() =
        assertEquals(TripEditInput.Invalid(NOT_A_NUMBER, AVERAGE_TOO_LOW), parseTripEdit(",", "0"))
}
