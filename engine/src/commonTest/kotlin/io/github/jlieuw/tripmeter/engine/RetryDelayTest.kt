package io.github.jlieuw.tripmeter.engine

import kotlin.test.Test
import kotlin.test.assertEquals

class RetryDelayTest {
    @Test fun backs_off_linearly_from_two_seconds() {
        assertEquals(2_000L, retryDelayMs(0))
        assertEquals(4_000L, retryDelayMs(1))
        assertEquals(20_000L, retryDelayMs(9))
    }

    @Test fun capped_at_thirty_seconds() {
        assertEquals(30_000L, retryDelayMs(14))
        assertEquals(30_000L, retryDelayMs(1_000))
        assertEquals(30_000L, retryDelayMs(Long.MAX_VALUE))
    }
}
