package io.github.jlieuw.tripmeter.app.analytics

import android.content.Context
import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics

/**
 * Anonymous usage analytics: which screens and features are used, never location, routes, times,
 * distances or the equipe number. Parameters are short fixed values only (e.g. "screen_tap").
 */
enum class AnalyticsEvent(val id: String) {
    /** Trip reset / ±distance / pause from an input; params: action, source. */
    TRIP_ACTION("trip_action"),
    /** Trips page start/stop; param: state. */
    TRIP_START_STOP("trip_start_stop"),
    /** Trips page exact distance; param: with_average. */
    TRIP_DISTANCE_SET("trip_distance_set"),
    RALLY_CLOCK_SET("rally_clock_set"),
    EQUIPE_CHANGED("equipe_changed"),
    /** param: direction (plus/minus). */
    DEVIATION_CHANGED("deviation_changed"),
    /** param: field (begin/rijtijd/ideal/ideal_cleared). */
    TIME_CONTROLS_SET("time_controls_set"),
    /** param: overlay (rose/ray_a/ray_b). */
    COMPASS_OVERLAY("compass_overlay"),
    /** param: result (saved/cleared). */
    COMPASS_CALIBRATION("compass_calibration"),
    CONSTRUCTION_IMAGE_OPENED("construction_image_opened"),
    CONSTRUCTION_SAVED("construction_saved"),
    CONSTRUCTION_SHARED("construction_shared"),
    CONSTRUCTION_GALLERY("construction_gallery"),
    /** param: method (driving/manual/reset). */
    DISTANCE_CALIBRATION("distance_calibration"),
    /** param: state (on/off). */
    BACKGROUND_GPS("background_gps"),
    /** param: mode (auto/light/dark). */
    THEME_CHANGED("theme_changed"),
    /** Sent once, just before the user turns analytics off. */
    ANALYTICS_DISABLED("analytics_disabled"),
}

/** Screen names reported as screen_view. */
object AnalyticsScreen {
    const val MODE_AVERAGE_SPEED = "mode_average_speed"
    const val MODE_LIAISON = "mode_liaison"
    const val MODE_COMPASS = "mode_compass"

    /** Navigation routes other than "main" are reported under their own name. */
    fun forRoute(route: String?): String? = route?.takeIf { it != "main" }
}

interface AnalyticsSink {
    fun setEnabled(enabled: Boolean)
    fun screen(name: String)
    fun event(id: String, params: Map<String, String>)
}

object NoopAnalyticsSink : AnalyticsSink {
    override fun setEnabled(enabled: Boolean) = Unit
    override fun screen(name: String) = Unit
    override fun event(id: String, params: Map<String, String>) = Unit
}

class FirebaseAnalyticsSink(context: Context) : AnalyticsSink {
    private val fa = FirebaseAnalytics.getInstance(context.applicationContext)

    override fun setEnabled(enabled: Boolean) = fa.setAnalyticsCollectionEnabled(enabled)

    override fun screen(name: String) = fa.logEvent(
        FirebaseAnalytics.Event.SCREEN_VIEW,
        Bundle().apply {
            putString(FirebaseAnalytics.Param.SCREEN_NAME, name)
            putString(FirebaseAnalytics.Param.SCREEN_CLASS, name)
        },
    )

    override fun event(id: String, params: Map<String, String>) =
        fa.logEvent(id, Bundle().apply { params.forEach { (k, v) -> putString(k, v) } })
}

/** App-wide entry point; a no-op until [install] is called (no Firebase config, or in tests). */
object Analytics {
    @Volatile
    private var sink: AnalyticsSink = NoopAnalyticsSink

    fun install(s: AnalyticsSink) {
        sink = s
    }

    fun setEnabled(enabled: Boolean) = sink.setEnabled(enabled)

    fun screen(name: String) = sink.screen(name)

    fun event(e: AnalyticsEvent, vararg params: Pair<String, String>) = sink.event(e.id, params.toMap())
}

/** Firebase naming rules: starts with a letter, letters/digits/underscore, max 40, no reserved prefix. */
internal fun isValidAnalyticsName(name: String): Boolean =
    Regex("^[A-Za-z][A-Za-z0-9_]{0,39}$").matches(name) &&
        listOf("firebase_", "google_", "ga_").none { name.startsWith(it) }
