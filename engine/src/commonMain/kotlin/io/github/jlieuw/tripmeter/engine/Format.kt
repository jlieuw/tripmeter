package io.github.jlieuw.tripmeter.engine

import java.time.Duration
import java.time.LocalTime
import java.util.Locale
import kotlin.math.floor
import kotlin.math.abs
import kotlin.math.roundToLong

object Format {
    /** Distance in the given unit, 2 decimals, truncated (not rounded). */
    fun trip(m: Double, u: DistanceUnit): String {
        val truncated = floor(m / 1000 / u.factor * 100 + 1e-9) / 100
        return String.format(Locale.US, "%.2f", truncated)
    }

    /** Speed in the given unit; 1 decimal, or 2 when [extraDecimal]. */
    fun speed(mps: Double, u: SpeedUnit, extraDecimal: Boolean): String {
        val value = mps * 3.6 / u.factor
        return String.format(Locale.US, if (extraDecimal) "%.2f" else "%.1f", value)
    }

    /** Measured calibration distance in the given unit, 3 decimals. */
    fun calibrationMeasured(m: Double, u: DistanceUnit): String =
        String.format(Locale.US, "%.3f", m / 1000 / u.factor)

    /** Calibration factor, 3 decimals. */
    fun factor(f: Double): String = String.format(Locale.US, "%.3f", f)

    /** Parses user input that may use a comma as decimal separator. Null if not a number. */
    fun parseDecimal(text: String): Double? =
        text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

    /** Allowed time as e.g. "1h 5m 30s"; zero parts are omitted, zero duration is "0s". */
    fun allowedTime(d: Duration): String {
        val total = d.seconds
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        val parts = buildList {
            if (h > 0) add("${h}h")
            if (m > 0) add("${m}m")
            if (s > 0) add("${s}s")
        }
        return if (parts.isEmpty()) "0s" else parts.joinToString(" ")
    }

    /** Time control time: "HH:mm", or "HH:mm:ss" when seconds or nanos are non-zero. */
    fun tcTime(t: LocalTime): String =
        if (t.second != 0 || t.nano != 0) clock(t)
        else String.format(Locale.US, "%02d:%02d", t.hour, t.minute)

    /** Compass heading as three digits and a degree sign: "005°", "182°" (359.6° → "000°"). */
    fun heading(deg: Double): String =
        String.format(Locale.US, "%03d°", Math.round(Compass.normalize(deg)).toInt() % 360)

    /** Carried time-control deviation in minutes: "+1" (late), "−2" (early, Unicode minus), "0". */
    fun deviationMinutes(minutes: Int): String = when {
        minutes > 0 -> "+$minutes"
        minutes < 0 -> "−${-minutes}"
        else -> "0"
    }

    /** Countdown: `[-]MM:SS` under one hour, otherwise `[-]H:MM:SS`. */
    fun countdown(seconds: Long): String {
        val sign = if (seconds < 0) "-" else ""
        val a = abs(seconds)
        val h = a / 3600
        val m = (a % 3600) / 60
        val s = a % 60
        return if (h == 0L) {
            String.format(Locale.US, "%s%02d:%02d", sign, m, s)
        } else {
            String.format(Locale.US, "%s%d:%02d:%02d", sign, h, m, s)
        }
    }

    /**
     * Secret-TC score right now in minutes: "OP TIJD", "N VROEG" (negative) or "N LAAT" (positive).
     * Kept as short as "OP TIJD" so a penalty is drawn at least as large as on-time.
     */
    fun scheduleStatus(penaltyMinutes: Long): String = when {
        penaltyMinutes == 0L -> "OP TIJD"
        penaltyMinutes < 0 -> "${-penaltyMinutes} VROEG"
        else -> "$penaltyMinutes LAAT"
    }

    /** Exact deviation from the schedule: "M:SS te vroeg" (positive), "M:SS te laat" or "op schema". */
    fun scheduleDeviation(deviationSeconds: Long): String {
        if (deviationSeconds == 0L) return "op schema"
        val a = abs(deviationSeconds)
        val text = String.format(Locale.US, "%d:%02d", a / 60, a % 60)
        return if (deviationSeconds > 0) "$text te vroeg" else "$text te laat"
    }

    /** Clock time as "HH:mm:ss". */
    fun clock(t: LocalTime): String =
        String.format(Locale.US, "%02d:%02d:%02d", t.hour, t.minute, t.second)
}

/** Converts a distance typed in [u] (e.g. trip-input value in km or mi) to meters. */
fun tripInputToMeters(value: Double, u: DistanceUnit): Double = value * 1000 * u.factor

/** Smallest average speed (in the chosen speed unit) accepted for deriving an elapsed time. */
const val MIN_AVERAGE_SPEED = 0.1

/**
 * Time in milliseconds to cover [distanceM] at average speed [avg] (in [u]). The distance's sign is
 * ignored (a reversed trip may be negative; time is never negative). Returns 0 when [avg] is below
 * [MIN_AVERAGE_SPEED] (which would give an absurdly long time).
 */
fun elapsedFromAverage(distanceM: Double, avg: Double, u: SpeedUnit): Long? {
    if (avg < MIN_AVERAGE_SPEED) return 0L
    val mps = avg * u.factor / 3.6
    return (abs(distanceM) / mps * 1000).roundToLong()
}
