package app.fittrack.data

/** The dumbbell-and-bench plan: warm-up, workouts A and B, and a finisher each. Every day is a workout day: A, B, A, B... plus any workout letters the person adds. */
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
    ),
    "B" to listOf(
        Lift("rdl", "Romanian deadlift", 4, "8–10", 10.0, rest = 90, tip = "Soft knees, push the hips back, keep the dumbbells close to your legs.", anim = "romanian_deadlift", ex = "Stiff-Legged_Dumbbell_Deadlift"),
        Lift("ip", "Incline press", 4, "8–10", 8.0, rest = 90, tip = "Bench at 30–45°, lower to the upper chest.", anim = "incline_press", ex = "Incline_Dumbbell_Press"),
        Lift("ir", "Chest-supported incline row", 3, "10–12", 8.0, rest = 60, tip = "Chest on the incline bench, squeeze your shoulder blades.", anim = "incline_row", ex = "Dumbbell_Incline_Row"),
        Lift("bss", "Bulgarian split squat", 3, "8–10 / leg", 6.0, rest = 60, tip = "Back foot on the bench, front knee tracks over your toes.", anim = "bulgarian_split_squat", ex = "Split_Squat_with_Dumbbells"),
        Lift("lr", "Lateral raise", 3, "12–15", 4.0, group = "Tri-set", rest = 60, tip = "Lead with the elbows, stop at shoulder height.", anim = "lateral_raise", ex = "Side_Lateral_Raise"),
        Lift("hc", "Hammer curl", 3, "10–12", 6.0, group = "Tri-set", rest = 60, tip = "Thumbs up, elbows still.", anim = "hammer_curl", ex = "Hammer_Curls"),
        Lift("sc", "Skull crusher", 3, "10–12", 5.0, group = "Tri-set", rest = 60, tip = "Lying on the bench, lower to your forehead, elbows in.", anim = "skull_crusher", ex = "Lying_Dumbbell_Tricep_Extension"),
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
)

fun letters(w: WorkoutState): List<String> = (listOf("A", "B") + w.custom.filterValues { it.isNotEmpty() }.keys).distinct().sorted()

private fun swapped(w: WorkoutState, l: Lift): Lift {
    val s = w.swaps[l.id] ?: return l
    return l.copy(id = l.id + "~" + (s.ex ?: s.name), name = s.name, ex = s.ex, anim = s.anim, tip = "")
}

/** The lifts of a workout as planned for [day]: swaps, the person's weights and the program week applied. */
fun liftsOf(w: WorkoutState, letter: String, day: String = Day.today()): List<Lift> =
    (BASE[letter].orEmpty().map { swapped(w, it) } + w.custom[letter].orEmpty())
        .map { l -> l.copy(kg = w.kg[l.id] ?: l.kg) }
        .map { applyPhase(it, phaseOn(w, day), w.step) }

/** The plan's own lift that [id] stands in for, if it is a swap. */
fun baseIdOf(id: String) = id.substringBefore("~")

fun progressOf(w: WorkoutState, letter: String): Progress = w.progress[letter] ?: Progress()

fun doneToday(w: WorkoutState, today: String): Boolean = w.due != null && w.due > today

/** The workout planned for [day]; null for today once today's is done. */
fun letterOn(w: WorkoutState, day: String, today: String): String? {
    val ls = letters(w)
    val base = if (doneToday(w, today)) w.due!! else today
    val k = Day.between(base, day)
    if (k < 0) return null
    val i = ls.indexOf(w.letter).coerceAtLeast(0)
    return ls[((i + k) % ls.size).toInt()]
}

fun todayLetter(w: WorkoutState, today: String): String? = letterOn(w, today, today)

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

fun nextUp(w: WorkoutState, letter: String, day: String = Day.today()): Next {
    val p = progressOf(w, letter)
    WARM.firstOrNull { it.id !in p.warm && it.id !in p.skipped }?.let { return Next.WarmUp(it) }
    for (block in blocks(liftsOf(w, letter, day))) {
        val open = block.filter { setsDone(p, it) < it.sets && it.id !in p.skipped }
        if (open.isEmpty()) continue
        // In a superset or tri-set, the move with the fewest sets done comes next, so the moves alternate.
        val lift = open.minBy { setsDone(p, it) }
        val partner = open.filter { it.id != lift.id }.minByOrNull { setsDone(p, it) }
        return Next.Lifting(lift, setsDone(p, lift) + 1, partner)
    }
    val fin = FINISHERS[letter]
    if (fin != null && !p.fin && "fin" !in p.skipped) return Next.Fin(fin)
    return Next.Done
}

/** What to prefill for set [setNo]: the last set today, else the same set last time, else the bottom of the rep range. */
fun defaultSet(w: WorkoutState, letter: String, lift: Lift, setNo: Int): SetLog {
    val kgToday = lift.load ?: lift.kg
    val low = repRange(lift.reps)?.first ?: 10
    progressOf(w, letter).logs[lift.id]?.lastOrNull()?.let { return it.copy(sec = null) }
    val last = w.sessions.lastOrNull { s -> s.lifts.any { it.id == lift.id && it.sets.isNotEmpty() } }?.lifts?.first { it.id == lift.id }?.sets
    if (last != null) {
        val s = last.getOrElse(setNo - 1) { last.last() }
        return if (kotlin.math.abs(s.kg - kgToday) < 1e-9) s.copy(sec = null) else SetLog(low, kgToday)
    }
    return SetLog(low, kgToday)
}

/** Acting on another day's workout makes it today's; the plan after it shifts to match. */
private fun WorkoutState.activate(letter: String, today: String): WorkoutState =
    if (letter == this.letter && !doneToday(this, today)) this else copy(letter = letter, due = today)

fun withProgress(w: WorkoutState, letter: String, today: String, change: (Progress) -> Progress): WorkoutState {
    val a = w.activate(letter, today)
    val p = change(progressOf(a, letter)).let { if (it.startedAt == null && anyDone(it)) it.copy(startedAt = System.currentTimeMillis()) else it }
    return a.copy(progress = a.progress + (letter to p))
}

/** Sets 1..k of [lift] done, each with its log; missing logs are filled with the defaults. */
private fun Progress.doneTo(w: WorkoutState, letter: String, lift: Lift, k: Int, last: SetLog?): Progress {
    val logs = logs[lift.id].orEmpty().take(k).toMutableList()
    while (logs.size < k) logs += if (logs.size == k - 1 && last != null) last else logs.lastOrNull() ?: defaultSet(w, letter, lift, logs.size + 1)
    return copy(sets = sets + (lift.id to k), logs = this.logs + (lift.id to logs), skipped = skipped - lift.id)
}

/** Seconds since the set was started; null if it wasn't, or if it ran so long it was clearly forgotten. */
fun setSeconds(w: WorkoutState, now: Long): Int? = w.setStart?.let { ((now - it) / 1000).toInt() }?.takeIf { it in 1..900 }

fun startSet(w: WorkoutState, now: Long = System.currentTimeMillis()): WorkoutState = w.copy(setStart = now)

/** Ticks off whatever is next: a warm-up move, a set (with its reps, kg and time), or the finisher. */
fun tick(w: WorkoutState, letter: String, today: String, log: SetLog? = null, now: Long = System.currentTimeMillis()): WorkoutState = when (val n = nextUp(w, letter, today)) {
    is Next.WarmUp -> withProgress(w, letter, today) { it.copy(warm = it.warm + n.warm.id) }
    is Next.Lifting -> {
        val base = log ?: defaultSet(w, letter, n.lift, n.setNo).copy(sec = null)
        val timed = if (base.sec == null) base.copy(sec = setSeconds(w, now)) else base
        withProgress(w, letter, today) { it.doneTo(w, letter, n.lift, n.setNo, timed) }.copy(setStart = null)
    }
    is Next.Fin -> withProgress(w, letter, today) { it.copy(fin = true) }
    Next.Done -> w
}

fun skip(w: WorkoutState, letter: String, today: String): WorkoutState = when (val n = nextUp(w.copy(setStart = null), letter, today)) {
    is Next.WarmUp -> withProgress(w, letter, today) { it.copy(skipped = it.skipped + n.warm.id) }
    is Next.Lifting -> withProgress(w, letter, today) { it.copy(skipped = it.skipped + n.lift.id) }.copy(setStart = null)
    is Next.Fin -> withProgress(w, letter, today) { it.copy(skipped = it.skipped + "fin") }
    Next.Done -> w
}

fun toggleWarm(w: WorkoutState, letter: String, id: String, today: String) =
    withProgress(w, letter, today) { if (id in it.warm) it.copy(warm = it.warm - id) else it.copy(warm = it.warm + id, skipped = it.skipped - id) }

/** Tapping an open set k ticks sets 1..k. */
fun tickSetsTo(w: WorkoutState, letter: String, lift: Lift, k: Int, today: String) =
    withProgress(w, letter, today) { it.doneTo(w, letter, lift, k, null) }

/** Unticks set k and the ones after it. */
fun untickFrom(w: WorkoutState, letter: String, lift: Lift, k: Int, today: String) =
    withProgress(w, letter, today) {
        val n = (k - 1).coerceAtLeast(0)
        it.copy(sets = it.sets + (lift.id to n), logs = it.logs + (lift.id to it.logs[lift.id].orEmpty().take(n)))
    }

/** Changes the reps and kg of done set k (1-based). */
fun editSet(w: WorkoutState, letter: String, lift: Lift, k: Int, log: SetLog, today: String) =
    withProgress(w, letter, today) { p ->
        val q = if (setsDone(p, lift) < k) p.doneTo(w, letter, lift, k, log) else p
        val logs = q.logs[lift.id].orEmpty().toMutableList()
        while (logs.size < k) logs += logs.lastOrNull() ?: defaultSet(w, letter, lift, logs.size + 1)
        logs[k - 1] = log
        q.copy(logs = q.logs + (lift.id to logs))
    }

fun toggleSkip(w: WorkoutState, letter: String, id: String, today: String) =
    withProgress(w, letter, today) { if (id in it.skipped) it.copy(skipped = it.skipped - id) else it.copy(skipped = it.skipped + id) }

fun setRounds(w: WorkoutState, letter: String, rounds: Int, today: String) =
    withProgress(w, letter, today) { it.copy(rounds = rounds.coerceIn(0, 99)) }

fun setFinisherDone(w: WorkoutState, letter: String, done: Boolean, today: String) =
    withProgress(w, letter, today) { it.copy(fin = done, skipped = it.skipped - "fin") }

fun setKg(w: WorkoutState, liftId: String, kg: Double): WorkoutState {
    val v = roundKg(kg.coerceIn(0.0, 200.0))
    val s = w.suggest[liftId]
    return w.copy(kg = w.kg + (liftId to v), suggest = if (s != null && v >= s - 1e-9) w.suggest - liftId else w.suggest)
}

fun applySuggestion(w: WorkoutState, liftId: String): WorkoutState = w.suggest[liftId]?.let { setKg(w, liftId, it) } ?: w

fun dismissSuggestion(w: WorkoutState, liftId: String): WorkoutState = w.copy(suggest = w.suggest - liftId)

fun addCustom(w: WorkoutState, letter: String, name: String, sets: Int, reps: String, kg: Double, anim: String? = null, ex: String? = null): WorkoutState {
    val lift = Lift("c" + newId(), name.trim(), sets.coerceIn(1, 10), reps.trim().ifEmpty { "8–12" }, kg, rest = 60, custom = true, anim = anim, ex = ex)
    return w.copy(custom = w.custom + (letter to (w.custom[letter].orEmpty() + lift)))
}

fun removeCustom(w: WorkoutState, letter: String, id: String): WorkoutState {
    val list = w.custom[letter].orEmpty().filter { it.id != id }
    val custom = if (list.isEmpty()) w.custom - letter else w.custom + (letter to list)
    val p = w.progress[letter]?.let { it.copy(sets = it.sets - id, skipped = it.skipped - id, logs = it.logs - id) }
    var next = w.copy(custom = custom, progress = if (p == null) w.progress else w.progress + (letter to p))
    if (next.letter !in letters(next)) next = next.copy(letter = "A")
    return next
}

/** Uses another exercise in place of the plan's lift [baseId]; null puts the plan's back. */
fun swapLift(w: WorkoutState, baseId: String, swap: Swap?): WorkoutState =
    w.copy(swaps = if (swap == null) w.swaps - baseId else w.swaps + (baseId to swap))

/** The next free letter for a new workout: C, D, ... */
fun nextLetter(w: WorkoutState): String = ('C'..'Z').map { it.toString() }.first { it !in letters(w) }

/** Logged sets of a workout in progress, per lift. */
fun liftLogs(w: WorkoutState, letter: String, day: String): List<LiftLog> {
    val p = progressOf(w, letter)
    return liftsOf(w, letter, day).mapNotNull { l ->
        val n = setsDone(p, l)
        if (n <= 0) null else {
            val logs = p.logs[l.id].orEmpty().take(n).toMutableList()
            while (logs.size < n) logs += logs.lastOrNull() ?: SetLog(repRange(l.reps)?.first ?: 10, l.load ?: l.kg)
            LiftLog(l.id, l.name, logs)
        }
    }
}

/** Saves the session, logs it on the calorie side and moves the plan on to tomorrow. */
fun finishWorkout(d: AppData, letter: String, today: String, now: Long = System.currentTimeMillis()): AppData {
    val w = d.workout
    val p = progressOf(w, letter)
    val lifts = liftsOf(w, letter, today)
    val logs = liftLogs(w, letter, today)
    val sets = p.sets.values.sum()
    val minutes = p.startedAt?.let { ((now - it) / 60000).toInt().coerceIn(10, 180) } ?: (10 + sets * 3).coerceAtMost(120)
    val ls = letters(w)
    val next = ls[(ls.indexOf(letter).coerceAtLeast(0) + 1) % ls.size]
    val suggest = w.suggest.toMutableMap()
    for (l in lifts) {
        val ll = logs.firstOrNull { it.id == l.id } ?: continue
        if (readyForMore(l, ll.sets)) suggest[l.id] = roundKg(l.kg + w.step)
    }
    val nw = w.copy(
        letter = next,
        due = Day.add(today, 1),
        progress = w.progress - letter,
        sessions = (w.sessions + Session(today, letter, minutes, sets, p.rounds, now, logs, if (w.programOn) programWeek(w, today) else null)).takeLast(300),
        finisherEnd = null,
        restEnd = null,
        setStart = null,
        suggest = suggest,
        programStart = w.programStart ?: if (w.programOn) today else null,
    )
    val ex = logs.map { l -> ExLog(l.name, l.sets.size, l.sets.first().reps, l.sets.maxOf { it.kg }) }
    val act = Activity(newId(), "gym", "Workout $letter", minutes, "mod", metKcal("gym", "mod", minutes, currentKg(d)), now, ex, "workout")
    return d.copy(workout = nw).withDay(today) { it.copy(act = it.act + act) }
}

/** A short line for notifications and the widget: what comes next. */
fun nextLabel(n: Next): String = when (n) {
    is Next.WarmUp -> "Warm-up: ${n.warm.name}"
    is Next.Lifting -> "${n.lift.name}, set ${n.setNo} of ${n.lift.sets}"
    is Next.Fin -> "Finisher: ${n.finisher.minutes} minutes"
    Next.Done -> "All done. Finish the workout to log it."
}

/** Seconds to rest after this set: none mid-superset, the lift's rest once the round is done. */
fun restAfter(p: Progress, n: Next.Lifting): Int {
    val roundDone = n.partner == null || setsDone(p, n.partner) >= n.setNo
    return if (roundDone) n.lift.rest else 0
}
