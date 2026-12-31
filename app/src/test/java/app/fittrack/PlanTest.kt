package app.fittrack

import app.fittrack.data.*
import app.fittrack.data.forToday
import app.fittrack.data.setTurns
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Saved workouts, the weekly schedule, picking any workout, and changing sets and reps. */
class PlanTest {
    private val today = "2026-12-15" // a Tuesday
    private val noProgram = WorkoutState(programOn = false)

    @Test
    fun builtInPlanIsTwoWorkoutsUntilEdited() {
        val w = WorkoutState()
        assertNull(w.plans)
        assertEquals(listOf("A", "B"), letters(w))
        assertEquals(BASE.getValue("A").map { it.id }, plansOf(w).first().lifts.map { it.id })
        assertEquals("Workout A", planName(w, "A"))
        assertNotNull(finisherOf(w, "A"))
        assertTrue(hasWarmup(w, "A"))
    }

    @Test
    fun oldSwapsAndAddedExercisesCarryIntoSavedWorkouts() {
        val extra = Lift("c1", "Plank", 3, "45 s", 0.0, custom = true)
        val old = WorkoutState(swaps = mapOf("bp" to Swap("Floor press", "Dumbbell_Floor_Press")), custom = mapOf("B" to listOf(extra), "C" to listOf(extra.copy(id = "c2"))))
        val m = materialize(old)
        assertEquals(listOf("A", "B", "C"), letters(m))
        assertTrue(m.swaps.isEmpty() && m.custom.isEmpty())
        assertEquals("Floor press", planOf(m, "A")!!.lifts.first { baseIdOf(it.id) == "bp" }.name)
        assertEquals("Plank", planOf(m, "B")!!.lifts.last().name)
        assertNull(planOf(m, "C")!!.finisher)
        // Same lifts before and after, so a workout in progress carries on.
        for (l in letters(old)) assertEquals(liftsOf(old, l, today), liftsOf(m, l, today))
    }

    @Test
    fun oldDataWithoutPlansStillLoads() {
        val json = """{"workout":{"letter":"B","custom":{"A":[{"id":"c9","name":"Curl","sets":3,"reps":"10","kg":6.0,"custom":true}]}}}"""
        val d = Json { ignoreUnknownKeys = true }.decodeFromString(AppData.serializer(), json)
        assertNull(d.workout.plans)
        assertFalse(d.workout.scheduleOn)
        assertEquals("Curl", liftsOf(d.workout, "A", today).last().name)
        assertEquals("B", todayLetter(d.workout, today))
    }

    @Test
    fun anyWorkoutCanBeDoneTodayAndTheRotationCarriesOn() {
        val w = pickWorkout(noProgram, "B", today)
        assertEquals("B", todayLetter(w, today))
        assertEquals("A", letterOn(w, Day.add(today, 1), today))
        val d = finishWorkout(AppData(workout = tick(w, "B", today)), "B", today)
        assertNull(todayLetter(d.workout, today))
        assertNull(d.workout.picked)
        assertEquals("A", letterOn(d.workout, Day.add(today, 1), today))
        // After finishing, another workout can still be picked the same day.
        assertEquals("A", todayLetter(pickWorkout(d.workout, "A", today), today))
    }

    @Test
    fun tickingAnotherWorkoutMakesItToday() {
        val w = tick(noProgram, "B", today)
        assertEquals("B", todayLetter(w, today))
        assertEquals(1, progressOf(w, "B").warm.size)
    }

    @Test
    fun weeklySchedule() {
        // Monday A, Wednesday B, Friday A; the rest are rest days.
        val w = noProgram.copy(scheduleOn = true, schedule = mapOf(1 to "A", 3 to "B", 5 to "A"))
        assertEquals(2, weekday(today))
        assertNull(todayLetter(w, today))
        assertTrue(isRestDay(w, today, today))
        assertEquals("B", letterOn(w, "2026-12-16", today))
        assertEquals("A", letterOn(w, "2026-12-18", today))
        assertNull(letterOn(w, "2026-12-19", today))
        assertEquals("2026-12-16" to "B", nextPlanned(w, today))
        assertEquals("Workout B tomorrow", nextLine(w, today))
        assertEquals("Workout A on Fri", nextLine(w, today, "2026-12-16"))
        // Training on a rest day anyway, then it's done for today and not a rest day.
        val picked = pickWorkout(w, "A", today)
        assertEquals("A", todayLetter(picked, today))
        val done = finishWorkout(AppData(workout = tick(picked, "A", today)), "A", today).workout
        assertNull(todayLetter(done, today))
        assertFalse(isRestDay(done, today, today))
        assertEquals("B", letterOn(done, "2026-12-16", today))
        assertEquals("✓", app.fittrack.ui.dayBadge(done, today, today))
        assertEquals("Rest", app.fittrack.ui.dayBadge(done, "2026-12-17", today))
    }

    @Test
    fun takingTurnsCanBeSwitchedOnAndOff() {
        val days = noProgram.copy(scheduleOn = true, schedule = mapOf(1 to "A", 3 to "A", 5 to "B"))
        val on = setTurns(days, true)
        assertTrue(on.turns)
        assertEquals("the days stay", days.schedule, on.schedule)
        assertEquals("off again, each day has its workout back", days, setTurns(on, false))
        // Days that were only switched on, with no workout chosen for them.
        val fresh = setTurns(noProgram.copy(scheduleOn = true, turns = true, schedule = mapOf(1 to "A", 3 to "A", 5 to "A")), false)
        assertEquals(mapOf(1 to "A", 3 to "B", 5 to "A"), fresh.schedule)
    }

    @Test
    fun deletingAWorkoutThatTakesTurnsKeepsTheTrainingDays() {
        val w = noProgram.copy(scheduleOn = true, turns = true, schedule = mapOf(1 to "A", 3 to "B", 5 to "A"))
        val one = deletePlan(w, "A")
        assertEquals(setOf(1, 3, 5), one.schedule.keys)
        assertEquals("B", letterOn(one, "2026-12-14", "2026-12-14"))
        assertEquals("B", letterOn(one, "2026-12-16", "2026-12-14"))
        // Also when none is left: the first new workout has days to go on.
        val new = addPlan(deletePlan(one, "B"), "Push").first
        assertEquals("A", letterOn(new, "2026-12-14", "2026-12-14"))
        assertNull(letterOn(new, "2026-12-15", "2026-12-14"))
    }

    @Test
    fun aChangeForTodayRemembersThePlanOnlyForTodaysWorkout() {
        val w = forToday(noProgram, "A", today)
        assertEquals(planOf(noProgram, "A")!!.lifts, progressOf(w, "A").base)
        assertEquals("changed twice, it's still the plan from before", w, forToday(w, "A", today))
        assertEquals("another workout is changed for good", noProgram, forToday(noProgram, "B", today))
        assertEquals(noProgram, forToday(noProgram, null, today))
    }

    @Test
    fun scheduleDaysOfADeletedWorkoutBecomeRest() {
        var w = noProgram.copy(scheduleOn = true, schedule = mapOf(1 to "A", 3 to "B"), letter = "B")
        w = deletePlan(w, "B")
        assertEquals(listOf("A"), letters(w))
        assertEquals(mapOf(1 to "A"), w.schedule)
        assertEquals("A", w.letter)
        // The last one can go too; then nothing is planned and the app asks you to plan.
        val none = deletePlan(w, "A")
        assertTrue(letters(none).isEmpty())
        assertNull(todayLetter(none, today))
        assertNull(nextLine(none, today))
        assertFalse(isRestDay(none.copy(scheduleOn = false), today, today))
    }

    @Test
    fun newWorkoutsAndEditing() {
        val (w0, id) = addPlan(noProgram, " Push day ")
        assertEquals("C", id)
        assertEquals("Push day", planName(w0, id))
        assertTrue(liftsOf(w0, id, today).isEmpty())
        assertFalse(finisherOf(w0, id) != null)
        var w = addCustom(w0, id, "Overhead press", 3, "8–10", 8.0, "shoulder_press", "Dumbbell_Shoulder_Press")
        w = addCustom(w, id, "Lateral raise", 3, "12–15", 4.0)
        val ohp = liftsOf(w, id, today).first()
        w = editLift(w, id, ohp.id, 5, " 5 ", 120)
        val e = liftsOf(w, id, today).first()
        assertEquals(5, e.sets); assertEquals("5", e.reps); assertEquals(120, e.rest)
        w = moveLift(w, id, ohp.id, 1)
        assertEquals(listOf("Lateral raise", "Overhead press"), liftsOf(w, id, today).map { it.name })
        assertEquals(w, moveLift(w, id, ohp.id, 1)) // already last
        w = setPlanWarmup(w, id, false)
        assertTrue(nextUp(w, id, today) is Next.Lifting)
        w = setPlanFinisher(w, id, "B")
        assertEquals(FINISHERS["B"], finisherOf(w, id))
        w = renamePlan(w, id, "Shoulders")
        assertEquals("Shoulders", planName(w, id))
        // Sets and reps stay sensible whatever is typed.
        w = editLift(w, id, ohp.id, 99, "", -5)
        val clamped = planOf(w, id)!!.lifts.first { it.id == ohp.id }
        assertEquals(20, clamped.sets); assertEquals("5", clamped.reps); assertEquals(0, clamped.rest)
    }

    @Test
    fun anyExerciseCanBeRemovedOrSwappedKeepingSetsAndReps() {
        var w = editLift(noProgram, "A", "bp", 5, "6–8", 90)
        w = swapLift(w, "bp", Swap("Floor press", "Dumbbell_Floor_Press"))
        val swapped = liftsOf(w, "A", today).first { baseIdOf(it.id) == "bp" }
        assertEquals("Floor press", swapped.name)
        assertEquals(5, swapped.sets); assertEquals("6–8", swapped.reps)
        w = swapLift(w, "bp", null)
        val back = liftsOf(w, "A", today).first { it.id == "bp" }
        assertEquals("Flat bench press", back.name)
        assertEquals(5, back.sets)
        w = removeCustom(tickSet(tickSet(w, "A", back.id, 1, today), "A", back.id, 2, today), "A", "bp")
        assertTrue(liftsOf(w, "A", today).none { it.id == "bp" })
        assertNull(progressOf(w, "A").sets["bp"])
    }

    @Test
    fun extraSetsAreForTodayOnly() {
        val lift = liftsOf(noProgram, "A", today).first()
        var w = addSetToday(noProgram, "A", lift.id, today)
        w = addSetToday(w, "A", lift.id, today)
        assertEquals(lift.sets + 2, liftsOf(w, "A", today).first().sets)
        assertEquals(lift.sets, planOf(w, "A")!!.lifts.first().sets)
        w = removeSetToday(w, "A", lift.id, lift.sets + 2, today)
        assertEquals(lift.sets + 1, liftsOf(w, "A", today).first().sets)
        val done = finishWorkout(AppData(workout = tick(w, "A", today)), "A", today).workout
        assertEquals(lift.sets, liftsOf(done, "A", Day.add(today, 2)).first().sets)
    }

    @Test
    fun anyExerciseCanBeDoneNowOutOfOrder() {
        val lifts = liftsOf(noProgram, "A", today)
        val last = lifts.last { it.group == null }
        // Straight to the last exercise, before the warm-up.
        var w = focusOn(noProgram, "A", last.id, today)
        val n = nextUp(w, "A", today) as Next.Lifting
        assertEquals(last.id, n.lift.id)
        assertEquals(1, n.setNo)
        repeat(last.sets) { w = tick(w, "A", today) }
        assertEquals(last.sets, progressOf(w, "A").sets[last.id])
        // Once lifting has started, the order carries on from the first open exercise; the warm-up isn't forced back in.
        assertEquals(lifts.first().id, (nextUp(w, "A", today) as Next.Lifting).lift.id)
        // A skipped exercise can be chosen again.
        w = skip(w, "A", today)
        w = focusOn(w, "A", lifts.first().id, today)
        assertEquals(lifts.first().id, (nextUp(w, "A", today) as Next.Lifting).lift.id)
        // The finisher too.
        w = focusOn(w, "A", "fin", today)
        assertTrue(nextUp(w, "A", today) is Next.Fin)
        w = tick(w, "A", today)
        assertTrue(progressOf(w, "A").fin)
    }

    @Test
    fun focusOnASupersetKeepsItsMovesAlternating() {
        val lifts = liftsOf(noProgram, "A", today)
        val block = blocks(lifts).first { it.size > 1 }
        var w = focusOn(noProgram, "A", block[1].id, today)
        val first = (nextUp(w, "A", today) as Next.Lifting).lift.id
        w = tick(w, "A", today)
        val second = (nextUp(w, "A", today) as Next.Lifting).lift.id
        assertTrue(first in block.map { it.id } && second in block.map { it.id } && first != second)
    }

    @Test
    fun defaultScheduleSpreadsWorkoutsOverTheWeek() {
        val plans = plansOf(WorkoutState())
        assertEquals(mapOf(1 to "A", 3 to "B", 5 to "A"), app.fittrack.ui.defaultSchedule(plans))
        assertTrue(app.fittrack.ui.estimateMinutes(plans.first()) in 30..90)
    }

    @Test
    fun theWorkoutWaitsAfterEachExerciseUntilTheNextIsStarted() {
        val lifts = liftsOf(noProgram, "A", today)
        var w = noProgram
        // Finishing the warm-up pauses before the first exercise.
        repeat(warmOf(w, "A").size - 1) { w = tick(w, "A", today); assertNull(progressOf(w, "A").hold) }
        w = tick(w, "A", today)
        assertEquals("warm", progressOf(w, "A").hold)
        assertEquals("Warm-up", app.fittrack.ui.heldName(lifts, "warm"))
        w = resume(w, "A", today)
        assertNull(progressOf(w, "A").hold)
        // Sets in the middle of an exercise don't pause; the last one does.
        val first = blocks(lifts).first()
        val setsInBlock = first.sumOf { it.sets }
        repeat(setsInBlock - 1) { w = tick(w, "A", today); assertNull(progressOf(w, "A").hold) }
        w = tick(w, "A", today)
        assertEquals(first.last().id, progressOf(w, "A").hold)
        assertEquals(first.joinToString(" + ") { it.name }, app.fittrack.ui.heldName(lifts, first.last().id))
        // The next one is still known, so it can be shown, and choosing any exercise ends the pause.
        assertEquals(blocks(lifts)[1].first().id, (nextUp(w, "A", today) as Next.Lifting).lift.id)
        w = focusOn(w, "A", lifts.last().id, today)
        assertNull(progressOf(w, "A").hold)
        // Skipping also moves on.
        val held = tick(resume(w, "A", today), "A", today)
        assertNull(skip(held.copy(progress = held.progress + ("A" to progressOf(held, "A").copy(hold = "x"))), "A", today).let { progressOf(it, "A").hold })
        // Finishing the very last exercise doesn't pause: it's time to finish.
        var all = noProgram
        repeat(200) { if (nextUp(all, "A", today) !is Next.Done) all = tick(resume(all, "A", today), "A", today) }
        assertTrue(nextUp(all, "A", today) == Next.Done)
        assertNull(progressOf(all, "A").hold)
    }

    @Test
    fun timedMovesGetReadyThenCountDown() {
        val plank = focusOn(noProgram, "A", "core_a2", today)
        val w = startTimedSet(plank.copy(restEnd = 9_000L), 30, now = 1_000L)
        assertNull(w.restEnd)
        assertTrue(countdownOn(w))
        assertEquals(1_000L + GET_READY * 1000L, w.setStart)
        assertEquals(w.setStart!! + 30_000L, w.setEnd)
        // Logging the set ends the countdown, and an ordinary set clears it.
        val logged = tick(w, "A", today, SetLog(30, 0.0, sec = 30), now = w.setEnd!!)
        assertFalse(countdownOn(logged))
        assertFalse(countdownOn(startSet(w)))
    }

    @Test
    fun anyWorkoutCanBePutOnAnyDays() {
        // Starting from rotation (no fixed days), picking a day turns the weekly schedule on.
        var w = noProgram.copy(scheduleOn = false, schedule = emptyMap())
        w = toggleDay(w, "B", 2)
        assertTrue(w.scheduleOn)
        assertEquals(listOf(2), daysOf(w, "B"))
        w = toggleDay(toggleDay(w, "A", 1), "A", 4)
        assertEquals(listOf(1, 4), daysOf(w, "A"))
        // A day holds one workout: giving Tuesday to A takes it from B.
        w = toggleDay(w, "A", 2)
        assertEquals(listOf(1, 2, 4), daysOf(w, "A"))
        assertTrue(daysOf(w, "B").isEmpty())
        // Tapping an own day again makes it a rest day.
        w = toggleDay(w, "A", 4)
        assertEquals(listOf(1, 2), daysOf(w, "A"))
        assertNull(w.schedule[4])
        // A weekday can be set straight to a workout or to rest.
        w = setDay(w, 6, "B")
        assertEquals(listOf(6), daysOf(w, "B"))
        w = setDay(w, 6, null)
        assertTrue(daysOf(w, "B").isEmpty())
        // My own new workout gets days like any other.
        val (withMine, mine) = addPlan(w, "Arms and abs")
        val placed = toggleDay(toggleDay(withMine, mine, 3), mine, 5)
        assertEquals(listOf(3, 5), daysOf(placed, mine))
        assertEquals(mine, letterOn(placed, nextWeekday(3), today))
        // With every day in turn, no workout has fixed days.
        assertTrue(daysOf(placed.copy(scheduleOn = false), mine).isEmpty())
    }

    private fun nextWeekday(dow: Int): String = (1..7).map { Day.add(today, it.toLong()) }.first { weekday(it) == dow }

    @Test
    fun supersetsCanBeSplitAnywhere() {
        val (w0, id) = addTemplate(noProgram, "full")
        val l = liftsOf(w0, id, today)
        // Three in a row, then split after the first or the second.
        val tri = linkNext(linkNext(w0, id, l[0].id), id, l[1].id)
        assertEquals(listOf(3, 1, 1, 2), blocks(liftsOf(tri, id, today)).map { it.size })
        assertEquals(listOf(1, 2, 1, 1, 2), blocks(liftsOf(splitAfter(tri, id, l[0].id), id, today)).map { it.size })
        assertEquals(listOf(2, 1, 1, 1, 2), blocks(liftsOf(splitAfter(tri, id, l[1].id), id, today)).map { it.size })
        // Splitting a pair leaves two single exercises.
        val pair = linkNext(w0, id, l[0].id)
        assertTrue(liftsOf(splitAfter(pair, id, l[0].id), id, today).take(2).all { it.group == null })
        // Nothing happens between exercises that aren't joined.
        assertEquals(liftsOf(w0, id, today), liftsOf(splitAfter(w0, id, l[0].id), id, today))
    }

    @Test
    fun finishersAreNamedByTheirMoves() {
        assertEquals("Thrusters, push-ups, mountain climbers", finisherName(FINISHERS.getValue("A")))
        assertEquals("Dumbbell swings, lunges, push-ups", finisherName(FINISHERS.getValue("B")))
        assertEquals("Plank, mountain climbers, bicycle crunches", finisherName(FINISHERS.getValue("core")))
        // An old saved workout C doesn't pick up a finisher by its letter.
        val old = WorkoutState(custom = mapOf("C" to listOf(Lift("c1", "Curl", 3, "10", 6.0, custom = true))))
        assertEquals(listOf("A", "B", "C"), letters(old))
        assertNull(planOf(old, "C")!!.finisher)
        assertEquals("A", planOf(old, "A")!!.finisher)
    }

    @Test
    fun startingASetEndsTheRest() {
        val w = noProgram.copy(restEnd = 5_000L, restLabel = "Bench, set 2")
        val started = startSet(w, now = 1_000L)
        assertNull(started.restEnd)
        assertEquals(1_000L, started.setStart)
    }

    @Test
    fun supersetsCanBeMadeAndUndone() {
        val (w0, id) = addTemplate(noProgram, "full")
        val lifts = liftsOf(w0, id, today)
        var w = linkNext(w0, id, lifts[1].id)
        assertEquals(listOf(1, 2, 1, 1, 2), blocks(liftsOf(w, id, today)).map { it.size })
        // Linking the next one too makes a tri-set.
        w = linkNext(w, id, lifts[2].id)
        assertEquals(listOf(1, 3, 1, 2), blocks(liftsOf(w, id, today)).map { it.size })
        assertEquals("Tri-set", blockName(3))
        // Taking out the middle one leaves two singles, which aren't supersets.
        w = unlink(w, id, lifts[2].id)
        assertTrue(liftsOf(w, id, today).take(5).all { it.group == null })
        // Two separate supersets side by side stay separate.
        w = linkNext(linkNext(w0, id, lifts[0].id), id, lifts[2].id)
        assertEquals(listOf(2, 2, 1, 2), blocks(liftsOf(w, id, today)).map { it.size })
        // Moving an exercise out of a superset takes it out.
        w = moveLift(w, id, lifts[1].id, 1)
        assertNull(liftsOf(w, id, today).first { it.id == lifts[1].id }.group)
    }

    @Test
    fun eachWorkoutHasItsOwnWarmUp() {
        var w = addWarm(noProgram, "A", WARM_MOVES.first { it.name == "Plank" })
        assertEquals(WARM.size + 1, warmOf(w, "A").size)
        assertEquals(WARM.size, warmOf(w, "B").size)
        w = removeWarm(w, "A", "wu1")
        w = editWarm(w, "A", "wu2", "45 sec")
        w = moveWarm(w, "A", "wu9", -10)
        assertEquals("45 sec", warmOf(w, "A").first { it.id == "wu2" }.amount)
        assertTrue(warmOf(w, "A").none { it.id == "wu1" })
        assertEquals("wu2", (nextUp(w, "A", today) as Next.WarmUp).warm.id)
        // Ticking walks through this workout's own moves.
        repeat(warmOf(w, "A").size) { w = tick(w, "A", today) }
        assertTrue(nextUp(w, "A", today) is Next.Lifting)
        // With the warm-up off there's none.
        assertTrue(warmOf(setPlanWarmup(w, "B", false), "B").isEmpty())
    }

    @Test
    fun programsSetUpWorkoutsAndDays() {
        val ppl = applyProgram(WorkoutState(), "ppl", listOf(5, 1, 3))
        assertEquals(listOf("Push", "Pull", "Legs"), plansOf(ppl).map { it.name })
        assertEquals(mapOf(1 to "A", 3 to "B", 5 to "C"), ppl.schedule)
        assertTrue(ppl.scheduleOn)
        val rotate = applyProgram(WorkoutState(), "ul", null)
        assertFalse(rotate.scheduleOn)
        assertEquals("A", todayLetter(rotate, today))
        assertEquals("B", letterOn(rotate, Day.add(today, 1), today))
        assertTrue(letters(applyProgram(WorkoutState(), "empty", listOf(1))).isEmpty())
        assertEquals(listOf("A", "B"), letters(applyProgram(WorkoutState(), "ab", null)))
        // Every program builds; its days come from the program and each template's exercises exist.
        for (p in PROGRAMS) {
            val w = applyProgram(WorkoutState(), p.key, p.days)
            assertEquals(p.key, if (p.key == "ab") 2 else p.templates.size, plansOf(w).size)
            assertEquals(p.key, p.days.size, w.schedule.size)
        }
        val six = applyProgram(WorkoutState(), "ppl6", PROGRAMS.first { it.key == "ppl6" }.days)
        assertEquals(listOf("A", "B", "C", "A", "B", "C"), (1..6).map { six.schedule[it] })
        assertEquals(listOf("Chest", "Back", "Shoulders", "Arms", "Legs"), plansOf(applyProgram(WorkoutState(), "split", null)).map { it.name })
        // Every dumbbell workout ends with core work, the Classic A / B too.
        val coreAnims = setOf("plank", "dead_bug", "side_plank", "crunch", "reverse_crunch", "russian_twist@none", "bicycle_crunch", "lying_leg_raise", "superman", "flutter_kicks", "mountain_climber")
        for (t in TEMPLATES.filter { it.kit == "db" } ) assertTrue(t.key, t.lifts.last().anim in coreAnims && t.lifts.last().group != null)
        for (p in plansOf(WorkoutState())) assertTrue(p.lifts.last().anim in coreAnims)
        // Bodyweight plans need no weights.
        for (t in TEMPLATES.filter { it.kit != "db" }) assertTrue(t.key, t.lifts.all { isBodyweight(it) })
        assertTrue(isTimed("30–45 s") && isTimed("20–30 s / side") && isTimed("40 s") && !isTimed("8–12 / side") && !isTimed("10 / leg"))
        // Lift ids are unique, so swaps can be put back.
        val ids = TEMPLATES.flatMap { it.lifts.map { l -> l.id } }
        assertEquals(ids.size, ids.toSet().size)
        // A HIIT circuit is one block: a set of each move in turn, then a minute's rest.
        val hiit = liftsOf(applyProgram(WorkoutState(), "hiit", null), "A", today)
        assertEquals(listOf(5), blocks(hiit).map { it.size })
        // Template exercises can be swapped and put back.
        val first = liftsOf(rotate, "A", today).first()
        val back = swapLift(swapLift(rotate, first.id, Swap("Floor press", "Dumbbell_Floor_Press", "floor_press")), first.id, null)
        assertEquals(first.name, liftsOf(back, "A", today).first().name)
    }
}
