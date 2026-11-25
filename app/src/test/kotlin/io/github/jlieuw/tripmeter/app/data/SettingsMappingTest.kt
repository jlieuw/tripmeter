package io.github.jlieuw.tripmeter.app.data

import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.preferencesOf
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import io.github.jlieuw.tripmeter.engine.DistanceUnit
import io.github.jlieuw.tripmeter.engine.LiaisonState
import io.github.jlieuw.tripmeter.engine.SpeedUnit

class SettingsMappingTest {
    @Test fun empty_prefs_give_defaults() = assertEquals(Settings(), preferencesOf().toSettings())

    @Test fun round_trip() {
        val s = Settings(
            distanceUnit = DistanceUnit.MI, trip1Unit = DistanceUnit.KM, speedUnit = SpeedUnit.MPH,
            calibrationFactor = 1.02, rallyOffsetMs = -1500, lastMode = Mode.LIAISON,
            tapActions = setOf(InputAction.PLUS_10, InputAction.PAUSE_TRIPS), volUpTapActions = emptySet(),
            liaison = LiaisonState(100L, 5, 600L),
        )
        val p = mutablePreferencesOf().also { it.writeSettings(s) }
        assertEquals(s, p.toSettings())
    }

    @Test fun unknown_enum_names_fall_back() {
        val p = mutablePreferencesOf()
        p[SettingsKeys.distanceUnit] = "FURLONG"
        p[SettingsKeys.longPressActions] = "NOPE,PLUS_100"
        val s = p.toSettings()
        assertEquals(DistanceUnit.KM, s.distanceUnit)
        assertEquals(setOf(InputAction.PLUS_100), s.longPressActions)
    }
}
