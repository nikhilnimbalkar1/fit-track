package app.fittrack

import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.DayLog
import app.fittrack.data.Food
import app.fittrack.data.Lift
import app.fittrack.data.PROGRAMS
import app.fittrack.data.Profile
import app.fittrack.data.Settings
import app.fittrack.data.SetupDraft
import app.fittrack.data.Store
import app.fittrack.data.Weigh
import app.fittrack.data.WorkoutPlan
import app.fittrack.data.WorkoutState
import app.fittrack.data.applySetup
import app.fittrack.data.hasData
import app.fittrack.data.letters
import app.fittrack.data.plansOf
import app.fittrack.data.prefill
import app.fittrack.data.readBackup
import app.fittrack.data.setupDraft
import app.fittrack.data.withKit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The guided setup: what's filled in already, and what the data is once it's finished. */
class SetupTest {
    private val today = "2026-12-29"
    private val filled = SetupDraft(step = 7, name = " Sam ", sex = "f", age = "29", height = "165", weight = "70.5", goal = "62", kit = "db", program = "beginner", days = listOf(1, 4))
    private val own = WorkoutState(plans = listOf(WorkoutPlan("A", "Garage day", listOf(Lift("mine", "Sandbag carry", 3, "10", 20.0)))))
    private val known = AppData(
        profile = Profile(name = "Sam", sex = "f", age = 29, heightCm = 165.0, startKg = 74.0, goalKg = 62.0),
        weights = listOf(Weigh("2026-11-01", 74.0), Weigh(today, 70.5)), workout = own, settings = Settings(waterGoal = 10, sounds = false), apiKey = "secret",
        days = mapOf(today to DayLog(food = listOf(Food(1, "Toast", 100)))),
    )

    @Test
    fun nothingIsGuessedForSomeoneNew() {
        val s = prefill(AppData())
        assertEquals(listOf("", "", "", "", ""), listOf(s.name, s.sex, s.height, s.weight, s.goal))
        assertTrue(s.readyMade)
        assertFalse(hasData(AppData()))
    }

    @Test
    fun whatsKnownIsFilledIn() {
        val s = prefill(known)
        assertEquals(listOf("Sam", "f", "29", "165", "70.5", "62"), listOf(s.name, s.sex, s.age, s.height, s.weight, s.goal))
        assertEquals("the workouts stay unless another plan is chosen", SetupDraft.KEEP, s.program)
        assertEquals(10, s.water)
        // Going through it without touching anything leaves everything as it was.
        assertEquals(known.copy(setupDone = true), applySetup(known, s.copy(step = 7), today))
    }

    @Test
    fun itGoesOnFromWhatWasKept() {
        assertEquals(filled, setupDraft(AppData(setup = filled)))
        assertEquals(prefill(known), setupDraft(known))
    }

    @Test
    fun thePlanFitsWhatThereIsToTrainWith() {
        val s = prefill(AppData())
        assertEquals("db", PROGRAMS.first { it.key == s.program }.kit)
        val bw = s.withKit("bw")
        assertEquals("bw", PROGRAMS.first { it.key == bw.program }.kit)
        assertEquals(PROGRAMS.first { it.key == bw.program }.days, bw.days)
        assertEquals("looking at another kind doesn't drop the own workouts", SetupDraft.KEEP, prefill(known).withKit("bw").program)
        val days = s.copy(days = listOf(2, 6))
        assertEquals("choosing the same again keeps the days", days, days.withKit("db"))
    }

    @Test
    fun finishingTheFirstTime() {
        val d = applySetup(AppData(setup = filled), filled, today)
        assertEquals("Sam", d.profile.name)
        assertEquals(listOf(165.0, 70.5, 62.0), listOf(d.profile.heightCm, d.profile.startKg, d.profile.goalKg))
        assertEquals(listOf(Weigh(today, 70.5)), d.weights)
        assertEquals(2, letters(d.workout).size)
        assertTrue(d.workout.scheduleOn)
        assertEquals(setOf(1, 4), d.workout.schedule.keys)
        assertTrue(d.setupDone)
        assertNull(d.setup)
        assertFalse("every day, one after the other", applySetup(AppData(), filled.copy(everyDay = true), today).workout.scheduleOn)
        assertTrue("built by hand: none yet", plansOf(applySetup(AppData(), filled.copy(program = SetupDraft.EMPTY), today).workout).isEmpty())
    }

    @Test
    fun aTypedWeightIsTodaysAlsoOverAnEarlierOne() {
        val d = applySetup(known, prefill(known).copy(weight = "69.8"), today)
        assertEquals(listOf(Weigh("2026-11-01", 74.0), Weigh(today, 69.8)), d.weights)
        assertEquals("the way to the goal still counts from the first weight", 74.0, d.profile.startKg, 0.0)
        val tomorrow = Day.add(today, 1)
        assertEquals("the one that was filled in already isn't logged for another day", known.weights, applySetup(known, prefill(known), tomorrow).weights)
    }

    @Test
    fun numbersThatCantBeRightChangeNothing() {
        val d = applySetup(known, prefill(known).copy(height = "1650", goal = "6", age = "290"), today)
        assertEquals(165.0, d.profile.heightCm, 0.0)
        assertEquals(62.0, d.profile.goalKg, 0.0)
        assertNull("no age is allowed", d.profile.age)
    }

    @Test
    fun aBackupHoldsNoKeyAlsoNotFromAHalfFilledSetup() {
        val text = Store.export(known.copy(setup = filled.copy(key = "half-typed")))
        assertFalse("secret" in text || "half-typed" in text)
        val back = readBackup(text)!!.data
        assertEquals(known.copy(apiKey = ""), back)
    }
}
