package app.fittrack.system

import app.fittrack.data.planName
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import app.fittrack.ACTION_ADD_FOOD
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

/** Daily and weekly reminders. Each alarm posts its notification only if it's still needed, then sets the next one. */
object Reminders {
    val KINDS = listOf("breakfast", "lunch", "dinner", "workout", "water", "weigh", "report", "backup", "lock")
    private val WATER_HOURS = listOf(10, 12, 14, 16, 18, 20)
    const val ADD_WATER = "app.fittrack.ADD_WATER"
    private const val EXTRA_KIND = "kind"
    private const val WATER_ID = 210

    private fun code(kind: String) = 200 + KINDS.indexOf(kind)

    private fun enabled(kind: String, s: Settings): Boolean = when (kind) {
        "breakfast", "lunch", "dinner" -> s.remindMeals
        "workout" -> s.remindWorkout
        "water" -> s.remindWater
        "weigh" -> s.remindWeigh
        "report" -> s.remindReport
        "backup" -> s.backupUri != null
        "lock" -> s.lockOn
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
            // The lock screen starts the new day just after midnight.
            "lock" -> daily(LocalTime.of(0, 1))
            else -> daily(LocalTime.of(3, 15))
        }
    }

    private fun pending(context: Context, kind: String): PendingIntent =
        PendingIntent.getBroadcast(
            context, code(kind),
            Intent(context, ReminderReceiver::class.java).putExtra(EXTRA_KIND, kind),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun schedule(context: Context, kind: String, s: Settings) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = pending(context, kind)
        if (!enabled(kind, s)) {
            am.cancel(pi)
            return
        }
        val t = next(kind, s, LocalDateTime.now()).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi) }
    }

    /** Sets or clears every reminder to match the settings. */
    fun reschedule(context: Context, d: AppData) {
        val app = context.applicationContext
        Notify.channels(app)
        KINDS.forEach { schedule(app, it, d.settings) }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + Crashes.background)

    internal fun receive(context: Context, intent: Intent, done: () -> Unit) {
        val app = context.applicationContext
        scope.launch {
            try {
                if (intent.action == ADD_WATER) {
                    Store.update(app) { addWater(it, Day.today(), 1) }
                    Notify.cancel(app, WATER_ID)
                } else {
                    val kind = intent.getStringExtra(EXTRA_KIND) ?: return@launch
                    val d = Store.load(app)
                    when (kind) {
                        "backup" -> AutoBackup.run(app)
                        "lock" -> LockScreen.update(app)
                        else -> remind(app, kind, d)
                    }
                    schedule(app, kind, Store.load(app).settings)
                }
            } finally {
                done()
            }
        }
    }

    private fun remind(context: Context, kind: String, d: AppData) {
        val today = Day.today()
        val log = dayLog(d, today)
        val b = Notify.builder(context, Notify.CH_REMIND).setAutoCancel(true)
        val id = code(kind)
        when (kind) {
            "breakfast", "lunch", "dinner" -> {
                if (log.food.any { it.meal == kind }) return
                b.setContentTitle("Log ${kind}").setContentText("Snap a photo or type what you ate.")
                    .setContentIntent(Notify.open(context, ACTION_ADD_FOOD, id))
            }
            "workout" -> {
                if (doneToday(d.workout, today)) return
                val letter = todayLetter(d.workout, today) ?: return
                val lifts = liftsOf(d.workout, letter, today)
                b.setContentTitle(planName(d.workout, letter) + " today")
                    .setContentText(lifts.take(2).joinToString(", ") { it.name } + if (lifts.size > 2) " and ${lifts.size - 2} more" else "")
                    .setContentIntent(Notify.open(context, ACTION_WORKOUT, id))
            }
            "water" -> {
                val goal = d.settings.waterGoal
                if (log.water >= goal) return
                val add = PendingIntent.getBroadcast(context, WATER_ID, Intent(context, ReminderReceiver::class.java).setAction(ADD_WATER), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                b.setContentTitle("Water: ${log.water} of $goal glasses").setContentText("Have a glass now?")
                    .setContentIntent(Notify.open(context, ACTION_ADD_FOOD, id))
                    .addAction(NotificationCompat.Action(0, "Drank a glass", add))
                    .setTimeoutAfter(110 * 60_000L)
                Notify.post(context, WATER_ID, b.build())
                return
            }
            "weigh" -> {
                if (d.weights.any { it.day == today }) return
                b.setContentTitle("Weigh-in day").setContentText("Step on the scale before breakfast, then log it.")
                    .setContentIntent(Notify.open(context, ACTION_WEIGH, id))
            }
            "report" -> {
                val r = weekReport(d, weekStart(today), today)
                if (r.daysLogged == 0 && r.workouts == 0) return
                b.setContentTitle("Your week").setContentText(reportLine(r))
                    .setContentIntent(Notify.open(context, ACTION_REPORT, id))
            }
            else -> return
        }
        Notify.post(context, id, b.build())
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
                val d = Store.load(app)
                Reminders.reschedule(app, d)
                Gate.sync(app, d)
                LockScreen.update(app)
                val now = System.currentTimeMillis()
                d.workout.restEnd?.takeIf { it > now }?.let { Timers.start(app, Timers.REST, it, "Resting", "Rest's over", d.workout.restLabel) }
                d.workout.finisherEnd?.takeIf { it > now }?.let { Timers.start(app, Timers.FINISHER, it, "Finisher", "Finisher's done", "Log your rounds.") }
            } finally {
                result.finish()
            }
        }
    }
}
