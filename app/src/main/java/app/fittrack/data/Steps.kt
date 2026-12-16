package app.fittrack.data

import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

/**
 * Steps from the phone's own step counter. The counter counts up from the last restart, so each day keeps the
 * reading it started from ([base]) and anything counted before a restart that day ([carry]).
 */
@Serializable
data class StepState(
    val on: Boolean = false,
    val goal: Int = 8000,
    /** Steps over [STEPS_IN_ACTIVITY] a day add to calories burned. */
    val toCalories: Boolean = false,
    val day: String? = null,
    val base: Long = 0,
    val carry: Long = 0,
    val last: Long = 0,
    /** Totals of earlier days, the last 60 kept. */
    val days: Map<String, Int> = emptyMap(),
)

/** About as many steps as everyday life brings, which the activity level already counts. */
const val STEPS_IN_ACTIVITY = 5000

/** Steps so far on the day the state is on. */
fun stepsNow(s: StepState): Int = (s.carry + (s.last - s.base)).coerceAtLeast(0).toInt()

/** The steps of [day], if counted. */
fun stepsOn(s: StepState, day: String): Int? = if (day == s.day) stepsNow(s) else s.days[day]

/**
 * Takes a step counter [reading] on [day]. A new day closes the last one and starts from the last reading, so steps
 * since then count today; a reading below the last one means the phone restarted and the counter began again at 0.
 */
fun recordSteps(s: StepState, reading: Long, day: String): StepState {
    if (reading < 0) return s
    if (s.day == null) return s.copy(day = day, base = reading, carry = 0, last = reading)
    var st = s
    if (day != s.day) {
        if (day < s.day) return s
        val days = (s.days + (s.day to stepsNow(s))).entries.sortedBy { it.key }.takeLast(60).associate { it.key to it.value }
        val start = if (reading >= s.last) s.last else 0
        st = s.copy(day = day, base = start, carry = 0, last = start, days = days)
    }
    return if (reading < st.last) st.copy(carry = st.carry + (st.last - st.base), base = 0, last = reading)
    else st.copy(last = reading)
}

/** Calories from [steps] beyond everyday walking, for someone of [kg]: about half a calorie per kg every 1,000 steps. */
fun stepKcal(steps: Int, kg: Double): Int = ((steps - STEPS_IN_ACTIVITY).coerceAtLeast(0) * kg * 0.0005).roundToInt()
