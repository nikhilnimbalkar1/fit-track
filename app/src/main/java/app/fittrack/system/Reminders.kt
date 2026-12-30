package app.fittrack.system

import java.time.Duration
import app.fittrack.data.rollOver
import app.fittrack.data.nextDayCheck
import app.fittrack.ACTION_WATER
import app.fittrack.ACTION_ADD_MEAL
import android.service.notification.StatusBarNotification
import android.os.Bundle
import android.os.Build
import android.app.NotificationManager
import app.fittrack.data.planName
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import app.fittrack.ACTION_REPORT
import app.fittrack.ACTION_WEIGH
import app.fittrack.ACTION_WORKOUT
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.Settings
import app.fittrack.data.Store
import app.fittrack.data.addWater
import app.fittrack.data.dayLog
import app.fittrack.data.doneToday
import app.fittrack.data.liftsOf
import app.fittrack.data.reportLine
import app.fittrack.data.todayLetter
import app.fittrack.data.weekReport
import app.fittrack.data.weekStart
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Daily and weekly reminders, and what else has to happen at a set time: the backup, and the start of a new day. Each alarm
 * posts its notification only if it's still needed, then sets the next one.
 */
object Reminders {
    /** In this order for good: an alarm is known by its place here. "lock" was the lock screen's own midnight, now part of "day". */
    val KINDS = listOf("breakfast", "lunch", "dinner", "workout", "water", "weigh", "report", "backup", "lock", "day")
    private val WATER_HOURS = listOf(10, 12, 14, 16, 18, 20)
    const val ADD_WATER = "app.fittrack.ADD_WATER"
    private const val EXTRA_KIND = "kind"
    private const val WATER_ID = 210
    private const val BUNDLE_ID = 220
    private const val BUNDLE = "reminders"

    private fun code(kind: String) = 200 + KINDS.indexOf(kind)

    /** Where a reminder shows: a meal's takes the place of the one for the meal before. */
    private fun place(kind: String) = when (kind) {
        "breakfast", "lunch", "dinner" -> code("breakfast")
        "water" -> WATER_ID
        else -> code(kind)
    }

    private val PLACES = KINDS.map { place(it) }.toSet()

    private fun enabled(kind: String, s: Settings): Boolean = when (kind) {
        "breakfast", "lunch", "dinner" -> s.remindMeals
        "workout" -> s.remindWorkout
        "water" -> s.remindWater
        "weigh" -> s.remindWeigh
        "report" -> s.remindReport
        "backup" -> s.backupUri != null
        "day" -> true
        else -> false
    }

    private fun at(min: Int) = LocalTime.of((min / 60).coerceIn(0, 23), (min % 60).coerceIn(0, 59))

    /** The next time [kind] should go off after [now]. */
    fun next(kind: String, s: Settings, now: LocalDateTime): LocalDateTime {
        fun daily(t: LocalTime): LocalDateTime = now.toLocalDate().atTime(t).let { if (it.isAfter(now)) it else it.plusDays(1) }
        fun weekly(dow: DayOfWeek, t: LocalTime): LocalDateTime {
            var x = now.toLocalDate().atTime(t)
            while (x.dayOfWeek != dow || !x.isAfter(now)) x = x.plusDays(1)
            return x
        }
        return when (kind) {
            "breakfast" -> daily(at(s.breakfastAt))
            "lunch" -> daily(at(s.lunchAt))
            "dinner" -> daily(at(s.dinnerAt))
            "workout" -> daily(at(s.workoutAt))
            "water" -> WATER_HOURS.map { now.toLocalDate().atTime(it, 0) }.firstOrNull { it.isAfter(now) } ?: now.toLocalDate().plusDays(1).atTime(WATER_HOURS.first(), 0)
            "weigh" -> weekly(DayOfWeek.MONDAY, LocalTime.of(7, 30))
            "report" -> weekly(DayOfWeek.SUNDAY, LocalTime.of(20, 0))
            "day" -> daily(LocalTime.of(0, 0, 2))
            else -> daily(LocalTime.of(3, 15))
        }
    }

    private fun pending(context: Context, kind: String): PendingIntent =
        PendingIntent.getBroadcast(
            context, code(kind),
            Intent(context, ReminderReceiver::class.java).putExtra(EXTRA_KIND, kind),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun schedule(context: Context, kind: String, d: AppData) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = pending(context, kind)
        if (!enabled(kind, d.settings)) {
            am.cancel(pi)
            return
        }
        val now = LocalDateTime.now()
        val t = (if (kind == "day") nextDayCheck(d.workout, now) else next(kind, d.settings, now)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        // On the minute, except for the backup: Android may hold an inexact alarm back for an hour.
        val exact = kind != "backup" && (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms())
        runCatching { if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi) else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi) }
    }

    /** Sets or clears every reminder to match the settings. */
    fun reschedule(context: Context, d: AppData) {
        val app = context.applicationContext
        Notify.channels(app)
        KINDS.forEach { schedule(app, it, d) }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + Crashes.background)

    internal fun receive(context: Context, intent: Intent, done: () -> Unit) {
        val app = context.applicationContext
        scope.launch {
            try {
                if (intent.action == ADD_WATER) {
                    Store.update(app) { addWater(it, Day.today(), 1) }
                    Notify.cancel(app, WATER_ID)
                    if (showing(app).none { it.id != WATER_ID }) Notify.cancel(app, BUNDLE_ID)
                } else {
                    val kind = intent.getStringExtra(EXTRA_KIND) ?: return@launch
                    val d = Store.load(app)
                    when (kind) {
                        "backup" -> AutoBackup.run(app)
                        "day" -> newDay(app)
                        else -> remind(app, kind, d)
                    }
                    schedule(app, kind, Store.load(app))
                }
            } finally {
                done()
            }
        }
    }

    /** Starts the new day everywhere outside the app: a workout left open is closed, and the home screen, lock screen and gate move on. */
    suspend fun newDay(context: Context): AppData {
        // Also redraws the widgets and the lock screen when nothing is left open.
        val d = Store.update(context) { rollOver(it, Day.today()) }
        LockScreen.update(context)
        Gate.sync(context, d)
        Gate.tell(context, d)
        return d
    }

    /** Whether there's still something to remind of. */
    internal fun needed(kind: String, d: AppData, today: String): Boolean = when (kind) {
        "breakfast", "lunch", "dinner" -> dayLog(d, today).food.none { it.meal == kind }
        "workout" -> !doneToday(d.workout, today) && todayLetter(d.workout, today) != null
        "water" -> dayLog(d, today).water < d.settings.waterGoal
        "weigh" -> d.weights.none { it.day == today }
        "report" -> weekReport(d, weekStart(today), today).let { it.daysLogged > 0 || it.workouts > 0 }
        else -> false
    }

    /** What a tap on a reminder opens. */
    internal fun opens(kind: String): String = when (kind) {
        "workout" -> ACTION_WORKOUT
        "water" -> ACTION_WATER
        "weigh" -> ACTION_WEIGH
        "report" -> ACTION_REPORT
        else -> ACTION_ADD_MEAL + kind
    }

    private fun remind(context: Context, kind: String, d: AppData) {
        val now = LocalDateTime.now()
        val today = Day.today()
        if (!needed(kind, d, today)) return
        // A reminder goes away by itself once it's no use any more.
        val midnight = Duration.between(now, now.toLocalDate().plusDays(1).atStartOfDay()).toMillis()
        val open = Notify.open(context, opens(kind), code(kind))
        val b = Notify.builder(context, Notify.CH_REMIND).setAutoCancel(true).setGroup(BUNDLE).setContentIntent(open)
            .setTimeoutAfter(midnight).addExtras(Bundle().apply { putString(EXTRA_KIND, kind) })
        when (kind) {
            "breakfast", "lunch", "dinner" -> b.setContentTitle("Log $kind").setContentText("Snap a photo or type what you ate.")
            "workout" -> {
                val letter = todayLetter(d.workout, today) ?: return
                val lifts = liftsOf(d.workout, letter, today)
                b.setContentTitle(planName(d.workout, letter) + " today")
                    .setContentText(lifts.take(2).joinToString(", ") { it.name } + if (lifts.size > 2) " and ${lifts.size - 2} more" else "")
            }
            "water" -> {
                val add = PendingIntent.getBroadcast(context, WATER_ID, Intent(context, ReminderReceiver::class.java).setAction(ADD_WATER), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                b.setContentTitle("Water: ${dayLog(d, today).water} of ${d.settings.waterGoal} glasses").setContentText("Have a glass now?")
                    .addAction(NotificationCompat.Action(0, "Drank a glass", add)).setTimeoutAfter(110 * 60_000L)
            }
            "weigh" -> b.setContentTitle("Weigh-in day").setContentText("Step on the scale before breakfast, then log it.")
            "report" -> b.setContentTitle("Your week").setContentText(reportLine(weekReport(d, weekStart(today), today))).setTimeoutAfter(midnight + 24 * 3_600_000L)
        }
        Notify.post(context, place(kind), b.build())
        bundle(context, place(kind), b, open)
    }

    private fun showing(context: Context): List<StatusBarNotification> =
        runCatching { context.getSystemService(NotificationManager::class.java).activeNotifications.filter { it.id in PLACES } }.getOrDefault(emptyList())

    /** From two on, Android folds the reminders into one line. A tap on that line goes where the newest one goes. */
    private fun bundle(context: Context, id: Int, newest: NotificationCompat.Builder, open: PendingIntent) {
        val others = showing(context).filter { it.id != id }
        if (others.isEmpty()) return
        val titles = listOf(newest.build().extras) + others.map { it.notification.extras }
        val lines = titles.mapNotNull { it.getCharSequence(NotificationCompat.EXTRA_TITLE) }
        val style = NotificationCompat.InboxStyle().also { s -> lines.forEach { s.addLine(it) } }
        val b = Notify.builder(context, Notify.CH_REMIND).setAutoCancel(true).setGroup(BUNDLE).setGroupSummary(true).setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
            .setContentTitle("${lines.size} reminders").setContentText(lines.first()).setStyle(style).setContentIntent(open).setTimeoutAfter(36 * 3_600_000L)
        Notify.post(context, BUNDLE_ID, b.build())
    }

    /** Takes away the reminders for what has been done meanwhile. */
    fun tidy(context: Context, d: AppData) {
        val shown = showing(context)
        val today = Day.today()
        val done = shown.filter { n -> n.notification.extras.getString(EXTRA_KIND)?.let { !needed(it, d, today) } == true }
        done.forEach { Notify.cancel(context, it.id) }
        if (done.isNotEmpty() && done.size == shown.size) Notify.cancel(context, BUNDLE_ID)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        Reminders.receive(context, intent) { result.finish() }
    }
}

/** After a restart or an app update, alarms have to be set again. */
class BootReceiver : BroadcastReceiver() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + Crashes.background)

    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        val app = context.applicationContext
        scope.launch {
            try {
                val d = Reminders.newDay(app)
                Reminders.reschedule(app, d)
                val now = System.currentTimeMillis()
                d.workout.restEnd?.takeIf { it > now }?.let { Timers.start(app, Timers.REST, it, "Resting", "Rest's over", d.workout.restLabel) }
                d.workout.finisherEnd?.takeIf { it > now }?.let { Timers.start(app, Timers.FINISHER, it, "Finisher", "Finisher's done", "Log your rounds.") }
            } finally {
                result.finish()
            }
        }
    }
}
