package app.fittrack.system

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import kotlinx.coroutines.CoroutineExceptionHandler
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Why the app last closed. Android keeps a record of each time the app's process ended (a crash, the system
 * closing it, a force stop, an update), and this adds the app's own record of any error, with where it happened.
 * A crash or a force stop also takes the app off the Recents screen, which is how this is usually noticed.
 */
object Crashes {
    private const val FILE = "errors.txt"
    private const val KEEP = 30_000

    @Volatile private var app: Context? = null

    /** Records any error that would close the app, before it closes. */
    fun install(context: Context) {
        val app = context.applicationContext
        this.app = app
        val before = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching { record(app, e, "Crashed on ${t.name}") }
            before?.uncaughtException(t, e)
        }
    }

    /** For work done in the background: an error is recorded and the app keeps running. */
    val background = CoroutineExceptionHandler { _, e -> app?.let { runCatching { record(it, e, "Error, kept running") } } }

    fun record(context: Context, e: Throwable, what: String) {
        val f = File(context.filesDir, FILE)
        val entry = "${stamp(System.currentTimeMillis())}  $what\n${e.stackTraceToString().take(6_000)}\n"
        val old = if (f.exists()) f.readText() else ""
        f.writeText((entry + old).take(KEEP))
    }

    fun errors(context: Context): String = File(context.filesDir, FILE).takeIf { it.exists() }?.readText().orEmpty()

    class Exit(val time: Long, val reason: String, val detail: String)

    /** The last few times the app's process ended, newest first (Android 11 and later). */
    fun exits(context: Context, max: Int = 12): List<Exit> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return emptyList()
        val am = context.getSystemService(ActivityManager::class.java) ?: return emptyList()
        return runCatching { am.getHistoricalProcessExitReasons(context.packageName, 0, max) }.getOrDefault(emptyList())
            .map { Exit(it.timestamp, reasonName(it.reason), it.description.orEmpty()) }
            .sortedByDescending { it.time }
    }

    fun reasonName(r: Int): String = when (r) {
        ApplicationExitInfo.REASON_CRASH -> "Crashed"
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "Crashed in native code"
        ApplicationExitInfo.REASON_ANR -> "Stopped responding"
        ApplicationExitInfo.REASON_LOW_MEMORY -> "Closed to free memory"
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "Closed for using too much"
        ApplicationExitInfo.REASON_USER_REQUESTED -> "Force stopped or swiped away"
        ApplicationExitInfo.REASON_USER_STOPPED -> "Stopped from Active apps"
        ApplicationExitInfo.REASON_PACKAGE_UPDATED -> "Updated"
        ApplicationExitInfo.REASON_PACKAGE_STATE_CHANGE -> "App changed"
        ApplicationExitInfo.REASON_PERMISSION_CHANGE -> "A permission changed"
        ApplicationExitInfo.REASON_EXIT_SELF -> "Closed itself"
        ApplicationExitInfo.REASON_SIGNALED -> "Closed by the system"
        ApplicationExitInfo.REASON_FREEZER -> "Closed while frozen"
        ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "Something it needed closed"
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "Failed to start"
        else -> "Closed by the system"
    }

    /** [s] cut to at most [n] letters at a word, with an ellipsis when cut. */
    fun short(s: String, n: Int): String = if (s.length <= n) s else s.take(n - 1).substringBeforeLast(' ').trimEnd(',', ':', ' ') + "…"

    fun stamp(t: Long): String = DateTimeFormatter.ofPattern("d MMM, HH:mm").withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(t))

    /** Everything above as text to copy. */
    fun report(context: Context, version: String): String = buildString {
        appendLine("FitTrack $version, Android ${Build.VERSION.RELEASE}, ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine()
        val ex = exits(context)
        if (ex.isEmpty()) appendLine("No app exits recorded")
        ex.forEach { appendLine("${stamp(it.time)}  ${it.reason}" + if (it.detail.isNotBlank()) "  (${it.detail})" else "") }
        val err = errors(context)
        if (err.isNotBlank()) {
            appendLine()
            append(err.take(12_000))
        }
    }
}
