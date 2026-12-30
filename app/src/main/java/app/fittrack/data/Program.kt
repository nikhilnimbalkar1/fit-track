package app.fittrack.data

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The 12-week program. Weeks 1–3 lay the foundation, week 4 is a deload, weeks 5–7 add a set to the main lifts,
 * week 8 deloads, weeks 9–11 move the main lifts to heavier sets of 6–8, week 12 deloads, then it starts again.
 */
data class Phase(val week: Int, val name: String, val note: String, val deload: Boolean = false, val build: Boolean = false, val strength: Boolean = false)

fun phaseFor(week: Int): Phase = when (week) {
    in 1..3 -> Phase(week, "Foundation", "Learn the moves and add weight when you hit the top of the rep range.")
    4, 8, 12 -> Phase(week, "Deload", "Lighter and fewer sets this week, so your body catches up.", deload = true)
    in 5..7 -> Phase(week, "Build", "One extra set on the main lifts.", build = true)
    else -> Phase(week, "Strength", "Main lifts: heavier, 6–8 reps, 2 minutes' rest.", strength = true)
}

/** The program week (1–12) for [day]; week 1 until the first workout is finished. */
fun programWeek(w: WorkoutState, day: String): Int {
    val start = w.programStart ?: return 1
    val k = Day.between(start, day)
    return if (k < 0) 1 else ((k / 7) % 12 + 1).toInt()
}

fun phaseOn(w: WorkoutState, day: String): Phase? = if (w.programOn) phaseFor(programWeek(w, day)) else null

/** The big compound lifts that lead each workout. */
fun isMain(l: Lift) = !l.custom && l.group == null && l.rest >= 90

fun roundDown(kg: Double, step: Double): Double = if (step <= 0) kg else floor(kg / step + 1e-9) * step

fun roundKg(kg: Double): Double = (kg * 100).roundToInt() / 100.0

fun applyPhase(l: Lift, ph: Phase?, step: Double): Lift = when {
    ph == null -> l
    // Fewer sets, but still two where there were two or more.
    ph.deload -> max(minOf(2, l.sets), (l.sets * 0.6).roundToInt()).let { n ->
        l.copy(
            sets = n, load = if (l.kg > 0) roundKg(roundDown(l.kg * 0.8, step)) else null,
            // Drop sets go first; sets with their own weight get lighter too.
            rows = l.rows?.let { rowsOf(l).sortedBy { r -> r.type == SetType.Drop }.take(n).map { r -> r.copy(kg = r.kg?.let { roundKg(roundDown(it * 0.8, step)) }) } },
        )
    }
    ph.build && isMain(l) -> l.copy(sets = l.sets + 1, rows = l.rows?.let {
        // The added set goes right after the last ordinary one, before any drop set.
        rowsOf(l).toMutableList().apply { val i = indexOfLast { it.type == SetType.Normal }; add(i + 1, getOrNull(i) ?: SetSpec()) }
    })
    ph.strength && isMain(l) -> l.copy(reps = "6–8", rest = 120)
    else -> l
}

/** "8–12 / side" → 8..12; "10" → 10..10. */
fun repRange(reps: String): IntRange? {
    Regex("(\\d+)\\s*[–—-]\\s*(\\d+)").find(reps)?.let { return (it.groupValues[1].toIntOrNull() ?: return null)..(it.groupValues[2].toIntOrNull() ?: return null) }
    return Regex("(\\d+)").find(reps)?.groupValues?.get(1)?.toIntOrNull()?.let { it..it }
}

/** Estimated one-rep max (Epley). Bodyweight sets have none. */
fun e1rm(s: SetLog): Double = if (s.kg <= 0 || s.reps <= 0) 0.0 else if (s.reps == 1) s.kg else s.kg * (1 + s.reps / 30.0)

data class Best(val liftId: String, val name: String, val e1rm: Double, val set: SetLog, val day: String)

/** Whether a finished exercise's sets are seconds, like a plank's: a built-in exercise for time, or one whose sets all took as long as they count. */
val LiftLog.inSeconds: Boolean
    get() = timed ?: (KNOWN_LIFTS[id]?.let { isTimed(it.reps) } == true || sets.isNotEmpty() && sets.all { it.sec == it.reps })

/** A finished exercise that says itself whether its sets are [seconds]. */
fun liftLog(id: String, name: String, sets: List<SetLog>, seconds: Boolean): LiftLog =
    LiftLog(id, name, sets).let { if (it.inSeconds == seconds) it else it.copy(timed = seconds) }

/** The same exercise with other sets. */
fun LiftLog.with(sets: List<SetLog>): LiftLog = liftLog(id, name, sets, inSeconds)

/** Its best estimated one-rep max; none for one that counts seconds. */
private fun LiftLog.top(): Double = if (inSeconds) 0.0 else sets.maxOfOrNull { e1rm(it) } ?: 0.0

/** Best set of each lift across [sessions]. */
fun bests(sessions: List<Session>): Map<String, Best> {
    val out = mutableMapOf<String, Best>()
    for (s in sessions) for (l in s.lifts) if (!l.inSeconds) for (set in l.sets) {
        val e = e1rm(set)
        if (e <= 0) continue
        val cur = out[l.id]
        if (cur == null || e > cur.e1rm + 1e-9) out[l.id] = Best(l.id, l.name, e, set, s.day)
    }
    return out
}

/** Each session's best estimated max for one lift, oldest first. */
fun strengthSeries(sessions: List<Session>, liftId: String): List<Pair<String, Double>> =
    sessions.mapNotNull { s ->
        val best = s.lifts.firstOrNull { it.id == liftId }?.top() ?: 0.0
        if (best > 0) s.day to best else null
    }

/** Lifts with any logged weight, most recent first: (id, name). */
fun loggedLifts(sessions: List<Session>): List<Pair<String, String>> {
    val seen = linkedMapOf<String, String>()
    for (s in sessions.asReversed()) for (l in s.lifts) if (l.id !in seen && l.top() > 0) seen[l.id] = l.name
    return seen.map { it.key to it.value }
}

/** Names of lifts in [logs] that beat a best from [before]. A lift's first log isn't a record. */
fun newRecords(before: List<Session>, logs: List<LiftLog>): List<String> {
    val b = bests(before)
    return logs.filter { l ->
        val prev = b[l.id] ?: return@filter false
        l.top() > prev.e1rm + 1e-9
    }.map { it.name }
}

/** Ready for more: every planned set reached the top of the rep range at the working weight. */
fun readyForMore(l: Lift, logs: List<SetLog>): Boolean {
    val top = repRange(l.reps)?.last ?: return false
    if (l.kg <= 0 || l.load != null || logs.size < l.sets) return false
    return logs.take(l.sets).all { it.reps >= top && it.kg >= l.kg - 1e-9 }
}

/** Seconds spent in timed sets during a session. */
fun workSeconds(s: Session): Int = s.lifts.sumOf { l -> l.sets.sumOf { it.sec ?: 0 } }

/** Minutes of timed work per session, oldest first, for sessions that were timed. */
fun workSeries(sessions: List<Session>): List<Pair<String, Double>> =
    sessions.mapNotNull { s -> workSeconds(s).takeIf { it > 0 }?.let { s.day to it / 60.0 } }

/** Average length of a timed set of one lift in a session; null if none were timed. */
fun avgSetSeconds(s: Session, liftId: String): Int? =
    s.lifts.firstOrNull { it.id == liftId }?.sets?.mapNotNull { it.sec }?.takeIf { it.isNotEmpty() }?.average()?.roundToInt()

/** Each session's average set time for one lift, oldest first. */
fun setTimeSeries(sessions: List<Session>, liftId: String): List<Pair<String, Double>> =
    sessions.mapNotNull { s -> avgSetSeconds(s, liftId)?.let { s.day to it.toDouble() } }

/** "0:42", "1:05". */
fun mmss(sec: Int): String = "${sec / 60}:${(sec % 60).toString().padStart(2, '0')}"
