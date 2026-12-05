package ai.nasken.thoughtlog

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/** Hilt entry point. Keep this class empty; app-wide setup goes into Hilt modules (di/). */
@HiltAndroidApp
class ThoughtLogApp : Application()
