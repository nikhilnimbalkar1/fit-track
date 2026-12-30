package app.fittrack

import app.fittrack.data.LiftLog
import app.fittrack.data.inSeconds
import app.fittrack.data.with
import app.fittrack.data.liftLog
import app.fittrack.data.newRecords
import app.fittrack.data.loggedLifts
import app.fittrack.data.bests
import app.fittrack.data.Activity
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.LEFT_MS
import app.fittrack.data.Next
import app.fittrack.data.PlanChange
import app.fittrack.data.Session
import app.fittrack.data.SetLog
import app.fittrack.data.Swap
import app.fittrack.data.WorkoutState
import app.fittrack.data.addCustom
import app.fittrack.data.addPlan
import app.fittrack.data.addTemplate
import app.fittrack.data.anyDone
import app.fittrack.data.applyPhase
import app.fittrack.data.applyProgram
import app.fittrack.data.backupLine
import app.fittrack.data.canReopen
import app.fittrack.data.dayLog
import app.fittrack.data.deleteSession
import app.fittrack.data.doneToday
import app.fittrack.data.editSession
import app.fittrack.data.finishKeeping
import app.fittrack.data.finishQuietly
import app.fittrack.data.finishWorkout
import app.fittrack.data.freeName
import app.fittrack.data.letterOn
import app.fittrack.data.letters
import app.fittrack.data.liftsOf
import app.fittrack.data.nextLetter
import app.fittrack.data.nextUp
import app.fittrack.data.phaseFor
import app.fittrack.data.planChanges
import app.fittrack.data.planName
import app.fittrack.data.planOf
import app.fittrack.data.progressOf
import app.fittrack.data.readBackup
import app.fittrack.data.rememberPlan
import app.fittrack.data.removeCustom
import app.fittrack.data.renamePlan
import app.fittrack.data.reopenSession
import app.fittrack.data.repRange
import app.fittrack.data.repsTarget
import app.fittrack.data.rollOver
import app.fittrack.data.sessionOf
import app.fittrack.data.setDay
import app.fittrack.data.startSet
import app.fittrack.data.streak
import app.fittrack.data.swapLift
import app.fittrack.data.tick
import app.fittrack.data.tickSet
import app.fittrack.data.todayLetter
import app.fittrack.data.toggleTraining
import app.fittrack.data.upgrade
import app.fittrack.data.withDay
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Workouts over more than one day: left open, past midnight, changed afterwards; and how long they took. */
class HistoryTest {
    // 28 December 2026 is a Monday.
    private val mon = "2026-12-28"
    private val tue = "2026-12-29"
    private fun at(day: String, h: Int, m: Int = 0) = LocalDateTime.parse("${day}T00:00").plusMinutes(h * 60L + m).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /** [n] things done from [from], one every [every] minutes. */
    private fun AppData.train(letter: String, day: String, from: Long, n: Int, every: Double = 2.0): AppData {
        var w = workout
        repeat(n) { i -> w = tick(w, letter, day, now = from + (i * every * 60_000).toLong()) }
        return copy(workout = w)
    }

    @Test
    fun minutesAreTimeSpentTraining() {
        val d = AppData().train("A", mon, at(mon, 18), 21, 2.0)
        assertEquals("40 minutes from the first to the last", 40, finishWorkout(d, "A", mon, at(mon, 18, 40)).workout.sessions.last().minutes)
        assertEquals("a few minutes more until it's finished", 45, finishWorkout(d, "A", mon, at(mon, 18, 45)).workout.sessions.last().minutes)
        assertEquals("finished hours later, the wait doesn't count", 40, finishWorkout(d, "A", mon, at(mon, 23)).workout.sessions.last().minutes)
        val short = AppData().train("A", mon, at(mon, 18), 6, 0.5)
        assertEquals("a short one isn't rounded up to ten", 3, finishWorkout(short, "A", mon, at(mon, 18, 3)).workout.sessions.last().minutes)
        val split = d.train("A", mon, at(mon, 20), 5, 2.0)
        assertEquals("an hour's break isn't training", 48, finishWorkout(split, "A", mon, at(mon, 20, 8)).workout.sessions.last().minutes)
        val batch = AppData().train("A", mon, at(mon, 19), 25, 0.01)
        assertEquals("sets ticked all at once count a minute each", 20, finishWorkout(batch, "A", mon, at(mon, 19)).workout.sessions.last().let { it.minutes.also { m -> assertEquals(it.sets, m) } })
    }

    @Test
    fun aTimedFirstSetIsPartOfTheTime() {
        var w = WorkoutState()
        w = startSet(w, at(mon, 18))
        w = tick(w, "A", mon, now = at(mon, 18, 1))
        assertEquals(at(mon, 18), progressOf(w, "A").startedAt)
    }

    @Test
    fun aWorkoutLeftOpenIsSavedToItsOwnDay() {
        val d = AppData().train("A", mon, at(mon, 18), 11)
        assertEquals("the same evening nothing happens", d, rollOver(d, mon, at(mon, 23, 59)))
        val x = rollOver(d, tue, at(tue, 8))
        val s = x.workout.sessions.single()
        assertEquals(mon, s.day)
        assertEquals(20, s.minutes)
        assertEquals(6, s.sets)
        assertTrue(x.workout.progress.isEmpty())
        assertEquals(1, dayLog(x, mon).act.size)
        assertTrue(dayLog(x, tue).act.isEmpty())
        assertFalse(doneToday(x.workout, tue))
        assertEquals("the plan goes on with the next workout", "B", todayLetter(x.workout, tue))
        assertEquals("only once", x, rollOver(x, tue, at(tue, 9)))
    }

    @Test
    fun whatWasSavedByItselfCanGoOnTheNextDay() {
        val x = rollOver(AppData().train("A", mon, at(mon, 18), 11), tue, at(tue, 8))
        val s = x.workout.sessions.single()
        assertEquals("the person is told about this one", s.t, x.workout.savedAlone)
        assertTrue(canReopen(x.workout, s, tue))
        val on = reopenSession(x, s.t, tue, at(tue, 8, 1))
        assertEquals("A", todayLetter(on.workout, tue))
        assertTrue(on.workout.sessions.isEmpty() && dayLog(on, mon).act.isEmpty())
        val done = finishWorkout(on, "A", tue, at(tue, 8, 5)).workout.sessions.single()
        assertEquals("the same sets, on the day they were finished", tue to s.lifts, done.day to done.lifts)
        assertFalse("not once the person has been told", canReopen(x.workout.copy(savedAlone = null), s, tue))
        assertFalse("not days later", canReopen(x.workout, s, "2026-12-30"))
        val busy = x.train("A", tue, at(tue, 9), 1)
        assertFalse("not over the same workout under way", canReopen(busy.workout, s, tue))
    }

    @Test
    fun oneThatRunsPastMidnightGoesOnAndCountsForItsEvening() {
        var d = AppData(workout = WorkoutState(scheduleOn = true, schedule = mapOf(1 to "A"))).train("A", mon, at(mon, 23, 30), 10)
        d = rollOver(d, tue, at(tue, 0, 1))
        assertEquals("Tuesday is a rest day, but the workout is still under way", "A", todayLetter(d.workout, tue))
        assertTrue(anyDone(progressOf(d.workout, "A")))
        d = d.train("A", tue, at(tue, 0, 2), 5)
        d = finishWorkout(d, "A", tue, at(tue, 0, 12))
        assertEquals(mon, d.workout.sessions.single().day)
        assertEquals(42, d.workout.sessions.single().minutes)
        assertFalse("Tuesday isn't used up", doneToday(d.workout, tue))
        assertNull(todayLetter(d.workout, tue))
    }

    @Test
    fun ticksWithoutASetAreDroppedAndTheDaysChangesPutBack() {
        var d = AppData(workout = WorkoutState())
        d = d.copy(workout = rememberPlan(d.workout, "A", mon, at(mon, 18)))
        val before = planOf(d.workout, "A")!!.lifts
        d = d.copy(workout = removeCustom(d.workout, "A", "row"))
        d = d.copy(workout = tick(d.workout, "A", mon, now = at(mon, 18, 1)))
        val x = rollOver(d, tue, at(tue, 9))
        assertTrue(x.workout.sessions.isEmpty())
        assertTrue(x.workout.progress.isEmpty())
        assertEquals("what was taken out for the day is back", before, planOf(x.workout, "A")!!.lifts)
        assertEquals("a skipped workout is still next", "A", todayLetter(x.workout, tue))
    }

    @Test
    fun aWorkoutChosenForTodayStays() {
        var d = AppData().train("A", mon, at(mon, 18), 8)
        d = d.copy(workout = d.workout.copy(picked = "B", pickedDay = tue, letter = "B", due = tue))
        val x = rollOver(d, tue, at(tue, 9))
        assertEquals("B", todayLetter(x.workout, tue))
        assertEquals("A", x.workout.sessions.single().letter)
    }

    @Test
    fun changesBeforeTheFirstSetAreAskedAbout() {
        var w = rememberPlan(WorkoutState(), "A", mon, at(mon, 18))
        w = swapLift(w, "bp", Swap("Push-ups", "Pushups", "push_up"))
        w = addCustom(w, "A", "Dips", 3, "10", 0.0)
        w = removeCustom(w, "A", "row")
        w = tick(w, "A", mon, now = at(mon, 18, 5))
        val kinds = planChanges(w, "A", mon).associate { it.kind to it.name }
        assertEquals(mapOf(PlanChange.Kind.Swapped to "Push-ups", PlanChange.Kind.Added to "Dips", PlanChange.Kind.Removed to "One-arm row"), kinds)
        val only = finishKeeping(AppData(workout = w), "A", mon, emptySet(), at(mon, 19)).workout
        assertEquals(planOf(WorkoutState(), "A")!!.lifts.map { it.id }, planOf(only, "A")!!.lifts.map { it.id })
        val quiet = finishQuietly(AppData(workout = w), "A", mon, at(mon, 19)).workout
        val names = planOf(quiet, "A")!!.lifts.map { it.name }
        assertTrue("without being asked, what was put in stays and what was taken out returns", listOf("Push-ups", "Dips", "One-arm row").all { it in names } && "Flat bench press" !in names)
    }

    private fun finished(): AppData = finishWorkout(AppData().train("A", mon, at(mon, 18), 11), "A", mon, at(mon, 18, 20))

    @Test
    fun aFinishedWorkoutCanBeChanged() {
        val d = finished()
        val s = d.workout.sessions.single()
        val x = editSession(d, s.t) { it.copy(minutes = 60, lifts = it.lifts.map { l -> l.copy(sets = l.sets.map { set -> set.copy(kg = 20.0) }.drop(1)) }) }
        val y = x.workout.sessions.single()
        assertEquals(s.sets - s.lifts.size, y.sets)
        val a = dayLog(x, mon).act.single()
        assertEquals(60, a.min)
        assertTrue("its calories follow its minutes", a.kcal > dayLog(d, mon).act.single().kcal)
        assertEquals(20.0, a.ex.first().kg!!, 1e-9)
        assertEquals(s, sessionOf(d.workout, dayLog(d, mon).act.single()))
        assertEquals(d, editSession(d, s.t) { it })
    }

    @Test
    fun deletingTodaysWorkoutOpensItAgain() {
        val d = finished()
        val x = deleteSession(d, d.workout.sessions.single().t, mon)
        assertTrue(x.workout.sessions.isEmpty())
        assertTrue(dayLog(x, mon).act.isEmpty())
        assertEquals("A", todayLetter(x.workout, mon))
        val y = deleteSession(d, d.workout.sessions.single().t, tue)
        assertEquals("an old one just goes", "B", todayLetter(y.workout, tue))
    }

    @Test
    fun todaysWorkoutCanGoOnAfterFinishing() {
        val d = finished()
        val s = d.workout.sessions.single()
        assertTrue(canReopen(d.workout, s, mon))
        assertFalse(canReopen(d.workout, s, tue))
        val x = reopenSession(d, s.t, mon, at(mon, 19))
        assertTrue(x.workout.sessions.isEmpty())
        val p = progressOf(x.workout, "A")
        assertEquals(s.sets, p.sets.values.sum())
        assertEquals("A", todayLetter(x.workout, mon))
        val next = nextUp(x.workout, "A", mon) as Next.Lifting
        assertEquals("it goes on after the sets already done", 3, next.setNo)
        val again = finishWorkout(x, "A", mon, at(mon, 19)).workout.sessions.single()
        assertEquals(s.lifts, again.lifts)
        assertEquals(s.minutes, again.minutes)
    }

    @Test
    fun anExerciseAddedForTheDayIsThereWhenItsReopened() {
        var w = rememberPlan(WorkoutState(), "A", mon, at(mon, 18))
        w = addCustom(w, "A", "Dips", 3, "10", 0.0)
        val dips = planOf(w, "A")!!.lifts.last().id
        var d = AppData(workout = w).train("A", mon, at(mon, 18), 6)
        d = d.copy(workout = tickSet(d.workout, "A", dips, 1, mon, SetLog(12, 0.0), at(mon, 18, 20)))
        d = finishKeeping(d, "A", mon, emptySet(), at(mon, 18, 21))
        assertTrue(planOf(d.workout, "A")!!.lifts.none { it.id == dips })
        val x = reopenSession(d, d.workout.sessions.single().t, mon, at(mon, 18, 30))
        assertEquals("Dips", liftsOf(x.workout, "A", mon).last().name)
        val done = finishKeeping(x, "A", mon, emptySet(), at(mon, 18, 40))
        assertEquals(d.workout.sessions.single().lifts, done.workout.sessions.single().lifts)
        assertEquals(planOf(d.workout, "A")!!.lifts.map { it.id }, planOf(done.workout, "A")!!.lifts.map { it.id })
    }

    @Test
    fun anExerciseSwappedForTheDayTakesItsPlaceAgainWhenItsReopened() {
        val swapped = swapLift(rememberPlan(WorkoutState(), "A", mon, at(mon, 18)), "bp", Swap("Push-ups", "Pushups", "push_up"))
        var d = AppData(workout = tickSet(swapped, "A", "bp~Pushups", 1, mon, SetLog(12, 0.0), at(mon, 18, 5)))
        val then = planOf(d.workout, "A")!!.lifts.map { it.id }
        d = finishKeeping(d, "A", mon, emptySet(), at(mon, 18, 21))
        assertEquals("only for today", "bp", planOf(d.workout, "A")!!.lifts[1].id)
        val x = reopenSession(d, d.workout.sessions.single().t, mon, at(mon, 18, 30))
        assertEquals(then, planOf(x.workout, "A")!!.lifts.map { it.id })
        val done = finishKeeping(x, "A", mon, emptySet(), at(mon, 18, 40))
        assertEquals("only for today, again", planOf(d.workout, "A")!!.lifts, planOf(done.workout, "A")!!.lifts)
    }

    @Test
    fun setsDoneForTimeAreSeconds() {
        var w = rememberPlan(WorkoutState(), "A", mon, at(mon, 18))
        w = addCustom(addCustom(w, "A", "Weighted plank", 3, "30–45 s", 20.0), "A", "Curl", 2, "12", 10.0)
        val (plank, curl) = planOf(w, "A")!!.lifts.takeLast(2).map { it.id }
        // Against the clock, and ticked off without it; and curls that happened to take a second each.
        w = tickSet(w, "A", plank, 1, mon, SetLog(40, 20.0, 40), at(mon, 18, 1))
        w = tickSet(w, "A", plank, 2, mon, SetLog(30, 20.0), at(mon, 18, 3))
        w = tickSet(w, "A", curl, 1, mon, SetLog(12, 10.0, 12), at(mon, 18, 5))
        val d = finishKeeping(AppData(workout = w), "A", mon, emptySet(), at(mon, 18, 6))
        val s = d.workout.sessions.single()
        fun seconds(x: AppData) = x.workout.sessions.single().lifts.associate { it.name to it.inSeconds }
        assertEquals(mapOf("Weighted plank" to true, "Curl" to false), seconds(d))
        assertEquals("seconds say nothing about strength", setOf(curl), bests(d.workout.sessions).keys)
        assertEquals(listOf(curl), loggedLifts(d.workout.sessions).map { it.first })
        assertTrue(newRecords(d.workout.sessions, listOf(liftLog(plank, "Weighted plank", listOf(SetLog(60, 20.0)), true))).isEmpty())

        val more = editSession(d, s.t) { x -> x.copy(lifts = x.lifts.map { it.with(it.sets + it.sets.last().copy(sec = null)) }) }
        assertEquals("also after a set is added", seconds(d), seconds(more))
        // Both were only there for the day, so they come back from what was logged.
        val again = liftsOf(reopenSession(d, s.t, mon, at(mon, 18, 10)).workout, "A", mon)
        assertEquals(listOf("40 s", "12"), again.takeLast(2).map { it.reps })

        val old = listOf(LiftLog("t_cx_plank", "Forearm plank", listOf(SetLog(45, 0.0))), LiftLog("c1", "Wall sit", listOf(SetLog(50, 0.0, 50))), LiftLog("c2", "Dips", listOf(SetLog(9, 0.0, 31))))
        assertEquals("ones from before this was kept", listOf(true, true, false), old.map { it.inSeconds })
    }

    @Test
    fun aReopenedWorkoutNeverGetsLongerThanAnyCanBe() {
        val d = finished().let { d -> editSession(d, d.workout.sessions.single().t) { it.copy(minutes = 600) } }
        val x = reopenSession(d, d.workout.sessions.single().t, mon, at(mon, 19))
        assertEquals(600, finishWorkout(x, "A", mon, at(mon, 19, 15)).workout.sessions.single().minutes)
    }

    @Test
    fun finishedWorkoutsKeepTheirNames() {
        var d = AppData(workout = renamePlan(WorkoutState(), "A", "Push day")).train("A", mon, at(mon, 18), 8)
        d = finishWorkout(d, "A", mon, at(mon, 19))
        d = d.copy(workout = applyProgram(d.workout, "ul", listOf(1, 2, 4, 5)))
        assertEquals("Push day", d.workout.sessions.single().name)
        // Saved before workouts had names: the activity of the same time knows it.
        val old = Session(mon, "A", 40, 10, 0, 77)
        val o = AppData(version = 2, workout = applyProgram(WorkoutState(), "ul", null).copy(sessions = listOf(old, old.copy(t = 78, letter = "B"), old.copy(t = 79, letter = "Z"))))
            .withDay(mon) { it.copy(act = listOf(Activity(1, "gym", "Push day", 40, t = 77, src = "workout"))) }
        val up = upgrade(o)
        assertEquals(listOf("Push day", planName(o.workout, "B"), "Workout Z"), up.workout.sessions.map { it.name })
        assertEquals(up, upgrade(up))
    }

    @Test
    fun twoWorkoutsTakeTurnsOverThreeDays() {
        val w = applyProgram(WorkoutState(), "ab", listOf(1, 3, 5))
        assertTrue(w.turns)
        fun week(from: String, w: WorkoutState, today: String) = (0..6L).map { letterOn(w, Day.add(from, it), today) }
        assertEquals(listOf("A", null, "B", null, "A", null, null), week(mon, w, mon))
        assertEquals("the next week starts with the other one", listOf("B", null, "A", null, "B", null, null), week(Day.add(mon, 7), w, mon))
        val done = finishWorkout(AppData(workout = w).train("A", mon, at(mon, 18), 8), "A", mon, at(mon, 19)).workout
        assertNull(todayLetter(done, mon))
        assertEquals("B", letterOn(done, "2026-12-30", mon))
        assertEquals("a missed day doesn't skip a workout", "B", letterOn(done, "2027-01-01", "2027-01-01"))
        assertFalse("three workouts fit three days", applyProgram(WorkoutState(), "ppl", listOf(1, 3, 5)).turns)
        assertFalse(applyProgram(WorkoutState(), "ab", null).turns)
        assertFalse("days chosen by hand hold their own workout", setDay(w, 2, "B").turns)
        assertEquals(setOf(1, 3), toggleTraining(w, 5).schedule.keys)
        assertEquals("B", letterOn(toggleTraining(w, 2), tue, mon))
    }

    @Test
    fun oldSchedulesThatDidntFitTakeTurns() {
        val fixed = WorkoutState(scheduleOn = true, schedule = mapOf(1 to "A", 3 to "B", 5 to "A"))
        assertTrue(upgrade(AppData(version = 2, workout = fixed)).workout.turns)
        assertFalse("chosen by hand", upgrade(AppData(version = 2, workout = fixed.copy(schedule = mapOf(1 to "B", 3 to "B", 5 to "A")))).workout.turns)
        assertFalse(upgrade(AppData(version = 2, workout = fixed.copy(schedule = mapOf(1 to "A", 4 to "B")))).workout.turns)
        assertFalse(upgrade(AppData(version = 2, workout = fixed.copy(scheduleOn = false))).workout.turns)
    }

    @Test
    fun restDaysDontBreakTheStreak() {
        fun s(vararg days: String) = days.mapIndexed { i, d -> Session(d, "A", 40, 10, 0, i.toLong()) }
        val plan = WorkoutState(scheduleOn = true, schedule = mapOf(1 to "A", 3 to "B", 5 to "A"))
        val w = plan.copy(sessions = s("2026-12-21", "2026-12-23", "2026-12-25", mon))
        assertEquals(4, streak(w, mon))
        assertEquals("today is still open", 4, streak(w, "2026-12-30"))
        assertEquals("Wednesday was missed", 0, streak(w, "2026-12-31"))
        assertEquals(2, streak(plan.copy(sessions = s("2026-12-18", "2026-12-25", mon)), mon))
        assertEquals("without set days every day counts", 1, streak(WorkoutState(sessions = s("2026-12-26", mon)), mon))
        assertEquals(0, streak(plan, mon))
    }

    @Test
    fun manyWorkoutsAndOddNumbers() {
        var w = WorkoutState()
        repeat(30) { w = addPlan(w, "Arms").first }
        assertEquals(32, letters(w).toSet().size)
        assertEquals(listOf("Z", "AA", "AB"), letters(w).drop(25).take(3))
        assertEquals("AG", nextLetter(w))
        assertEquals(listOf("Arms", "Arms 2", "Arms 3"), w.plans!!.drop(2).take(3).map { it.name })
        assertEquals("a workout can keep its own name", "Arms", freeName(w, "Arms", "C"))
        assertEquals("Push day 2", addTemplate(addTemplate(WorkoutState(), "push").first.let { x -> renamePlan(x, "C", "Push day") }, "push").first.let { x -> freeName(x, "push day") }.replaceFirstChar { it.uppercase() })
        assertTrue(freeName(renamePlan(w, "C", "x".repeat(30)), "x".repeat(40)).length <= 30)
        assertNull(repRange("99999999999"))
        assertNull(repsTarget("99999999999–5"))
        assertEquals(8..12, repRange("8–12 / side"))
    }

    @Test
    fun aLighterWeekNeverAddsASet() {
        val l = liftsOf(WorkoutState(programOn = false), "A", mon).first()
        assertEquals(listOf(1, 2, 2, 2, 3), (1..5).map { applyPhase(l.copy(sets = it), phaseFor(4), 1.0).sets })
    }

    @Test
    fun onlyFitTrackBackupsAreTaken() {
        for (bad in listOf("", "{}", "[]", "null", "{\"name\":\"other-app\",\"version\":\"1.0.0\"}", "{\"version\":2}", "{\"version\":2,\"days\":[]}", "{\"version\":1,\"workout\":\"legs\"}", "{\"version\":2,\"days\":{\"2026-12-28\":{\"food\":[{\"id\":\"x\"}]}}}", "{\"version\":2,\"workout\":{\"letter\":\"A\"", "hello")) {
            assertNull(bad, readBackup(bad))
        }
        val d = finished().withDay(mon) { it.copy(water = 3) }.copy(weights = listOf(app.fittrack.data.Weigh(mon, 80.0)))
        val text = app.fittrack.data.Store.export(d.copy(apiKey = "secret"))
        assertFalse("the key never leaves the phone", "secret" in text)
        val b = readBackup("\uFEFF$text\n")
        assertNotNull(b)
        assertEquals(d, b!!.data)
        assertEquals("1 workout and 1 weigh-in, up to 28 Dec", backupLine(b))
        assertEquals("Nothing logged yet", backupLine(readBackup(app.fittrack.data.Store.export(AppData()))!!))
    }
}
