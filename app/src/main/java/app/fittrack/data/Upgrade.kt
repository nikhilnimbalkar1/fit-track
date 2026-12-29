package app.fittrack.data

/** The version [upgrade] brings data to. */
const val DATA_VERSION = 3

/**
 * Brings data saved by an older FitTrack up to date, once:
 * - finished workouts keep the name they had, so changing or replacing a plan doesn't rename them;
 * - a weekly schedule filled from a plan whose workouts don't fit its days evenly (two workouts on three days) takes
 *   turns, so no workout is done twice as often as another.
 */
fun upgrade(d: AppData): AppData {
    if (d.version >= DATA_VERSION) return d
    val w = d.workout
    val sessions = w.sessions.map { s ->
        if (s.name.isNotBlank()) return@map s
        val logged = d.days[s.day]?.act?.firstOrNull { it.src == "workout" && it.t == s.t }?.name
        s.copy(name = logged?.ifBlank { null } ?: planName(w, s.letter))
    }
    return d.copy(version = DATA_VERSION, workout = w.copy(sessions = sessions, turns = w.turns || unevenSchedule(w)))
}
