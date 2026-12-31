package app.fittrack

import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.LiftLog
import app.fittrack.data.Next
import app.fittrack.data.Progress
import app.fittrack.data.Session
import app.fittrack.data.SetLog
import app.fittrack.data.Swap
import app.fittrack.data.WARM
import app.fittrack.data.WorkoutState
import app.fittrack.data.applySuggestion
import app.fittrack.data.avgSetSeconds
import app.fittrack.data.baseIdOf
import app.fittrack.data.bests
import app.fittrack.data.dayLog
import app.fittrack.data.defaultSet
import app.fittrack.data.e1rm
import app.fittrack.data.editLift
import app.fittrack.data.editSet
import app.fittrack.data.finishWorkout
import app.fittrack.data.liftsOf
import app.fittrack.data.loggedLifts
import app.fittrack.data.mmss
import app.fittrack.data.newRecords
import app.fittrack.data.nextLabel
import app.fittrack.data.nextLift
import app.fittrack.data.nextUp
import app.fittrack.data.phaseFor
import app.fittrack.data.planOf
import app.fittrack.data.programWeek
import app.fittrack.data.progressOf
import app.fittrack.data.readyForMore
import app.fittrack.data.repRange
import app.fittrack.data.restAfter
import app.fittrack.data.setKg
import app.fittrack.data.setTimeSeries
import app.fittrack.data.skip
import app.fittrack.data.startSet
import app.fittrack.data.strengthSeries
import app.fittrack.data.swapLift
import app.fittrack.data.tick
import app.fittrack.data.tickSet
import app.fittrack.data.untickSet
import app.fittrack.data.workSeconds
import app.fittrack.data.workSeries
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutLogTest {
    private val today = "2026-12-15"

    private fun warmedUp(): WorkoutState {
        var w = WorkoutState()
        repeat(WARM.size) { w = tick(w, "A", today) }
        return w
    }

    @Test
    fun phasesOfTheProgram() {
        assertEquals(listOf("Foundation", "Foundation", "Foundation", "Deload", "Build", "Build", "Build", "Deload", "Strength", "Strength", "Strength", "Deload"), (1..12).map { phaseFor(it).name })
        assertTrue(phaseFor(4).deload && phaseFor(8).deload && phaseFor(12).deload)
    }

    @Test
    fun programWeekCountsFromTheStartAndRepeats() {
        assertEquals(1, programWeek(WorkoutState(), today))
        val w = WorkoutState(programStart = "2026-12-01")
        assertEquals(3, programWeek(w, today))
        assertEquals(1, programWeek(w, "2027-02-23"))
        assertEquals(1, programWeek(w, "2026-11-20"))
    }

    @Test
    fun weeksChangeThePlan() {
        val gs = { w: WorkoutState -> liftsOf(w, "A", today).first { it.id == "gs" } }
        val base = WorkoutState()
        assertEquals(4, gs(base).sets)
        assertNull(gs(base).load)

        val deload = base.copy(programStart = Day.add(today, -21))
        assertEquals(2, gs(deload).sets)
        assertEquals(8.0, gs(deload).load!!, 1e-9)
        assertEquals("working weight stays", 10.0, gs(deload).kg, 1e-9)
        assertEquals(4.0, liftsOf(deload, "A", today).first { it.id == "sp" }.load!!, 1e-9)
        assertEquals(4.5, liftsOf(deload.copy(step = 0.5), "A", today).first { it.id == "sp" }.load!!, 1e-9)

        val build = base.copy(programStart = Day.add(today, -28))
        assertEquals(5, gs(build).sets)
        assertEquals("accessories keep their sets", 3, liftsOf(build, "A", today).first { it.id == "row" }.sets)

        val strength = base.copy(programStart = Day.add(today, -56))
        assertEquals("6–8", gs(strength).reps)
        assertEquals(120, gs(strength).rest)
        assertEquals("10–12", liftsOf(strength, "A", today).first { it.id == "cu" }.reps)

        assertEquals("program off: same plan", 4, gs(deload.copy(programOn = false)).sets)
    }

    @Test
    fun setsAreLoggedWithRepsAndWeight() {
        var w = warmedUp()
        val n = nextUp(w, "A", today) as Next.Lifting
        assertEquals("gs", n.lift.id)
        assertEquals(SetLog(8, 10.0), defaultSet(w, "A", n.lift, 1))
        w = tick(w, "A", today, SetLog(10, 10.0))
        val n2 = nextUp(w, "A", today) as Next.Lifting
        assertEquals(2, n2.setNo)
        assertEquals("prefill is the last set", SetLog(10, 10.0), defaultSet(w, "A", n2.lift, 2))

        for (k in 2..4) w = tickSet(w, "A", "gs", k, today)
        assertEquals(4, progressOf(w, "A").sets["gs"])
        assertEquals(List(4) { SetLog(10, 10.0) }, progressOf(w, "A").logs["gs"])

        w = editSet(w, "A", n2.lift, 3, SetLog(9, 11.0), today)
        assertEquals(SetLog(9, 11.0), progressOf(w, "A").logs["gs"]!![2])

        w = untickSet(w, "A", n2.lift, 4, today)
        assertEquals(3, progressOf(w, "A").sets["gs"])
        assertEquals(3, progressOf(w, "A").logs["gs"]!!.size)
    }

    @Test
    fun prefillComesFromLastTimeUnlessTheWeightChanged() {
        val last = Session("2026-12-13", "A", 50, 20, 0, 1, listOf(LiftLog("gs", "Goblet squat", listOf(SetLog(10, 10.0), SetLog(9, 10.0)))))
        val w = warmedUp().copy(sessions = listOf(last))
        val gs = liftsOf(w, "A", today).first { it.id == "gs" }
        assertEquals(SetLog(9, 10.0), defaultSet(w, "A", gs, 2))
        assertEquals(SetLog(9, 10.0), defaultSet(w, "A", gs, 4))
        val heavier = setKg(w, "gs", 11.0)
        val gs2 = liftsOf(heavier, "A", today).first { it.id == "gs" }
        assertEquals("new weight starts at the bottom of the range", SetLog(8, 11.0), defaultSet(heavier, "A", gs2, 1))
    }

    @Test
    fun heavyWeightsAreKeptAsTyped() {
        assertEquals(260.0, setKg(WorkoutState(), "leg", 260.0).kg["leg"]!!, 0.0)
        assertEquals("no weight at all", 0.0, setKg(WorkoutState(), "leg", -5.0).kg["leg"]!!, 0.0)
        val w = WorkoutState(suggest = mapOf("leg" to 210.0))
        assertEquals("still suggested", mapOf("leg" to 210.0), setKg(w, "leg", 205.0).suggest)
        assertTrue("reached", setKg(w, "leg", 212.5).suggest.isEmpty())
    }

    @Test
    fun heavierWeightSuggestedAtTheTopOfTheRange() {
        var w = warmedUp()
        repeat(4) { w = tick(w, "A", today, SetLog(10, 10.0)) }
        repeat(4) { w = tick(w, "A", today, SetLog(8, 10.0)) }
        var d = finishWorkout(AppData(workout = w), "A", today)
        assertEquals(11.0, d.workout.suggest["gs"]!!, 1e-9)
        assertNull("bench stopped short of 10 reps", d.workout.suggest["bp"])
        assertEquals(today, d.workout.programStart)
        val s = d.workout.sessions.last()
        assertEquals(1, s.week)
        assertEquals(listOf("gs", "bp"), s.lifts.map { it.id })
        assertEquals(4, s.lifts[0].sets.size)
        val act = d.days[today]!!.act.single()
        assertEquals(10.0, act.ex.first().kg!!, 1e-9)

        d = d.copy(workout = applySuggestion(d.workout, "gs"))
        assertEquals(11.0, d.workout.kg["gs"]!!, 1e-9)
        assertTrue(d.workout.suggest.isEmpty())
    }

    @Test
    fun noSuggestionInADeloadOrForBodyweight() {
        val gs = liftsOf(WorkoutState(programStart = Day.add(today, -21)), "A", today).first { it.id == "gs" }
        assertFalse(readyForMore(gs, List(gs.sets) { SetLog(10, 8.0) }))
        val plain = liftsOf(WorkoutState(), "A", today).first { it.id == "gs" }
        assertTrue(readyForMore(plain, List(4) { SetLog(10, 10.0) }))
        assertFalse("one set short", readyForMore(plain, List(3) { SetLog(10, 10.0) }))
        assertFalse(readyForMore(plain.copy(kg = 0.0), List(4) { SetLog(10, 0.0) }))
    }

    @Test
    fun repRanges() {
        assertEquals(8..10, repRange("8–10"))
        assertEquals(8..12, repRange("8–12 / side"))
        assertEquals(6..8, repRange("6-8"))
        assertEquals(10..10, repRange("10"))
        assertNull(repRange("max"))
    }

    @Test
    fun recordsAndStrength() {
        assertEquals(13.333, e1rm(SetLog(10, 10.0)), 1e-3)
        assertEquals(12.0, e1rm(SetLog(1, 12.0)), 1e-9)
        assertEquals(0.0, e1rm(SetLog(20, 0.0)), 1e-9)
        val s1 = Session("2026-12-01", "A", 50, 10, 0, 1, listOf(LiftLog("bp", "Bench", listOf(SetLog(10, 10.0), SetLog(8, 12.0)))))
        val s2 = Session("2026-12-03", "A", 50, 10, 0, 2, listOf(LiftLog("bp", "Bench", listOf(SetLog(9, 12.0)))))
        assertEquals(15.2, bests(listOf(s1))["bp"]!!.e1rm, 1e-9)
        assertEquals(listOf("Bench"), newRecords(listOf(s1), s2.lifts))
        assertEquals(emptyList<String>(), newRecords(listOf(s1), listOf(LiftLog("bp", "Bench", listOf(SetLog(8, 12.0))))))
        assertEquals("a first log isn't a record", emptyList<String>(), newRecords(emptyList(), s2.lifts))
        assertEquals(listOf("2026-12-01" to 15.2, "2026-12-03" to 15.6), strengthSeries(listOf(s1, s2), "bp").map { it.first to Math.round(it.second * 10) / 10.0 })
        assertEquals(listOf("bp" to "Bench"), loggedLifts(listOf(s1, s2)))
    }

    @Test
    fun swapsUseTheirOwnIdAndCanBeUndone() {
        val w = swapLift(WorkoutState(), "bp", Swap("Dumbbell Floor Press", "Dumbbell_Floor_Press", "floor_press"))
        val l = liftsOf(w, "A", today)[1]
        assertEquals("bp~Dumbbell_Floor_Press", l.id)
        assertEquals("Dumbbell Floor Press", l.name)
        assertEquals("floor_press", l.anim)
        assertEquals("bp", baseIdOf(l.id))
        assertEquals(4, l.sets)
        assertEquals("bp", liftsOf(swapLift(w, "bp", null), "A", today)[1].id)
    }

    @Test
    fun setsDoneBeforeASwapStayInTheWorkout() {
        val now = 1_798_500_000_000L
        var w = WorkoutState()
        for (k in 1..2) w = tickSet(w, "A", "bp", k, today, SetLog(8, 10.0), now)
        w = swapLift(w, "bp", Swap("Push-ups", "Pushups", "push_up"))
        w = tickSet(w, "A", "bp~Pushups", 1, today, SetLog(15, 0.0), now + 60_000)
        w = tickSet(w, "A", "gs", 1, today, SetLog(10, 10.0), now + 90_000)
        val d = finishWorkout(AppData(workout = w), "A", today, now + 120_000)
        val s = d.workout.sessions.single()
        assertEquals("in the order of the workout", listOf("Goblet squat" to 1, "Flat bench press" to 2, "Push-ups" to 1), s.lifts.map { it.name to it.sets.size })
        assertEquals(4, s.sets)
        assertEquals(listOf("Goblet squat", "Flat bench press", "Push-ups"), dayLog(d, today).act.single().ex.map { it.n })
    }

    @Test
    fun aWorkoutMadeShorterMeanwhileKeepsTheSetsDone() {
        var w = WorkoutState()
        for (k in 1..3) w = tickSet(w, "A", "gs", k, today, SetLog(10, 10.0))
        w = editLift(w, "A", "gs", 2, "8–10", 90)
        assertEquals("today", 3, liftsOf(w, "A", today).first().sets)
        assertEquals("in the plan", 2, planOf(w, "A")!!.lifts.first().sets)
        assertEquals("next is another exercise", "bp", nextLift(w, "A", today)!!.lift.id)
    }

    @Test
    fun restOnlyAfterAFullSupersetRound() {
        var w = WorkoutState(progress = mapOf("A" to Progress(warm = WARM.map { it.id }.toSet(), sets = mapOf("gs" to 4, "bp" to 4, "row" to 3, "sp" to 3))))
        val cu = nextUp(w, "A", today) as Next.Lifting
        assertEquals("cu", cu.lift.id)
        assertEquals(0, restAfter(progressOf(w, "A"), cu))
        w = tick(w, "A", today)
        val te = nextUp(w, "A", today) as Next.Lifting
        assertEquals("te", te.lift.id)
        assertEquals(60, restAfter(progressOf(w, "A"), te))
        assertEquals("Overhead triceps extension, set 1 of 3", nextLabel(te))
    }

    @Test
    fun setsAreTimedFromStartToLog() {
        var w = warmedUp()
        w = startSet(w, now = 1_000_000L)
        assertEquals(1_000_000L, w.setStart)
        w = tick(w, "A", today, SetLog(10, 10.0), now = 1_042_000L)
        assertEquals(SetLog(10, 10.0, 42), progressOf(w, "A").logs["gs"]!!.single())
        assertNull("the stopwatch stops with the log", w.setStart)
        val gs = liftsOf(w, "A", today).first { it.id == "gs" }
        assertNull("the next set's prefill has no time", defaultSet(w, "A", gs, 2).sec)

        w = tick(w, "A", today, SetLog(10, 10.0))
        assertNull("not started: no time", progressOf(w, "A").logs["gs"]!![1].sec)

        w = tick(startSet(w, now = 0L), "A", today, SetLog(10, 10.0), now = 2_000_000L)
        assertNull("a forgotten stopwatch isn't a set time", progressOf(w, "A").logs["gs"]!![2].sec)

        assertNull("skipping stops it", skip(startSet(w), "A", today).setStart)
    }

    @Test
    fun setTimesForProgress() {
        val s1 = Session("2026-12-10", "A", 50, 4, 0, 1, listOf(LiftLog("gs", "Goblet squat", listOf(SetLog(10, 10.0, 40), SetLog(10, 10.0, 50), SetLog(8, 10.0)))))
        val s2 = Session("2026-12-12", "A", 50, 4, 0, 2, listOf(LiftLog("gs", "Goblet squat", listOf(SetLog(10, 10.0, 60)))))
        val s3 = Session("2026-12-14", "B", 50, 4, 0, 3, listOf(LiftLog("rdl", "RDL", listOf(SetLog(10, 10.0)))))
        assertEquals(90, workSeconds(s1))
        assertEquals(45, avgSetSeconds(s1, "gs"))
        assertNull(avgSetSeconds(s3, "rdl"))
        assertEquals(listOf("2026-12-10" to 45.0, "2026-12-12" to 60.0), setTimeSeries(listOf(s1, s2, s3), "gs"))
        assertEquals(listOf("2026-12-10" to 1.5, "2026-12-12" to 1.0), workSeries(listOf(s1, s2, s3)))
        assertEquals("0:42", mmss(42))
        assertEquals("1:05", mmss(65))
    }
}
