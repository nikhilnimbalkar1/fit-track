package app.fittrack

import app.fittrack.data.Activity
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.DayLog
import app.fittrack.data.Food
import app.fittrack.data.LiftLog
import app.fittrack.data.Profile
import app.fittrack.data.Session
import app.fittrack.data.SetLog
import app.fittrack.data.Settings
import app.fittrack.data.Weigh
import app.fittrack.data.WorkoutState
import app.fittrack.data.finishWorkout
import app.fittrack.data.reportLine
import app.fittrack.data.trend
import app.fittrack.data.trendRate
import app.fittrack.data.weekReport
import app.fittrack.data.weekStart
import app.fittrack.data.withDay
import app.fittrack.system.Reminders
import app.fittrack.ui.nextWeekTips
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportTest {
    @Test
    fun trendSmoothsTheScale() {
        val t = trend(listOf(Weigh("2026-12-01", 90.0), Weigh("2026-12-02", 91.0), Weigh("2026-12-03", 90.0)))
        assertEquals(listOf(90.0, 90.1, 90.09), t.map { it.kg })
        val gap = trend(listOf(Weigh("2026-12-08", 88.0), Weigh("2026-12-01", 90.0)))
        assertEquals("a week's gap moves it further", 88.96, gap.last().kg, 1e-9)
        assertTrue(trend(emptyList()).isEmpty())
    }

    @Test
    fun trendRatePerWeek() {
        val today = "2026-12-21"
        val pts = (0..20).map { Weigh(Day.add(today, (it - 20).toLong()), 92.0 - 0.1 * it) }
        assertEquals(-0.7, trendRate(pts, today)!!, 1e-9)
        assertNull("too few points", trendRate(pts.takeLast(2), today))
    }

    @Test
    fun weeksStartOnMonday() {
        assertEquals("2026-12-14", weekStart("2026-12-14"))
        assertEquals("2026-12-14", weekStart("2026-12-17"))
        assertEquals("2026-12-14", weekStart("2026-12-20"))
        assertEquals("2026-12-21", weekStart("2026-12-21"))
    }

    @Test
    fun weeklyReport() {
        val mon = "2026-12-14"
        val s1 = Session("2026-12-07", "A", 50, 20, 0, 1, listOf(LiftLog("bp", "Bench", listOf(SetLog(8, 10.0)))))
        val s2 = Session("2026-12-15", "A", 50, 22, 4, 2, listOf(LiftLog("bp", "Bench", listOf(SetLog(8, 12.0)))))
        val d = AppData(
            profile = Profile(sex = "m", age = 31),
            days = mapOf(
                mon to DayLog(food = listOf(Food(1, "x", 1800, 140, 0, 0)), water = 6),
                "2026-12-15" to DayLog(food = listOf(Food(2, "y", 2500, 100, 0, 0)), act = listOf(Activity(3, "gym", "Workout A", 50, "mod", 250))),
                "2026-12-13" to DayLog(food = listOf(Food(4, "z", 3000))),
            ),
            workout = WorkoutState(sessions = listOf(s1, s2)),
            weights = listOf(Weigh("2026-12-10", 92.0), Weigh("2026-12-16", 91.0)),
        )
        val r = weekReport(d, mon, "2026-12-17")
        assertEquals("2026-12-17", r.end)
        assertEquals(2, r.daysLogged)
        assertEquals(2150, r.avgKcal)
        assertEquals(1, r.onTarget)
        assertEquals(120, r.avgProtein)
        assertEquals(1, r.workouts)
        assertEquals(22, r.sets)
        assertEquals(listOf("Bench"), r.records)
        assertEquals(92.0, r.trendStart!!, 1e-9)
        assertTrue(r.trendChange!! < 0)
        assertEquals("6 glasses over 4 days", 1.5, r.waterAvg, 1e-9)
        assertTrue(reportLine(r).startsWith("2,150 kcal a day, 1 workout"))
        assertTrue(nextWeekTips(r).size in 1..2)
    }

    @Test
    fun reminderTimes() {
        val s = Settings()
        val tue8 = LocalDateTime.of(2026, 12, 15, 8, 0)
        assertEquals(LocalDateTime.of(2026, 12, 15, 9, 0), Reminders.next("breakfast", s, tue8))
        assertEquals(LocalDateTime.of(2026, 12, 16, 9, 0), Reminders.next("breakfast", s, tue8.withHour(10)))
        assertEquals(LocalDateTime.of(2026, 12, 15, 12, 0), Reminders.next("water", s, tue8.withHour(10).withMinute(30)))
        assertEquals(LocalDateTime.of(2026, 12, 16, 10, 0), Reminders.next("water", s, tue8.withHour(21)))
        assertEquals(LocalDateTime.of(2026, 12, 21, 7, 30), Reminders.next("weigh", s, tue8))
        assertEquals(LocalDateTime.of(2026, 12, 20, 20, 0), Reminders.next("report", s, tue8))
        assertEquals(LocalDateTime.of(2026, 12, 15, 18, 0), Reminders.next("workout", s, tue8))
        assertEquals(LocalDateTime.of(2026, 12, 16, 3, 15), Reminders.next("backup", s, tue8))
        assertEquals("the new day starts right after midnight", LocalDateTime.of(2026, 12, 16, 0, 0, 2), Reminders.next("day", s, tue8))
        assertEquals("not the same moment again", LocalDateTime.of(2026, 12, 16, 9, 0), Reminders.next("breakfast", s, tue8.withHour(9)))
    }

    @Test
    fun remindersComeOnlyWhileTheyreOfUse() {
        val today = "2026-12-15"
        val none = AppData()
        for (kind in listOf("breakfast", "lunch", "dinner", "workout", "water", "weigh")) assertTrue(kind, Reminders.needed(kind, none, today))
        assertFalse("nothing to report", Reminders.needed("report", none, today))
        val lunch = none.withDay(today) { DayLog(food = listOf(Food(1, "Dal", 300, meal = "lunch")), water = Settings().waterGoal) }
        assertTrue(Reminders.needed("breakfast", lunch, today) && Reminders.needed("dinner", lunch, today))
        assertFalse(Reminders.needed("lunch", lunch, today))
        assertFalse(Reminders.needed("water", lunch, today))
        assertTrue(Reminders.needed("report", lunch, today))
        assertFalse(Reminders.needed("weigh", none.copy(weights = listOf(Weigh(today, 80.0))), today))
        assertFalse("done today", Reminders.needed("workout", finishWorkout(none, "A", today), today))
        val rest = WorkoutState(scheduleOn = true, schedule = mapOf(1 to "A"))
        assertFalse("a Tuesday off", Reminders.needed("workout", AppData(workout = rest), today))
    }

    @Test
    fun aReminderOpensWhatItsAbout() {
        assertEquals(ACTION_WORKOUT, Reminders.opens("workout"))
        assertEquals(ACTION_WATER, Reminders.opens("water"))
        assertEquals(ACTION_WEIGH, Reminders.opens("weigh"))
        assertEquals(ACTION_REPORT, Reminders.opens("report"))
        assertEquals(ACTION_ADD_MEAL + "lunch", Reminders.opens("lunch"))
    }
}
