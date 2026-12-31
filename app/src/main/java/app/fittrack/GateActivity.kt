package app.fittrack

import app.fittrack.ui.rememberToday
import app.fittrack.ui.LocalToday
import app.fittrack.data.gateNeeded
import androidx.compose.runtime.CompositionLocalProvider
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import app.fittrack.data.Settings
import app.fittrack.data.Store
import app.fittrack.system.Gate
import app.fittrack.system.SquatSensor
import app.fittrack.ui.FitTheme
import app.fittrack.ui.GateScreen
import app.fittrack.ui.isDark

/** The app gate's screen, shown over an app the person chose. Closing it returns to that app. */
class GateActivity : ComponentActivity() {
    private var app by mutableStateOf("")

    /** Goes up each time the gate leaves the screen, so its wait or squats start over. */
    private var visit by mutableIntStateOf(0)
    private val leave = Runnable { finish() }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        holdTextSize(newBase)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        app = intent.getStringExtra(APP).orEmpty()
        setContent {
            val d by Store.data.collectAsState()
            LaunchedEffect(Unit) { Store.load(this@GateActivity) }
            val s = d?.settings ?: Settings()
            val dark = isDark(s, isSystemInDarkTheme())
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(style, style)
            }
            // Back leaves for the home screen, since going back to the app would only show this again.
            BackHandler { home() }
            val today = rememberToday()
            FitTheme(s) {
                d?.let { data ->
                    // A new day can be a rest day, and the workout can be finished from the home screen meanwhile.
                    LaunchedEffect(data, today) { if (!gateNeeded(data, today)) finish() }
                    CompositionLocalProvider(LocalToday provides today) { key(app, visit) {
                        GateScreen(
                            data, Gate.label(this, app), SquatSensor.available(this),
                            onStart = {
                                startActivity(Intent(this, MainActivity::class.java).setAction(ACTION_WORKOUT).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                                finish()
                            },
                            onSquats = { Gate.squatsDone(); finish() },
                            // Covered by another screen, the wait doesn't count.
                            onWaited = { if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) { Gate.waited(app); finish() } },
                        )
                    } }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        app = intent.getStringExtra(APP).orEmpty()
    }

    override fun onStart() {
        super.onStart()
        window.decorView.removeCallbacks(leave)
    }

    override fun onResume() {
        super.onResume()
        Gate.showing = true
    }

    override fun onPause() {
        super.onPause()
        Gate.showing = false
    }

    /**
     * Leaving without choosing ends it, so the wait can't run out unseen. Opening the app again starts over.
     * It ends a moment later, not at once: when an app's next screen covers the gate, the gate is put back over it,
     * and ending then would close the one just put back.
     */
    override fun onStop() {
        super.onStop()
        if (isChangingConfigurations) return
        visit++
        window.decorView.postDelayed(leave, LEAVE_MS)
    }

    override fun onDestroy() {
        window.decorView.removeCallbacks(leave)
        super.onDestroy()
    }

    private fun home() {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }

    companion object {
        const val APP = "app"
        private const val LEAVE_MS = 3_000L
    }
}
