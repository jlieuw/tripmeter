package io.github.jlieuw.tripmeter.engine

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.Locale
import java.util.Random

/** The common replacements for JVM-only APIs behave exactly like the JVM originals. */
class JvmParityTest {
    private fun javaFixed(v: Double, decimals: Int) = String.format(Locale.US, "%.${decimals}f", v)

    @Test
    fun format_fixed_matches_string_format() {
        val values = buildList {
            addAll(listOf(0.0, -0.0, 0.5, 1.5, 2.5, -0.5, 0.05, 0.15, 0.25, 1.005, 1.015, 2.675, 0.125, -0.001, -1.25))
            addAll(listOf(9.995, 99.995, 999.9995, 1e-9, 123456.785, 72.0, 1609.344 / 1000, 1234567.891))
            val rnd = Random(1)
            repeat(20_000) { add((rnd.nextDouble() * 2 - 1) * 10.0.pow(rnd.nextInt(7))) }
            // Exact ties at 1..3 decimals, the cases where rounding rules differ.
            repeat(20_000) {
                val d = 1 + rnd.nextInt(3)
                val tie = (rnd.nextInt(2_000_000) - 1_000_000 + 0.5) / 10.0.pow(d)
                add(tie)
            }
        }
        for (d in 0..3) for (v in values) assertEquals(javaFixed(v, d), formatFixed(v, d), "value $v, $d decimals")
    }

    @Test
    fun format_fixed_special_values() {
        for (v in listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)) {
            assertEquals(javaFixed(v, 2), formatFixed(v, 2))
        }
    }

    @Test
    fun pad_matches_java_zero_padding() {
        for (n in listOf(-120L, -5L, 0L, 5L, 59L, 123L, 4567L)) {
            assertEquals(String.format(Locale.US, "%02d", n), pad(n))
            assertEquals(String.format(Locale.US, "%03d", n), pad(n, 3))
        }
    }

    @Test
    fun angles_match_java_math() {
        val rnd = Random(2)
        repeat(10_000) {
            val v = (rnd.nextDouble() * 2 - 1) * 720
            assertEquals(Math.toRadians(v), toRadians(v))
            assertEquals(Math.toDegrees(v), toDegrees(v))
            assertEquals(Math.round(v), roundHalfUp(v))
        }
        assertEquals(Math.round(Double.NaN), roundHalfUp(Double.NaN))
    }

    @Test
    fun java_random_port_matches_java_util_random() {
        for (seed in listOf(0L, 7L, 42L, -1L, 123456789L)) {
            val a = Random(seed)
            val b = JavaRandom(seed)
            repeat(10_000) { assertEquals(a.nextDouble(), b.nextDouble()) }
        }
    }

    private fun Double.pow(n: Int) = Math.pow(this, n.toDouble())
}
