package io.github.jlieuw.tripmeter.app.data

import io.github.jlieuw.tripmeter.engine.DistanceUnit
import io.github.jlieuw.tripmeter.engine.LiaisonState
import io.github.jlieuw.tripmeter.engine.SpeedUnit

/** Screen modes. A stored "TRIPMETER" (removed mode) falls back to the default, AVERAGE_SPEED. */
enum class Mode { AVERAGE_SPEED, LIAISON, COMPASS }

/** Overlay on the Kompas dial: compass rose or SRA-I ray diagram A/B. */
enum class CompassOverlay { ROSE, RAY_A, RAY_B }

/** App theme: AUTO follows the system dark-mode setting. */
enum class ThemeMode { AUTO, LIGHT, DARK }

enum class InputAction { RESET_TRIP1, RESET_TRIP2, PLUS_10, PLUS_100, MINUS_10, MINUS_100, PAUSE_TRIPS }

data class Settings(
    val distanceUnit: DistanceUnit = DistanceUnit.KM,
    val trip1Unit: DistanceUnit? = null,
    val trip2Unit: DistanceUnit? = null,
    val speedUnit: SpeedUnit = SpeedUnit.KMH,
    val extraSpeedDecimal: Boolean = false,
    val calibrationFactor: Double = 1.0,
    val backgroundGps: Boolean = false,
    val forceLocationManager: Boolean = false,
    /** Ignore GPS position wander while the Doppler speed says the car is standing still. */
    val stationaryFilter: Boolean = true,
    val showTripToolbar: Boolean = true,
    /** Official time − device time (whole minutes). */
    val rallyOffsetMs: Long = 0,
    /** Start number; the rally clock runs this many minutes behind official time (shows IPT0 time). */
    val equipe: Int = 0,
    /** Deviation carried from the last time control, in minutes; + = late (clock goes back). */
    val deviationMinutes: Int = 0,
    val compassOverlay: CompassOverlay = CompassOverlay.ROSE,
    /** Kernkampweg calibration: magnetic = GPS true course + offset; null = geomagnetic model. */
    val compassOffsetDeg: Double? = null,
    /** Anonymous usage analytics (Firebase), on by default; switch in Settings › Privacy. */
    val analyticsEnabled: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.AUTO,
    val lastMode: Mode = Mode.AVERAGE_SPEED,
    val tapActions: Set<InputAction> = setOf(InputAction.RESET_TRIP1),
    val longPressActions: Set<InputAction> = setOf(InputAction.RESET_TRIP2),
    val volUpTapActions: Set<InputAction> = setOf(InputAction.RESET_TRIP1),
    val volDownLongPressActions: Set<InputAction> = setOf(InputAction.RESET_TRIP1, InputAction.RESET_TRIP2),
    val liaison: LiaisonState = LiaisonState(),
) {
    /** Unit for trip 1, falling back to [distanceUnit]. */
    val effectiveTrip1Unit: DistanceUnit get() = trip1Unit ?: distanceUnit

    /** Unit for trip 2, falling back to [distanceUnit]. */
    val effectiveTrip2Unit: DistanceUnit get() = trip2Unit ?: distanceUnit
}
