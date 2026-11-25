package rally.tripmeter.app

import android.app.Application
import android.util.Log
import java.io.File
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import rally.tripmeter.app.data.SettingsRepository
import rally.tripmeter.app.data.StateStore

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

    override fun onCreate() {
        super.onCreate()
        settings = SettingsRepository(this)
        repo = TripmeterRepository(this, settings, StateStore(File(filesDir, "trips.json")), appScope)
    }
}
