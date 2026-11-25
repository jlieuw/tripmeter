package rally.tripmeter.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import rally.tripmeter.app.ui.MainScreen
import rally.tripmeter.app.ui.theme.TripmeterTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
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

    override fun onStart() {
        super.onStart()
        // Covers returning from the system location / app settings screens.
        (application as TripmeterApp).repo.refreshPermission()
    }
}
