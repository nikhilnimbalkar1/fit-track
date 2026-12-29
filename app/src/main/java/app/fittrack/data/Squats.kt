package app.fittrack.data

import kotlin.math.exp
import kotlin.math.sqrt

/** The part of a movement that is straight up (positive) or down (negative), whichever way the phone is held. */
fun vertical(ax: Float, ay: Float, az: Float, gx: Float, gy: Float, gz: Float): Float {
    val g = sqrt(gx * gx + gy * gy + gz * gz)
    return if (g < 1f) 0f else (ax * gx + ay * gy + az * gz) / g
}

/**
 * Counts squats from the phone's vertical acceleration (gravity taken out) while it's held against the body.
 * A squat speeds down, then pushes up: a stretch of downward acceleration followed by a longer, stronger upward one.
 * Shaking and walking switch direction too fast to count.
 */
class SquatCounter {
    var count = 0
        private set

    private var last = 0L
    private var smooth = 0f
    private var sign = 0
    private var since = 0L
    private var speed = 0f
    private var dipped = false
    private var dipAt = 0L
    private var lastPush = -REP_MS

    /** Takes one reading, [a] in m/s² at [ms]; true when it completes a squat. */
    fun add(ms: Long, a: Float): Boolean {
        val gap = ms - last
        if (last == 0L || gap > MAX_GAP_MS) {
            // The first reading, or the sensor paused: start again from standing.
            last = ms
            smooth = 0f
            sign = 0
            dipped = false
            return false
        }
        if (gap <= 0) return false
        last = ms
        smooth += (a - smooth) * (1 - exp(-gap / SMOOTH_MS))
        val now = if (smooth > EDGE) 1 else if (smooth < -EDGE) -1 else 0
        var counted = false
        if (now != sign) {
            counted = ended(ms)
            sign = now
            since = ms
            speed = 0f
        }
        speed += smooth * gap / 1000f
        return counted
    }

    /** One stretch in the same direction ended at [ms]. */
    private fun ended(ms: Long): Boolean {
        val long = ms - since >= PHASE_MS
        if (sign < 0 && long && speed <= -DIP_SPEED) {
            dipped = true
            dipAt = ms
        } else if (sign > 0) {
            val spaced = since - lastPush >= REP_MS
            lastPush = since
            val squat = dipped && spaced && long && speed >= PUSH_SPEED && since - dipAt <= BOTTOM_MS
            dipped = false
            if (squat) {
                count++
                return true
            }
        }
        return false
    }

    private companion object {
        const val SMOOTH_MS = 80f
        const val MAX_GAP_MS = 500L
        /** Readings weaker than this (m/s²) are standing still. */
        const val EDGE = 0.35f
        /** Each direction lasts at least this long in a squat. */
        const val PHASE_MS = 250L
        /** The speed gained going down and pushing up, in m/s. */
        const val DIP_SPEED = 0.2f
        const val PUSH_SPEED = 0.35f
        /** Nobody squats faster than this; steps come quicker. */
        const val REP_MS = 900L
        /** The longest pause at the bottom. */
        const val BOTTOM_MS = 3000L
    }
}
