package io.github.jlieuw.tripmeter.engine

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.math.ulp

/** Same constants as `java.lang.Math`, so angles convert bit-for-bit like on the JVM. */
private const val DEGREES_TO_RADIANS = 0.017453292519943295
private const val RADIANS_TO_DEGREES = 57.29577951308232

/** Like `Math.round`: half-up, NaN gives 0 (Kotlin's `roundToLong` would throw). */
internal fun roundHalfUp(x: Double): Long = if (x.isNaN()) 0L else x.roundToLong()

internal fun toRadians(deg: Double): Double = deg * DEGREES_TO_RADIANS

internal fun toDegrees(rad: Double): Double = rad * RADIANS_TO_DEGREES

/**
 * [value] with exactly [decimals] decimals and a '.' separator, the same text as Java's
 * `String.format(Locale.US, "%.Nf", value)`: half-up on the value's shortest decimal form, so a value
 * that reads as an exact tie (1.005) rounds up even when its binary value lies just below the tie.
 * The sign is kept for values that round to zero ("-0.00").
 */
fun formatFixed(value: Double, decimals: Int): String {
    require(decimals in 0..9) { "decimals out of range: $decimals" }
    if (value.isNaN()) return "NaN"
    if (value.isInfinite()) return if (value > 0) "Infinity" else "-Infinity"
    val negative = value < 0.0 || (value == 0.0 && 1.0 / value < 0.0)
    val scaled = abs(value) * 10.0.pow(decimals)
    // A few ulps of slack catch ties lost to binary representation and the multiplication above.
    val units = floor(scaled + 0.5 + 4 * scaled.ulp).toLong()
    var pow = 1L
    repeat(decimals) { pow *= 10 }
    val whole = (units / pow).toString()
    val text = if (decimals == 0) whole else whole + "." + (units % pow).toString().padStart(decimals, '0')
    return if (negative) "-$text" else text
}

/** [n] left-padded with zeros to [width] digits, like Java's `%0Nd` for non-negative numbers. */
internal fun pad(n: Long, width: Int = 2): String =
    if (n < 0) "-" + (-n).toString().padStart(width - 1, '0') else n.toString().padStart(width, '0')

internal fun pad(n: Int, width: Int = 2): String = pad(n.toLong(), width)
