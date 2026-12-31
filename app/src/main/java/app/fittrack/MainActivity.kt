package app.fittrack

import app.fittrack.system.Reminders
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.fittrack.data.Settings
import app.fittrack.data.Store
import app.fittrack.system.Gate
import app.fittrack.system.LockScreen
import app.fittrack.ui.App
import app.fittrack.ui.FitTheme
import app.fittrack.ui.isDark
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

const val ACTION_ADD_FOOD = "app.fittrack.ADD_FOOD"
const val ACTION_CAMERA = "app.fittrack.CAMERA"

/** Followed by a meal key: opens Log food for that meal. */
const val ACTION_ADD_MEAL = "app.fittrack.ADD_MEAL."
const val ACTION_WATER = "app.fittrack.WATER"
const val ACTION_WORKOUT = "app.fittrack.WORKOUT"
const val ACTION_WEIGH = "app.fittrack.WEIGH"
const val ACTION_REPORT = "app.fittrack.REPORT"

/** Settings > Hard to ignore, where the app gate gets its permissions. */
const val ACTION_GATE = "app.fittrack.GATE"

class MainActivity : ComponentActivity() {
    private val launches = MutableStateFlow<String?>(null)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        holdTextSize(newBase)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) launches.value = intent?.action
        setContent {
            val d by Store.data.collectAsState()
            val s = d?.settings ?: Settings()
            val dark = isDark(s, isSystemInDarkTheme())
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(style, style)
            }
            FitTheme(s) { App(launches) }
        }
    }

    override fun onStart() {
        super.onStart()
        LockScreen.appOpen = true
        lifecycleScope.launch {
            val d = Store.load(this@MainActivity)
            // Closing the app by force clears its alarms, so opening it sets them again.
            Reminders.reschedule(this@MainActivity, d)
            Gate.sync(this@MainActivity, d)
        }
    }

    override fun onStop() {
        super.onStop()
        LockScreen.appOpen = false
        LockScreen.refresh(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        launches.value = intent.action
    }
}
