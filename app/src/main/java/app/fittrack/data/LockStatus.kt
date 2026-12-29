package app.fittrack.data

/**
 * What the lock screen says about [day]: the workout and how far it's got, calories left (negative once over) and the streak.
 * [state] is empty on a rest day.
 */
data class LockStatus(val day: String, val title: String, val state: String, val done: Boolean, val kcalLeft: Int, val streak: Int)

fun lockStatus(d: AppData, today: String): LockStatus {
    val w = d.workout
    val finished = w.sessions.lastOrNull { it.day == today }
    val letter = todayLetter(w, today)
    val (title, state) = when {
        finished != null -> planName(w, finished.letter) to "Done"
        letter == null -> (if (letters(w).isEmpty()) "No workouts yet" else if (doneToday(w, today)) "Workout done" else "Rest day") to ""
        else -> planName(w, letter) to progressLine(w, letter, today)
    }
    val left = target(d, today) - totals(dayLog(d, today).food).kcal
    return LockStatus(today, title, state, finished != null || doneToday(w, today), left, streak(w.sessions, today))
}

private fun progressLine(w: WorkoutState, letter: String, today: String): String {
    val p = progressOf(w, letter)
    if (!anyDone(p)) return "Not started"
    val lifts = liftsOf(w, letter, today)
    return "${lifts.sumOf { minOf(setsDone(p, it), it.sets) }} of ${lifts.sumOf { it.sets }} sets"
}
