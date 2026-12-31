package app.fittrack

import app.fittrack.data.Activity
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.DayLog
import app.fittrack.data.Food
import app.fittrack.data.GAIN_MAX
import app.fittrack.data.GoalWay
import app.fittrack.data.Profile
import app.fittrack.data.Session
import app.fittrack.data.Weigh
import app.fittrack.data.WorkoutState
import app.fittrack.data.changeSoFar
import app.fittrack.data.goalLeft
import app.fittrack.data.goalShare
import app.fittrack.data.goalWay
import app.fittrack.data.onTarget
import app.fittrack.data.pace
import app.fittrack.data.plan
import app.fittrack.data.weekReport
import app.fittrack.ui.nextWeekTips
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Losing, holding and gaining weight: the daily target, how far it is to the goal, and what the report says about it. */
class GoalsTest {
    // 28 December 2026 is a Monday.
    private val mon = "2026-12-28"

    @Test
    fun whatChangedHasTheRightWord() {
        fun so(start: Double, goal: Double, now: Double) = changeSoFar(AppData(profile = Profile(startKg = start, goalKg = goal), weights = listOf(Weigh(mon, now))))
        assertEquals("Lost" to 2.0, so(82.0, 75.0, 80.0))
        assertEquals("Gained" to 1.5, so(60.0, 70.0, 61.5))
        assertEquals("the wrong way", "Gained" to 1.0, so(82.0, 75.0, 83.0))
        assertEquals("the wrong way", "Lost" to 1.0, so(60.0, 70.0, 59.0))
        assertEquals("nothing yet", "Gained" to 0.0, so(60.0, 70.0, 60.0))
        assertEquals("nothing yet", "Lost" to 0.0, so(82.0, 75.0, 82.04))
    }

    private fun person(start: Double, goal: Double, vararg kg: Double, rate: Double = 0.5) = AppData(
        profile = Profile(sex = "m", age = 30, heightCm = 178.0, startKg = start, goalKg = goal, rate = rate),
        weights = kg.mapIndexed { i, x -> Weigh(Day.add(mon, i - kg.size + 1L), x) },
    )

    @Test
    fun theTargetGoesTheWayOfTheGoal() {
        val lose = plan(person(90.0, 80.0, 88.0))
        val gain = plan(person(60.0, 70.0, 62.0))
        val hold = plan(person(80.0, 80.0, 80.0))
        assertEquals(GoalWay.Lose, lose.way)
        assertEquals(GoalWay.Gain, gain.way)
        assertEquals(GoalWay.Hold, hold.way)
        assertTrue("less than is burned", lose.kcal < lose.tdee)
        assertTrue("more than is burned", gain.kcal > gain.tdee)
        assertEquals("as much as is burned", hold.tdee.toDouble(), hold.kcal.toDouble(), 5.0)
        assertEquals("half a kilo a week is 550 kcal a day", 550, lose.deficit)
        assertEquals(-550, gain.deficit)
    }

    @Test
    fun gainingIsNeverFasterThanHalfAKilo() {
        val fast = person(60.0, 70.0, 62.0, rate = 1.0)
        assertEquals(GAIN_MAX, pace(fast.profile, GoalWay.Gain), 0.0)
        assertEquals(-550, plan(fast).deficit)
        assertEquals("losing is as fast as chosen", 1.0, pace(fast.profile, GoalWay.Lose), 0.0)
    }

    @Test
    fun aroundTheGoalTheWeightHolds() {
        val p = Profile(startKg = 90.0, goalKg = 80.0)
        assertEquals(GoalWay.Lose, goalWay(p, 80.6))
        assertEquals("a swing below isn't a reason to eat more", GoalWay.Hold, goalWay(p, 78.5))
        assertEquals(GoalWay.Gain, goalWay(p, 77.9))
        val up = Profile(startKg = 60.0, goalKg = 70.0)
        assertEquals(GoalWay.Gain, goalWay(up, 69.4))
        assertEquals(GoalWay.Hold, goalWay(up, 71.9))
        assertEquals(GoalWay.Lose, goalWay(up, 72.1))
        // One heavy morning doesn't turn the target around: the trend counts.
        assertEquals(GoalWay.Hold, goalWay(person(90.0, 80.0, 79.9, 80.1, 82.0)))
    }

    @Test
    fun theWayToTheGoalIsCountedFromTheStart() {
        assertEquals(0.2, goalShare(person(60.0, 70.0, 62.0)), 1e-9)
        assertEquals(8.0, goalLeft(person(60.0, 70.0, 62.0)), 1e-9)
        assertEquals(0.4, goalShare(person(90.0, 80.0, 86.0)), 1e-9)
        assertEquals("heavier than at the start is none of the way", 0.0, goalShare(person(90.0, 80.0, 92.0)), 0.0)
        assertEquals(12.0, goalLeft(person(90.0, 80.0, 92.0)), 1e-9)
        assertEquals("at the goal it's all", 1.0, goalShare(person(90.0, 80.0, 79.8)), 0.0)
        assertEquals(0.0, goalLeft(person(90.0, 80.0, 79.8)), 0.0)
        assertEquals("nothing logged yet", 0.0, goalShare(person(90.0, 80.0)), 0.0)
        assertEquals(10.0, goalLeft(person(90.0, 80.0)), 1e-9)
    }

    @Test
    fun aDayMeetsTheTargetDependingOnTheGoal() {
        assertTrue(onTarget(1200, 2000, GoalWay.Lose) && onTarget(2000, 2000, GoalWay.Lose) && !onTarget(2001, 2000, GoalWay.Lose))
        assertTrue(!onTarget(1200, 2000, GoalWay.Gain) && onTarget(1900, 2000, GoalWay.Gain) && onTarget(2600, 2000, GoalWay.Gain))
        assertTrue(!onTarget(1700, 2000, GoalWay.Hold) && onTarget(1900, 2000, GoalWay.Hold) && onTarget(2100, 2000, GoalWay.Hold) && !onTarget(2200, 2000, GoalWay.Hold))
    }

    private fun week(d: AppData, kcal: Int, days: Int = 7, protein: Int = 200): AppData = d.copy(days = (0 until days).associate { i ->
        Day.add(mon, i.toLong()) to DayLog(food = listOf(Food(i.toLong(), "x", kcal, protein, 0, 0)), water = 8)
    })

    @Test
    fun theReportsTipsFitTheGoal() {
        val sun = Day.add(mon, 6)
        val trained = WorkoutState(sessions = listOf(mon, Day.add(mon, 2), Day.add(mon, 4)).mapIndexed { i, x -> Session(x, "A", 40, 12, 0, i.toLong()) })
        fun tips(d: AppData, kcal: Int) = nextWeekTips(weekReport(week(d, kcal).copy(workout = trained), mon, sun))
        assertTrue(tips(person(60.0, 70.0, 62.0), 1500).first().startsWith("Most days ended under the target"))
        assertTrue(tips(person(90.0, 80.0, 88.0), 3500).first().startsWith("You went over on most days"))
        assertTrue(tips(person(80.0, 80.0, 80.0), 3500).first().startsWith("Most days were well off the target"))
        assertTrue("eating a lot is what gaining is about", tips(person(60.0, 70.0, 62.0), 3500).single().startsWith("A solid week"))
    }

    @Test
    fun aWeekThatJustBeganGetsNoTips() {
        val d = person(90.0, 80.0, 88.0)
        assertTrue("Monday morning", nextWeekTips(weekReport(d, mon, mon)).isEmpty())
        val r = weekReport(d.copy(workout = WorkoutState(sessions = listOf(Session(Day.add(mon, -3), "A", 40, 12, 0, 1)))), mon, Day.add(mon, 1))
        assertEquals("one day over has no room for three workouts a week", 0, r.planned)
        assertTrue(nextWeekTips(r).isEmpty())
        // Breakfast on Monday isn't a week of too few days, calories and glasses of water.
        val gaining = person(60.0, 70.0, 62.0)
        for (days in 1..3) assertTrue("$days days", nextWeekTips(weekReport(week(gaining, 300, days, 10), mon, Day.add(mon, days - 1L))).isEmpty())
    }

    @Test
    fun tipsGoByTheDaysThatAreOver() {
        val trained = WorkoutState(sessions = listOf(mon, Day.add(mon, 2)).mapIndexed { i, x -> Session(x, "A", 40, 12, 0, i.toLong()) })
        val good = week(person(60.0, 70.0, 62.0), 3500, 3).copy(workout = trained)
        val thu = Day.add(mon, 3)
        val breakfast = good.copy(days = good.days + (thu to DayLog(food = listOf(Food(9, "x", 300, 5, 0, 0)), water = 1)))
        assertTrue("Thursday morning", nextWeekTips(weekReport(breakfast, mon, thu)).single().startsWith("A solid week"))
        val one = good.copy(days = good.days.filterKeys { it == mon })
        assertTrue(nextWeekTips(weekReport(one, mon, thu)).first().startsWith("You logged 1 of 3 days"))
        assertTrue(nextWeekTips(weekReport(one, mon, Day.add(mon, 9))).first().startsWith("You logged 1 of 7 days"))
    }

    @Test
    fun plannedWorkoutsAreTheScheduleOrThreeAWeek() {
        val old = listOf(Session(Day.add(mon, -30), "A", 40, 12, 0, 1))
        val free = AppData(workout = WorkoutState(sessions = old))
        assertEquals(3, weekReport(free, mon, Day.add(mon, 9)).planned)
        val tueThu = free.copy(workout = free.workout.copy(scheduleOn = true, schedule = mapOf(2 to "A", 4 to "B")))
        assertEquals(2, weekReport(tueThu, mon, Day.add(mon, 9)).planned)
        assertEquals("only the days that are over", 1, weekReport(tueThu, mon, Day.add(mon, 3)).planned)
        assertTrue(nextWeekTips(weekReport(tueThu, mon, Day.add(mon, 6))).first().startsWith("0 workouts this week"))
    }

    @Test
    fun walksArentWorkoutsAndAGymSessionLoggedByHandIsOne() {
        val s = Session(mon, "A", 42, 20, 0, 100, name = "Workout A")
        val d = AppData(
            workout = WorkoutState(sessions = listOf(s)),
            days = mapOf(mon to DayLog(act = listOf(
                Activity(1, "gym", "Workout A", 42, "mod", 210, 100, src = "workout"),
                Activity(2, "walk", "Walk", 30, "mod", 120, 200),
                Activity(3, "gym", "Hotel gym", 25, "mod", 120, 300),
            ))),
        )
        val r = weekReport(d, mon, mon)
        assertEquals("the finished one and the one by hand", 2, r.workouts)
        assertEquals(67, r.minutes)
        assertEquals(1, r.activities)
        assertEquals(30, r.activeMin)
        // Before 2.7 a finished workout's activity didn't say where it came from.
        val older = d.copy(days = mapOf(mon to DayLog(act = listOf(Activity(1, "gym", "Workout A", 42, "mod", 210, 999)))))
        assertEquals("not counted twice", 1, weekReport(older, mon, mon).workouts)
    }

    @Test
    fun yearsShowWhereTheyChange() {
        assertEquals(listOf("2026-01-01", "2027-01-01"), Day.newYears("2025-11-10", "2027-01-01"))
        assertTrue(Day.newYears("2026-01-01", "2026-12-31").isEmpty())
        assertEquals("5 Jan 2027", Day.short("2027-01-05", true))
        assertEquals("5 Jan", Day.short("2027-01-05", false))
    }
}
