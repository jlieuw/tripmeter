package io.github.jlieuw.tripmeter.app.ui.time

import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.assertEquals
import io.github.jlieuw.tripmeter.engine.Liaison
import io.github.jlieuw.tripmeter.engine.LiaisonState

class LiaisonEditsTest {
    @Test
    fun picksPreviousDayAcrossMidnight() {
        val now = LocalDateTime.of(2026, 11, 26, 0, 5, 0)
        val s = LiaisonState().withLastTc(LocalTime.of(23, 50), now)
        assertEquals(LocalDateTime.of(2026, 11, 25, 23, 50, 0), Liaison.lastTc(s))
    }

    @Test
    fun allowedSeconds() {
        assertEquals(3930L, LiaisonState().withAllowedSeconds(3930).allowedSeconds)
    }
}
