package io.github.jlieuw.tripmeter.app

import io.github.jlieuw.tripmeter.app.analytics.Analytics
import io.github.jlieuw.tripmeter.app.analytics.FirebaseAnalyticsSink
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import android.app.Application
import android.util.Log
import java.io.File
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.runBlocking
import io.github.jlieuw.tripmeter.app.data.Settings
import io.github.jlieuw.tripmeter.app.data.SettingsRepository
import io.github.jlieuw.tripmeter.app.data.StateStore

class TripmeterApp : Application() {
    /** Lives as long as the process; owns the location flow and periodic saves. */
    val appScope = CoroutineScope(
        SupervisorJob() + Dispatchers.Default +
            // Log instead of crashing the process; the SupervisorJob keeps the other jobs running.
            CoroutineExceptionHandler { _, e -> Log.e("TripmeterApp", "Uncaught exception in app scope", e) },
    )

    lateinit var settings: SettingsRepository
        private set

    lateinit var repo: TripmeterRepository
        private set

    /**
     * Latest settings, shared by all screens. Seeded with the stored value before any UI exists, so
     * screens (also after recreation) never flash the defaults.
     */
    lateinit var settingsState: StateFlow<Settings>
        private set

    override fun onCreate() {
        super.onCreate()
        settings = SettingsRepository(this)
        // Small preferences file; read once up front (like the trip state below) to avoid a defaults flash.
        val initial = runBlocking { settings.settings.first() }
        settingsState = settings.settings.stateIn(appScope, SharingStarted.Eagerly, initial)
        repo = TripmeterRepository(this, settings, StateStore(File(filesDir, "trips.json")), appScope)
        // Collection starts disabled (manifest) and follows the user's switch from here on.
        if (BuildConfig.ANALYTICS_CONFIGURED) {
            Analytics.install(FirebaseAnalyticsSink(this))
            appScope.launch {
                settingsState.map { it.analyticsEnabled }.distinctUntilChanged().collect { Analytics.setEnabled(it) }
            }
        }
    }
}
