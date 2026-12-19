package io.github.jlieuw.tripmeter.app

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import io.github.jlieuw.tripmeter.app.location.permissionStatus
import io.github.jlieuw.tripmeter.engine.LocationStatus

/** The trip restore cases moved to the engine's `TripmeterCoreTest`. */
class TripRestoreTest {
    @Test fun permission_status_decision() {
        assertEquals(LocationStatus.DISABLED, permissionStatus(false, true, true, true))
        assertNull(permissionStatus(true, true, true, true))
        assertEquals(LocationStatus.REDUCED, permissionStatus(true, false, true, true))
        assertEquals(LocationStatus.NOT_ASKED, permissionStatus(true, false, false, false))
        assertEquals(LocationStatus.DENIED, permissionStatus(true, false, false, true))
    }
}
