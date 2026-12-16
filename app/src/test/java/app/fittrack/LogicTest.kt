package app.fittrack

import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.Next
import app.fittrack.data.Profile
import app.fittrack.data.WARM
import app.fittrack.data.finishWorkout
import app.fittrack.data.letterOn
import app.fittrack.data.liftsOf
import app.fittrack.data.nextUp
import app.fittrack.data.plan
import app.fittrack.data.quickParse
import app.fittrack.data.skip
import app.fittrack.data.tick
import app.fittrack.data.addCustom
import app.fittrack.data.todayLetter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import app.fittrack.data.BASE
import org.junit.Test

class LogicTest {
    private val today = "2026-12-15"

    @Test
    fun targetMatchesThePage() {
        // The page gave 2,070 kcal and 145 g protein for a man at 93 kg, 180.3 cm, light activity, 0.5 kg a week.
        val pl = plan(AppData(profile = Profile(sex = "m", age = 31)))
        assertEquals(2070, pl.kcal)
        assertEquals(145, pl.prot)
    }

    @Test
    fun rotationAndFinish() {
        var d = AppData()
        assertEquals("A", todayLetter(d.workout, today))
        assertEquals("B", letterOn(d.workout, Day.add(today, 1), today))
        assertEquals("A", letterOn(d.workout, Day.add(today, 2), today))
        // warm-up first, then the first lift
        repeat(WARM.size) { d = d.copy(workout = tick(d.workout, "A", today)) }
        val n = nextUp(d.workout, "A")
        assertTrue(n is Next.Lifting && n.lift.id == "gs" && n.setNo == 1)
        d = d.copy(workout = tick(d.workout, "A", today))
        assertEquals(2, (nextUp(d.workout, "A") as Next.Lifting).setNo)
        d = finishWorkout(d, "A", today)
        assertNull(todayLetter(d.workout, today))
        assertEquals("B", letterOn(d.workout, Day.add(today, 1), today))
        assertEquals(1, d.days.getValue(today).act.size)
        assertEquals("Workout A", d.days.getValue(today).act.first().name)
        // a missed day: tomorrow's B is still waiting the day after
        assertEquals("B", todayLetter(d.workout, Day.add(today, 2)))
    }

    @Test
    fun supersetAlternates() {
        var d = AppData()
        val w0 = d.workout
        var w = w0
        repeat(WARM.size) { w = tick(w, "A", today) }
        // skip the 4 straight lifts
        repeat(4) { w = skip(w, "A", today) }
        val first = nextUp(w, "A") as Next.Lifting
        assertEquals("cu", first.lift.id)
        assertEquals("te", first.partner?.id)
        w = tick(w, "A", today)
        assertEquals("te", (nextUp(w, "A") as Next.Lifting).lift.id)
        w = tick(w, "A", today)
        assertEquals("cu", (nextUp(w, "A") as Next.Lifting).lift.id)
        d = d.copy(workout = w)
        assertEquals(BASE.getValue("A").size, liftsOf(d.workout, "A").size)
    }

    @Test
    fun customWorkoutJoinsTheRotation() {
        val w = addCustom(AppData().workout, "C", "Dumbbell fly", 3, "12", 6.0)
        assertEquals("C", letterOn(w, Day.add(today, 2), today))
        assertEquals("A", letterOn(w, Day.add(today, 3), today))
    }

    @Test
    fun quickParseNumbers() {
        assertEquals("Banana" to 105, quickParse("Banana 105 kcal"))
        assertEquals("Quick add" to 250, quickParse("250"))
        assertNull(quickParse("2 rotis with dal"))
    }
}
