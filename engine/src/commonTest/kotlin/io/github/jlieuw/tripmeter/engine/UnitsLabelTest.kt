package io.github.jlieuw.tripmeter.engine

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class UnitsLabelTest {
    @Test fun speed_label_is_dutch() = assertEquals("km/u", SpeedUnit.KMH.label)
    @Test fun distance_label_unchanged() = assertEquals("km", DistanceUnit.KM.label)
}
