package io.github.jlieuw.tripmeter.engine

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class GeoTest {
    @Test fun one_degree_latitude() =
        assertEquals(111_194.93, Geo.distanceBetween(52.0, 53.0, 5.0, 5.0), 0.01)

    @Test fun zero_distance() =
        assertEquals(0.0, Geo.distance(GeoPoint(52.1, 5.1), GeoPoint(52.1, 5.1)), 0.0)

    @Test fun symmetric() {
        val a = GeoPoint(52.0, 5.0)
        val b = GeoPoint(52.01, 5.02)
        assertEquals(Geo.distance(a, b), Geo.distance(b, a), 1e-9)
    }
}
