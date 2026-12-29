package app.fittrack

import android.app.Activity
import android.content.Context
import android.content.res.Configuration

/** The largest text the app's pages are made for. Past it, words break and buttons leave the screen. */
const val MAX_TEXT = 1.5f

/** Holds the phone's text size at [MAX_TEXT] for this activity and its dialogs. Call it once, right after the base context is attached. */
fun Activity.holdTextSize(base: Context) {
    if (base.resources.configuration.fontScale > MAX_TEXT) applyOverrideConfiguration(Configuration().apply { fontScale = MAX_TEXT })
}
