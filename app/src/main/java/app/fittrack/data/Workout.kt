package app.fittrack.data

import kotlinx.serialization.Serializable

/** The dumbbell-and-bench plan: warm-up, workouts A and B, and a finisher each. Every day is a workout day: A, B, A, B... plus any workout letters the person adds. */
@Serializable
data class Warm(val id: String, val name: String, val amount: String, val anim: String? = null, val ex: String? = null)
data class Move(val name: String, val anim: String, val ex: String? = null)
data class Finisher(val moves: String, val minutes: Int, val parts: List<Move> = emptyList())

val WARM = listOf(
    Warm("wu1", "Jumping jacks", "60 sec", "jumping_jacks", "Jumping_Jacks"),
    Warm("wu2", "Arm circles", "30 sec", "arm_circles", "Arm_Circles"),
    Warm("wu3", "Bodyweight squats", "15 reps", "bodyweight_squat", "Bodyweight_Squat"),
    Warm("wu4", "Hip hinges", "10 reps", "hip_hinge"),
    Warm("wu5", "Push-ups", "10 reps", "push_up", "Pushups"),
)

val BASE: Map<String, List<Lift>> = mapOf(
    "A" to listOf(
        Lift("gs", "Goblet squat", 4, "8–10", 10.0, rest = 90, tip = "Chest up, elbows inside the knees, sit down between your heels.", anim = "goblet_squat", ex = "Goblet_Squat"),
        Lift("bp", "Flat bench press", 4, "6–10", 10.0, rest = 90, tip = "Shoulder blades pinned, lower to mid-chest, press up and slightly in.", anim = "bench_press", ex = "Dumbbell_Bench_Press"),
        Lift("row", "One-arm row", 3, "8–12 / side", 10.0, rest = 60, tip = "Knee and hand on the bench, pull the elbow back to your hip.", anim = "one_arm_row", ex = "One-Arm_Dumbbell_Row"),
        Lift("sp", "Seated shoulder press", 3, "8–12", 6.0, rest = 60, tip = "Bench upright, ribs down, press without arching your back.", anim = "seated_shoulder_press", ex = "Dumbbell_Shoulder_Press"),
        Lift("cu", "Biceps curl", 3, "10–12", 6.0, group = "Superset", rest = 60, tip = "Elbows pinned to your sides, no swinging.", anim = "biceps_curl", ex = "Dumbbell_Bicep_Curl"),
        Lift("te", "Overhead triceps extension", 3, "10–12", 6.0, group = "Superset", rest = 60, tip = "Elbows point forward, lower the dumbbell behind your head.", anim = "overhead_triceps_extension", ex = "Standing_Dumbbell_Triceps_Extension"),
        Lift("core_a1", "Dead bug", 3, "8 / side", 0.0, group = "Core", rest = 45, tip = "Low back pressed into the floor; reach the opposite arm and leg slowly.", anim = "dead_bug", ex = "Dead_Bug"),
        Lift("core_a2", "Side plank", 3, "20–30 s / side", 0.0, group = "Core", rest = 45, tip = "Elbow under the shoulder, body in one straight line, hips high.", anim = "side_plank", ex = "Side_Bridge"),
    ),
    "B" to listOf(
        Lift("rdl", "Romanian deadlift", 4, "8–10", 10.0, rest = 90, tip = "Soft knees, push the hips back, keep the dumbbells close to your legs.", anim = "romanian_deadlift", ex = "Stiff-Legged_Dumbbell_Deadlift"),
        Lift("ip", "Incline press", 4, "8–10", 8.0, rest = 90, tip = "Bench at 30–45°, lower to the upper chest.", anim = "incline_press", ex = "Incline_Dumbbell_Press"),
        Lift("ir", "Chest-supported incline row", 3, "10–12", 8.0, rest = 60, tip = "Chest on the incline bench, squeeze your shoulder blades.", anim = "incline_row", ex = "Dumbbell_Incline_Row"),
        Lift("bss", "Bulgarian split squat", 3, "8–10 / leg", 6.0, rest = 60, tip = "Back foot on the bench, front knee tracks over your toes.", anim = "bulgarian_split_squat", ex = "Split_Squat_with_Dumbbells"),
        Lift("lr", "Lateral raise", 3, "12–15", 4.0, group = "Tri-set", rest = 60, tip = "Lead with the elbows, stop at shoulder height.", anim = "lateral_raise", ex = "Side_Lateral_Raise"),
        Lift("hc", "Hammer curl", 3, "10–12", 6.0, group = "Tri-set", rest = 60, tip = "Thumbs up, elbows still.", anim = "hammer_curl", ex = "Hammer_Curls"),
        Lift("sc", "Skull crusher", 3, "10–12", 5.0, group = "Tri-set", rest = 60, tip = "Lying on the bench, lower to your forehead, elbows in.", anim = "skull_crusher", ex = "Lying_Dumbbell_Tricep_Extension"),
        Lift("core_b1", "Reverse crunch", 3, "12–15", 0.0, group = "Core", rest = 45, tip = "Curl the hips off the floor, then lower them slowly.", anim = "reverse_crunch", ex = "Reverse_Crunch"),
        Lift("core_b2", "Russian twist", 3, "10 / side", 0.0, group = "Core", rest = 45, tip = "Lean back a little and turn from the ribs, not the arms.", anim = "russian_twist@none", ex = "Russian_Twist"),
    ),
)

val FINISHERS = mapOf(
    "A" to Finisher(
        "As many rounds as you can: 10 thrusters, 10 push-ups, 20 mountain climbers", 8,
        listOf(Move("Thrusters", "thruster", "Kettlebell_Thruster"), Move("Push-ups", "push_up", "Pushups"), Move("Mountain climbers", "mountain_climber", "Mountain_Climbers")),
    ),
    "B" to Finisher(
        "As many rounds as you can: 12 dumbbell swings, 10 lunges, 10 push-ups", 8,
        listOf(Move("Dumbbell swings", "dumbbell_swing", "One-Arm_Kettlebell_Swings"), Move("Lunges", "lunge", "Dumbbell_Lunges"), Move("Push-ups", "push_up", "Pushups")),
    ),
    // Not a letter: old saved data gives workouts A and B the finisher of the same letter.
    "core" to Finisher(
        "As many rounds as you can: 30 s plank, 20 mountain climbers, 20 bicycle crunches", 6,
        listOf(Move("Plank", "plank", "Plank"), Move("Mountain climbers", "mountain_climber", "Mountain_Climbers"), Move("Bicycle crunches", "bicycle_crunch", "Air_Bike")),
    ),
)

/** A finisher named by its moves: "Thrusters, push-ups, mountain climbers". */
fun finisherName(f: Finisher): String =
    f.parts.mapIndexed { i, m -> if (i == 0) m.name else m.name.replaceFirstChar { it.lowercase() } }.joinToString(", ")

private fun legacyLetters(w: WorkoutState): List<String> = (listOf("A", "B") + w.custom.filterValues { it.isNotEmpty() }.keys).distinct().sorted()

private fun swapped(w: WorkoutState, l: Lift): Lift {
    val s = w.swaps[l.id] ?: return l
    return l.copy(id = l.id + "~" + (s.ex ?: s.name), name = s.name, ex = s.ex, anim = s.anim, tip = "")
}

/** The saved workouts; before any edit, the built-in A and B (with swaps) plus any added exercises and workouts. */
fun plansOf(w: WorkoutState): List<WorkoutPlan> = w.plans ?: legacyLetters(w).map { l ->
    WorkoutPlan(l, "", BASE[l].orEmpty().map { swapped(w, it) } + w.custom[l].orEmpty(), warmup = true, finisher = l.takeIf { it in FINISHERS })
}

fun planOf(w: WorkoutState, letter: String): WorkoutPlan? = plansOf(w).firstOrNull { it.id == letter }

fun planName(p: WorkoutPlan?): String = p?.name?.ifBlank { null } ?: "Workout ${p?.id ?: ""}".trim()

fun planName(w: WorkoutState, letter: String): String = planOf(w, letter)?.let { planName(it) } ?: "Workout $letter"

fun letters(w: WorkoutState): List<String> = plansOf(w).map { it.id }

fun finisherOf(w: WorkoutState, letter: String): Finisher? = planOf(w, letter)?.finisher?.let { FINISHERS[it] }

/** The warm-up moves of a workout: its own, the standard five, or none when the warm-up is off. */
fun warmOf(w: WorkoutState, letter: String): List<Warm> {
    val p = planOf(w, letter) ?: return WARM
    return if (!p.warmup) emptyList() else p.warm ?: WARM
}

fun hasWarmup(w: WorkoutState, letter: String): Boolean = warmOf(w, letter).isNotEmpty()

/** The lifts of a workout for [day]: the person's weights, the program week and today's own sets applied. */
fun liftsOf(w: WorkoutState, letter: String, day: String = Day.today()): List<Lift> {
    val extra = w.progress[letter]?.extra.orEmpty()
    return planOf(w, letter)?.lifts.orEmpty()
        .map { l -> l.copy(kg = w.kg[l.id] ?: l.kg) }
        .map { applyPhase(it, phaseOn(w, day), w.step) }
        .map { l -> extra[l.id]?.let { l.copy(sets = (l.sets + it).coerceIn(1, 20)) } ?: l }
        .map { l -> w.progress[letter]?.rows?.get(l.id)?.let { withRows(l, it) } ?: l }
        // Sets done today stay, also when the plan has fewer since.
        .map { l -> (doneRows(progressOf(w, letter), l.id).maxOrNull() ?: 0).let { if (it < l.sets) l else withRows(l, rowsOf(l) + List(it + 1 - l.sets) { SetSpec() }) } }
}

/** The plan's own lift that [id] stands in for, if it is a swap. */
fun baseIdOf(id: String) = id.substringBefore("~")

fun progressOf(w: WorkoutState, letter: String): Progress = w.progress[letter] ?: Progress()

fun doneToday(w: WorkoutState, today: String): Boolean = w.due != null && w.due > today

fun weekday(day: String): Int = java.time.LocalDate.parse(day).dayOfWeek.value

/**
 * The workout planned for [day]: a picked one today, the weekly schedule (null on rest days), or the A, B, A, B rotation,
 * over the schedule's days when the workouts take turns. Null for today once it's done.
 */
fun letterOn(w: WorkoutState, day: String, today: String): String? {
    val ls = letters(w)
    if (ls.isEmpty()) return null
    if (day == today && w.pickedDay == today && w.picked in ls) return w.picked
    if (w.scheduleOn && !w.turns) {
        if (day == today && doneToday(w, today)) return null
        return w.schedule[weekday(day)]?.takeIf { it in ls }
    }
    val base = if (doneToday(w, today)) w.due!! else today
    val days = Day.between(base, day)
    if (days < 0) return null
    val k = if (!w.scheduleOn) days else {
        if (weekday(day) !in w.schedule) return null
        (0 until days).count { weekday(Day.add(base, it)) in w.schedule }.toLong()
    }
    val i = ls.indexOf(w.letter).coerceAtLeast(0)
    return ls[((i + k) % ls.size).toInt()]
}

/** Whether a weekly schedule goes through the workouts in order but its days don't fit them evenly, as A, B, A does. */
fun unevenSchedule(w: WorkoutState): Boolean {
    val ls = letters(w)
    val days = w.schedule.keys.sorted()
    return w.scheduleOn && ls.size > 1 && days.isNotEmpty() && days.size % ls.size != 0 && days.withIndex().all { (i, d) -> w.schedule[d] == ls[i % ls.size] }
}

/** Trains on [weekday] or rests, for workouts that take turns. */
fun toggleTraining(w: WorkoutState, weekday: Int): WorkoutState =
    setSchedule(w, weekday, if (weekday in w.schedule) null else letters(w).firstOrNull()).copy(scheduleOn = true)

/** Whether the workouts take turns over the training days, or every day keeps a workout of its own. */
fun setTurns(w: WorkoutState, on: Boolean): WorkoutState {
    val ls = letters(w)
    // Days that were only switched on or off have no workout of their own yet.
    val own = if (on || ls.all { it in w.schedule.values }) w.schedule else w.schedule.keys.sorted().mapIndexed { i, d -> d to ls[i % ls.size] }.toMap()
    return w.copy(turns = on, schedule = own, scheduleOn = true)
}

/** A rest day in the weekly schedule (not a finished workout). */
fun isRestDay(w: WorkoutState, day: String, today: String): Boolean =
    w.scheduleOn && letterOn(w, day, today) == null && !(day == today && doneToday(w, today))

fun todayLetter(w: WorkoutState, today: String): String? = letterOn(w, today, today)

/** The next day after [from] (within two weeks) with a workout planned, and which. */
fun nextPlanned(w: WorkoutState, today: String, from: String = today): Pair<String, String>? =
    (1..14).asSequence().map { Day.add(from, it.toLong()) }.firstNotNullOfOrNull { d -> letterOn(w, d, today)?.let { d to it } }

/** "Push day tomorrow", "Workout B on Wed", or null if nothing is planned. */
fun nextLine(w: WorkoutState, today: String, from: String = today): String? =
    nextPlanned(w, today, from)?.let { (d, l) -> planName(w, l) + if (d == Day.add(today, 1)) " tomorrow" else " on " + Day.weekday(d) }

/** Does workout [letter] today, whatever the schedule says; the rotation carries on from it. */
fun pickWorkout(w: WorkoutState, letter: String, today: String): WorkoutState =
    w.copy(letter = letter, due = today, picked = letter, pickedDay = today)

/** Saves the built-in plan as the person's own, so it can be edited. */
fun materialize(w: WorkoutState): WorkoutState = if (w.plans != null) w else w.copy(plans = plansOf(w), swaps = emptyMap(), custom = emptyMap())

private fun withPlan(w: WorkoutState, letter: String, change: (WorkoutPlan) -> WorkoutPlan): WorkoutState {
    val m = materialize(w)
    return m.copy(plans = m.plans!!.map { if (it.id == letter) change(it) else it })
}

/** The next free letter for a new workout: C, D, … Z, then AA, AB, … */
fun nextLetter(w: WorkoutState): String {
    val taken = letters(w).toSet()
    val one = ('A'..'Z').map { "$it" }
    return (one.asSequence() + one.asSequence().flatMap { a -> one.asSequence().map { b -> a + b } } + generateSequence(1) { it + 1 }.map { "W$it" }).first { it !in taken }
}

/** [name], or "Push day 2" when another workout than [letter] already has it, so they can be told apart. */
fun freeName(w: WorkoutState, name: String, letter: String? = null): String {
    val clean = name.trim().take(NAME_MAX).trim()
    val taken = plansOf(w).filter { it.id != letter }.map { planName(it).lowercase() }.toSet()
    if (clean.isEmpty() || clean.lowercase() !in taken) return clean
    return generateSequence(2) { it + 1 }.map { n -> clean.take(NAME_MAX - 1 - "$n".length).trim() + " $n" }.first { it.lowercase() !in taken }
}

/** The longest name a workout can have. */
const val NAME_MAX = 30

fun addPlan(w: WorkoutState, name: String): Pair<WorkoutState, String> {
    val m = materialize(w)
    val id = nextLetter(m)
    return m.copy(plans = m.plans!! + WorkoutPlan(id, freeName(m, name), emptyList(), warmup = true, finisher = null)) to id
}

fun renamePlan(w: WorkoutState, letter: String, name: String) = withPlan(w, letter) { it.copy(name = freeName(w, name, letter)) }

fun setPlanWarmup(w: WorkoutState, letter: String, on: Boolean) = withPlan(w, letter) { it.copy(warmup = on) }

fun setPlanFinisher(w: WorkoutState, letter: String, key: String?) = withPlan(w, letter) { it.copy(finisher = key?.takeIf { k -> k in FINISHERS }) }

/** Deletes a workout and its progress; its own days become rest days, unless the workouts take turns over them. The last one can go too. */
fun deletePlan(w: WorkoutState, letter: String): WorkoutState {
    val m = materialize(w)
    val left = m.plans!!.filter { it.id != letter }
    return m.copy(
        plans = left,
        progress = m.progress - letter,
        schedule = if (m.turns) m.schedule.mapValues { (_, l) -> if (l == letter) left.firstOrNull()?.id ?: l else l } else m.schedule.filterValues { it != letter },
        letter = if (m.letter == letter) left.firstOrNull()?.id ?: "A" else m.letter,
        picked = m.picked.takeIf { it != letter },
    )
}

/** Changes sets, reps and rest of one exercise in a saved workout. */
fun editLift(w: WorkoutState, letter: String, liftId: String, sets: Int, reps: String, rest: Int) = withPlan(w, letter) { p ->
    p.copy(lifts = p.lifts.map { if (it.id == liftId) withRows(it, List(sets.coerceIn(1, 20)) { i -> rowsOf(it).getOrElse(i) { SetSpec() } }).copy(reps = reps.trim().ifEmpty { it.reps }.take(14), rest = rest.coerceIn(0, 600)) else it })
}

/** Moves an exercise up (-1) or down (+1) in its workout. Moving out of a superset takes it out of the superset. */
fun moveLift(w: WorkoutState, letter: String, liftId: String, by: Int) = withPlan(w, letter) { p ->
    val i = p.lifts.indexOfFirst { it.id == liftId }
    val j = i + by
    if (i < 0 || j !in p.lifts.indices) p else {
        val l = p.lifts.toMutableList()
        val moving = l[i]; val other = l[j]
        l[i] = other; l[j] = if (moving.group != null && moving.group != other.group) moving.copy(group = null) else moving
        p.copy(lifts = tidyGroups(l))
    }
}

/** Groups of one aren't supersets. */
fun tidyGroups(lifts: List<Lift>): List<Lift> {
    val out = lifts.toMutableList()
    var i = 0
    while (i < out.size) {
        var j = i + 1
        val g = out[i].group
        while (g != null && j < out.size && out[j].group == g) j++
        if (g != null && j - i == 1) out[i] = out[i].copy(group = null)
        i = j
    }
    return out
}

/** "Superset" for two moves done back to back, "Tri-set" for three, "Giant set" for more. */
fun blockName(size: Int) = when (size) { 2 -> "Superset"; 3 -> "Tri-set"; else -> "Giant set" }

/** Joins an exercise with the one after it, so they're done back to back, one set of each, then the rest. */
fun linkNext(w: WorkoutState, letter: String, liftId: String) = withPlan(w, letter) { p ->
    val i = p.lifts.indexOfFirst { it.id == liftId }
    if (i < 0 || i + 1 >= p.lifts.size) return@withPlan p
    val a = p.lifts[i]; val b = p.lifts[i + 1]
    val g = a.group ?: b.group ?: ("g" + newId())
    val old = setOfNotNull(a.group, b.group) - g
    p.copy(lifts = p.lifts.mapIndexed { k, l -> if (k == i || k == i + 1 || (l.group != null && l.group in old)) l.copy(group = g) else l })
}

/** Splits a superset between [liftId] and the exercise after it; each side stays a superset if it still has two or more. */
fun splitAfter(w: WorkoutState, letter: String, liftId: String) = withPlan(w, letter) { p ->
    val i = p.lifts.indexOfFirst { it.id == liftId }
    if (i < 0 || i + 1 >= p.lifts.size || p.lifts[i].group == null || p.lifts[i + 1].group != p.lifts[i].group) return@withPlan p
    val g = p.lifts[i].group
    val after = "g" + newId()
    val l = p.lifts.toMutableList()
    var k = i + 1
    while (k < l.size && l[k].group == g) { l[k] = l[k].copy(group = after); k++ }
    p.copy(lifts = tidyGroups(l))
}

/** Takes an exercise out of its superset; the rest of the superset stays together if two or more are left on a side. */
fun unlink(w: WorkoutState, letter: String, liftId: String) = withPlan(w, letter) { p ->
    val i = p.lifts.indexOfFirst { it.id == liftId }
    if (i < 0 || p.lifts[i].group == null) return@withPlan p
    val g = p.lifts[i].group
    // The moves after it get their own group, so the two sides don't join up again.
    val after = "g" + newId()
    var k = i + 1
    val l = p.lifts.toMutableList()
    l[i] = l[i].copy(group = null)
    while (k < l.size && l[k].group == g) { l[k] = l[k].copy(group = after); k++ }
    p.copy(lifts = tidyGroups(l))
}

/** Adds a move to a workout's warm-up (starting from the standard five if it had none of its own). */
fun addWarm(w: WorkoutState, letter: String, move: Warm) = withPlan(w, letter) { p ->
    val list = p.warm ?: WARM
    val id = if (list.any { it.id == move.id }) "wu" + newId() else move.id
    p.copy(warm = list + move.copy(id = id), warmup = true)
}

fun editWarm(w: WorkoutState, letter: String, id: String, amount: String) = withPlan(w, letter) { p ->
    p.copy(warm = (p.warm ?: WARM).map { if (it.id == id) it.copy(amount = amount.trim().ifEmpty { it.amount }.take(20)) else it })
}

fun removeWarm(w: WorkoutState, letter: String, id: String) = withPlan(w, letter) { p -> p.copy(warm = (p.warm ?: WARM).filter { it.id != id }) }

fun moveWarm(w: WorkoutState, letter: String, id: String, by: Int) = withPlan(w, letter) { p ->
    val l = (p.warm ?: WARM).toMutableList()
    val i = l.indexOfFirst { it.id == id }
    val j = i + by
    if (i < 0 || j !in l.indices) p else { val x = l[i]; l[i] = l[j]; l[j] = x; p.copy(warm = l) }
}

fun setSchedule(w: WorkoutState, weekday: Int, letter: String?): WorkoutState =
    w.copy(schedule = if (letter == null) w.schedule - weekday else w.schedule + (weekday to letter))

/** The weekdays (1 = Monday … 7 = Sunday) workout [letter] is on. */
fun daysOf(w: WorkoutState, letter: String): List<Int> = if (!w.scheduleOn || w.turns) emptyList() else (1..7).filter { w.schedule[it] == letter }

/**
 * Puts workout [letter] on [weekday], or takes it off if it's already there. A day holds one workout, so it moves
 * from whichever had it. Choosing days means following them, so the weekly schedule turns on.
 */
fun toggleDay(w: WorkoutState, letter: String, weekday: Int): WorkoutState {
    val on = w.scheduleOn && w.schedule[weekday] == letter
    return setSchedule(w, weekday, if (on) null else letter).copy(scheduleOn = true, turns = false)
}

/** Sets what [weekday] holds: a workout, or rest when null. The weekly schedule turns on. */
fun setDay(w: WorkoutState, weekday: Int, letter: String?): WorkoutState = setSchedule(w, weekday, letter).copy(scheduleOn = true, turns = false)

/** Consecutive lifts of one superset or tri-set form a block. */
fun blocks(lifts: List<Lift>): List<List<Lift>> {
    val out = mutableListOf<MutableList<Lift>>()
    for (l in lifts) {
        val last = out.lastOrNull()
        if (l.group != null && last != null && last.first().group == l.group) last += l else out += mutableListOf(l)
    }
    return out
}

sealed interface Next {
    data class WarmUp(val warm: Warm) : Next
    data class Lifting(val lift: Lift, val setNo: Int, val partner: Lift?) : Next
    data class Fin(val finisher: Finisher) : Next
    data object Done : Next
}

fun setsDone(p: Progress, lift: Lift) = p.sets[lift.id] ?: 0
fun anyDone(p: Progress) = p.warm.isNotEmpty() || p.sets.values.any { it > 0 } || p.rounds > 0 || p.fin

/** The next set in a block: the one the person chose, or in a superset or tri-set the move with the fewest sets done, so the moves alternate. */
private fun nextIn(block: List<Lift>, p: Progress): Next.Lifting? {
    val open = block.filter { setsDone(p, it) < it.sets && it.id !in p.skipped }
    if (open.isEmpty()) return null
    val chosen = p.focusSet?.let { k -> open.firstOrNull { it.id == p.focus && k in 1..it.sets && !setIsDone(p, it.id, k) } }
    val lift = chosen ?: open.minBy { setsDone(p, it) }
    val partner = open.filter { it.id != lift.id }.minByOrNull { setsDone(p, it) }
    return Next.Lifting(lift, if (chosen != null) p.focusSet!! else firstOpen(p, lift), partner)
}

/** The next set to lift, whether or not the warm-up or the finisher comes first; null when every set is done or skipped. */
fun nextLift(w: WorkoutState, letter: String, day: String = Day.today()): Next.Lifting? =
    nextUp(w, letter, day) as? Next.Lifting ?: blocks(liftsOf(w, letter, day)).firstNotNullOfOrNull { nextIn(it, progressOf(w, letter)) }

/**
 * What to do next: the move the person chose, if it isn't finished; otherwise the warm-up (until the first set is lifted),
 * the exercises in order, then the finisher.
 */
fun nextUp(w: WorkoutState, letter: String, day: String = Day.today()): Next {
    val p = progressOf(w, letter)
    val lifts = liftsOf(w, letter, day)
    val fin = finisherOf(w, letter)
    val finOpen = fin != null && !p.fin && "fin" !in p.skipped
    when (val f = p.focus) {
        null -> {}
        "fin" -> if (finOpen) return Next.Fin(fin!!)
        else -> {
            warmOf(w, letter).firstOrNull { it.id == f && it.id !in p.warm }?.let { return Next.WarmUp(it) }
            blocks(lifts).firstOrNull { b -> b.any { it.id == f } }?.let { b -> nextIn(b, p)?.let { return it } }
        }
    }
    val lifted = p.sets.values.any { it > 0 }
    if (!lifted) warmOf(w, letter).firstOrNull { it.id !in p.warm && it.id !in p.skipped }?.let { return Next.WarmUp(it) }
    for (block in blocks(lifts)) nextIn(block, p)?.let { return it }
    if (finOpen) return Next.Fin(fin!!)
    return Next.Done
}

/** Makes [id] (an exercise, a warm-up move or "fin") the one to do now; it's unskipped if it was skipped. */
fun focusOn(w: WorkoutState, letter: String, id: String, today: String): WorkoutState =
    withProgress(w, letter, today) { it.copy(focus = id, focusSet = null, skipped = it.skipped - id, hold = null) }.copy(setStart = null)

/** What to prefill for set [setNo]: the last set today, else the same set last time, else the bottom of the rep range. */
fun defaultSet(w: WorkoutState, letter: String, lift: Lift, setNo: Int): SetLog {
    val kg = kgAt(lift, setNo, w.step)
    carriedSet(progressOf(w, letter), lift, setNo)?.let { return it.copy(sec = null) }
    val last = previousSet(w, lift, setNo)?.takeIf { kotlin.math.abs(it.kg - kg) < 1e-9 }
    return last?.copy(sec = null, type = SetType.Normal) ?: SetLog(repRange(repsAt(lift, setNo))?.first ?: 10, kg)
}

/** The set to beat: the one just logged for [lift] today, else the same set last time. */
fun lastSet(w: WorkoutState, letter: String, lift: Lift, setNo: Int): SetLog? =
    carriedSet(progressOf(w, letter), lift, setNo) ?: previousSet(w, lift, setNo)

/** Acting on another day's workout makes it today's; the plan after it shifts to match. */
private fun WorkoutState.activate(letter: String, today: String): WorkoutState =
    if (letter == todayLetter(this, today)) this else pickWorkout(this, letter, today)

fun withProgress(w: WorkoutState, letter: String, today: String, now: Long = Day.now(), change: (Progress) -> Progress): WorkoutState {
    val a = w.activate(letter, today)
    val old = progressOf(a, letter)
    val p = change(old).let {
        // The workout began when its first set was started, if that was timed.
        if (it.startedAt == null && anyDone(it)) it.copy(startedAt = (w.setStart ?: now).takeIf { s -> s in now - PAUSE_MS..now } ?: now, base = it.base ?: planOf(a, letter)?.lifts) else it
    }
    return a.copy(progress = a.progress + (letter to p.copy(last = now, active = trained(p, now))))
}

/** A break longer than this isn't training. */
const val PAUSE_MS = 20 * 60_000L

/** The training time of [p] up to [now], in ms: from its first set, without the long breaks. */
fun trained(p: Progress, now: Long): Long {
    val start = p.startedAt ?: return 0
    val last = p.last ?: return (now - start).coerceIn(0, 3 * 3_600_000L)
    // What was changed before the first set, such as another weight, isn't training yet.
    if (last < start) return (now - start).coerceIn(0, PAUSE_MS)
    return p.active + (now - last).let { if (it in 0..PAUSE_MS) it else 0 }
}

/** Remembers the exercises of a workout as they are now, before one is added, swapped or taken out for today. */
fun rememberPlan(w: WorkoutState, letter: String, today: String, now: Long = Day.now()): WorkoutState =
    if (progressOf(w, letter).base != null) w else withProgress(w, letter, today, now) { it.copy(base = planOf(w, letter)?.lifts) }

/** [w] ready for an exercise to be added, swapped or taken out in the workout under way: finishing it asks whether that stays. */
fun forToday(w: WorkoutState, letter: String?, today: String): WorkoutState =
    if (letter != null && letter == todayLetter(w, today)) rememberPlan(w, letter, today) else w

/** Seconds since the set was started; null if it wasn't, or if it ran so long it was clearly forgotten. */
fun setSeconds(w: WorkoutState, now: Long): Int? = w.setStart?.let { ((now - it) / 1000).toInt() }?.takeIf { it in 1..900 }

/** Starts timing a set. Only one clock runs at a time, so any rest still counting down ends here. */
fun startSet(w: WorkoutState, now: Long = System.currentTimeMillis()): WorkoutState = w.copy(setStart = now, setEnd = null, restEnd = null)

/** Seconds to get into position before a timed move's countdown starts. */
const val GET_READY = 5

/** Starts a timed move: [GET_READY] seconds to get set, then a countdown of [seconds]. Any rest ends here. */
fun startTimedSet(w: WorkoutState, seconds: Int, now: Long = System.currentTimeMillis()): WorkoutState {
    val start = now + GET_READY * 1000L
    return w.copy(setStart = start, setEnd = start + seconds.coerceIn(1, 3600) * 1000L, restEnd = null)
}

/** The countdown of a timed move, if one is running. */
fun countdownOn(w: WorkoutState): Boolean = w.setStart != null && w.setEnd != null

/**
 * Ticks off whatever is next: a warm-up move, a set (with its reps, kg and time), or the finisher. When that finishes an exercise (all its sets, or its whole superset) or the warm-up,
 * the workout pauses there ([Progress.hold]) until the person starts the next one.
 */
fun tick(w: WorkoutState, letter: String, today: String, log: SetLog? = null, now: Long = System.currentTimeMillis()): WorkoutState {
    val n = nextUp(w, letter, today)
    val after = when (n) {
        is Next.WarmUp -> withProgress(w, letter, today, now) { it.copy(warm = it.warm + n.warm.id, hold = null) }
        is Next.Lifting -> {
            val base = log ?: defaultSet(w, letter, n.lift, n.setNo).copy(sec = null)
            val timed = if (base.sec == null) base.copy(sec = setSeconds(w, now)) else base
            withProgress(w, letter, today, now) { it.withSet(w, letter, n.lift, n.setNo, timed).copy(hold = null, focusSet = null) }.copy(setStart = null, setEnd = null)
        }
        is Next.Fin -> withProgress(w, letter, today, now) { it.copy(fin = true, hold = null) }
        Next.Done -> return w
    }
    val then = nextUp(after, letter, today)
    val finished = when (n) {
        is Next.WarmUp -> "warm".takeIf { then !is Next.WarmUp }
        is Next.Lifting -> n.lift.id.takeIf { then !is Next.Lifting || blockOf(after, letter, today, then.lift.id) != blockOf(after, letter, today, n.lift.id) }
        else -> null
    }
    if (finished == null || then == Next.Done) return after
    return withProgress(after, letter, today, now) { it.copy(hold = finished, focus = null) }
}

/** The ids of the superset (or single exercise) that [liftId] belongs to. */
private fun blockOf(w: WorkoutState, letter: String, day: String, liftId: String): List<String> =
    blocks(liftsOf(w, letter, day)).firstOrNull { b -> b.any { it.id == liftId } }?.map { it.id }.orEmpty()

/** Starts the next exercise after a finished one. */
fun resume(w: WorkoutState, letter: String, today: String): WorkoutState = withProgress(w, letter, today) { it.copy(hold = null) }

fun skip(w: WorkoutState, letter: String, today: String, now: Long = System.currentTimeMillis()): WorkoutState = when (val n = nextUp(w.copy(setStart = null), letter, today)) {
    is Next.WarmUp -> withProgress(w, letter, today, now) { it.copy(skipped = it.skipped + n.warm.id, hold = null) }
    is Next.Lifting -> withProgress(w, letter, today, now) { it.copy(skipped = it.skipped + n.lift.id, hold = null) }.copy(setStart = null)
    is Next.Fin -> withProgress(w, letter, today, now) { it.copy(skipped = it.skipped + "fin", hold = null) }
    Next.Done -> w
}

fun toggleWarm(w: WorkoutState, letter: String, id: String, today: String) =
    withProgress(w, letter, today) { if (id in it.warm) it.copy(warm = it.warm - id) else it.copy(warm = it.warm + id, skipped = it.skipped - id) }

/** Changes the reps and kg of done set k (1-based). */
fun editSet(w: WorkoutState, letter: String, lift: Lift, k: Int, log: SetLog, today: String) =
    withProgress(w, letter, today) { it.withSet(w, letter, lift, k, log) }

fun toggleSkip(w: WorkoutState, letter: String, id: String, today: String) =
    withProgress(w, letter, today) { if (id in it.skipped) it.copy(skipped = it.skipped - id) else it.copy(skipped = it.skipped + id) }

fun setRounds(w: WorkoutState, letter: String, rounds: Int, today: String) =
    withProgress(w, letter, today) { it.copy(rounds = rounds.coerceIn(0, 99)) }

fun setFinisherDone(w: WorkoutState, letter: String, done: Boolean, today: String) =
    withProgress(w, letter, today) { it.copy(fin = done, skipped = it.skipped - "fin") }

fun setKg(w: WorkoutState, liftId: String, kg: Double): WorkoutState {
    val v = roundKg(kg.coerceIn(Ranges.LOAD))
    val s = w.suggest[liftId]
    return w.copy(kg = w.kg + (liftId to v), suggest = if (s != null && v >= s - 1e-9) w.suggest - liftId else w.suggest)
}

fun applySuggestion(w: WorkoutState, liftId: String): WorkoutState = w.suggest[liftId]?.let { setKg(w, liftId, it) } ?: w

fun dismissSuggestion(w: WorkoutState, liftId: String): WorkoutState = w.copy(suggest = w.suggest - liftId)

fun addCustom(w: WorkoutState, letter: String, name: String, sets: Int, reps: String, kg: Double, anim: String? = null, ex: String? = null): WorkoutState {
    val lift = Lift("c" + newId(), name.trim(), sets.coerceIn(1, 20), reps.trim().ifEmpty { "8–12" }, kg, rest = 60, custom = true, anim = anim, ex = ex)
    val m = materialize(w)
    val plans = if (m.plans!!.any { it.id == letter }) m.plans.map { if (it.id == letter) it.copy(lifts = it.lifts + lift) else it }
    else m.plans + WorkoutPlan(letter, "", listOf(lift))
    return m.copy(plans = plans)
}

/** Takes an exercise out of a saved workout (any exercise, the built-in ones too). */
fun removeCustom(w: WorkoutState, letter: String, id: String): WorkoutState {
    val m = withPlan(w, letter) { p -> p.copy(lifts = tidyGroups(p.lifts.filter { it.id != id })) }
    val p = m.progress[letter]?.let { it.copy(sets = it.sets - id, skipped = it.skipped - id, logs = it.logs - id, extra = it.extra - id, at = it.at - id, rows = it.rows - id, names = it.names - id) }
    return m.copy(progress = if (p == null) m.progress else m.progress + (letter to p))
}

/**
 * Uses another exercise in place of [id] in every workout that has it, or another one in its place; null puts the plan's own back.
 * Sets and reps stay, and so does what was done of the old one today.
 */
fun swapLift(w: WorkoutState, id: String, swap: Swap?): WorkoutState {
    val m = materialize(w)
    val base = baseIdOf(id)
    val original = KNOWN_LIFTS[base]
    val progress = m.progress.toMutableMap()
    return m.copy(plans = m.plans!!.map { p ->
        val l = p.lifts.firstOrNull { it.id == id } ?: p.lifts.firstOrNull { baseIdOf(it.id) == base } ?: return@map p
        val new = if (swap == null) (original?.copy(sets = l.sets, reps = l.reps, rest = l.rest, group = l.group, rows = l.rows) ?: l)
        else l.copy(id = base + "~" + (swap.ex ?: swap.name), name = swap.name, ex = swap.ex, anim = swap.anim, tip = "")
        if (p.lifts.any { it.id == new.id }) return@map p
        progress[p.id]?.let { x ->
            progress[p.id] = x.copy(
                names = if ((x.sets[l.id] ?: 0) > 0) x.names + (l.id to l.name) else x.names,
                focus = if (x.focus == l.id) new.id else x.focus, focusSet = x.focusSet.takeIf { x.focus != l.id }, hold = x.hold.takeIf { it != l.id },
            )
        }
        p.copy(lifts = p.lifts.map { if (it.id == l.id) new else it })
    }, progress = progress)
}

/** Logged sets of a workout in progress, per lift. An exercise that was swapped after some sets keeps those, before the one in its place. */
fun liftLogs(w: WorkoutState, letter: String, day: String): List<LiftLog> {
    val p = progressOf(w, letter)
    val lifts = liftsOf(w, letter, day)
    val gone = p.names.filterKeys { id -> lifts.none { it.id == id } }.mapNotNull { (id, name) -> p.logs[id]?.takeIf { it.isNotEmpty() }?.let { sets ->
        val was = p.base?.firstOrNull { it.id == id }
        if (was == null) LiftLog(id, name, sets) else liftLog(id, name, sets, isTimed(was.reps))
    } }
    val now = lifts.flatMap { l ->
        val n = setsDone(p, l)
        gone.filter { baseIdOf(it.id) == baseIdOf(l.id) } + if (n <= 0) emptyList() else {
            val logs = p.logs[l.id].orEmpty().take(n).toMutableList()
            while (logs.size < n) logs += logs.lastOrNull() ?: SetLog(repRange(l.reps)?.first ?: 10, l.load ?: l.kg)
            val rows = doneRows(p, l.id)
            listOf(liftLog(l.id, l.name, logs.mapIndexed { i, s -> s.copy(type = rowAt(l, (rows.getOrNull(i) ?: i) + 1).type) }, isTimed(repsAt(l, (rows.lastOrNull() ?: 0) + 1))))
        }
    }
    return now + gone.filter { it !in now }
}

/** Minutes a workout took: its training time, and at least one a set, for sets that were ticked off all at once. */
fun workoutMinutes(p: Progress, now: Long): Int {
    val sets = p.sets.values.sum()
    if (p.startedAt == null) return (10 + sets * 3).coerceAtMost(120)
    return maxOf(1, sets, ((trained(p, now) + 30_000) / 60_000).toInt()).coerceAtMost(Ranges.MINUTES.endInclusive.toInt())
}

/** The day a workout under way belongs to: the evening it was started, if it runs past midnight. */
fun workoutDay(p: Progress, today: String): String =
    p.startedAt?.let { Day.of(it) }?.takeIf { it == Day.add(today, -1) } ?: today

/** Saves the session, logs it on the calorie side and moves the plan on to the next day. */
fun finishWorkout(d: AppData, letter: String, day: String, now: Long = System.currentTimeMillis()): AppData {
    val w = d.workout
    val p = progressOf(w, letter)
    val today = workoutDay(p, day)
    val lifts = liftsOf(w, letter, today)
    val logs = liftLogs(w, letter, today)
    val sets = logs.sumOf { it.sets.size }
    val minutes = workoutMinutes(p, now)
    val ls = letters(w).ifEmpty { listOf(letter) }
    val next = ls[(ls.indexOf(letter).coerceAtLeast(0) + 1) % ls.size]
    val suggest = w.suggest.toMutableMap()
    for (l in lifts) {
        val ll = logs.firstOrNull { it.id == l.id } ?: continue
        // Only ordinary sets at the working weight tell whether it's time for more.
        val plain = rowsOf(l).count { it.plain }
        val counted = ll.sets.filterIndexed { i, _ -> rowAt(l, (doneRows(p, l.id).getOrNull(i) ?: i) + 1).plain }
        if (plain > 0 && readyForMore(l.copy(sets = plain, rows = null), counted)) suggest[l.id] = roundKg(l.kg + w.step)
    }
    val nw = w.copy(
        letter = next,
        due = Day.add(today, 1),
        progress = w.progress - letter,
        sessions = (w.sessions + Session(today, letter, minutes, sets, p.rounds, now, logs, if (w.programOn) programWeek(w, today) else null, planName(w, letter))).sortedBy { it.day }.takeLast(SESSIONS_MAX),
        finisherEnd = null,
        restEnd = null,
        setStart = null,
        setEnd = null,
        picked = null,
        pickedDay = null,
        suggest = suggest,
        programStart = w.programStart ?: if (w.programOn) today else null,
    )
    val act = Activity(newId(), "gym", planName(w, letter), minutes, "mod", metKcal("gym", "mod", minutes, currentKg(d)), now, exLogs(logs), "workout")
    return d.copy(workout = nw).withDay(today) { it.copy(act = it.act + act) }
}

/** How many finished workouts are kept: over five years of training four times a week. */
const val SESSIONS_MAX = 1200

/** A short line for notifications and the widget: what comes next. */
fun nextLabel(n: Next): String = when (n) {
    is Next.WarmUp -> "Warm-up: ${n.warm.name}"
    is Next.Lifting -> "${n.lift.name}, ${setTitle(n.lift, n.setNo).replaceFirstChar { it.lowercase() }}"
    is Next.Fin -> "Finisher: ${n.finisher.minutes} minutes"
    Next.Done -> "All done. Finish the workout to log it."
}

/** Seconds to rest once [n] is logged, which made [before] into [after]: none after an exercise's last set, or the workout's. Those wait for the person. */
fun restNow(before: WorkoutState, after: WorkoutState, letter: String, n: Next, today: String): Int =
    if (n !is Next.Lifting || progressOf(after, letter).hold != null || nextUp(after, letter, today) == Next.Done) 0 else restAfter(progressOf(before, letter), n)

/** Seconds to rest after this set: none mid-superset or right before a drop set, the lift's rest once the round is done. */
fun restAfter(p: Progress, n: Next.Lifting): Int {
    if (n.partner == null && n.setNo < n.lift.sets && rowAt(n.lift, n.setNo + 1).type == SetType.Drop && !setIsDone(p, n.lift.id, n.setNo + 1)) return 0
    val roundDone = n.partner == null || setsDone(p, n.partner) > setsDone(p, n.lift)
    return if (roundDone) n.lift.rest else 0
}
