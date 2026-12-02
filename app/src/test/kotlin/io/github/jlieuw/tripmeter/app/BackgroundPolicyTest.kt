package io.github.jlieuw.tripmeter.app

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BackgroundPolicyTest {
    @Test fun service_runs_only_with_setting_permission_running_trip_and_not_suspended() {
        assertTrue(backgroundServiceWanted(settingOn = true, fineGranted = true, anyTripRunning = true, suspended = false))
        assertFalse(backgroundServiceWanted(settingOn = false, fineGranted = true, anyTripRunning = true, suspended = false))
        assertFalse(backgroundServiceWanted(settingOn = true, fineGranted = false, anyTripRunning = true, suspended = false))
        assertFalse(backgroundServiceWanted(settingOn = true, fineGranted = true, anyTripRunning = false, suspended = false))
        assertFalse(backgroundServiceWanted(settingOn = true, fineGranted = true, anyTripRunning = true, suspended = true))
    }

    @Test fun location_on_while_visible() {
        assertTrue(locationWanted(fineGranted = true, visible = true, serviceWanted = false))
    }

    @Test fun location_on_in_background_only_with_the_service() {
        assertTrue(locationWanted(fineGranted = true, visible = false, serviceWanted = true))
        assertFalse(locationWanted(fineGranted = true, visible = false, serviceWanted = false))
    }

    @Test fun location_off_without_permission() {
        assertFalse(locationWanted(fineGranted = false, visible = true, serviceWanted = true))
    }

    @Test fun standstill_stops_only_in_background_with_the_service_after_ten_minutes() {
        val ten = STANDSTILL_STOP_MS
        assertEquals(600_000L, ten)
        assertTrue(standstillStop(visible = false, serviceWanted = true, stillForMs = ten))
        assertFalse(standstillStop(visible = false, serviceWanted = true, stillForMs = ten - 1))
        assertFalse(standstillStop(visible = true, serviceWanted = true, stillForMs = ten * 3))
        assertFalse(standstillStop(visible = false, serviceWanted = false, stillForMs = ten * 3))
    }
}
