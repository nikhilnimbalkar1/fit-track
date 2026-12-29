package app.fittrack.system

import app.fittrack.widget.Widgets
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import app.fittrack.ACTION_WORKOUT

/**
 * Rest and finisher countdowns that ring even with the screen off: an exact alarm fires [TimerReceiver] at the end,
 * and a silent notification counts down meanwhile.
 */
object Timers {
    const val REST = 101
    const val FINISHER = 102
    const val SET = 103
    private const val EXTRA_KIND = "kind"
    private const val EXTRA_TITLE = "title"
    private const val EXTRA_TEXT = "text"

    private fun pending(context: Context, kind: Int, title: String = "", text: String = ""): PendingIntent =
        PendingIntent.getBroadcast(
            context, kind,
            Intent(context, TimerReceiver::class.java).putExtra(EXTRA_KIND, kind).putExtra(EXTRA_TITLE, title).putExtra(EXTRA_TEXT, text),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    /** Starts a countdown to [end]; [title] and [text] are what the alert says when it's over. */
    fun start(context: Context, kind: Int, end: Long, running: String, title: String, text: String) {
        val app = context.applicationContext
        Notify.channels(app)
        val am = app.getSystemService(AlarmManager::class.java)
        val pi = pending(app, kind, title, text)
        val exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        runCatching {
            if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, end, pi) else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, end, pi)
        }
        val n = Notify.builder(app, Notify.CH_TIMER)
            .setContentTitle(running)
            .setContentText(text)
            .setWhen(end)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setTimeoutAfter((end - System.currentTimeMillis()).coerceAtLeast(1000))
            .setContentIntent(Notify.open(app, ACTION_WORKOUT, kind))
            .build()
        Notify.post(app, kind, n)
    }

    fun cancel(context: Context, kind: Int) {
        val app = context.applicationContext
        runCatching { app.getSystemService(AlarmManager::class.java).cancel(pending(app, kind)) }
        Notify.cancel(app, kind)
        Notify.cancel(app, kind + 10)
    }

    internal fun fire(context: Context, intent: Intent) {
        val kind = intent.getIntExtra(EXTRA_KIND, REST)
        Notify.cancel(context, kind)
        Notify.channels(context)
        val n = Notify.builder(context, Notify.CH_ALERT)
            .setContentTitle(intent.getStringExtra(EXTRA_TITLE).orEmpty().ifEmpty { "Time's up" })
            .setContentText(intent.getStringExtra(EXTRA_TEXT).orEmpty())
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setTimeoutAfter(5 * 60_000L)
            .setContentIntent(Notify.open(context, ACTION_WORKOUT, kind + 10))
            .build()
        Notify.post(context, kind + 10, n)
    }
}

class TimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Timers.fire(context, intent)
        // The home screen stops saying until when to rest.
        Widgets.refresh(context)
    }
}
