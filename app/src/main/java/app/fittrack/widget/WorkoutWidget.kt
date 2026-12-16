package app.fittrack.widget

import app.fittrack.data.nextLine
import app.fittrack.data.isRestDay
import app.fittrack.data.planName
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.glance.Button
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.width
import app.fittrack.ACTION_WORKOUT
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.Next
import app.fittrack.data.Store
import app.fittrack.data.finishWorkout
import app.fittrack.data.kg1
import app.fittrack.data.letterOn
import app.fittrack.data.nextUp
import app.fittrack.data.resume
import app.fittrack.data.skip
import app.fittrack.data.tick
import app.fittrack.data.todayLetter
import app.fittrack.data.nextLabel
import app.fittrack.data.progressOf
import app.fittrack.data.restAfter
import app.fittrack.system.Timers
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class WorkoutWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        Store.load(context)
        provideContent {
            val d by Store.data.collectAsState()
            Themed(context, d) { d?.let { WorkoutBody(context, it) } }
        }
    }
}

class WorkoutWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WorkoutWidget()
}

class DoneSetAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val today = Day.today()
        val before = Store.load(context).workout
        val letter = todayLetter(before, today) ?: return
        val n = nextUp(before, letter, today)
        Timers.cancel(context, Timers.SET)
        val after = Store.update(context) { d -> d.copy(workout = tick(d.workout, letter, today)) }.workout
        // The last set of an exercise: the workout waits for the person to start the next one, with no rest timer.
        if (n is Next.Lifting && progressOf(after, letter).hold == null) {
            val rest = restAfter(progressOf(before, letter), n)
            if (rest > 0) {
                val end = System.currentTimeMillis() + rest * 1000L
                val label = nextLabel(nextUp(after, letter, today))
                Store.update(context) { it.copy(workout = it.workout.copy(restEnd = end, restLabel = label)) }
                Timers.start(context, Timers.REST, end, "Resting", "Rest's over", label)
            }
        }
    }
}

class ResumeAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val today = Day.today()
        Store.update(context) { d -> todayLetter(d.workout, today)?.let { d.copy(workout = resume(d.workout, it, today)) } ?: d }
    }
}

class SkipAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val today = Day.today()
        Store.update(context) { d ->
            val l = todayLetter(d.workout, today) ?: return@update d
            d.copy(workout = skip(d.workout, l, today))
        }
    }
}

class FinishAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val today = Day.today()
        Store.update(context) { d ->
            val l = todayLetter(d.workout, today) ?: return@update d
            finishWorkout(d, l, today)
        }
    }
}

@Composable
private fun WorkoutBody(context: Context, d: AppData) {
    val today = Day.today()
    val w = d.workout
    val letter = todayLetter(w, today)
    val roomy = LocalSize.current.height >= 140.dp
    val open = actionStartActivity(Widgets.open(context, ACTION_WORKOUT))
    Column(cardModifier.clickable(open)) {
        if (letter == null) {
            val s = w.sessions.lastOrNull { it.day == today }
            WLabel(if (app.fittrack.data.letters(w).isEmpty()) "No workouts yet" else if (isRestDay(w, today, today)) "Rest day" else (s?.let { planName(w, it.letter) } ?: "Workout") + " done ✓")
            WTitle(nextLine(w, today) ?: "Tap to plan your workouts")
            if (roomy && s != null) WDetail("${s.minutes} min · ${s.sets} sets")
            return@Column
        }
        val n = nextUp(w, letter, today)
        val rest = w.restEnd?.takeIf { it > System.currentTimeMillis() }
        val held = progressOf(w, letter).hold != null && n != Next.Done
        WLabel(if (rest != null) "Rest until " + DateTimeFormatter.ofPattern("h:mm").format(Instant.ofEpochMilli(rest).atZone(ZoneId.systemDefault())) else if (held) "Done ✓ · Up next" else "Today · " + planName(w, letter))
        when (n) {
            is Next.WarmUp -> { WTitle(n.warm.name); if (roomy) WDetail("Warm-up · ${n.warm.amount}") }
            is Next.Lifting -> {
                WTitle(n.lift.name)
                WDetail("Set ${n.setNo} of ${n.lift.sets} · ${n.lift.reps}" + (n.lift.load ?: n.lift.kg).let { if (it > 0) " · ${kg1(it)} kg" else "" })
            }
            is Next.Fin -> { WTitle("Finisher"); if (roomy) WDetail("${n.finisher.minutes} min, as many rounds as you can") }
            Next.Done -> { WTitle("All sets done"); if (roomy) WDetail("Finish to log it") }
        }
        Spacer(GlanceModifier.defaultWeight())
        Row(GlanceModifier.fillMaxWidth()) {
            when (n) {
                Next.Done -> Button("Finish workout", actionRunCallback<FinishAction>(), GlanceModifier.defaultWeight())
                is Next.Fin -> Button("Open timer", open, GlanceModifier.defaultWeight())
                else -> if (held) {
                    Button("Start", actionRunCallback<ResumeAction>(), GlanceModifier.defaultWeight())
                } else {
                    Button("Done", actionRunCallback<DoneSetAction>(), GlanceModifier.defaultWeight())
                    Spacer(GlanceModifier.width(8.dp))
                    Button("Skip", actionRunCallback<SkipAction>(), colors = secondaryColors())
                }
            }
        }
    }
}
