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

/**
 * What the gate remembers: the app in front, and which apps may open until when. [held] is the app it stands before,
 * until the person gets through or opens something else; [shownAt] and [tries] are when it was last put there and how often.
 */
data class GateState(
    val front: String? = null, val passes: Map<String, Long> = emptyMap(), val allUntil: Long = 0,
    val held: String? = null, val shownAt: Long = 0, val tries: Int = 0,
)

fun hasPass(s: GateState, app: String, now: Long): Boolean = now < s.allUntil || now < (s.passes[app] ?: 0)

/** The phone's clock was set forward, or back when [by] is below zero: a pass still lasts as long as it was given for. */
fun clockSet(s: GateState, by: Long): GateState =
    s.copy(passes = s.passes.mapValues { it.value + by }, allUntil = s.allUntil + by, shownAt = s.shownAt + by)

/** Where Android's own permission questions come from. */
private val QUESTIONS = setOf("com.google.android.permissioncontroller", "com.android.permissioncontroller")

/**
 * [app] came to the front at [now]. Returns the new state and whether to show the gate over it.
 * The gate only shows as an app is opened, so a pass that runs out doesn't interrupt an app already in use.
 * [own] is FitTrack itself, whose gate coming to the front isn't the person moving on.
 */
fun onFront(s: GateState, app: String, now: Long, needed: Boolean, apps: Set<String>, own: String = ""): Pair<GateState, Boolean> {
    val opened = app != s.front
    val show = opened && needed && app in apps && !hasPass(s, app, now)
    val next = s.copy(front = app)
    return when {
        show -> next.copy(held = app, shownAt = now, tries = if (app == s.held) s.tries else 0) to true
        opened && app != own -> next.copy(held = null, tries = 0) to false
        else -> next to false
    }
}

/**
 * Goes through the apps that came to the front since the last look, oldest first. Returns the new state and the app
 * to show the gate over: only the one still in front, not one that was opened and left again in between.
 * A permission question stands over the app that asks it, so that app is still the one in front.
 */
fun onFronts(s: GateState, opened: List<String>, now: Long, needed: Boolean, apps: Set<String>, own: String = ""): Pair<GateState, String?> {
    var state = s
    var gate: String? = null
    for (app in opened) {
        if (app in QUESTIONS) continue
        val (next, show) = onFront(state, app, now, needed, apps, own)
        state = next
        if (show) gate = app else if (app != gate) gate = null
    }
    return state to gate
}

/** How long the gate gets to come up before it's put there again, and how often it's tried in a row. */
const val GATE_AGAIN_MS = 1000L
const val GATE_TRIES = 8

/**
 * The app that slipped past, if one did: an app's next screen can land on top of the gate. It's still in front without
 * a pass and the gate isn't [showing], so the gate goes back over it.
 */
fun slippedPast(s: GateState, now: Long, needed: Boolean, showing: Boolean): Pair<GateState, String?> {
    val app = s.held
    if (showing) return s.copy(tries = 0) to null
    if (!needed || app == null || app != s.front || hasPass(s, app, now) || now - s.shownAt < GATE_AGAIN_MS || s.tries >= GATE_TRIES) return s to null
    return s.copy(shownAt = now, tries = s.tries + 1) to app
}

fun squatPass(s: GateState, now: Long): GateState = s.copy(allUntil = now + SQUAT_PASS_MS)

fun waitPass(s: GateState, app: String, now: Long): GateState =
    s.copy(passes = s.passes.filterValues { it > now } + (app to now + WAIT_PASS_MS))

/** Whole seconds left of the wait that began at [from], rounded up, so it shows 30 first and 0 only when it's over. */
fun waitLeft(from: Long, now: Long): Int = ((from + GATE_WAIT_MS - now).coerceIn(0, GATE_WAIT_MS) + 999).toInt() / 1000
