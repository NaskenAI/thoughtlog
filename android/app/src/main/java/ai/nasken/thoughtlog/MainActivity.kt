package ai.nasken.thoughtlog

import ai.nasken.thoughtlog.security.blockScreenCapture
import ai.nasken.thoughtlog.ui.navigation.ThoughtLogNavHost
import ai.nasken.thoughtlog.ui.theme.ThoughtLogTheme
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint

/** Single activity. Screens are Compose destinations inside [ThoughtLogNavHost]. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // DoD: no screenshots, no recording, blank preview in recents. Set before content is drawn.
        window.blockScreenCapture()
        enableEdgeToEdge()
        setContent {
            ThoughtLogTheme {
                ThoughtLogNavHost()
            }
        }
    }
}
