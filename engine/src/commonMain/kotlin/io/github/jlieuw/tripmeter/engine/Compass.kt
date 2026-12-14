package io.github.jlieuw.tripmeter.engine

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Compass maths for SARK compass rides (SRA-G) and ray-diagram rides (SRA-I).
 * The heading is the car's direction of travel from GPS, never the phone's magnetometer.
 */
object Compass {
    /** Default calibration reference: Prof. W.J.A. Kernkampweg towards Kwattaweg (SRA-A 11.1). */
    const val KERNKAMPWEG_DEG = 16.0

    /** Minimum number of course samples for a calibration. */
    const val MIN_CALIBRATION_SAMPLES = 5

    /** Angle in [0, 360). */
    fun normalize(deg: Double): Double {
        val r = deg % 360.0
        return if (r < 0) r + 360.0 else r + 0.0
    }

    /** Angle in (-180, 180]. */
    fun signed(deg: Double): Double {
        val n = normalize(deg)
        return if (n > 180.0) n - 360.0 else n
    }

    private fun toRad(d: Double) = Math.toRadians(d)

    /** Mean direction of [degs] (so 359° and 1° average to 0°); null when empty or undefined. */
    fun circularMean(degs: Collection<Double>): Double? {
        if (degs.isEmpty()) return null
        val s = degs.sumOf { sin(toRad(it)) }
        val c = degs.sumOf { cos(toRad(it)) }
        if (hypot(s, c) < 1e-9) return null
        return normalize(Math.toDegrees(atan2(s, c)))
    }

    /** Circular standard deviation in degrees (0 = all equal). */
    fun circularSpreadDeg(degs: Collection<Double>): Double {
        if (degs.isEmpty()) return 0.0
        val s = degs.sumOf { sin(toRad(it)) } / degs.size
        val c = degs.sumOf { cos(toRad(it)) } / degs.size
        val r = hypot(s, c).coerceIn(1e-12, 1.0)
        return Math.toDegrees(sqrt(-2.0 * ln(r)))
    }

    /**
     * Magnetic heading from a GPS (true) course: with a calibration [offsetDeg] it is true + offset;
     * otherwise true − [declinationDeg] (declination east positive, from a geomagnetic model).
     */
    fun magnetic(trueDeg: Double, declinationDeg: Double, offsetDeg: Double?): Double =
        normalize(if (offsetDeg != null) trueDeg + offsetDeg else trueDeg - declinationDeg)

    /**
     * Offset that makes the mean of [trueDegs] read [referenceDeg]: reference − mean, in (-180, 180];
     * null with fewer than [MIN_CALIBRATION_SAMPLES] samples.
     */
    fun calibrationOffset(trueDegs: Collection<Double>, referenceDeg: Double): Double? {
        if (trueDegs.size < MIN_CALIBRATION_SAMPLES) return null
        val mean = circularMean(trueDegs) ?: return null
        return signed(referenceDeg - mean)
    }
}

/** SRA-I ray diagrams: angle of ray n clockwise from straight ahead (you arrive from below). */
enum class RayDiagram(private val firstRayDeg: Double) {
    /** Rays every 45°: 1 straight on, 3 square right, 5 back, 7 square left. */
    A(0.0),

    /** Diagram A turned 22.5°: 1 slightly right, 3 sharp right back, 8 slightly left. */
    B(22.5);

    fun angleDeg(ray: Int): Double = firstRayDeg + (ray - 1) * 45.0

    companion object {
        val RAYS = 1..8
    }
}

/**
 * The car's true course from GPS bearings. A sample counts only while driving (speed ≥ [minSpeedMps])
 * and, when the provider reports it, with bearing accuracy ≤ [maxBearingAccuracyDeg]. The heading is the
 * circular mean of the valid samples in the last [windowMs]; without new valid samples it stays at
 * the last value (frozen), so slowing down and standing at a junction keep the approach heading.
 */
class HeadingTracker(
    private val minSpeedMps: Double = 2.8,
    private val maxBearingAccuracyDeg: Double = 15.0,
    private val windowMs: Long = 2_000,
) {
    private val samples = ArrayDeque<Pair<Long, Double>>()

    /** True course in degrees [0, 360), or null before the first valid sample. */
    var heading: Double? = null
        private set

    val hasHeading: Boolean get() = heading != null

    /** Feeds one fix; returns true when it was a valid course sample. */
    fun onSample(timeMs: Long, speedMps: Double?, bearingDeg: Double?, bearingAccuracyDeg: Double?): Boolean {
        if (speedMps == null || bearingDeg == null || speedMps < minSpeedMps) return false
        if (bearingAccuracyDeg != null && bearingAccuracyDeg > maxBearingAccuracyDeg) return false
        samples.addLast(timeMs to Compass.normalize(bearingDeg))
        while (samples.isNotEmpty() && samples.first().first < timeMs - windowMs) samples.removeFirst()
        heading = Compass.circularMean(samples.map { it.second }) ?: heading
        return true
    }

    fun reset() {
        samples.clear()
        heading = null
    }
}
