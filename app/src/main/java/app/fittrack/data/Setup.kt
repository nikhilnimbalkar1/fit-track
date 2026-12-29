package app.fittrack.data

import kotlinx.serialization.Serializable

/** What's filled in so far in the guided setup, as typed. The first time it's kept with the data, so closing the app halfway loses nothing. */
@Serializable
data class SetupDraft(
    val step: Int = 0,
    val name: String = "",
    val sex: String = "",
    val age: String = "",
    val height: String = "",
    val weight: String = "",
    val goal: String = "",
    val rate: Double = 0.5,
    val activity: Double = 1.375,
    /** What the plan needs: "db", "bw" or "core". */
    val kit: String = "db",
    /** A ready-made plan, [KEEP] or [EMPTY]. */
    val program: String = "ab",
    val days: List<Int> = listOf(1, 3, 5),
    /** A workout every day, in turn, instead of on [days]. */
    val everyDay: Boolean = false,
    val water: Int = 8,
    val remindMeals: Boolean = false,
    val remindWorkout: Boolean = false,
    val remindWater: Boolean = false,
    val remindWeigh: Boolean = false,
    val mode: String = "system",
    val sounds: Boolean = true,
    val ticks: Boolean = true,
    val keepScreenOn: Boolean = true,
    val key: String = "",
) {
    /** Whether [program] is one of the ready-made plans, which come with training days. */
    val readyMade: Boolean get() = program != KEEP && program != EMPTY

    companion object {
        /** The workouts that are there already. */
        const val KEEP = "keep"

        /** None: the person builds their own. */
        const val EMPTY = "empty"
    }
}

/** True when there's anything worth keeping: logs, weigh-ins, finished workouts or a name. */
fun hasData(d: AppData) = d.days.isNotEmpty() || d.weights.isNotEmpty() || d.workout.sessions.isNotEmpty() || d.profile.name.isNotBlank()

/** Whether there are workouts to keep: the person's own, or the built-in ones for someone who has used the app. */
fun hasWorkouts(d: AppData) = d.workout.plans?.isNotEmpty() ?: hasData(d)

/** The setup filled in with what's known already; nothing is guessed for someone new. */
fun prefill(d: AppData): SetupDraft {
    val p = d.profile
    val s = d.settings
    val known = hasData(d)
    return SetupDraft(
        name = p.name, sex = p.sex, age = p.age?.toString().orEmpty(),
        height = if (known) kg1(p.heightCm) else "", weight = if (known) kg1(currentKg(d)) else "", goal = if (known) kg1(p.goalKg) else "",
        rate = p.rate, activity = p.activity,
        program = if (hasWorkouts(d)) SetupDraft.KEEP else PROGRAMS.first().key, days = PROGRAMS.first().days,
        water = s.waterGoal, remindMeals = s.remindMeals, remindWorkout = s.remindWorkout, remindWater = s.remindWater, remindWeigh = s.remindWeigh,
        mode = s.mode, sounds = s.sounds, ticks = s.ticks, keepScreenOn = s.keepScreenOn,
        key = d.apiKey,
    )
}

/** Where the setup starts: at what was filled in before the app was closed, or from the data. */
fun setupDraft(d: AppData): SetupDraft = d.setup ?: prefill(d)

/** Chooses what to train with, and with it that kind's first plan. Workouts the person keeps stay chosen while they look around. */
fun SetupDraft.withKit(k: String): SetupDraft {
    val first = PROGRAMS.firstOrNull { it.kit == k }
    return if (program == SetupDraft.KEEP || k == kit || first == null) copy(kit = k) else copy(kit = k).withProgram(first)
}

fun SetupDraft.withProgram(p: Program): SetupDraft = copy(program = p.key, days = p.days)

/** The profile as filled in; a number that can't be right leaves the one from [p]. */
fun SetupDraft.profile(p: Profile): Profile = p.copy(
    name = name.trim().take(40), sex = sex, age = age.toIntOrNull()?.takeIf { it.toDouble() in Ranges.AGE },
    heightCm = height.toDoubleOrNull()?.takeIf { it in Ranges.HEIGHT } ?: p.heightCm,
    startKg = weight.toDoubleOrNull()?.takeIf { it in Ranges.KG } ?: p.startKg,
    goalKg = goal.toDoubleOrNull()?.takeIf { it in Ranges.KG } ?: p.goalKg,
    activity = activity, rate = rate,
)

/**
 * The data once the setup is finished. A weight that was typed is today's weigh-in, also over an earlier one from today;
 * the weight that was filled in already isn't logged again. The start of the goal stays for someone who has weighed in before.
 */
fun applySetup(d: AppData, s: SetupDraft, today: String): AppData {
    val profile = s.profile(d.profile)
    val first = d.weights.isEmpty()
    val weighed = first || s.weight != prefill(d).weight
    return d.copy(
        profile = if (first) profile else profile.copy(startKg = d.profile.startKg),
        weights = if (weighed) (d.weights.filter { it.day != today } + Weigh(today, profile.startKg)).sortedBy { it.day } else d.weights,
        workout = if (s.program == SetupDraft.KEEP) d.workout else applyProgram(d.workout, s.program, if (s.everyDay) null else s.days),
        settings = d.settings.copy(
            waterGoal = s.water, remindMeals = s.remindMeals, remindWorkout = s.remindWorkout, remindWater = s.remindWater, remindWeigh = s.remindWeigh,
            mode = s.mode, sounds = s.sounds, ticks = s.ticks, keepScreenOn = s.keepScreenOn,
        ),
        apiKey = s.key.trim(),
        setupDone = true,
        setup = null,
    )
}
