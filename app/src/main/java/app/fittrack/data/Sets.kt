package app.fittrack.data

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.max

/** What a set is for. Drop sets follow the set before them without a rest; warm-ups don't count towards muscles or a heavier weight. */
@Serializable
enum class SetType(val letter: String, val label: String) { Normal("", "Normal"), Warmup("W", "Warm-up"), Drop("D", "Drop set"), Failure("F", "To failure") }

/** One planned set. Its own [reps] and [kg] are null when it follows the exercise's. */
@Serializable
data class SetSpec(val type: SetType = SetType.Normal, val reps: String? = null, val kg: Double? = null) {
    /** An ordinary set at the exercise's own reps and weight. */
    val plain: Boolean get() = type == SetType.Normal && reps == null && kg == null
}

/** The planned sets of [l], always [Lift.sets] of them. */
fun rowsOf(l: Lift): List<SetSpec> = l.rows.orEmpty().take(l.sets).let { it + List(l.sets - it.size) { SetSpec() } }

/** The lift with [rows] as its sets; all-ordinary sets are kept as a plain count. */
fun withRows(l: Lift, rows: List<SetSpec>): Lift = l.copy(sets = rows.size, rows = rows.takeIf { r -> r.any { !it.plain } })

/** Planned set [k] (from 1). */
fun rowAt(l: Lift, k: Int): SetSpec = l.rows?.getOrNull(k - 1) ?: SetSpec()

fun repsAt(l: Lift, k: Int): String = rowAt(l, k).reps ?: l.reps

/** The weight planned for set [k]: its own, or the working weight, a bit over half of it for a warm-up and 70% for a drop set. */
fun kgAt(l: Lift, k: Int, step: Double): Double {
    val row = rowAt(l, k)
    row.kg?.let { return it }
    val base = l.load ?: l.kg
    val part = when (row.type) { SetType.Warmup -> 0.6; SetType.Drop -> 0.7; else -> return base }
    return if (base <= 0) 0.0 else minOf(base, max(step, roundKg(roundDown(base * part, step))))
}

/** What the round badge of set [k] says: W, D or F, or its number among the ordinary sets. */
fun setBadge(l: Lift, k: Int): String =
    rowAt(l, k).type.letter.ifEmpty { "${(1..k).count { rowAt(l, it).type == SetType.Normal }}" }

/** "Set 3 of 4", or "Warm-up", "Drop set", "To failure". */
fun setTitle(l: Lift, k: Int): String = when (val t = rowAt(l, k).type) {
    SetType.Normal -> "Set ${setBadge(l, k)} of ${rowsOf(l).count { it.type == SetType.Normal }}"
    else -> t.label
}

/** The done sets of a lift, from 0, in order. Without [Progress.at] they are the first ones, as before sets could be done in any order. */
fun doneRows(p: Progress, liftId: String): List<Int> = p.at[liftId] ?: List(p.sets[liftId] ?: 0) { it }

fun setIsDone(p: Progress, liftId: String, k: Int): Boolean = k - 1 in doneRows(p, liftId)

/** What was logged for set [k] today; null if it isn't done, or was ticked before sets had logs. */
fun logOf(p: Progress, liftId: String, k: Int): SetLog? =
    doneRows(p, liftId).indexOf(k - 1).takeIf { it >= 0 }?.let { p.logs[liftId]?.getOrNull(it) }

fun firstOpen(p: Progress, l: Lift): Int = (1..l.sets).firstOrNull { !setIsDone(p, l.id, it) } ?: l.sets

/** Stores the done sets of a lift; [Progress.at] is only written when they aren't simply the first ones. */
internal fun Progress.withDone(liftId: String, done: List<Pair<Int, SetLog>>): Progress {
    val s = done.sortedBy { it.first }
    val at = s.map { it.first }
    return copy(
        sets = sets + (liftId to s.size), logs = logs + (liftId to s.map { it.second }),
        at = if (at == at.indices.toList()) this.at - liftId else this.at + (liftId to at),
    )
}

/** The done sets with a log each; ones ticked before v1.1 get the default. */
internal fun Progress.done(w: WorkoutState, letter: String, lift: Lift): List<Pair<Int, SetLog>> {
    var last: SetLog? = null
    return doneRows(this, lift.id).mapIndexed { i, row ->
        val log = logs[lift.id]?.getOrNull(i) ?: last ?: defaultSet(w, letter, lift, row + 1)
        last = log
        row to log
    }
}

/** Logs set [k] of [lift], or changes its log if it's done already. */
internal fun Progress.withSet(w: WorkoutState, letter: String, lift: Lift, k: Int, log: SetLog): Progress =
    withDone(lift.id, done(w, letter, lift).filter { it.first != k - 1 } + (k - 1 to log)).copy(skipped = skipped - lift.id)

/** Makes set [k] of an exercise the one to do now. */
fun focusSet(w: WorkoutState, letter: String, liftId: String, k: Int, today: String): WorkoutState =
    withProgress(w, letter, today) { it.copy(focus = liftId, focusSet = k, skipped = it.skipped - liftId, hold = null) }.copy(setStart = null, setEnd = null)

/** Logs set [k] of an exercise, whichever set was up next. */
fun tickSet(w: WorkoutState, letter: String, liftId: String, k: Int, today: String, log: SetLog? = null, now: Long = System.currentTimeMillis()): WorkoutState =
    tick(aim(w, letter, liftId, k, today), letter, today, log, now)

/** [w] with set [k] up next; unchanged, its stopwatch included, when it already is. */
fun aim(w: WorkoutState, letter: String, liftId: String, k: Int, today: String): WorkoutState {
    val n = nextUp(w, letter, today)
    return if (n is Next.Lifting && n.lift.id == liftId && n.setNo == k) w else focusSet(w, letter, liftId, k, today)
}

/** Takes back set [k] alone; the other done sets stay. */
fun untickSet(w: WorkoutState, letter: String, lift: Lift, k: Int, today: String): WorkoutState =
    withProgress(w, letter, today) { p -> p.withDone(lift.id, p.done(w, letter, lift).filter { it.first != k - 1 }).copy(hold = null) }

private fun todaysLift(w: WorkoutState, letter: String, liftId: String, today: String): Lift? = liftsOf(w, letter, today).firstOrNull { it.id == liftId }

/** Changes the sets of an exercise for today only. */
private fun editToday(w: WorkoutState, letter: String, liftId: String, today: String, change: (List<SetSpec>) -> List<SetSpec>): WorkoutState {
    val l = todaysLift(w, letter, liftId, today) ?: return w
    return withProgress(w, letter, today) { it.copy(rows = it.rows + (liftId to change(rowsOf(l)).take(20)), extra = it.extra - liftId) }
}

fun setTypeToday(w: WorkoutState, letter: String, liftId: String, k: Int, type: SetType, today: String): WorkoutState =
    editToday(w, letter, liftId, today) { rows -> rows.mapIndexed { i, r -> if (i == k - 1 && r.type != type) SetSpec(type, r.reps) else r } }

fun addSetToday(w: WorkoutState, letter: String, liftId: String, today: String): WorkoutState = editToday(w, letter, liftId, today) { it + SetSpec() }

/** Drops set [k] from today's session, with its log if it was done. An exercise keeps at least one set. */
fun removeSetToday(w: WorkoutState, letter: String, liftId: String, k: Int, today: String): WorkoutState {
    val l = todaysLift(w, letter, liftId, today) ?: return w
    if (l.sets <= 1 || k !in 1..l.sets) return w
    val less = editToday(w, letter, liftId, today) { rows -> rows.filterIndexed { i, _ -> i != k - 1 } }
    return withProgress(less, letter, today) { p ->
        p.withDone(liftId, p.done(w, letter, l).filter { it.first != k - 1 }.map { (i, s) -> (if (i > k - 1) i - 1 else i) to s }).copy(focusSet = null)
    }
}

/** The same set last time: matched by its place among sets of the same type, so an added warm-up doesn't shift the rest. */
fun previousSet(w: WorkoutState, lift: Lift, k: Int): SetLog? {
    val type = rowAt(lift, k).type
    val last = w.sessions.lastOrNull { s -> s.lifts.any { it.id == lift.id && it.sets.isNotEmpty() } }?.lifts?.first { it.id == lift.id }?.sets ?: return null
    val same = last.filter { it.type == type }
    return same.getOrNull((1 until k).count { rowAt(lift, it).type == type }) ?: same.lastOrNull().takeIf { type == SetType.Normal }
}

/** Today's nearest ordinary set done before set [k] (or any, if none was), to carry its reps and weight on. */
internal fun carriedSet(p: Progress, lift: Lift, k: Int): SetLog? {
    if (!rowAt(lift, k).plain) return null
    val done = doneRows(p, lift.id).filter { it != k - 1 && rowAt(lift, it + 1).plain }
    return (done.lastOrNull { it < k - 1 } ?: done.lastOrNull())?.let { logOf(p, lift.id, it + 1) }
}

/** Saves the sets of an exercise in a workout. When its ordinary sets all have one target, that becomes the exercise's own. */
fun editRows(w: WorkoutState, letter: String, liftId: String, rows: List<SetSpec>): WorkoutState {
    val plan = planOf(w, letter)?.lifts?.firstOrNull { it.id == liftId } ?: return w
    if (rows.isEmpty()) return w
    val kg = w.kg[liftId] ?: plan.kg
    val targets = rows.filter { it.type == SetType.Normal }.map { (it.reps ?: plan.reps) to (it.kg ?: kg) }.distinct()
    val (reps, work) = targets.singleOrNull() ?: (plan.reps to kg)
    val tidy = rows.take(20).map { r ->
        if (r.type == SetType.Normal) SetSpec(r.type, r.reps.takeIf { it != reps }, r.kg?.takeIf { abs(it - work) > 1e-9 }) else r
    }
    val m = materialize(w)
    val saved = m.copy(plans = m.plans!!.map { p -> if (p.id != letter) p else p.copy(lifts = p.lifts.map { if (it.id == liftId) withRows(it.copy(reps = reps), tidy) else it }) })
    return if (abs(work - kg) > 1e-9) setKg(saved, liftId, work) else saved
}

/** Reps as the editor's buttons see them: "8–12 / side" is 8, 12 and " / side". Null when there's no number in front. */
data class RepsTarget(val low: Int, val high: Int, val rest: String) {
    override fun toString() = (if (low == high) "$low" else "$low–$high") + rest
    fun withLow(n: Int) = n.coerceIn(1, 600).let { copy(low = it, high = maxOf(it, high)) }
    fun withHigh(n: Int) = n.coerceIn(1, 600).let { copy(low = minOf(it, low), high = it) }
}

fun repsTarget(reps: String): RepsTarget? = Regex("^\\s*(\\d+)(?:\\s*[–—-]\\s*(\\d+))?(.*)$").find(reps)?.let { m ->
    val low = m.groupValues[1].toIntOrNull() ?: return null
    RepsTarget(low, m.groupValues[2].toIntOrNull() ?: low, m.groupValues[3].trimEnd())
}

/** Sets of a workout still open, without the exercises that were skipped. */
fun setsLeft(w: WorkoutState, letter: String, day: String): Int {
    val p = progressOf(w, letter)
    return liftsOf(w, letter, day).filter { it.id !in p.skipped }.sumOf { (it.sets - setsDone(p, it)).coerceAtLeast(0) }
}

/** Whether typed reps can be a target: a number or a range of 1 to 600, with anything after it, such as "8–12 / side" or "30 s". */
fun repsOk(reps: String): Boolean = repsTarget(reps)?.let { it.low in 1..600 && it.high in it.low..600 } ?: false

/** Something done differently from the saved workout, offered when it's finished. */
data class PlanChange(val kind: Kind, val liftId: String, val name: String, val anim: String?, val from: String?, val to: String) {
    enum class Kind { Weight, Sets, Added, Swapped, Removed }
    val key: String get() = "$kind/$liftId"
}

/** An exercise's new working weight, new weights for sets with their own (from 0), and whether its sets changed. */
private class Drift(val kg: Double?, val own: Map<Int, Double>, val sets: Boolean, val rows: List<SetSpec>)

private fun drift(p: Progress, l: Lift, planned: Lift, step: Double, deload: Boolean): Drift {
    val rows = rowsOf(l)
    // A deload week is lighter and shorter on purpose, so nothing from it is worth keeping.
    if (deload) return Drift(null, emptyMap(), false, rows)
    val done = doneRows(p, l.id)
    val kg = done.lastOrNull { rowAt(l, it + 1).plain }?.let { logOf(p, l.id, it + 1)?.kg }?.takeIf { abs(it - l.kg) > 1e-9 }
    val own = done.filter { !rowAt(l, it + 1).plain }.mapNotNull { i ->
        logOf(p, l.id, i + 1)?.kg?.takeIf { abs(it - kgAt(l, i + 1, step)) > 1e-9 }?.let { i to it }
    }.toMap()
    return Drift(kg, own, rows.map { it.type } != rowsOf(planned).map { it.type }, rows)
}

private fun plannedToday(w: WorkoutState, letter: String, day: String): Map<String, Lift> =
    liftsOf(w.copy(progress = w.progress - letter), letter, day).associateBy { it.id }

private fun kgText(kg: Double) = "${kg1(kg)} kg"
private fun setsText(n: Int) = if (n == 1) "1 set" else "$n sets"

/** What today's session changed: weights, sets, and exercises added, swapped or taken out since its first set. */
fun planChanges(w: WorkoutState, letter: String, day: String): List<PlanChange> {
    val p = progressOf(w, letter)
    val deload = phaseOn(w, day)?.deload == true
    val planned = plannedToday(w, letter, day)
    val lifts = liftsOf(w, letter, day)
    val base = p.base
    val out = mutableListOf<PlanChange>()
    val swappedOut = mutableSetOf<String>()
    for (l in lifts) {
        if (base != null && base.none { it.id == l.id }) {
            val old = base.firstOrNull { b -> baseIdOf(b.id) == baseIdOf(l.id) && lifts.none { it.id == b.id } }
            if (old == null) { out += PlanChange(PlanChange.Kind.Added, l.id, l.name, l.anim, null, "Added"); continue }
            swappedOut += old.id
            out += PlanChange(PlanChange.Kind.Swapped, l.id, l.name, l.anim, null, "Swapped in")
        }
        val plan = planned[l.id] ?: continue
        val x = drift(p, l, plan, w.step, deload)
        if (x.kg != null) out += PlanChange(PlanChange.Kind.Weight, l.id, l.name, l.anim, l.kg.takeIf { it > 0 }?.let(::kgText), kgText(x.kg))
        else x.own.entries.firstOrNull()?.let { (i, kg) -> out += PlanChange(PlanChange.Kind.Weight, l.id, l.name, l.anim, kgText(kgAt(l, i + 1, w.step)), kgText(kg)) }
        if (x.sets) out += PlanChange(PlanChange.Kind.Sets, l.id, l.name, l.anim, setsText(plan.sets).takeIf { plan.sets != l.sets }, if (plan.sets != l.sets) setsText(l.sets) else "New set types")
    }
    base.orEmpty().filter { b -> b.id !in swappedOut && lifts.none { it.id == b.id } }
        .forEach { out += PlanChange(PlanChange.Kind.Removed, it.id, it.name, it.anim, null, "Removed") }
    return out
}

/**
 * Finishes the workout, keeping the changes whose keys are in [keep] in the saved workout. The session logs what was
 * done either way; exercises added, swapped or removed on the way go back to how they were unless kept.
 */
fun finishKeeping(d: AppData, letter: String, day: String, keep: Set<String>, now: Long = System.currentTimeMillis()): AppData {
    val w0 = d.workout
    val p = progressOf(w0, letter)
    val today = workoutDay(p, day)
    val changes = planChanges(w0, letter, today)
    val planned = plannedToday(w0, letter, today)
    val phase = phaseOn(w0, today)
    fun kept(kind: PlanChange.Kind, id: String) = changes.any { it.liftId == id && it.key in keep && (it.kind == kind || it.kind == PlanChange.Kind.Added) }
    var w = w0
    for (l in liftsOf(w0, letter, today)) {
        val weight = kept(PlanChange.Kind.Weight, l.id)
        val sets = kept(PlanChange.Kind.Sets, l.id)
        val saved = planOf(w0, letter)?.lifts?.firstOrNull { it.id == l.id } ?: continue
        if (!weight && !sets) continue
        val x = drift(p, l, planned[l.id] ?: continue, w0.step, phase?.deload == true)
        // Today's sets stay as they were done while the plan under them changes.
        w = w.copy(progress = w.progress + (letter to progressOf(w, letter).let { it.copy(rows = it.rows + (l.id to x.rows), extra = it.extra - l.id) }))
        // A build week adds a set of its own to the main lifts; that one isn't saved.
        val extraFromPhase = phase?.build == true && isMain(saved)
        var rows = if (sets && x.sets) x.rows.let { r -> if (extraFromPhase && r.size > 1) r.toMutableList().apply { val i = indexOfLast { it.type == SetType.Normal }; if (i >= 0) removeAt(i) } else r } else rowsOf(saved)
        if (weight) rows = rows.mapIndexed { i, r -> x.own[i]?.takeIf { r.type == rowAt(l, i + 1).type }?.let { r.copy(kg = it) } ?: r }
        w = editRows(w, letter, l.id, rows)
        if (weight && x.kg != null) w = setKg(w, l.id, x.kg)
    }
    val done = finishWorkout(d.copy(workout = w), letter, today, now)
    return done.copy(workout = putBack(done.workout, letter, p.base.orEmpty(), changes.filter { it.key !in keep }))
}

internal fun putBack(w: WorkoutState, letter: String, base: List<Lift>, changes: List<PlanChange>): WorkoutState {
    var out = w
    for (c in changes) when (c.kind) {
        PlanChange.Kind.Added -> out = removeCustom(out, letter, c.liftId)
        PlanChange.Kind.Swapped -> base.firstOrNull { b -> baseIdOf(b.id) == baseIdOf(c.liftId) && planOf(out, letter)?.lifts?.none { it.id == b.id } == true }?.let { old ->
            out = swapLift(out, c.liftId, if (old.id == baseIdOf(old.id)) null else Swap(old.name, old.ex, old.anim))
        }
        PlanChange.Kind.Removed -> {
            val i = base.indexOfFirst { it.id == c.liftId }
            val m = materialize(out)
            out = m.copy(plans = m.plans!!.map { p ->
                if (p.id != letter) return@map p
                // Its superset, if removing it had left the others on their own, comes back with it.
                val mates = base.filter { it.group != null && it.group == base[i].group }.map { it.id }
                val lifts = p.lifts.map { if (it.id in mates) it.copy(group = base[i].group) else it }.toMutableList()
                lifts.add(i.coerceIn(0, lifts.size), base[i])
                p.copy(lifts = tidyGroups(lifts))
            })
        }
        else -> {}
    }
    return out
}
