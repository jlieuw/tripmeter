package io.github.jlieuw.tripmeter.app

import io.github.jlieuw.tripmeter.app.analytics.Analytics
import io.github.jlieuw.tripmeter.app.analytics.AnalyticsEvent
import io.github.jlieuw.tripmeter.app.analytics.AnalyticsScreen
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import io.github.jlieuw.tripmeter.app.data.InputAction
import io.github.jlieuw.tripmeter.app.data.Settings
import io.github.jlieuw.tripmeter.app.input.InputActions
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import io.github.jlieuw.tripmeter.app.ui.MainScreen
import io.github.jlieuw.tripmeter.app.ui.calibration.CalibrateByDrivingScreen
import io.github.jlieuw.tripmeter.app.ui.construction.ConstructionScreen
import io.github.jlieuw.tripmeter.app.ui.construction.SavedConstructionsScreen
import io.github.jlieuw.tripmeter.app.ui.settings.SettingsScreen
import io.github.jlieuw.tripmeter.app.ui.trips.TripsScreen
import io.github.jlieuw.tripmeter.app.ui.theme.TripmeterTheme
import io.github.jlieuw.tripmeter.app.data.ThemeMode
import androidx.compose.runtime.LaunchedEffect
import android.os.Build
import android.app.UiModeManager
import io.github.jlieuw.tripmeter.app.ui.theme.isDark
import androidx.compose.runtime.collectAsState
import android.graphics.drawable.ColorDrawable
import android.content.res.Configuration

/**
 * Leaves the page [route] (back button). Pops by route, not "one step", so it does nothing once the
 * page is already leaving: during the 0.7 s fade-out the old page still takes taps (its ← sits where
 * the main page's ☰ is), and a second plain popBackStack() would pop "main" too, leaving an empty screen.
 */
private fun NavController.leave(route: String) {
    popBackStack(route, inclusive = true)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as TripmeterApp
        // Edge-to-edge before the first frame; the effect below keeps it in step with the theme.
        val systemDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        applyWindowTheme(
            when (app.settingsState.value.themeMode) {
                ThemeMode.AUTO -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            },
        )
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            val themeMode = app.settingsState.collectAsState().value.themeMode
            val dark = themeMode.isDark()
            DisposableEffect(dark) {
                applyWindowTheme(dark)
                onDispose {}
            }
            LaunchedEffect(themeMode) { applyNightMode(themeMode) }
            TripmeterTheme(dark = dark) {
                val nav = rememberNavController()
                DisposableEffect(nav) {
                    val l = NavController.OnDestinationChangedListener { _, d, _ ->
                        currentRoute = d.route
                        // "main" reports its mode itself (MainScreen).
                        AnalyticsScreen.forRoute(d.route)?.let { Analytics.screen(it) }
                    }
                    nav.addOnDestinationChangedListener(l)
                    onDispose { nav.removeOnDestinationChangedListener(l) }
                }
                NavHost(navController = nav, startDestination = "main") {
                    composable("main") {
                        MainScreen(
                            onOpenSettings = { nav.navigate("settings") },
                            onOpenTrips = { nav.navigate("trips") },
                            onOpenConstruction = { nav.navigate("construction") },
                        )
                    }
                    composable("trips") { TripsScreen(onBack = { nav.leave("trips") }) }
                    composable("construction") {
                        ConstructionScreen(onBack = { nav.leave("construction") }, onOpenSaved = { nav.navigate("construction_saved") })
                    }
                    composable("construction_saved") { SavedConstructionsScreen(onBack = { nav.leave("construction_saved") }) }
                    composable("settings") {
                        SettingsScreen(onBack = { nav.leave("settings") }, onCalibrateByDriving = { nav.navigate("calibrate") })
                    }
                    composable("calibrate") { CalibrateByDrivingScreen(onBack = { nav.leave("calibrate") }) }
                }
            }
        }
    }

    /** System bar icons and the window behind Compose follow the theme (no flash on recreation). */
    private fun applyWindowTheme(dark: Boolean) {
        val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
        window.setBackgroundDrawable(ColorDrawable(if (dark) Color.BLACK else Color.WHITE))
    }

    /**
     * Android 12+: tells the system the app's own choice, so the launch splash screen and window
     * match it too (otherwise they follow the system setting until Compose draws).
     */
    private fun applyNightMode(mode: ThemeMode) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val night = when (mode) {
            ThemeMode.AUTO -> UiModeManager.MODE_NIGHT_AUTO
            ThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
            ThemeMode.DARK -> UiModeManager.MODE_NIGHT_YES
        }
        getSystemService(UiModeManager::class.java)?.setApplicationNightMode(night)
    }

    private var volumeLongFired = false

    /** Current nav route; volume actions only run on the main screen (keys are consumed everywhere). */
    private var currentRoute: String? = "main"

    private fun isVolumeKey(code: Int) = code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN

    /** Runs the configured actions with the latest settings; keys are always consumed. */
    private fun runVolumeActions(source: String, pick: (Settings) -> Set<InputAction>) {
        if (currentRoute != "main") return
        val app = application as TripmeterApp
        lifecycleScope.launch {
            val s = app.settings.settings.first()
            InputActions.execute(pick(s), app.repo, s, source)
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (!isVolumeKey(keyCode)) return super.onKeyDown(keyCode, event)
        if (event.repeatCount == 0) {
            volumeLongFired = false
            event.startTracking()
        }
        return true // consumed: never changes the media volume
    }

    override fun onKeyLongPress(keyCode: Int, event: KeyEvent): Boolean {
        if (!isVolumeKey(keyCode)) return super.onKeyLongPress(keyCode, event)
        volumeLongFired = true
        // Volume-up long press has no setting: consumed, does nothing.
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) runVolumeActions("volume_down_long") { it.volDownLongPressActions }
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (!isVolumeKey(keyCode)) return super.onKeyUp(keyCode, event)
        if (!volumeLongFired && event.isTracking && !event.isCanceled && keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
            runVolumeActions("volume_up") { it.volUpTapActions }
        }
        // Volume-down tap has no setting: consumed, does nothing.
        return true
    }

    override fun onStart() {
        super.onStart()
        // Covers returning from the system location / app settings screens.
        val repo = (application as TripmeterApp).repo
        repo.refreshPermission()
        repo.setVisible(true)
    }

    override fun onStop() {
        super.onStop()
        // A rotation restarts the activity at once: keep GPS running through it.
        if (!isChangingConfigurations) (application as TripmeterApp).repo.setVisible(false)
    }
}
