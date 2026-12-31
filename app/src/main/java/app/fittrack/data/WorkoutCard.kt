package app.fittrack.data

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** What the home screen says about today's workout: how it stands, what's next with its picture, and the button for it. */
data class WorkoutCard(
    val label: String,
    val title: String,
    val details: List<String> = emptyList(),
    val anim: String? = null,
    /** Sets done and planned, once there's a workout today. */
    val done: Int = 0,
    val sets: Int = 0,
    val step: Step? = null,
    /** [label] in a few letters, for a widget too narrow for it. */
    val brief: String = label,
) {
    /** The main button's words, and shorter ones for a narrow widget. */
    enum class Step(val words: String, val short: String) { Done("Done", "Done"), Start("Start", "Start"), Timer("Open timer", "Timer"), Finish("Finish workout", "Finish") }

    /** Only what's to be done can be skipped. */
    val skip: Boolean get() = step == Step.Done
}

private val PLAIN_REPS = Regex("[\\d\\s–-]+")

/** "8–10 × 20 kg", "12 reps" or "30–45 s": what to do in set [k]. */
fun targetLine(l: Lift, k: Int, step: Double): String {
    val reps = repsAt(l, k)
    val kg = kgAt(l, k, step)
    return if (kg > 0) "$reps × ${kg1(kg)} kg" else if (PLAIN_REPS.matches(reps)) "$reps reps" else reps
}

fun workoutCard(d: AppData, today: String, now: Long, zone: ZoneId = ZoneId.systemDefault()): WorkoutCard {
    val w = d.workout
    val letter = todayLetter(w, today)
    if (letter == null) {
        val s = w.sessions.lastOrNull { it.day == today }
        return when {
            letters(w).isEmpty() -> WorkoutCard("No workouts yet", "Plan your workouts")
            s != null -> WorkoutCard("Done today", sessionName(w, s), listOfNotNull("${s.minutes} min", nextLine(w, today)), brief = "Done")
            doneToday(w, today) -> WorkoutCard("Done today", nextLine(w, today) ?: "Workout done", brief = "Done")
            else -> WorkoutCard("Rest day", nextLine(w, today) ?: "Nothing planned", brief = "Rest")
        }
    }
    val p = progressOf(w, letter)
    val lifts = liftsOf(w, letter, today)
    val n = nextUp(w, letter, today)
    val rest = w.restEnd?.takeIf { it > now && n != Next.Done }?.let { DateTimeFormatter.ofPattern("h:mm", Locale.ENGLISH).format(Instant.ofEpochMilli(it).atZone(zone)) }
    val name = planName(w, letter)
    val card = WorkoutCard(
        label = if (rest != null) "Rest until $rest" else name, brief = if (rest != null) "Until $rest" else if (name == "Workout $letter") letter else name,
        title = "All sets done", done = lifts.sumOf { minOf(setsDone(p, it), it.sets) }, sets = lifts.sumOf { it.sets },
    )
    val step = if (p.hold != null) WorkoutCard.Step.Start else WorkoutCard.Step.Done
    return when (n) {
        is Next.WarmUp -> card.copy(title = n.warm.name, details = listOf(n.warm.amount), anim = n.warm.anim, step = step)
        is Next.Lifting -> card.copy(title = n.lift.name, details = listOf(setTitle(n.lift, n.setNo), targetLine(n.lift, n.setNo, w.step)), anim = n.lift.anim, step = step)
        is Next.Fin -> card.copy(title = "Finisher", details = listOf("${n.finisher.minutes} min"), anim = n.finisher.parts.firstOrNull()?.anim, step = WorkoutCard.Step.Timer)
        Next.Done -> card.copy(step = WorkoutCard.Step.Finish)
    }
}
