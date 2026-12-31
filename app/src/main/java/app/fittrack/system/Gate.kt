package app.fittrack.system

import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.provider.Settings
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import app.fittrack.ACTION_GATE
import app.fittrack.ACTION_WORKOUT
import app.fittrack.GateActivity
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.GateState
import app.fittrack.data.Store
import app.fittrack.data.clockSet
import app.fittrack.data.gateNeeded
import app.fittrack.data.onFronts
import app.fittrack.data.slippedPast
import app.fittrack.data.squatPass
import app.fittrack.data.waitPass
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Why the gate is on but can't do its work, in a few [words]. */
enum class GateProblem(val words: String) { Permission("A permission is off."), Battery("Battery use is restricted.") }

/** The app gate: watches which app is opened and shows FitTrack before the chosen ones. The rules are in data/Gate.kt. */
object Gate {
    private var state = GateState()
    private var seen = 0L

    /** The phone's clock minus the time since the phone started: it changes only when the clock is set. */
    private var clock: Long? = null
    private const val CLOCK_SET_MS = 2_000L
    private const val TROUBLE = 231

    /** Whether [GateActivity] is on the screen, set by the page itself. */
    @Volatile var showing = false

    /** "Usage access" in Android's settings: lets the app see which app is in front. */
    @Suppress("DEPRECATION")
    fun usageAllowed(context: Context): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java) ?: return false
        return ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName) == AppOpsManager.MODE_ALLOWED
    }

    /** "Display over other apps": lets the app open its screen while another app is in front. */
    fun overlayAllowed(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun ready(context: Context, d: AppData): Boolean =
        d.settings.gateOn && d.settings.gateApps.isNotEmpty() && usageAllowed(context) && overlayAllowed(context)

    /** What keeps a gate that's switched on from showing; null when all is well. */
    fun problem(context: Context, d: AppData): GateProblem? = when {
        !d.settings.gateOn || d.settings.gateApps.isEmpty() -> null
        !usageAllowed(context) || !overlayAllowed(context) -> GateProblem.Permission
        batteryRestricted(context) -> GateProblem.Battery
        else -> null
    }

    /** The phone's battery setting "Restricted" for FitTrack: Android then stops the gate a minute after leaving the app. */
    fun batteryRestricted(context: Context): Boolean =
        Build.VERSION.SDK_INT >= 28 && context.getSystemService(ActivityManager::class.java)?.isBackgroundRestricted == true

    /** Left out of the phone's battery saving, so neither Android nor the phone's maker puts the gate to sleep. */
    fun alwaysRuns(context: Context): Boolean =
        !batteryRestricted(context) && context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) != false

    /**
     * Android 15 and newer keep both permissions locked for an app installed from a downloaded file, until the person
     * chooses "Allow restricted settings" on the app's page in the phone's settings. True while that's still to do.
     */
    fun locked(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 35) return false
        val mode = runCatching {
            context.getSystemService(AppOpsManager::class.java).unsafeCheckOpNoThrow("android:access_restricted_settings", Process.myUid(), context.packageName)
        }.getOrDefault(AppOpsManager.MODE_DEFAULT)
        return when (mode) {
            AppOpsManager.MODE_ALLOWED -> false
            AppOpsManager.MODE_ERRORED, AppOpsManager.MODE_IGNORED -> true
            else -> {
                val from = runCatching { context.packageManager.getInstallSourceInfo(context.packageName).packageSource }.getOrNull()
                from == PackageInstaller.PACKAGE_SOURCE_LOCAL_FILE || from == PackageInstaller.PACKAGE_SOURCE_DOWNLOADED_FILE
            }
        }
    }

    /** Starts or stops watching to match the settings and permissions. */
    fun sync(context: Context, d: AppData) {
        val app = context.applicationContext
        val i = Intent(app, GateService::class.java)
        if (ready(app, d)) runCatching { ContextCompat.startForegroundService(app, i) }
        else app.stopService(i)
        if (problem(app, d) == null) Notify.cancel(app, TROUBLE)
    }

    /** Says in a notification that the gate is on but can't show, for when FitTrack itself isn't opened. */
    fun tell(context: Context, d: AppData) {
        val why = problem(context, d) ?: return
        val n = Notify.builder(context, Notify.CH_GATE).setContentTitle("App gate isn't working").setContentText(why.words).setAutoCancel(true)
        Notify.post(context, TROUBLE, n.setContentIntent(Notify.open(context, ACTION_GATE, TROUBLE)).build())
    }

    /** When the phone's clock is set, Android moves the times of all it noted along with it, and so does the gate. */
    private fun followClock(now: Long, running: Long) {
        val ahead = now - running
        val moved = ahead - (clock ?: ahead)
        clock = ahead
        if (abs(moved) < CLOCK_SET_MS) return
        seen += moved
        state = clockSet(state, moved)
    }

    /** Starts afresh: whatever is opened next, or was in the last [back] milliseconds, counts as opened. Passes already earned stay. */
    @Synchronized
    fun forget(now: Long = System.currentTimeMillis(), running: Long = SystemClock.elapsedRealtime(), back: Long = 0) {
        followClock(now, running)
        state = state.copy(front = null, held = null, tries = 0)
        seen = now - back
    }

    /** Looks at what was opened since the last look; returns the app to show the gate over, if any. */
    @Suppress("DEPRECATION")
    @Synchronized
    fun look(context: Context, d: AppData, now: Long = System.currentTimeMillis(), running: Long = SystemClock.elapsedRealtime()): String? {
        val usage = context.getSystemService(UsageStatsManager::class.java) ?: return null
        followClock(now, running)
        val events = usage.queryEvents(seen + 1, now + 1000) ?: return null
        val opened = mutableListOf<String>()
        val e = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            if (e.eventType != UsageEvents.Event.MOVE_TO_FOREGROUND || e.timeStamp <= seen) continue
            opened += e.packageName
            seen = e.timeStamp
        }
        val needed = gateNeeded(d, Day.today())
        val (next, app) = onFronts(state, opened, now, needed, d.settings.gateApps, context.packageName)
        state = next
        if (app != null) return app
        // An app's next screen can land on top of the gate; it's then put back.
        val (after, again) = slippedPast(state, now, needed, showing)
        state = after
        return again
    }

    @Synchronized
    fun squatsDone(now: Long = System.currentTimeMillis()) {
        state = squatPass(state, now)
    }

    @Synchronized
    fun waited(app: String, now: Long = System.currentTimeMillis()) {
        state = waitPass(state, app, now)
    }

    /** For tests. */
    @Synchronized
    internal fun reset() {
        state = GateState()
        seen = 0
        clock = null
    }

    fun label(context: Context, app: String): String = runCatching {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(app, 0)).toString()
    }.getOrDefault("the app")
}

/** Keeps watching while the gate is on. Android shows its silent notification for as long as it runs. */
class GateService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default + Crashes.background)
    private val screenOn = MutableStateFlow(true)
    private var watching = false

    private val screen = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            screenOn.value = intent.action == Intent.ACTION_SCREEN_ON
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Notify.channels(this)
        screenOn.value = getSystemService(PowerManager::class.java)?.isInteractive != false
        val filter = IntentFilter(Intent.ACTION_SCREEN_ON).apply { addAction(Intent.ACTION_SCREEN_OFF) }
        ContextCompat.registerReceiver(this, screen, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val n = Notify.builder(this, Notify.CH_GATE).setContentTitle("App gate on").setOngoing(true).setSilent(true)
            .setContentIntent(Notify.open(this, ACTION_WORKOUT, NOTICE)).build()
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        try {
            ServiceCompat.startForeground(this, NOTICE, n, type)
        } catch (e: RuntimeException) {
            // Android may refuse when it restarts the service by itself; opening FitTrack starts it again.
            Crashes.record(this, e, "App gate couldn't start")
            stopSelf()
            return START_NOT_STICKY
        }
        if (!watching) {
            watching = true
            scope.launch { watch() }
        }
        return START_STICKY
    }

    private suspend fun watch() {
        Gate.forget()
        while (scope.isActive) {
            if (!screenOn.value) {
                screenOn.first { it }
                // Unlocking into an app counts as opening it.
                Gate.forget(back = UNLOCK_MS)
            }
            val d = Store.load(this)
            if (!Gate.ready(this, d)) {
                Gate.tell(this, d)
                stopSelf()
                return
            }
            if (!gateNeeded(d, Day.today())) {
                delay(IDLE_MS)
                Gate.forget()
                continue
            }
            Gate.look(this, d)?.let { app ->
                startActivity(
                    Intent(this, GateActivity::class.java).putExtra(GateActivity.APP, app)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION),
                )
            }
            delay(LOOK_MS)
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(screen) }
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val NOTICE = 230
        const val LOOK_MS = 500L
        const val IDLE_MS = 5_000L
        const val UNLOCK_MS = 1_000L
    }
}
