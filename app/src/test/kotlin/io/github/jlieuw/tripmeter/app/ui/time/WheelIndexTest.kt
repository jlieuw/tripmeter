package io.github.jlieuw.tripmeter.app.ui.time

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class WheelIndexTest {
    @Test fun value_wraps_after_59() {
        val start = wheelStartIndex(59, 0..59)
        assertEquals(59, wheelValueAt(start, 0..59))
        assertEquals(0, wheelValueAt(start + 1, 0..59))
        assertEquals(1, wheelValueAt(start + 2, 0..59))
    }

    @Test fun value_wraps_before_0() {
        val start = wheelStartIndex(0, 0..23)
        assertEquals(23, wheelValueAt(start - 1, 0..23))
        assertEquals(22, wheelValueAt(start - 2, 0..23))
    }

    @Test fun start_is_far_from_both_ends() {
        val start = wheelStartIndex(30, 0..59)
        assertEquals(30, wheelValueAt(start, 0..59))
        assert(start > 60 * 500) { "can scroll back many turns" }
        assert(WHEEL_ITEM_COUNT - start > 60 * 500) { "can scroll forward many turns" }
    }

    @Test fun out_of_range_value_is_clamped() = assertEquals(23, wheelValueAt(wheelStartIndex(99, 0..23), 0..23))
}
