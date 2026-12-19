package io.github.jlieuw.tripmeter.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TripsJsonTest {
    private val sample: TripsSnapshot = run {
        val t = TripOps.initialRunning(OdoReading(0.0, 0), GeoPoint(52.0, 5.0))
        TripsSnapshot(t.snapshot(OdoReading(100.0, 1000)), TripOps.setPaused(t, OdoReading(250.0, 2000), true, null).snapshot(OdoReading(300.0, 3000)))
    }

    @Test fun round_trip() = assertEquals(sample, TripsJson.decode(TripsJson.encode(sample)))

    @Test fun corrupt_is_null() = assertNull(TripsJson.decode("{not json"))

    @Test fun unknown_key_is_ignored() {
        val text = TripsJson.encode(sample)
        assertEquals(sample, TripsJson.decode("{\"future\":42," + text.removePrefix("{")))
    }
}
