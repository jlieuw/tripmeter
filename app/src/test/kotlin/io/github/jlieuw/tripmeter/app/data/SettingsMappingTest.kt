package io.github.jlieuw.tripmeter.app.data

import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.preferencesOf
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import io.github.jlieuw.tripmeter.engine.DistanceUnit
import io.github.jlieuw.tripmeter.engine.LiaisonState
import io.github.jlieuw.tripmeter.engine.SpeedUnit

class SettingsMappingTest {
    @Test fun analytics_on_by_default() = org.junit.jupiter.api.Assertions.assertTrue(preferencesOf().toSettings().analyticsEnabled)

    @Test fun empty_prefs_give_defaults() = assertEquals(Settings(), preferencesOf().toSettings())

    @Test fun round_trip() {
        val s = Settings(
            distanceUnit = DistanceUnit.MI, trip1Unit = DistanceUnit.KM, speedUnit = SpeedUnit.MPH,
            calibrationFactor = 1.02, rallyOffsetMs = -1500, equipe = 10, deviationMinutes = -2,
            compassOverlay = CompassOverlay.RAY_B, compassOffsetDeg = 2.5, analyticsEnabled = false, themeMode = ThemeMode.LIGHT, lastMode = Mode.LIAISON, stationaryFilter = false,
            tapActions = setOf(InputAction.PLUS_10, InputAction.PAUSE_TRIPS), volUpTapActions = emptySet(),
            liaison = LiaisonState(100L, 5, 600L),
        )
        val p = mutablePreferencesOf().also { it.writeSettings(s) }
        assertEquals(s, p.toSettings())
    }

    @Test fun theme_follows_system_by_default() = assertEquals(ThemeMode.AUTO, preferencesOf().toSettings().themeMode)

    @Test fun unknown_theme_falls_back_to_auto() {
        val p = mutablePreferencesOf()
        p[SettingsKeys.themeMode] = "SEPIA"
        assertEquals(ThemeMode.AUTO, p.toSettings().themeMode)
    }

    @Test fun cleared_compass_offset_is_removed() {
        val p = mutablePreferencesOf().also { it.writeSettings(Settings(compassOffsetDeg = 3.0)) }
        p.writeSettings(Settings(compassOffsetDeg = null))
        assertEquals(null, p.toSettings().compassOffsetDeg)
    }

    @Test fun removed_tripmeter_mode_opens_average_speed() {
        val p = mutablePreferencesOf()
        p[SettingsKeys.lastMode] = "TRIPMETER"
        assertEquals(Mode.AVERAGE_SPEED, p.toSettings().lastMode)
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

class GestureDefaultsMigrationTest {
    @Test fun new_defaults_tap_resets_trip1_long_press_resets_trip2() {
        assertEquals(setOf(InputAction.RESET_TRIP1), Settings().tapActions)
        assertEquals(setOf(InputAction.RESET_TRIP2), Settings().longPressActions)
    }

    @Test fun old_stored_defaults_are_switched() {
        val p = mutablePreferencesOf()
        p[SettingsKeys.tapActions] = ""
        p[SettingsKeys.longPressActions] = "RESET_TRIP1,RESET_TRIP2"
        p.migrateGestureDefaults()
        val s = p.toSettings()
        assertEquals(setOf(InputAction.RESET_TRIP1), s.tapActions)
        assertEquals(setOf(InputAction.RESET_TRIP2), s.longPressActions)
        assertEquals(false, p.needsGestureDefaultsMigration())
    }

    @Test fun customised_gestures_are_kept() {
        val p = mutablePreferencesOf()
        p[SettingsKeys.tapActions] = "PLUS_10"
        p[SettingsKeys.longPressActions] = "RESET_TRIP1,RESET_TRIP2"
        p.migrateGestureDefaults()
        assertEquals(setOf(InputAction.PLUS_10), p.toSettings().tapActions)
        assertEquals(setOf(InputAction.RESET_TRIP1, InputAction.RESET_TRIP2), p.toSettings().longPressActions)
    }

    @Test fun runs_only_once() {
        val p = mutablePreferencesOf()
        p.migrateGestureDefaults()
        p[SettingsKeys.tapActions] = ""
        p[SettingsKeys.longPressActions] = "RESET_TRIP1,RESET_TRIP2"
        assertEquals(false, p.needsGestureDefaultsMigration())
    }
}
