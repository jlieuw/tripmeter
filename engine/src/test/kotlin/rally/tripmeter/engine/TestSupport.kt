package rally.tripmeter.engine

fun fix(lat: Double = 52.0, lon: Double = 5.0, speed: Double? = 10.0, acc: Double? = 5.0): Fix =
    Fix(lat, lon, speed, acc)

/** Adds every fix of [track] in turn and returns the resulting steps. */
fun feed(odo: RawOdometer, track: List<Pair<Fix, Long>>): List<RawStep> =
    track.map { (f, t) -> odo.add(f, t) }

/** Chord from the current anchor to the last accepted point, scaled by the factor. */
fun lastChord(odo: RawOdometer, track: List<Pair<Fix, Long>> = Tracks.straightLine()): Double {
    val last = track.last().first
    return Geo.distance(odo.anchor!!, GeoPoint(last.lat, last.lon)) * odo.factor
}
