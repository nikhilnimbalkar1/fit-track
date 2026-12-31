package app.fittrack

import app.fittrack.data.*
import app.fittrack.data.repsOk
import app.fittrack.data.setsLeft
import app.fittrack.data.toggleSkip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Sets one by one: any order, types, their own targets, and what finishing offers to keep. */
class SetsTest {
    private val today = "2026-12-29"
    private val W = SetSpec(SetType.Warmup)
    private val N = SetSpec()
    private val D = SetSpec(SetType.Drop)

    /** "Push": bench 3 × 8–10 at 20 kg with 90 s rest, then a superset of raise and dips, 2 sets each. */
    private fun push(rows: List<SetSpec>? = null, program: Boolean = false) = WorkoutState(
        programOn = program, programStart = if (program) today else null,
        plans = listOf(WorkoutPlan("A", "Push", listOf(
            Lift("bp", "Bench", 3, "8–10", 20.0, rest = 90).let { if (rows != null) withRows(it, rows) else it },
            Lift("lr", "Raise", 2, "12–15", 4.0, group = "g", rest = 60),
            Lift("dp", "Dips", 2, "8–12", 0.0, group = "g", rest = 60),
        ), warmup = false)),
    )
    private fun lift(w: WorkoutState, id: String = "bp") = liftsOf(w, "A", today).first { it.id == id }
    private fun p(w: WorkoutState) = progressOf(w, "A")
    private fun next(w: WorkoutState) = nextUp(w, "A", today) as Next.Lifting

    @Test
    fun setsAreDoneInAnyOrder() {
        var w = tickSet(push(), "A", "bp", 3, today, SetLog(8, 22.0))
        assertEquals(listOf(2), doneRows(p(w), "bp"))
        assertEquals("the first open set is next", 1, next(w).setNo)
        w = tickSet(w, "A", "bp", 1, today, SetLog(10, 20.0))
        assertEquals(2, next(w).setNo)
        assertEquals("carried on from the set before it", SetLog(10, 20.0), defaultSet(w, "A", lift(w), 2))
        w = untickSet(w, "A", lift(w), 1, today)
        assertEquals("only that set is taken back", SetLog(8, 22.0), logOf(p(w), "bp", 3))
        assertNull(logOf(p(w), "bp", 1))
        w = tick(tick(w, "A", today), "A", today)
        assertEquals("in order again, nothing extra is stored", emptyMap<String, List<Int>>(), p(w).at)
        assertEquals(3, p(w).sets["bp"])
        assertEquals("then the workout waits before the next exercise", "bp", p(w).hold)
    }

    @Test
    fun choosingTheNextSetKeepsItsStopwatch() {
        val w = startSet(push(), now = 1_000L)
        assertEquals("already next: nothing changes", w, aim(w, "A", "bp", 1, today))
        assertNull(aim(w, "A", "bp", 2, today).setStart)
        val t = tickSet(w, "A", "bp", 1, today, SetLog(9, 20.0), now = 41_000L)
        assertEquals(40, logOf(p(t), "bp", 1)!!.sec)
    }

    @Test
    fun typesNumberAndTargetTheSets() {
        val w = push(listOf(W, N, N, D))
        val l = lift(w)
        assertEquals(listOf("W", "1", "2", "D"), (1..4).map { setBadge(l, it) })
        assertEquals("Set 2 of 2", setTitle(l, 3))
        assertEquals(listOf(12.0, 20.0, 20.0, 14.0), (1..4).map { kgAt(l, it, 1.0) })
        assertEquals("Bench, warm-up", nextLabel(next(w)))
        // A warm-up's log doesn't carry over to the working sets.
        val after = tickSet(w, "A", "bp", 1, today, SetLog(15, 8.0))
        assertEquals(SetLog(8, 20.0), defaultSet(after, "A", l, 2))
        val own = push(listOf(N, SetSpec(reps = "5", kg = 24.0), N))
        assertEquals(SetLog(5, 24.0), defaultSet(own, "A", lift(own), 2))
    }

    @Test
    fun previousMatchesSetsOfTheSameType() {
        val last = Session("2026-12-27", "A", 40, 4, 0, 1, listOf(LiftLog("bp", "Bench", listOf(SetLog(12, 8.0, type = SetType.Warmup), SetLog(10, 20.0), SetLog(9, 20.0), SetLog(12, 14.0, type = SetType.Drop)))))
        val w = push(listOf(N, N, N, D)).copy(sessions = listOf(last))
        assertEquals(listOf(10, 9, 9, 12), (1..4).map { previousSet(w, lift(w), it)!!.reps })
        assertNull(previousSet(push(listOf(SetSpec(SetType.Failure))).copy(sessions = listOf(last)), lift(push(listOf(SetSpec(SetType.Failure)))), 1))
        assertEquals("the drop set repeats last time's", SetLog(12, 14.0), defaultSet(w, "A", lift(w), 4))
    }

    @Test
    fun noRestBeforeADropSet() {
        val w = push(listOf(N, D, N))
        assertEquals(0, restAfter(p(w), next(w)))
        val w2 = tick(w, "A", today)
        assertEquals(90, restAfter(p(w2), next(w2)))
        val out = tickSet(w, "A", "bp", 2, today)
        assertEquals("the drop set is done already", 90, restAfter(p(out), next(out)))
    }

    @Test
    fun supersetsAlternateFromAnySet() {
        var w = tickSet(push(), "A", "dp", 2, today)
        assertEquals("lr" to 1, next(w).let { it.lift.id to it.setNo })
        assertEquals("the round is complete", 60, restAfter(p(w), next(w)))
        w = tick(w, "A", today)
        assertEquals("lr" to 2, next(w).let { it.lift.id to it.setNo })
        assertEquals(0, restAfter(p(w), next(w)))
        w = tick(w, "A", today)
        assertEquals("dp" to 1, next(w).let { it.lift.id to it.setNo })
    }

    @Test
    fun todaysSetsChangeWithoutTouchingThePlan() {
        var w = tickSet(push(), "A", "bp", 1, today, SetLog(9, 20.0))
        w = tickSet(w, "A", "bp", 3, today, SetLog(7, 20.0))
        w = addSetToday(w, "A", "bp", today)
        w = setTypeToday(w, "A", "bp", 4, SetType.Drop, today)
        assertEquals("D", setBadge(lift(w), 4))
        w = removeSetToday(w, "A", "bp", 2, today)
        assertEquals(3, lift(w).sets)
        assertEquals("the logs move with their sets", listOf(9, 7), (1..2).map { logOf(p(w), "bp", it)!!.reps })
        assertEquals(3, next(w).setNo)
        assertEquals(push().plans, w.plans)
    }

    @Test
    fun whatsLeftIsCountedInSets() {
        val w = push()
        val all = liftsOf(w, "A", today).sumOf { it.sets }
        assertEquals(all, setsLeft(w, "A", today))
        val some = tickSet(tickSet(w, "A", "bp", 1, today), "A", "bp", 3, today)
        assertEquals(all - 2, setsLeft(some, "A", today))
        assertEquals("a skipped exercise isn't left", all - lift(w).sets, setsLeft(toggleSkip(w, "A", "bp", today), "A", today))
    }

    @Test
    fun typedRepsHaveToBeANumberOrARange() {
        for (ok in listOf("8", "8–10", "8-12", " 12 ", "8–12 / side", "30 s", "30–45 s", "600 s", "20 total")) assertTrue(ok, repsOk(ok))
        for (bad in listOf("", "abc", "0", "10–8", "999999", "601 s", "–")) assertFalse(bad, repsOk(bad))
    }

    @Test
    fun programWeeksKeepTheTypes() {
        val rows = listOf(W, N, N, SetSpec(kg = 24.0), D)
        val l = withRows(Lift("bp", "Bench", 5, "8–10", 20.0), rows)
        val base = push(rows, program = true).let { it.copy(plans = it.plans!!.map { p -> p.copy(lifts = listOf(l)) }) }
        fun week(n: Int) = lift(base.copy(programStart = Day.add(today, -7L * (n - 1))))
        val deload = week(4)
        assertEquals(listOf("W", "1", "2"), (1..deload.sets).map { setBadge(deload, it) })
        assertEquals(16.0, kgAt(deload, 2, 1.0), 1e-9)
        assertTrue((1..12).map { week(it) }.all { it.rows!!.size == it.sets })
    }

    @Test
    fun warmUpsDontCountForMusclesOrMoreWeight() {
        var w = push(listOf(W, N, N))
        w = tickSet(w, "A", "bp", 1, today, SetLog(5, 10.0))
        w = tickSet(w, "A", "bp", 2, today, SetLog(10, 20.0))
        w = tickSet(w, "A", "bp", 3, today, SetLog(10, 20.0))
        val d = finishWorkout(AppData(workout = w), "A", today)
        assertEquals(21.0, d.workout.suggest["bp"]!!, 1e-9)
        assertEquals(listOf(SetType.Warmup, SetType.Normal, SetType.Normal), d.workout.sessions.last().lifts.single().sets.map { it.type })
        assertEquals(10, d.days[today]!!.act.single().ex.single().reps)
    }

    @Test
    fun nothingChangedAsksNothing() {
        var w = push()
        repeat(3) { w = tick(w, "A", today) }
        assertEquals(emptyList<PlanChange>(), planChanges(w, "A", today))
        assertEquals(finishWorkout(AppData(workout = w), "A", today, 5).workout, finishKeeping(AppData(workout = w), "A", today, emptySet(), 5).workout)
    }

    private fun changed(): WorkoutState {
        var w = push()
        repeat(3) { k -> w = tickSet(w, "A", "bp", k + 1, today, SetLog(8, 22.0)) }
        w = addSetToday(w, "A", "lr", today)
        w = addCustom(w, "A", "Fly", 2, "12", 6.0)
        w = removeCustom(w, "A", "dp")
        return tickSet(w, "A", lift(w, "lr").id, 1, today, SetLog(12, 4.0))
    }

    @Test
    fun finishingOffersWhatChanged() {
        val c = planChanges(changed(), "A", today)
        assertEquals(listOf("Bench" to "22 kg", "Raise" to "3 sets", "Fly" to "Added", "Dips" to "Removed"), c.map { it.name to it.to })
        assertEquals("20 kg", c[0].from)
        assertEquals("2 sets", c[1].from)
    }

    @Test
    fun keptChangesAreInTheWorkoutNextTime() {
        val w = changed()
        val d = finishKeeping(AppData(workout = w), "A", today, planChanges(w, "A", today).map { it.key }.toSet())
        val l = liftsOf(d.workout, "A", "2026-12-31")
        assertEquals(listOf("Bench", "Raise", "Fly"), l.map { it.name })
        assertEquals(22.0, l[0].kg, 1e-9)
        assertEquals(3, l[1].sets)
        assertNull(l[1].rows)
        assertEquals(4, d.workout.sessions.last().sets)
    }

    @Test
    fun onlyTodayPutsTheWorkoutBack() {
        val w = changed()
        val d = finishKeeping(AppData(workout = w), "A", today, emptySet())
        assertEquals(push().plans!!.single().lifts, planOf(d.workout, "A")!!.lifts)
        assertTrue(d.workout.kg.isEmpty())
        assertEquals("the session still has what was lifted", 22.0, d.workout.sessions.last().lifts.first().sets.first().kg, 1e-9)
    }

    @Test
    fun onlySomeChangesCanBeKept() {
        val w = changed()
        val d = finishKeeping(AppData(workout = w), "A", today, setOf("Weight/bp"))
        val l = liftsOf(d.workout, "A", "2026-12-31")
        assertEquals(22.0, l.first().kg, 1e-9)
        assertEquals(setOf("bp", "lr", "dp"), l.map { it.id }.toSet())
        assertEquals(2, l.first { it.id == "lr" }.sets)
    }

    @Test
    fun aDeloadWeekOffersNoWeightsOrSets() {
        val w = push(program = true).copy(programStart = Day.add(today, -21))
        var x = w
        x = tickSet(x, "A", "bp", 1, today, SetLog(8, 12.0))
        x = addSetToday(x, "A", "bp", today)
        assertEquals(emptyList<PlanChange>(), planChanges(x, "A", today))
    }

    @Test
    fun aBuildWeeksOwnSetIsNotSaved() {
        val base = WorkoutState(programStart = Day.add(today, -28))
        val planned = planOf(base, "A")!!.lifts.first()
        val l0 = liftsOf(base, "A", today).first()
        assertEquals("week 5 adds a set", planned.sets + 1, l0.sets)
        var w = tickSet(base, "A", l0.id, 1, today)
        w = addSetToday(w, "A", l0.id, today)
        val c = planChanges(w, "A", today).single()
        val d = finishKeeping(AppData(workout = w), "A", today, setOf(c.key))
        assertEquals(planned.sets + 1, planOf(d.workout, "A")!!.lifts.first().sets)
    }

    @Test
    fun editingRowsKeepsPlainSetsPlain() {
        var w = editRows(push(), "A", "bp", List(4) { SetSpec(reps = "6–8", kg = 24.0) })
        var l = lift(w)
        assertEquals(listOf<Any?>(4, "6–8", 24.0, null), listOf(l.sets, l.reps, l.kg, l.rows))
        w = editRows(w, "A", "bp", listOf(W, N, N.copy(kg = 26.0)))
        l = lift(w)
        assertEquals(listOf(14.0, 24.0, 26.0), (1..3).map { kgAt(l, it, 1.0) })
        assertEquals("nothing to save", w, editRows(w, "A", "bp", emptyList()))
    }

    @Test
    fun repsAreReadForTheButtons() {
        assertEquals("8–12 / side", repsTarget("8–12 / side").toString())
        assertEquals("30 s", repsTarget("30 s").toString())
        assertEquals("9–12", repsTarget("8-12")!!.withLow(9).toString())
        assertEquals("13", repsTarget("8–12")!!.withLow(13).toString())
        assertNull(repsTarget("max"))
    }
}
