package app.fittrack.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.fittrack.data.Next
import app.fittrack.data.WorkoutState
import app.fittrack.system.Sounds
import kotlinx.coroutines.delay

/** Where the workout's clocks stand: the rest, a set's stopwatch, or a timed move's get-ready and countdown. */
class WorkoutClock(val now: Long, private val w: WorkoutState, lifting: Boolean) {
    val resting = (w.restEnd ?: 0L) > now
    val timing = w.setStart != null && lifting
    /** A timed move: GET_READY seconds to get set, then the time counting down to zero. */
    val countdown = timing && w.setEnd != null
    val readying = countdown && now < w.setStart!!
    val readyLeft = if (readying) left(w.setStart!!) else 0
    val holdLeft = if (countdown && !readying) left(w.setEnd!!).coerceAtLeast(0) else 0
    val elapsed = if (countdown && !readying) ((now - w.setStart!!) / 1000).toInt().coerceAtLeast(1) else 0
    val restLeft = if (resting) left(w.restEnd!!) else 0
    val finLeft = (w.finisherEnd ?: 0L).let { if (it > now) left(it) else 0 }
    val setSec = if (timing) ((now - w.setStart!!) / 1000).toInt() else 0
    val ended = countdown && now >= w.setEnd!!

    private fun left(end: Long) = ((end - now + 999) / 1000).toInt()
}

/** The workout's clocks, updated while one runs. Silent, so any number of places can show them. */
@Composable
fun rememberTime(w: WorkoutState, lifting: Boolean = true): WorkoutClock {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val restEnd = w.restEnd ?: 0L
    val finEnd = w.finisherEnd ?: 0L
    LaunchedEffect(restEnd, w.setStart, finEnd) {
        while (System.currentTimeMillis() < maxOf(restEnd, finEnd) || w.setStart != null) {
            now = System.currentTimeMillis()
            delay(100)
        }
        now = System.currentTimeMillis()
    }
    return WorkoutClock(now, w, lifting)
}

/**
 * [rememberTime] with its sounds: one a second for whichever clock is running, ticks, then 3-2-1 beeps and a rising "go"
 * when a countdown ends. [onEnded] gets a timed move's full seconds when its countdown reaches zero. Used once per screen.
 */
@Composable
fun rememberClock(w: WorkoutState, next: Next, onEnded: (Int) -> Unit): WorkoutClock {
    val t = rememberTime(w, next is Next.Lifting)
    val now = t.now
    val restEnd = w.restEnd ?: 0L
    val finEnd = w.finisherEnd ?: 0L
    LaunchedEffect(t.restLeft) { if (t.restLeft in 1..3) Sounds.beep() else if (t.restLeft > 3) Sounds.tick() }
    LaunchedEffect(t.setSec) { if (t.setSec > 0 && !t.countdown) Sounds.tick() }
    LaunchedEffect(t.readyLeft) { if (t.readyLeft in 1..3) Sounds.beep() }
    var wasReadying by remember { mutableStateOf(t.readying) }
    LaunchedEffect(t.readying) {
        if (wasReadying && !t.readying && t.countdown) Sounds.go()
        wasReadying = t.readying
    }
    LaunchedEffect(t.holdLeft) { if (t.countdown && !t.readying) { if (t.holdLeft in 1..3) Sounds.beep() else if (t.holdLeft > 3) Sounds.tick() } }
    LaunchedEffect(t.finLeft) { if (t.finLeft in 1..3) Sounds.beep() else if (t.finLeft > 3) Sounds.tick() }
    val counting = t.resting || t.finLeft > 0
    var wasCounting by remember { mutableStateOf(counting) }
    LaunchedEffect(counting) {
        if (wasCounting && !counting && ((restEnd in 1..now) || (finEnd in 1..now))) Sounds.go()
        wasCounting = counting
    }
    LaunchedEffect(w.setEnd, t.ended) { if (t.ended) onEnded(((w.setEnd!! - w.setStart!!) / 1000).toInt()) }
    return t
}

/** The clocks' sounds and a countdown's end for the list, which shows the time itself in its rows and rest bar. */
@Composable
fun ListClock(w: WorkoutState, next: Next, onEnded: (Int) -> Unit) {
    rememberClock(w, next, onEnded)
}
