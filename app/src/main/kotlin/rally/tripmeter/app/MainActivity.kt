package rally.tripmeter.app

import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import rally.tripmeter.app.data.InputAction
import rally.tripmeter.app.data.Settings
import rally.tripmeter.app.input.InputActions
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import rally.tripmeter.app.ui.MainScreen
import rally.tripmeter.app.ui.theme.TripmeterTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            TripmeterTheme {
                MainScreen(
                    onOpenSettings = { /* TODO(Task 12): open the settings screen. */ },
                    onOpenClockSetter = { /* TODO(Task 13): open the rally clock setter sheet. */ },
                    onOpenTimeControls = { /* TODO(Task 13): open the time controls sheet. */ },
                )
            }
        }
    }

    private var volumeLongFired = false

    private fun isVolumeKey(code: Int) = code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN

    /** Runs the configured actions with the latest settings; keys are always consumed. */
    private fun runVolumeActions(pick: (Settings) -> Set<InputAction>) {
        val app = application as TripmeterApp
        lifecycleScope.launch {
            val s = app.settings.settings.first()
            InputActions.execute(pick(s), app.repo, s)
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
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) runVolumeActions { it.volDownLongPressActions }
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (!isVolumeKey(keyCode)) return super.onKeyUp(keyCode, event)
        if (!volumeLongFired && event.isTracking && !event.isCanceled && keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
            runVolumeActions { it.volUpTapActions }
        }
        // Volume-down tap has no setting: consumed, does nothing.
        return true
    }

    override fun onStart() {
        super.onStart()
        // Covers returning from the system location / app settings screens.
        (application as TripmeterApp).repo.refreshPermission()
    }
}
