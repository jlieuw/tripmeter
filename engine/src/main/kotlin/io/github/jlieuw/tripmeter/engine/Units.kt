package io.github.jlieuw.tripmeter.engine

enum class DistanceUnit(val factor: Double, val label: String) {
    KM(1.0, "km"),
    MI(1.609344, "mi")
}

enum class SpeedUnit(val factor: Double, val label: String) {
    KMH(1.0, "km/h"),
    MPH(1.609344, "mph")
}
