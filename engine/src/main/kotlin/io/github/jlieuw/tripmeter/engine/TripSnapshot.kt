package io.github.jlieuw.tripmeter.engine

import kotlinx.serialization.Serializable

@Serializable
data class TripDataSnapshot(
    val accumulatedDistanceM: Double,
    val accumulatedTimeMs: Long,
    val stopped: Boolean,
    val maxSpeedMps: Double?,
    val geoA: GeoPoint?,
    val geoB: GeoPoint?,
)

@Serializable
data class TripSnapshot(val reversed: Boolean, val paused: Boolean, val data: TripDataSnapshot?)

@Serializable
data class TripsSnapshot(val trip1: TripSnapshot, val trip2: TripSnapshot)

/** Freezes the trip at reading [r]: stores distanceAt(r) / elapsedMsAt(r). */
fun Trip.snapshot(r: OdoReading): TripSnapshot = TripSnapshot(
    reversed = config.reversed,
    paused = config.paused,
    data = data?.let {
        TripDataSnapshot(distanceAt(r), elapsedMsAt(r), it.stopped, it.maxSpeedMps, it.geoA, it.geoB)
    },
)

/** Rebases onto [r]: odoA = r, accum/time = saved values. */
fun TripSnapshot.restore(r: OdoReading): Trip = Trip(
    config = TripConfig(reversed, paused),
    data = data?.let {
        TripData(r, it.accumulatedDistanceM, it.accumulatedTimeMs, it.stopped, it.maxSpeedMps, it.geoA, it.geoB)
    },
)
