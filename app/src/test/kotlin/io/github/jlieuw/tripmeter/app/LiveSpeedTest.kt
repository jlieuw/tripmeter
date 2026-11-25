package io.github.jlieuw.tripmeter.app

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import io.github.jlieuw.tripmeter.engine.OdoFix

class LiveSpeedTest {
    private val state = OdoFix(distanceM = 100.0, speedMps = 20.0, timeMs = 10_000)

    @Test fun no_state_is_zero() = assertEquals(0.0, liveSpeedMps(null, 10_000))

    @Test fun fresh_state_shows_its_speed() {
        assertEquals(20.0, liveSpeedMps(state, 10_000))
        assertEquals(20.0, liveSpeedMps(state, 13_000)) // exactly 3000 ms old: still shown
    }

    @Test fun stale_state_is_zero() = assertEquals(0.0, liveSpeedMps(state, 13_001))
}
