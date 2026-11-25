package io.github.jlieuw.tripmeter.engine

import kotlinx.serialization.Serializable
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

@Serializable
data class GeoPoint(val lat: Double, val lon: Double)

object Geo {
    const val EARTH_RADIUS_M = 6_371_000.0

    private fun rad(deg: Double): Double = deg * PI / 180.0

    /** Haversine great-circle distance in metres. */
    fun distanceBetween(lat1: Double, lat2: Double, lon1: Double, lon2: Double): Double {
        val dLat = rad(lat2 - lat1)
        val dLon = rad(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(rad(lat1)) * cos(rad(lat2)) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * atan2(sqrt(a), sqrt(1 - a)) * EARTH_RADIUS_M
    }

    fun distance(a: GeoPoint, b: GeoPoint): Double = distanceBetween(a.lat, b.lat, a.lon, b.lon)
}
