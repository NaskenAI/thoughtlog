package ai.nasken.thoughtlog.gallery

import ai.nasken.thoughtlog.security.blockScreenCapture
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

/**
 * Debug builds only: the component gallery (task C1), opened from the "Components" icon. Like
 * MainActivity it blocks screenshots, so the gallery is checked the way the app is.
 */
class GalleryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.blockScreenCapture()
        enableEdgeToEdge()
        setContent {
            ComponentGallery()
        }
    }
}
