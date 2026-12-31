package app.fittrack

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.Lift
import app.fittrack.data.Progress
import app.fittrack.data.SetLog
import app.fittrack.data.WorkoutPlan
import app.fittrack.data.WorkoutState
import app.fittrack.data.applyProgram
import app.fittrack.data.dayLog
import app.fittrack.data.finishWorkout
import app.fittrack.data.letterOn
import app.fittrack.data.liftsOf
import app.fittrack.data.logOf
import app.fittrack.data.nextUp
import app.fittrack.data.Next
import app.fittrack.data.planOf
import app.fittrack.data.plansOf
import app.fittrack.data.progressOf
import app.fittrack.data.tick
import app.fittrack.data.weekday
import app.fittrack.ui.PlanScreen
import app.fittrack.ui.Taps
import app.fittrack.ui.WorkoutScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Today's workout, the finished ones and the plan, on a phone of the usual size. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w384dp-h780dp-xxhdpi")
class WorkoutFlowsTest : Flows() {
    private val quiet = sam.settings.copy(timeSets = false)

    /** "Push day": bench 2 × 8–10 at 20 kg, then a row 2 × 10 at 12 kg. No warm-up or finisher. */
    private fun pushDay() = WorkoutState(programOn = false, plans = listOf(WorkoutPlan("A", "Push day", listOf(
        Lift("bp", "Bench press", 2, "8–10", 20.0, rest = 90, ex = "Dumbbell_Bench_Press"),
        Lift("row", "One-arm row", 2, "10", 12.0, rest = 60),
    ), warmup = false)))

    /** What a tap on it does, for a screen reader. */
    private fun does(label: String) = SemanticsMatcher("does '$label'") { it.config.getOrElseNullable(SemanticsActions.OnClick) { null }?.label == label }

    private fun typeNumber(what: String, text: String) {
        reach(rule.onAllNodes(does("Type the $what")).onFirst()).performClick(); frames()
        rule.onNode(hasContentDescription(what) and hasSetTextAction()).performTextReplacement(text)
        settle()
        rule.onNodeWithText("OK").performClick(); frames()
    }

    @Test
    fun theNextStepOfAWholeWorkoutIsAlwaysOnTheScreen() {
        // The built-in workout A: a warm-up, eight exercises with a superset and a core block, and a finisher.
        seed(sam.copy(workout = WorkoutState(), settings = quiet))
        show { WorkoutScreen(it, SnackbarHostState()) }
        var sets = 0
        repeat(60) {
            val w = saved().workout
            val p = progressOf(w, "A")
            val n = nextUp(w, "A", today)
            val button = when {
                n == Next.Done -> return@repeat
                p.hold != null -> "Start " + when (n) { is Next.WarmUp -> n.warm.name; is Next.Lifting -> n.lift.name; else -> "finisher" }
                n is Next.WarmUp -> "Done"
                n is Next.Fin -> "Start 8:00 timer"
                n is Next.Lifting && "s" in n.lift.reps.split(" ") -> "Start ${n.lift.reps.substringBefore("–")} s"
                else -> "Log set"
            }
            // The page goes back to its top after every step, and a tap while it moves only stops it.
            frames()
            inView(button)
            when (button) {
                // A countdown would have to run out here.
                "Start 8:00 timer" -> tap("Mark done")
                "Start 20 s" -> tap("Log without timing")
                else -> { rule.onNodeWithText(button).performClick(); settle() }
            }
            if (n is Next.Lifting && p.hold == null) sets++
            waitFor("step after $button") { progressOf(it.workout, "A") != p }
            if (saved().workout.restEnd != null) { seed(saved().let { d -> d.copy(workout = d.workout.copy(restEnd = null)) }); settle() }
        }
        assertEquals("every set was there to log", liftsOf(saved().workout, "A", today).sumOf { it.sets }, sets)
        inView("Finish workout")
        rule.onNodeWithText("Finish workout").performClick(); frames()
        assertTrue("nothing left over", !seen("left", substring = true))
        rule.onNodeWithText("Finish").performClick(); frames()
        waitFor("the finished workout") { it.workout.sessions.size == 1 }
    }

    @Test
    fun finishingEarlySaysWhatsLeftAndCountsOnlyTheTimeItTook() {
        seed(sam.copy(workout = pushDay(), settings = quiet))
        show { WorkoutScreen(it, SnackbarHostState()) }
        tap("Log set")
        waitFor("a set") { progressOf(it.workout, "A").sets["bp"] == 1 }
        tap("Finish workout"); frames()
        assertTrue(seen("3 sets left"))
        rule.onNodeWithText("Not yet").performClick(); frames()
        assertEquals(0, saved().workout.sessions.size)
        tap("Finish workout"); frames()
        rule.onNodeWithText("Finish").performClick(); frames()
        waitFor("the finished workout") { it.workout.sessions.size == 1 }
        val s = saved().workout.sessions.single()
        assertEquals("one set is a minute, not ten", 1, s.minutes)
        assertTrue("${dayLog(saved(), today).act.single().kcal} kcal", dayLog(saved(), today).act.single().kcal in 1..10)
        assertTrue(seen("Push day done"))
    }

    @Test
    @Config(qualifiers = NARROW)
    fun aWeightIsTypedAndOneThatCantBeRightIsRefused() {
        seed(sam.copy(workout = pushDay(), settings = quiet))
        show { WorkoutScreen(it, SnackbarHostState()) }
        typeNumber("kg", "37.5")
        assertTrue(seen("37.5"))
        // Too much: the box stays and says what works.
        typeNumber("kg", "9999")
        assertTrue(seen("0 to 999 kg"))
        rule.onNodeWithText("Cancel").performClick(); frames()
        typeNumber("reps", "12")
        rule.onNodeWithText("Log set").performClick(); settle()
        waitFor("the set") { progressOf(it.workout, "A").sets["bp"] == 1 }
        assertEquals(37.5, logOf(progressOf(saved().workout, "A"), "bp", 1)!!.kg, 1e-9)
        assertEquals(12, logOf(progressOf(saved().workout, "A"), "bp", 1)!!.reps)
    }

    @Test
    fun holdingPlusGoesOnAndLettingGoAddsNothing() {
        seed(sam.copy(workout = pushDay(), settings = quiet))
        show { WorkoutScreen(it, SnackbarHostState()) }
        fun kg() = rule.onAllNodes(does("Type the kg")).fetchSemanticsNodes().single().config.toString()
            .let { Regex("Text : '?\\[?(\\d+(\\.\\d+)?)").find(it)!!.groupValues[1].toDouble() }
        val plus = reach(rule.onNodeWithContentDescription("More kg"))
        plus.performTouchInput { down(center) }
        repeat(100) { rule.mainClock.advanceTimeByFrame() }
        // Let go right after a step, so that no other is due while the finger lifts.
        val was = kg()
        var frames = 0
        while (kg() == was && frames++ < 20) rule.mainClock.advanceTimeByFrame()
        val held = kg()
        plus.performTouchInput { up() }
        settle()
        assertTrue("held for a second and a half: $held kg", held >= 25)
        assertEquals(held, kg(), 1e-9)
        // A tap is one step.
        plus.performClick(); settle()
        assertTrue(seen(app.fittrack.data.kg1(held + 1)))
    }

    @Test
    fun aQuickDoubleTapLogsOneSet() {
        Taps.GAP_MS = 600L
        seed(sam.copy(workout = pushDay(), settings = quiet))
        show { WorkoutScreen(it, SnackbarHostState()) }
        val log = rule.onNodeWithText("Log set")
        log.performClick()
        log.performClick()
        settle()
        waitFor("the set") { progressOf(it.workout, "A").sets["bp"] == 1 }
        settle()
        assertEquals(1, progressOf(saved().workout, "A").sets["bp"])
    }

    @Test
    fun anExerciseTakenOutTodayStaysInThePlanAndCanComeBack() {
        open(sam.copy(workout = pushDay(), settings = quiet))
        tap("Workout"); frames()
        fun remove() {
            bringUp(hasText("One-arm row"))
            reach(rule.onAllNodesWithText("One-arm row").onLast()).performClick(); frames()
            tap("Remove from today"); frames()
            waitFor("the row gone") { liftsOf(it.workout, "A", today).size == 1 }
        }
        remove()
        rule.onNodeWithText("Undo").performClick(); frames()
        waitFor("the row back") { liftsOf(it.workout, "A", today).map { l -> l.id } == listOf("bp", "row") }
        remove()
        tap("Log set")
        waitFor("a set") { progressOf(it.workout, "A").sets["bp"] == 1 }
        tap("Finish workout"); frames()
        assertTrue(seen("Save to Push day?"))
        assertTrue(seen("Removed"))
        rule.onNodeWithText("Only today").performClick(); frames()
        waitFor("the finished workout") { it.workout.sessions.size == 1 }
        assertEquals("the plan is as it was", listOf("bp", "row"), planOf(saved().workout, "A")!!.lifts.map { it.id })
    }

    @Test
    fun anExerciseSwappedTodayComesBackNextTime() {
        // The built-in plan, on the goblet squat.
        open(sam.copy(workout = WorkoutState(plans = plansOf(WorkoutState()).map { it.copy(warmup = false, finisher = null) }), settings = quiet))
        tap("Workout"); frames()
        bringUp(hasText("One-arm row"))
        reach(rule.onAllNodesWithText("One-arm row").onLast()).performClick(); frames()
        tap("Swap for another exercise"); frames()
        rule.onNode(hasSetTextAction()).performTextReplacement("hammer curls"); settle()
        rule.onAllNodesWithText("Hammer Curls").onFirst().performClick(); frames()
        rule.onNodeWithText("Use instead of One-arm row").performClick(); frames()
        waitFor("the swap") { d -> liftsOf(d.workout, "A", today).any { it.name == "Hammer Curls" } }
        tap("Log set"); settle()
        waitFor("a set") { progressOf(it.workout, "A").sets.values.sum() == 1 }
        tap("Finish workout"); frames()
        assertTrue(seen("Swapped in"))
        rule.onNodeWithText("Only today").performClick(); frames()
        waitFor("the finished workout") { it.workout.sessions.size == 1 }
        assertTrue("the plan's own is back", planOf(saved().workout, "A")!!.lifts.any { it.name == "One-arm row" })
        assertTrue(planOf(saved().workout, "A")!!.lifts.none { it.name == "Hammer Curls" })
    }

    /** Push day finished today, both exercises done. */
    private fun finished(): AppData {
        var d = sam.copy(workout = pushDay(), settings = quiet)
        val from = ago(40)
        val set = (System.currentTimeMillis() - from) / 5
        repeat(4) { i -> d = d.copy(workout = tick(d.workout, "A", today, SetLog(10, 20.0), from + i * set)) }
        return finishWorkout(d, "A", today, from + 4 * set)
    }

    @Test
    @Config(qualifiers = NARROW)
    fun aFinishedWorkoutIsPutRightAndDeletingItCanBeUndone() {
        open(finished())
        val before = saved().workout.sessions.single()
        tap("Workout"); frames()
        tap("Edit"); frames()
        typeNumber("minutes", "50")
        waitFor("50 minutes") { it.workout.sessions.single().minutes == 50 }
        val act = dayLog(saved(), today).act.single()
        assertEquals("the calories follow", 50, act.min)
        assertTrue(act.kcal > dayLog(finished(), today).act.single().kcal)

        // The first set was 22.5 kg, and the last one wasn't done.
        bringUp(hasText("One-arm row"))
        reach(rule.onAllNodes(does("Change this set")).onFirst()).performClick(); frames()
        typeNumber("kg", "22.5")
        rule.onNodeWithText("Save").performClick(); frames()
        waitFor("22.5 kg") { it.workout.sessions.single().lifts[0].sets[0].kg == 22.5 }
        press("Remove set 2 of One-arm row"); frames()
        waitFor("three sets") { it.workout.sessions.single().sets == 3 }
        assertEquals(22.5, dayLog(saved(), today).act.single().ex.first().kg!!, 1e-9)
        messageGone()

        tap("Delete workout"); frames()
        waitFor("gone") { it.workout.sessions.isEmpty() }
        assertTrue("its calories too", dayLog(saved(), today).act.isEmpty())
        rule.onNodeWithText("Undo").performClick(); frames()
        waitFor("back") { it.workout.sessions.size == 1 }
        assertEquals(before.t, saved().workout.sessions.single().t)
        assertEquals(50, dayLog(saved(), today).act.single().min)
    }

    @Test
    fun aPlankIsCountedInSeconds() {
        val plan = WorkoutPlan("A", "Core", listOf(Lift("mine", "Side plank", 1, "30 s"), Lift("mine2", "Dips", 1, "10")), warmup = false)
        var d = sam.copy(workout = WorkoutState(programOn = false, plans = listOf(plan)), settings = quiet)
        val from = ago(20)
        d = d.copy(workout = tick(d.workout, "A", today, SetLog(30, 0.0, 30), from))
        d = d.copy(workout = tick(d.workout, "A", today, SetLog(12, 0.0), from + 60_000))
        open(finishWorkout(d, "A", today, from + 120_000))
        tap("Workout"); frames()
        tap("Edit"); frames()
        bringUp(hasText("Side plank"))
        assertTrue(seen("30 s") && seen("12 reps"))
        reach(rule.onAllNodes(does("Change this set")).onFirst()).performClick(); frames()
        press("More seconds")
        rule.onNodeWithText("Save").performClick(); frames()
        waitFor("35 seconds, and that long") { it.workout.sessions.single().lifts[0].sets == listOf(SetLog(35, 0.0, 35)) }
        assertTrue(seen("35 s"))
    }

    @Test
    fun todaysFinishedWorkoutCanGoOn() {
        open(finished())
        tap("Workout"); frames()
        tap("Edit"); frames()
        tap("Go on with it"); frames()
        waitFor("open again") { it.workout.sessions.isEmpty() && progressOf(it.workout, "A").sets.values.sum() == 4 }
        assertTrue(dayLog(saved(), today).act.isEmpty())
        inView("Finish workout")
    }

    @Test
    fun allFinishedWorkoutsAreListedWithTheirMonths() {
        var d = sam.copy(workout = pushDay(), settings = quiet)
        for (day in listOf("2025-11-05", "2025-12-03", "2025-12-05", "2025-12-08", "2025-12-10")) {
            d = finishWorkout(d.copy(workout = tick(d.workout.copy(due = null), "A", day, now = at(day, 18))), "A", day, at(day, 19))
        }
        open(d)
        tap("Workout"); frames()
        bringUp(hasText("All"))
        tap("All"); frames()
        assertTrue(seen("Finished workouts"))
        assertTrue(seen("Dec 2025") && seen("Nov 2025"))
        // The tab behind the page shows only the last three.
        for (day in listOf("Wed 10 Dec", "Mon 8 Dec", "Fri 5 Dec", "Wed 3 Dec", "Wed 5 Nov")) assertTrue(day, seen(day))
    }

    @Test
    fun aWorkoutLeftOpenYesterdayIsSavedToYesterdayAndToldAbout() {
        val yesterday = Day.add(today, -1)
        val at = at(yesterday, 17)
        var w = pushDay()
        repeat(2) { i -> w = tick(w, "A", yesterday, SetLog(10, 20.0), at + i * 6 * 60_000L) }
        // It's from yesterday evening, and by now over for more than six hours.
        val late = System.currentTimeMillis() - (at + 360_000L) >= app.fittrack.data.LEFT_MS
        open(sam.copy(workout = w, settings = quiet))
        if (!late) return
        waitFor("yesterday's workout") { it.workout.sessions.size == 1 }
        val s = saved().workout.sessions.single()
        assertEquals(yesterday, s.day)
        assertTrue("${s.minutes} min", s.minutes in 2..10)
        assertTrue(seen("Push day saved to Yesterday"))
        assertTrue("today starts with nothing ticked", progressOf(saved().workout, "A") == Progress())
        rule.onNodeWithText("Go on with it").performClick(); frames()
        waitFor("open again") { it.workout.sessions.isEmpty() && progressOf(it.workout, "A").sets["bp"] == 2 }
    }

    @Test
    fun workoutsTakeTurnsOverTheTrainingDays() {
        val w = applyProgram(WorkoutState(), "ab", listOf(1, 3, 5))
        seed(sam.copy(workout = w))
        show { PlanScreen(it, SnackbarHostState(), null) }
        assertTrue("two workouts on three days take turns", saved().workout.turns)
        // Two weeks have each of the two workouts three times.
        val days = (0..13L).map { Day.add(today, it) }.mapNotNull { letterOn(saved().workout, it, today) }
        assertEquals(6, days.size)
        assertEquals(3, days.count { it == "A" })
        // A day's own workout can't be chosen then, but whether to train on it can.
        val rest = (1..7).first { it !in w.schedule }
        val name = java.time.DayOfWeek.of(rest).getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH)
        rule.onAllNodesWithContentDescription("$name, rest").onFirst().performClick(); frames()
        waitFor("training on $name") { rest in it.workout.schedule }
        rule.onNodeWithText("Workouts take turns").performClick(); frames()
        waitFor("no turns") { !it.workout.turns }
        assertTrue("every training day has a workout of its own", saved().workout.schedule.values.all { it in listOf("A", "B") })
        assertTrue(weekday(today) in 1..7)
    }

    @Test
    fun aWorkoutChosenInThePlanIsTodays() {
        open(sam.copy(workout = applyProgram(WorkoutState(), "ppl", listOf(1, 2, 3, 4, 5, 6, 7)), settings = quiet))
        rule.onAllNodesWithContentDescription("Open menu").onFirst().performClick(); frames()
        rule.onNodeWithText("Plan").performClick(); frames()
        tap("Legs"); frames()
        rule.onNodeWithText("Do this workout today").performClick(); frames()
        waitFor("legs today") { letterOn(it.workout, today, today) == "C" }
        assertTrue("on the Workout tab", seen("Legs"))
        assertNull(saved().workout.savedAlone)
    }
}
