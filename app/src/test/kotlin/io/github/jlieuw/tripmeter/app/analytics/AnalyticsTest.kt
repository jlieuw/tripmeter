package io.github.jlieuw.tripmeter.app.analytics

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AnalyticsTest {
    private class Recorder : AnalyticsSink {
        val events = mutableListOf<Pair<String, Map<String, String>>>()
        val screens = mutableListOf<String>()
        var enabled: Boolean? = null
        override fun setEnabled(enabled: Boolean) { this.enabled = enabled }
        override fun screen(name: String) { screens += name }
        override fun event(id: String, params: Map<String, String>) { events += id to params }
    }

    @AfterEach fun reset() = Analytics.install(NoopAnalyticsSink)

    @Test fun all_event_ids_are_valid_firebase_names() =
        AnalyticsEvent.entries.forEach { assertTrue(isValidAnalyticsName(it.id), it.id) }

    @Test fun event_ids_are_unique() =
        assertEquals(AnalyticsEvent.entries.size, AnalyticsEvent.entries.map { it.id }.toSet().size)

    @Test fun screen_names_are_valid() =
        listOf(AnalyticsScreen.MODE_AVERAGE_SPEED, AnalyticsScreen.MODE_LIAISON, AnalyticsScreen.MODE_COMPASS,
            "trips", "construction", "construction_saved", "settings", "calibrate")
            .forEach { assertTrue(isValidAnalyticsName(it), it) }

    @Test fun reserved_prefixes_rejected() {
        assertFalse(isValidAnalyticsName("firebase_x"))
        assertFalse(isValidAnalyticsName("ga_x"))
        assertFalse(isValidAnalyticsName("1abc"))
        assertFalse(isValidAnalyticsName("a".repeat(41)))
    }

    @Test fun main_route_is_not_a_screen() {
        assertNull(AnalyticsScreen.forRoute("main"))
        assertEquals("trips", AnalyticsScreen.forRoute("trips"))
    }

    @Test fun facade_forwards_to_installed_sink() {
        val r = Recorder()
        Analytics.install(r)
        Analytics.setEnabled(false)
        Analytics.screen("trips")
        Analytics.event(AnalyticsEvent.TRIP_ACTION, "action" to "reset_trip1", "source" to "screen_tap")
        assertEquals(false, r.enabled)
        assertEquals(listOf("trips"), r.screens)
        assertEquals(listOf("trip_action" to mapOf("action" to "reset_trip1", "source" to "screen_tap")), r.events)
    }

    @Test fun default_sink_is_silent() {
        Analytics.event(AnalyticsEvent.CONSTRUCTION_SAVED) // must not throw without Firebase
    }
}
