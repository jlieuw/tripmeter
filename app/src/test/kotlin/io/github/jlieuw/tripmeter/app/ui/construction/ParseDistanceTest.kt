package io.github.jlieuw.tripmeter.app.ui.construction

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ParseDistanceTest {
    @Test fun meters_with_comma() = assertEquals(12.5, parseDistance("12,5", km = false))
    @Test fun kilometers_to_meters() = assertEquals(1500.0, parseDistance("1.5", km = true))
    @Test fun zero_and_negative_rejected() {
        assertNull(parseDistance("0", km = false))
        assertNull(parseDistance("-3", km = false))
        assertNull(parseDistance("abc", km = false))
    }
}
