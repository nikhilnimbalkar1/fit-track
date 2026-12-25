package app.fittrack

import android.app.Application
import app.fittrack.system.Crashes

/** Starts before anything else, including reminders and widgets with the app closed, so any error is recorded. */
class FitTrackApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Crashes.install(this)
    }
}
