package app.fittrack

import android.app.Application
import android.content.res.Configuration
import app.fittrack.system.Crashes
import app.fittrack.widget.Widgets

/** Starts before anything else, including reminders and widgets with the app closed, so any error is recorded. */
class FitTrackApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Crashes.install(this)
    }

    /** A new text size, or light and dark, changes how the widgets are laid out. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        Widgets.refresh(this)
    }
}
