package app.fittrack

import app.fittrack.data.AppData
import app.fittrack.data.Change
import app.fittrack.data.Food
import app.fittrack.data.Session
import app.fittrack.data.SetLog
import app.fittrack.data.Weigh
import app.fittrack.data.WorkoutState
import app.fittrack.data.addCustom
import app.fittrack.data.addPlan
import app.fittrack.data.addWater
import app.fittrack.data.applyProgram
import app.fittrack.data.blocks
import app.fittrack.data.dayLog
import app.fittrack.data.editSession
import app.fittrack.data.finishWorkout
import app.fittrack.data.liftLogs
import app.fittrack.data.liftsOf
import app.fittrack.data.linkNext
import app.fittrack.data.moveLift
import app.fittrack.data.planOf
import app.fittrack.data.progressOf
import app.fittrack.data.removeCustom
import app.fittrack.data.removeSetToday
import app.fittrack.data.renamePlan
import app.fittrack.data.setDay
import app.fittrack.data.setKg
import app.fittrack.data.setsDone
import app.fittrack.data.skip
import app.fittrack.data.tick
import app.fittrack.data.tickSet
import app.fittrack.data.toggleSkip
import app.fittrack.data.undone
import app.fittrack.data.withDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Undo takes back one change and keeps everything done since. */
class UndoTest {
    private val day = "2026-12-29"
    private val now = 1_798_500_000_000L
    private fun food(id: Long, name: String, kcal: Int = 100) = Food(id, name, kcal, meal = "lunch", t = id)
    private fun AppData.eat(f: Food) = withDay(day) { it.copy(food = it.food + f) }
    private fun AppData.work(f: (WorkoutState) -> WorkoutState) = copy(workout = f(workout))
    private fun lifts(d: AppData) = planOf(d.workout, "A")!!.lifts.map { it.id }

    /** What's left after [change] is made, then [since], and the change is taken back. */
    private fun back(d: AppData, change: (AppData) -> AppData, since: (AppData) -> AppData): AppData {
        val after = change(d)
        return undone(Change(d, after), since(after))
    }

    @Test
    fun waterAddedSinceStays() {
        val d = AppData().eat(food(1, "Poha"))
        val x = back(d, { it.eat(food(2, "Banana")) }, { addWater(it, day, 2) })
        assertEquals(listOf("Poha"), dayLog(x, day).food.map { it.name })
        assertEquals(2, dayLog(x, day).water)
    }

    @Test
    fun aDaysOnlyFoodComesBackNextToNewWater() {
        val d = AppData().eat(food(1, "Poha"))
        val x = back(d, { it.withDay(day) { l -> l.copy(food = emptyList()) } }, { addWater(it, day, 1) })
        assertEquals(listOf("Poha"), dayLog(x, day).food.map { it.name })
        assertEquals(1, dayLog(x, day).water)
    }

    @Test
    fun firstFoodOfADayGoesButItsWaterStays() {
        val x = back(AppData(), { it.eat(food(1, "Poha")) }, { addWater(it, day, 1) })
        assertTrue(dayLog(x, day).food.isEmpty())
        assertEquals(1, dayLog(x, day).water)
    }

    @Test
    fun glassesAreCountedNotReplaced() {
        val d = addWater(AppData(), day, 2)
        assertEquals(4, dayLog(back(d, { addWater(it, day, 1) }, { addWater(it, day, 2) }), day).water)
        assertEquals("never below none", 0, dayLog(back(d, { addWater(it, day, 1) }, { addWater(it, day, -3) }), day).water)
    }

    @Test
    fun aDeletedFoodReturnsToItsPlace() {
        val d = AppData().eat(food(1, "Poha")).eat(food(2, "Tea")).eat(food(3, "Rice"))
        val x = back(d, { it.withDay(day) { l -> l.copy(food = l.food.filter { f -> f.id != 2L }) } }, { it.eat(food(4, "Curd")) })
        assertEquals(listOf("Poha", "Tea", "Rice", "Curd"), dayLog(x, day).food.map { it.name })
    }

    @Test
    fun anEditedFoodGoesBackAndLaterFoodStays() {
        val d = AppData().eat(food(1, "Poha", 300))
        val x = back(d, { it.withDay(day) { l -> l.copy(food = l.food.map { f -> f.copy(kcal = 450, name = "Big poha") }) } }, { it.eat(food(2, "Tea")) })
        assertEquals(listOf("Poha" to 300, "Tea" to 100), dayLog(x, day).food.map { it.name to it.kcal })
    }

    @Test
    fun whatWasChangedAgainSinceStays() {
        val d = AppData().work { setKg(it, "bp", 10.0) }
        val x = back(d, { it.work { w -> setKg(w, "bp", 12.0) } }, { it.work { w -> setKg(w, "bp", 14.0) } })
        assertEquals(14.0, x.workout.kg.getValue("bp"), 1e-9)
    }

    @Test
    fun aRemovedExerciseReturnsToItsPlaceWithItsSets() {
        val d = AppData().work { renamePlan(tick(it, "A", day, now = now), "A", "Push") }
        val id = lifts(d)[2]
        val x = back(d, { it.work { w -> removeCustom(w, "A", id) } }, { it.work { w -> addCustom(w, "A", "Dips", 3, "10", 0.0) } })
        assertEquals(lifts(d), lifts(x).dropLast(1))
        assertEquals("Dips", planOf(x.workout, "A")!!.lifts.last().name)
        assertEquals(d.workout.progress, x.workout.progress)
    }

    @Test
    fun aMovedExerciseMovesBackPastANewOne() {
        val d = AppData().work { renamePlan(it, "A", "Push") }
        val x = back(d, { it.work { w -> moveLift(w, "A", lifts(d)[0], 1) } }, { it.work { w -> addCustom(w, "A", "Dips", 3, "10", 0.0) } })
        assertEquals(lifts(d), lifts(x).dropLast(1))
    }

    @Test
    fun aFinishedWorkoutOpensAgainAndLaterFoodStays() {
        var d = AppData()
        repeat(9) { i -> d = d.work { tick(it, "A", day, now = now + i * 60_000L) } }
        val x = back(d, { finishWorkout(it, "A", day, now + 600_000) }, { addWater(it.eat(food(1, "Curd")), day, 1) })
        assertEquals(d.workout, x.workout)
        assertTrue(dayLog(x, day).act.isEmpty())
        assertEquals(1, dayLog(x, day).food.size)
        assertEquals(1, dayLog(x, day).water)
    }

    @Test
    fun aNewPlanGoesBackToTheOldOne() {
        val d = AppData().work { addPlan(setDay(it, 2, "B"), "Arms").first }
        assertEquals(d, back(d, { it.work { w -> applyProgram(w, "ppl", listOf(1, 3, 5)) } }, { it }))
        val x = back(d, { it.work { w -> applyProgram(w, "ppl", listOf(1, 3, 5)) } }, { it.copy(weights = listOf(Weigh(day, 80.0))) })
        assertEquals(d.workout, x.workout)
        assertEquals(1, x.weights.size)
    }

    /** Two changes to different parts of the data: taking back the first leaves exactly the second. */
    @Test
    fun anyChangeCanBeTakenBackAfterAnyOther() {
        var start = AppData(weights = listOf(Weigh("2026-12-20", 81.0), Weigh("2026-12-27", 80.0))).eat(food(1, "Poha")).eat(food(2, "Tea"))
        start = start.work { w -> addPlan(applyProgram(w, "ul", listOf(1, 2, 4, 5)), "Arms").first.copy(sessions = listOf(Session("2026-12-27", "A", 40, 12, 0, 5, name = "Upper"))) }
        val a = planOf(start.workout, "A")!!.lifts
        val b = planOf(start.workout, "B")!!.lifts
        val changes: List<Pair<String, (AppData) -> AppData>> = listOf(
            "eat" to { d -> d.eat(food(9, "Rice")) },
            "delete food" to { d -> d.withDay(day) { l -> l.copy(food = l.food.filter { it.id != 1L }) } },
            "water" to { d -> addWater(d, day, 1) },
            "yesterday's water" to { d -> addWater(d, "2026-12-28", 3) },
            "weigh in" to { d -> d.copy(weights = d.weights + Weigh(day, 79.5)) },
            "delete weigh-in" to { d -> d.copy(weights = d.weights.filter { it.day != "2026-12-20" }) },
            "remove from A" to { d -> d.work { removeCustom(it, "A", a[1].id) } },
            "add to B" to { d -> d.work { w -> w.copy(plans = w.plans!!.map { if (it.id == "B") it.copy(lifts = it.lifts + b[0].copy(id = "x")) else it }) } },
            "rename C" to { d -> d.work { renamePlan(it, "C", "Upper body") } },
            "day off" to { d -> d.work { setDay(it, 4, null) } },
            "heavier" to { d -> d.work { setKg(it, a[0].id, 20.0) } },
            "goal" to { d -> d.copy(profile = d.profile.copy(goalKg = 70.0)) },
            "glass" to { d -> d.copy(settings = d.settings.copy(waterGoal = 10)) },
            "favourite" to { d -> d.copy(settings = d.settings.copy(gateApps = d.settings.gateApps + "app.one")) },
        )
        for ((n1, c1) in changes) for ((n2, c2) in changes) if (n1 != n2) assertEquals("$n1, then $n2", c2(start), undone(Change(start, c1(start)), c2(c1(start))))
    }

    @Test
    fun theFirstChangeToTheBuiltInPlanGoesAloneToo() {
        val d = AppData()
        val x = back(d, { it.work { w -> removeCustom(w, "A", lifts(d)[1]) } }, { it.work { w -> addCustom(w, "A", "Dips", 3, "10", 0.0) } })
        assertEquals(lifts(d), lifts(x).dropLast(1))
        assertEquals("Dips", planOf(x.workout, "A")!!.lifts.last().name)
    }

    @Test
    fun aSetTakenOutTodayReturnsAfterAnotherWasDone() {
        val d = AppData().work { w -> (1..2).fold(w) { x, k -> tickSet(x, "A", "gs", k, day, SetLog(10, 10.0), now) } }
        val x = back(d, { it.work { w -> removeSetToday(w, "A", "gs", 4, day) } }, { it.work { w -> tickSet(w, "A", "gs", 3, day, SetLog(9, 10.0), now + 1) } })
        val l = liftsOf(x.workout, "A", day).first { it.id == "gs" }
        assertEquals("3 of 4 sets", 3 to 4, setsDone(progressOf(x.workout, "A"), l) to l.sets)
        assertEquals(listOf(10, 10, 9), liftLogs(x.workout, "A", day).single().sets.map { it.reps })
    }

    @Test
    fun setsOfAnExerciseThatGoesAreStillInTheWorkout() {
        val d = AppData().work { tickSet(it, "A", "gs", 1, day, SetLog(10, 10.0), now) }
        lateinit var id: String
        val x = back(d, { it.work { w -> addCustom(w, "A", "Dips", 3, "10", 0.0) }.also { y -> id = lifts(y).last() } }, { it.work { w -> tickSet(w, "A", id, 1, day, SetLog(12, 0.0), now + 1) } })
        assertEquals(lifts(d), lifts(x))
        val s = finishWorkout(x, "A", day, now + 60_000).workout.sessions.single()
        assertEquals(listOf("Goblet squat" to 1, "Dips" to 1), s.lifts.map { it.name to it.sets.size })
        assertEquals(2, s.sets)
    }

    @Test
    fun nothingReturnsToAWorkoutFinishedSince() {
        val d = AppData().work { tickSet(it, "A", "gs", 1, day, SetLog(10, 10.0), now) }
        val x = back(d, { it.work { w -> removeCustom(w, "A", "gs") } }, { finishWorkout(it.work { w -> tickSet(w, "A", "bp", 1, day, SetLog(8, 10.0), now + 1) }, "A", day, now + 60_000) })
        assertTrue("the exercise is back", "gs" in lifts(x))
        assertTrue("but no set of it is ticked for next time", x.workout.progress.isEmpty())
    }

    @Test
    fun noSupersetOfOneIsLeft() {
        val d = AppData().work { renamePlan(it, "A", "Push") }
        val (a, b) = lifts(d)
        val x = back(d, { it.work { w -> removeCustom(linkNext(w, "A", a), "A", b) } }, { it.work { w -> renamePlan(w, "A", "Pull") } })
        assertEquals(planOf(d.workout, "A")!!.lifts, planOf(x.workout, "A")!!.lifts)
        val y = back(d.work { linkNext(it, "A", a) }, { it.work { w -> removeCustom(w, "A", b) } }, { it.work { w -> removeCustom(w, "A", a) } })
        assertTrue(blocks(planOf(y.workout, "A")!!.lifts).all { it.size > 1 || it.single().group == null })
    }

    @Test
    fun aFinishedWorkoutsNumbersFitItsSets() {
        var d = AppData()
        repeat(16) { i -> d = d.work { tick(it, "A", day, now = now + i * 60_000L) } }
        d = finishWorkout(d, "A", day, now + 1_000_000)
        val s = d.workout.sessions.single()
        fun without(d: AppData, id: String) = editSession(d, s.t) { it.copy(lifts = it.lifts.map { l -> if (l.id == id) l.copy(sets = l.sets.drop(1)) else l }) }
        val (a, b) = s.lifts.map { it.id }
        val x = back(d, { without(it, a) }, { without(it, b) })
        assertEquals(without(d, b), x)
    }

    @Test
    fun skippingAndUnskippingInOneWorkout() {
        val d = AppData().work { tick(it, "A", day, now = now) }
        val x = back(d, { it.work { w -> toggleSkip(w, "A", "row", day) } }, { it.work { w -> toggleSkip(w, "A", "sp", day) } })
        assertEquals(setOf("sp"), x.workout.progress.getValue("A").skipped)
        val y = back(d, { it.work { w -> skip(w, "A", day) } }, { it })
        assertEquals(d, y)
    }
}
