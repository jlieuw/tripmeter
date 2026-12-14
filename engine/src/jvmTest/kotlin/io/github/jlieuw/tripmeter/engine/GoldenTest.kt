package io.github.jlieuw.tripmeter.engine

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.io.File

class GoldenTest {
    private val tracks: Map<String, () -> List<Pair<Fix, Long>>> = mapOf(
        "straightLine" to Tracks::straightLine,
        "stationary" to { Tracks.stationary() },
        "quarterCircle" to Tracks::quarterCircle,
        "withGap" to Tracks::withGap,
        "mixedAccuracy" to Tracks::mixedAccuracy,
        "noisyLong" to Tracks::noisyLong,
    )

    private fun resource(name: String): String =
        GoldenTest::class.java.getResource("/golden/$name")!!.readText()

    @Tag("fixtures")
    @Test
    fun writeFixtures() {
        val dir = File("src/jvmTest/resources/golden").apply { mkdirs() }
        for ((name, gen) in tracks) {
            val arr = JsonArray(gen().map { (f, t) ->
                JsonObject(
                    mapOf(
                        "lat" to JsonPrimitive(f.lat),
                        "lon" to JsonPrimitive(f.lon),
                        "speed" to JsonPrimitive(f.speedMps),
                        "acc" to JsonPrimitive(f.accuracyM),
                        "t" to JsonPrimitive(t),
                    )
                )
            })
            File(dir, "$name.fixes.json").writeText(Json.encodeToString(JsonArray.serializer(), arr))
        }
    }

    @Test
    fun raw_total_matches_reference() {
        for (name in tracks.keys) {
            val fixes = Json.parseToJsonElement(resource("$name.fixes.json")) as JsonArray
            val expected = Json.parseToJsonElement(resource("$name.expected.json")).jsonObject
            val odo = RawOdometer()
            for (e in fixes) {
                val o = e.jsonObject
                odo.add(
                    Fix(
                        o["lat"]!!.jsonPrimitive.double,
                        o["lon"]!!.jsonPrimitive.double,
                        o["speed"]!!.jsonPrimitive.let { if (it is kotlinx.serialization.json.JsonNull) null else it.double },
                        o["acc"]!!.jsonPrimitive.let { if (it is kotlinx.serialization.json.JsonNull) null else it.double },
                    ),
                    o["t"]!!.jsonPrimitive.long,
                )
            }
            assertEquals(expected["total"]!!.jsonPrimitive.double, odo.total, 1e-6, "track $name")
        }
    }

    @Test
    fun odometer_matches_reference() {
        for (name in tracks.keys) {
            val fixes = Json.parseToJsonElement(resource("$name.fixes.json")) as JsonArray
            val expected = Json.parseToJsonElement(resource("$name.expected.json")).jsonObject
            val expOdo = expected["odo"] as JsonArray
            val expSpeed = expected["speed"] as JsonArray
            val engine = OdometerEngine()
            // The reference values start with OdoFix(0, 0, zero) and keeps its previous state on Ignored/Reanchored.
            var cur = OdoFix(0.0, 0.0, 0L)
            fun nullable(p: kotlinx.serialization.json.JsonElement): Double? =
                p.jsonPrimitive.let { if (it is kotlinx.serialization.json.JsonNull) null else it.double }
            fixes.forEachIndexed { i, e ->
                val o = e.jsonObject
                val s = engine.onFix(
                    Fix(o["lat"]!!.jsonPrimitive.double, o["lon"]!!.jsonPrimitive.double, nullable(o["speed"]!!), nullable(o["acc"]!!)),
                    o["t"]!!.jsonPrimitive.long,
                )
                if (s != null) cur = s
                assertEquals(expOdo[i].jsonPrimitive.double, cur.distanceM, 1e-6, "track $name odo[$i]")
                assertEquals(expSpeed[i].jsonPrimitive.double, cur.speedMps, 1e-6, "track $name speed[$i]")
            }
        }
    }
}
