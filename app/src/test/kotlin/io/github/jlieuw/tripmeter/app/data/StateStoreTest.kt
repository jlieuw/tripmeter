package io.github.jlieuw.tripmeter.app.data

import java.io.File
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import io.github.jlieuw.tripmeter.engine.GeoPoint
import io.github.jlieuw.tripmeter.engine.OdoReading
import io.github.jlieuw.tripmeter.engine.TripOps
import io.github.jlieuw.tripmeter.engine.TripsSnapshot
import io.github.jlieuw.tripmeter.engine.snapshot

class StateStoreTest {
    private val sample: TripsSnapshot = run {
        val t = TripOps.initialRunning(OdoReading(0.0, 0), GeoPoint(52.0, 5.0))
        TripsSnapshot(t.snapshot(OdoReading(100.0, 1000)), t.snapshot(OdoReading(250.0, 2000)))
    }

    @Test fun round_trip(@TempDir d: File) {
        val st = StateStore(File(d, "trips.json"))
        st.save(sample)
        assertEquals(sample, st.load())
    }

    @Test fun corrupt_returns_null(@TempDir d: File) {
        File(d, "trips.json").writeText("{bad")
        assertNull(StateStore(File(d, "trips.json")).load())
    }

    @Test fun missing_returns_null(@TempDir d: File) = assertNull(StateStore(File(d, "none.json")).load())
}
