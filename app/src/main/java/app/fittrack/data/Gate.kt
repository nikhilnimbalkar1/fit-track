package app.fittrack.data

/*
 * The app gate: until today's workout is done, opening one of the chosen apps shows FitTrack first.
 * It's never a full lock. Ten squats or a 30-second wait always lets the person through.
 */

const val GATE_SQUATS = 10
const val GATE_WAIT_MS = 30_000L

/** Ten squats open every chosen app for an hour. */
const val SQUAT_PASS_MS = 60 * 60_000L

/** Waiting opens only the app that was waited for, for ten minutes. */
const val WAIT_PASS_MS = 10 * 60_000L

/** Whether the gate has anything to guard: it's on, apps are chosen, and a workout is planned today and not done. */
fun gateNeeded(d: AppData, today: String): Boolean =
    d.settings.gateOn && d.settings.gateApps.isNotEmpty() && workoutOpen(d.workout, today)

/** A workout planned for [today] that isn't finished. A second workout picked after finishing one doesn't count. */
fun workoutOpen(w: WorkoutState, today: String): Boolean =
    !doneToday(w, today) && w.sessions.none { it.day == today } && todayLetter(w, today) != null

/** What the gate remembers: the app in front, and which apps may open until when. */
data class GateState(val front: String? = null, val passes: Map<String, Long> = emptyMap(), val allUntil: Long = 0)

fun hasPass(s: GateState, app: String, now: Long): Boolean = now < s.allUntil || now < (s.passes[app] ?: 0)

/**
 * [app] came to the front at [now]. Returns the new state and whether to show the gate over it.
 * The gate only shows as an app is opened, so a pass that runs out doesn't interrupt an app already in use.
 */
fun onFront(s: GateState, app: String, now: Long, needed: Boolean, apps: Set<String>): Pair<GateState, Boolean> {
    val opened = app != s.front
    return s.copy(front = app) to (opened && needed && app in apps && !hasPass(s, app, now))
}

/**
 * Goes through the apps that came to the front since the last look, oldest first. Returns the new state and the app
 * to show the gate over: only the one still in front, not one that was opened and left again in between.
 */
fun onFronts(s: GateState, opened: List<String>, now: Long, needed: Boolean, apps: Set<String>): Pair<GateState, String?> {
    var state = s
    var gate: String? = null
    for (app in opened) {
        val (next, show) = onFront(state, app, now, needed, apps)
        state = next
        if (show) gate = app else if (app != gate) gate = null
    }
    return state to gate
}

fun squatPass(s: GateState, now: Long): GateState = s.copy(allUntil = now + SQUAT_PASS_MS)

fun waitPass(s: GateState, app: String, now: Long): GateState =
    s.copy(passes = s.passes.filterValues { it > now } + (app to now + WAIT_PASS_MS))

/** Whole seconds left of the wait that began at [from], rounded up, so it shows 30 first and 0 only when it's over. */
fun waitLeft(from: Long, now: Long): Int = ((from + GATE_WAIT_MS - now).coerceIn(0, GATE_WAIT_MS) + 999).toInt() / 1000
