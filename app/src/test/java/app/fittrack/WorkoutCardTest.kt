package app.fittrack

import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.LEFT_MS
import app.fittrack.data.Lift
import app.fittrack.data.Next
import app.fittrack.data.Progress
import app.fittrack.data.SetSpec
import app.fittrack.data.SetType
import app.fittrack.data.WorkoutCard
import app.fittrack.data.WorkoutPlan
import app.fittrack.data.WorkoutState
import app.fittrack.data.doneOnWidget
import app.fittrack.data.finishWorkout
import app.fittrack.data.nextDayCheck
import app.fittrack.data.nextUp
import app.fittrack.data.progressOf
import app.fittrack.data.restNow
import app.fittrack.data.skipOnWidget
import app.fittrack.data.targetLine
import app.fittrack.data.tick
import app.fittrack.data.workoutCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

/** The workout on the home screen: what it says, and what its buttons do. */
class WorkoutCardTest {
    // 28 December 2026 is a Monday.
    private val mon = "2026-12-28"
    private val zone = ZoneId.systemDefault()
    private fun at(day: String, h: Int, m: Int = 0, s: Int = 0) = LocalDateTime.parse("${day}T00:00").plusSeconds(h * 3600L + m * 60 + s).atZone(zone).toInstant().toEpochMilli()

    private val bench = Lift("bp", "Bench press", 2, "8–10", 20.0, rest = 90, anim = "bench_press")
    private val row = Lift("row", "One-arm row", 1, "10", 0.0, rest = 60)
    private fun push(vararg lifts: Lift = arrayOf(bench, row)) = AppData(workout = WorkoutState(programOn = false, plans = listOf(WorkoutPlan("A", "Push day", lifts.toList(), warmup = false))))

    @Test
    fun itSaysWhatsNextAndHowFarItIs() {
        val now = at(mon, 18)
        val first = workoutCard(push(), mon, now)
        assertEquals("Push day", first.label)
        assertEquals("Bench press", first.title)
        assertEquals(listOf("Set 1 of 2", "8–10 × 20 kg"), first.details)
        assertEquals("bench_press", first.anim)
        assertEquals(0 to 3, first.done to first.sets)
        assertEquals(WorkoutCard.Step.Done, first.step)
        assertTrue(first.skip)

        var d = doneOnWidget(push(), mon, now)
        val resting = workoutCard(d, mon, now + 1000, zone)
        assertEquals("a widget can't count down, so it says until when", "Rest until 6:01", resting.label)
        assertEquals("Until 6:01", resting.brief)
        assertEquals(listOf("Set 2 of 2", "8–10 × 20 kg"), resting.details)
        assertEquals("once it's over it's the workout again", "Push day", workoutCard(d, mon, now + 90_000).label)

        d = doneOnWidget(d, mon, now + 120_000)
        val waiting = workoutCard(d, mon, now + 121_000)
        assertEquals("One-arm row", waiting.title)
        assertEquals("the next exercise waits until it's started", WorkoutCard.Step.Start, waiting.step)
        assertFalse(waiting.skip)
        assertEquals(listOf("Set 1 of 1", "10 reps"), waiting.details)

        d = d.copy(workout = tick(d.workout.copy(progress = d.workout.progress.mapValues { it.value.copy(hold = null) }), "A", mon, now = now + 240_000))
        val over = workoutCard(d, mon, now + 241_000)
        assertEquals("All sets done", over.title)
        assertEquals(WorkoutCard.Step.Finish, over.step)
        assertEquals(3, over.done)
        val finished = workoutCard(finishWorkout(d, "A", mon, now + 300_000), mon, now + 301_000)
        assertEquals("Done today", finished.label)
        assertEquals("Done", finished.brief)
        assertEquals("Push day", finished.title)
        assertNull(finished.step)
        assertEquals(listOf("5 min", "Push day tomorrow"), finished.details)
    }

    @Test
    fun daysWithoutAWorkoutSaySo() {
        val rest = push().let { it.copy(workout = it.workout.copy(scheduleOn = true, schedule = mapOf(3 to "A"))) }
        val card = workoutCard(rest, mon, at(mon, 9))
        assertEquals("Rest day", card.label)
        assertEquals("Rest", card.brief)
        assertEquals("Push day on Wed", card.title)
        assertNull(card.step)
        assertEquals("No workouts yet", workoutCard(AppData(workout = WorkoutState(plans = emptyList())), mon, at(mon, 9)).label)
    }

    @Test
    fun theTargetOfASet() {
        assertEquals("8–10 × 20 kg", targetLine(bench, 1, 2.5))
        assertEquals("10 reps", targetLine(row, 1, 2.5))
        assertEquals("30–45 s", targetLine(Lift("pl", "Plank", 2, "30–45 s", 0.0), 1, 2.5))
        assertEquals("a warm-up set's own weight", "12 × 10 kg", targetLine(bench.copy(rows = listOf(SetSpec(SetType.Warmup, "12", 10.0), SetSpec())), 1, 2.5))
    }

    @Test
    fun twoQuickTapsAreOne() {
        val now = at(mon, 18)
        val once = doneOnWidget(push(), mon, now)
        assertEquals(1, progressOf(once.workout, "A").sets["bp"])
        assertEquals("the second of a double tap", once, doneOnWidget(once, mon, now + 300))
        assertEquals("a real second set", 2, progressOf(doneOnWidget(once, mon, now + 1500).workout, "A").sets["bp"])
        assertEquals("after the phone's clock was set back an hour", 2, progressOf(doneOnWidget(once, mon, now - 3_600_000).workout, "A").sets["bp"])
        val skipped = skipOnWidget(push(), mon, now)
        assertEquals(setOf("bp"), progressOf(skipped.workout, "A").skipped)
        assertEquals("the exercise after it isn't skipped too", skipped, skipOnWidget(skipped, mon, now + 300))
    }

    @Test
    fun doneStartsTheRestLikeTheApp() {
        val now = at(mon, 18)
        val d = doneOnWidget(push(), mon, now)
        assertEquals(now + 90_000, d.workout.restEnd)
        assertEquals(now, d.workout.restStart)
        // The next exercise waits for its own start, so there's no countdown to it.
        assertNull(doneOnWidget(d, mon, now + 60_000).workout.restEnd)
        val a = push(bench.copy(group = "s", sets = 2), row.copy(group = "s", sets = 2)).workout
        val n = nextUp(a, "A", mon)
        val b = tick(a, "A", mon, now = now)
        assertEquals("straight on to the superset's other move", 0, restNow(a, b, "A", n, mon))
        val c = tick(b, "A", mon, now = now + 60_000)
        assertEquals("rest once both are done", 60, restNow(b, c, "A", nextUp(b, "A", mon), mon))
        val last = push(bench.copy(sets = 1)).workout
        assertEquals("nothing to rest for after the last set", 0, restNow(last, tick(last, "A", mon, now = now), "A", nextUp(last, "A", mon), mon))
        assertEquals(Next.Done, nextUp(tick(last, "A", mon, now = now), "A", mon))
    }

    @Test
    fun theWidgetMovesOnToTheNewDayByItself() {
        val tue = Day.add(mon, 1)
        val open = doneOnWidget(push(), mon, at(mon, 21))
        // Tapped the next evening: yesterday's workout is saved to yesterday and today's begins.
        val d = doneOnWidget(open, tue, at(tue, 18))
        assertEquals(mon, d.workout.sessions.single().day)
        assertEquals(1, progressOf(d.workout, "A").sets["bp"])
        assertEquals(at(tue, 18), progressOf(d.workout, "A").startedAt)
    }

    @Test
    fun theDayIsLookedAtAfterMidnightAndOnceAnOpenWorkoutIsOver() {
        val evening = LocalDateTime.parse("${mon}T21:00")
        assertEquals(LocalDateTime.parse("2026-12-29T00:00:02"), nextDayCheck(WorkoutState(), evening))
        val late = WorkoutState(progress = mapOf("A" to Progress(sets = mapOf("bp" to 1), startedAt = at(mon, 23, 30), last = at(mon, 23, 50))))
        val after = LocalDateTime.parse("2026-12-29T00:00:05")
        val over = LocalDateTime.parse("${mon}T23:50:01").plusNanos(LEFT_MS * 1_000_000)
        assertEquals("six hours after the last set", over, nextDayCheck(late, after))
        assertEquals("then midnight again", LocalDateTime.parse("2026-12-30T00:00:02"), nextDayCheck(late, over.plusSeconds(1)))
    }
}
