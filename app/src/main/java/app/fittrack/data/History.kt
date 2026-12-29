package app.fittrack.data

/*
 * Finished workouts after the fact: changing, deleting and reopening them, and closing the ones left open on an earlier day.
 * A finished workout is kept twice, as a session with its sets and as an activity with its calories on the same day.
 * The two carry the same time and change together.
 */

fun sessionName(w: WorkoutState, s: Session): String = s.name.ifBlank { planName(w, s.letter) }

private fun Activity.of(s: Session) = src == "workout" && t == s.t

private fun AppData.withActivity(s: Session, change: (Activity) -> Activity?): AppData =
    if (dayLog(this, s.day).act.none { it.of(s) }) this
    else withDay(s.day) { l -> l.copy(act = l.act.mapNotNull { if (it.of(s)) change(it) else it }) }

/** The finished workout an activity stands for; null for a walk and the like. */
fun sessionOf(w: WorkoutState, a: Activity): Session? = if (a.src != "workout") null else w.sessions.firstOrNull { a.of(it) }

/** What a finished workout looks like on the calorie side. */
internal fun exLogs(lifts: List<LiftLog>): List<ExLog> = lifts.filter { it.sets.isNotEmpty() }.map { l ->
    ExLog(l.name, l.sets.size, (l.sets.firstOrNull { it.type != SetType.Warmup } ?: l.sets.first()).reps, l.sets.maxOf { it.kg })
}

/** Changes the minutes, rounds or sets of the workout finished at [t]; its calories follow its minutes. */
fun editSession(d: AppData, t: Long, change: (Session) -> Session): AppData {
    val old = d.workout.sessions.firstOrNull { it.t == t } ?: return d
    val new = change(old).let { s ->
        val lifts = s.lifts.filter { it.sets.isNotEmpty() }
        // A workout from version 1.0 has a number of sets but not the sets themselves.
        s.copy(lifts = lifts, sets = if (old.lifts.isEmpty()) s.sets else lifts.sumOf { it.sets.size }, minutes = s.minutes.coerceIn(1, 600), rounds = s.rounds.coerceIn(0, 99))
    }
    if (new == old) return d
    return d.copy(workout = d.workout.copy(sessions = d.workout.sessions.map { if (it.t == t) new else it })).withActivity(old) { a ->
        a.copy(
            min = new.minutes, kcal = if (new.minutes == old.minutes) a.kcal else metKcal(a.type, a.intensity, new.minutes, currentKg(d)),
            ex = if (new.lifts == old.lifts) a.ex else exLogs(new.lifts),
        )
    }
}

/** Deletes the workout finished at [t]. If it was the only one today, today's workout is open again. */
fun deleteSession(d: AppData, t: Long, today: String): AppData {
    val s = d.workout.sessions.firstOrNull { it.t == t } ?: return d
    val left = d.workout.sessions.filter { it.t != t }
    var w = d.workout.copy(sessions = left)
    if (s.day == today && doneToday(w, today) && left.none { it.day == today }) {
        w = w.copy(due = today, letter = s.letter.takeIf { it in letters(w) } ?: w.letter)
    }
    return d.copy(workout = w).withActivity(s) { null }
}

/** Whether today's finished workout can be opened again: its workout is still in the plan and isn't already under way. */
fun canReopen(w: WorkoutState, s: Session, today: String): Boolean =
    s.day == today && s.lifts.isNotEmpty() && planOf(w, s.letter) != null && !anyDone(progressOf(w, s.letter))

/** Opens the workout finished today at [t] again, with its sets still ticked, to go on with it. */
fun reopenSession(d: AppData, t: Long, today: String, now: Long = System.currentTimeMillis()): AppData {
    val s = d.workout.sessions.firstOrNull { it.t == t } ?: return d
    if (!canReopen(d.workout, s, today)) return d
    val without = deleteSession(d, t, today)
    val m = materialize(without.workout)
    val base = planOf(m, s.letter)!!.lifts
    // An exercise that was only there for that session comes back for this one.
    val extra = s.lifts.filter { l -> base.none { it.id == l.id } }.map { l -> Lift(l.id, l.name, l.sets.size, "${l.sets.first().reps}", l.sets.first().kg, rest = 60, custom = true) }
    val w = m.copy(plans = m.plans!!.map { if (it.id == s.letter) it.copy(lifts = it.lifts + extra) else it })
    val planned = liftsOf(w.copy(progress = w.progress - s.letter), s.letter, today).associateBy { it.id }
    val rows = s.lifts.mapNotNull { l ->
        val plan = rowsOf(planned[l.id] ?: return@mapNotNull null)
        val done = l.sets.mapIndexed { i, x -> plan.getOrNull(i)?.takeIf { it.type == x.type } ?: SetSpec(x.type) }
        (l.id to done + plan.drop(done.size)).takeIf { it.second != plan }
    }.toMap()
    val time = s.minutes * 60_000L
    val p = Progress(
        warm = warmOf(w, s.letter).map { it.id }.toSet(), sets = s.lifts.associate { it.id to it.sets.size }, logs = s.lifts.associate { it.id to it.sets },
        rounds = s.rounds, fin = s.rounds > 0, rows = rows, base = base, startedAt = now - time, last = now, active = time,
    )
    return without.copy(workout = pickWorkout(w, s.letter, today).let { it.copy(progress = it.progress + (s.letter to p)) })
}

/**
 * Finishes without asking what to keep, for the widget and for a workout left open. Exercises added or swapped in stay
 * in the plan, ones taken out for the day come back, and the plan's sets and weights stay as they were.
 */
fun finishQuietly(d: AppData, letter: String, today: String, now: Long = System.currentTimeMillis()): AppData =
    finishKeeping(d, letter, today, keptQuietly(d.workout, letter, today), now)

private fun keptQuietly(w: WorkoutState, letter: String, day: String): Set<String> =
    planChanges(w, letter, day).filter { it.kind == PlanChange.Kind.Added || it.kind == PlanChange.Kind.Swapped }.map { it.key }.toSet()

/** Without anything done for this long, a workout from an earlier day counts as over. */
const val LEFT_MS = 6 * 3_600_000L

/** Goes on after all with a workout from an earlier day that [rollOver] would close. */
fun goOn(d: AppData, letter: String, today: String, now: Long = System.currentTimeMillis()): AppData {
    val p = d.workout.progress[letter] ?: return d
    return rollOver(d.copy(workout = d.workout.copy(progress = d.workout.progress + (letter to p.copy(last = now)))), today, now)
}

/**
 * Closes workouts left open on an earlier day: one with sets done is saved to the day it was done, one without loses its
 * ticks. A workout still under way at midnight goes on, whatever the new day has planned.
 */
fun rollOver(d: AppData, today: String, now: Long = System.currentTimeMillis()): AppData {
    var out = d
    for ((letter, p) in d.workout.progress) {
        val at = p.last ?: p.startedAt ?: continue
        val day = Day.of(p.startedAt ?: at)
        if (day >= today) continue
        val w = out.workout
        if (now - at < LEFT_MS) {
            if (anyDone(p) && todayLetter(w, today) != letter) out = out.copy(workout = pickWorkout(w, letter, today))
            continue
        }
        val worked = p.sets.values.any { it > 0 } || p.rounds > 0 || p.fin
        out = if (worked && planOf(w, letter) != null) finishQuietly(out, letter, day, at)
        else out.copy(workout = putBack(w, letter, p.base.orEmpty(), planChanges(w, letter, day).filter { it.key !in keptQuietly(w, letter, day) }).let { it.copy(progress = it.progress - letter) })
        // What was chosen or finished since stays: only the old workout is closed.
        if (w.pickedDay == today || (w.due != null && w.due > Day.add(day, 1))) {
            out = out.copy(workout = out.workout.copy(letter = w.letter, due = w.due, picked = w.picked, pickedDay = w.pickedDay))
        }
        if (w.progress.any { (l, x) -> l != letter && x.last != null && now - x.last < LEFT_MS }) {
            out = out.copy(workout = out.workout.copy(restEnd = w.restEnd, setStart = w.setStart, setEnd = w.setEnd, finisherEnd = w.finisherEnd))
        }
    }
    return out
}
