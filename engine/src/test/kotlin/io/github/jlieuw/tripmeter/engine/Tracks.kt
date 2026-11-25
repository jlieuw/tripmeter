package io.github.jlieuw.tripmeter.engine

import java.util.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object Tracks {
    private const val R = Geo.EARTH_RADIUS_M
    private const val LAT0 = 52.0
    private const val LON0 = 5.0

    private fun northM(m: Double) = LAT0 + Math.toDegrees(m / R)
    private fun offset(northM: Double, eastM: Double) = Pair(
        LAT0 + Math.toDegrees(northM / R),
        LON0 + Math.toDegrees(eastM / (R * cos(Math.toRadians(LAT0)))),
    )

    fun straightLine(): List<Pair<Fix, Long>> =
        (0..50).map { i -> Fix(northM(20.0 * i), LON0, 20.0, 5.0) to i * 1000L }

    /** Straight drive where every 5th fix has no accuracy and every 7th (otherwise) has 60 m (gated out). */
    fun mixedAccuracy(): List<Pair<Fix, Long>> =
        (0..50).map { i ->
            val acc: Double? = when {
                i % 5 == 0 -> null
                i % 7 == 0 -> 60.0
                else -> 5.0
            }
            Fix(northM(20.0 * i), LON0, if (acc == null) null else 20.0, acc) to i * 1000L
        }

    /** 6000 jittery fixes, accuracy 49 m: never commits, trail exceeds 5000 points (decimation). */
    fun noisyLong(): List<Pair<Fix, Long>> {
        val rnd = Random(7)
        return (0 until 6000).map { i ->
            val n = (rnd.nextDouble() * 2 - 1) * 15.0
            val e = (rnd.nextDouble() * 2 - 1) * 15.0
            val (lat, lon) = offset(n, e)
            Fix(lat, lon, 0.0, 49.0) to i * 1000L
        }
    }

    fun withGap(): List<Pair<Fix, Long>> =
        straightLine().filter { (_, t) -> t <= 10_000L || t >= 40_000L }

    fun stationary(seed: Long = 42L): List<Pair<Fix, Long>> {
        val rnd = Random(seed)
        return (0 until 600).map { i ->
            val n = (rnd.nextDouble() * 2 - 1) * 5.0
            val e = (rnd.nextDouble() * 2 - 1) * 5.0
            val (lat, lon) = offset(n, e)
            Fix(lat, lon, 0.0, 8.0) to i * 1000L
        }
    }

    /** Radius 200 m, 10 m/s, counter-clockwise from east of centre, ending at exactly 90 degrees. */
    fun quarterCircle(): List<Pair<Fix, Long>> {
        val radius = 200.0
        val out = ArrayList<Pair<Fix, Long>>()
        for (k in 0..31) {
            val th = k * 10.0 / radius
            val (lat, lon) = offset(radius * sin(th), radius * cos(th))
            out += Fix(lat, lon, 10.0, 5.0) to k * 1000L
        }
        val (lat, lon) = offset(radius, 0.0)
        out += Fix(lat, lon, 10.0, 5.0) to 32_000L
        return out
    }
}
