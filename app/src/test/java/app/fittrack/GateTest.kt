package app.fittrack

import app.fittrack.data.AppData
import app.fittrack.data.Food
import app.fittrack.data.GATE_AGAIN_MS
import app.fittrack.data.GATE_SQUATS
import app.fittrack.data.GATE_TRIES
import app.fittrack.data.GateState
import app.fittrack.data.SQUAT_PASS_MS
import app.fittrack.data.Settings
import app.fittrack.data.SquatCounter
import app.fittrack.data.WAIT_PASS_MS
import app.fittrack.data.finishWorkout
import app.fittrack.data.clockSet
import app.fittrack.data.gateNeeded
import app.fittrack.data.lockStatus
import app.fittrack.data.onFront
import app.fittrack.data.onFronts
import app.fittrack.data.pickWorkout
import app.fittrack.data.plan
import app.fittrack.data.slippedPast
import app.fittrack.data.squatPass
import app.fittrack.data.tick
import app.fittrack.data.vertical
import app.fittrack.data.waitLeft
import app.fittrack.data.waitPass
import app.fittrack.data.withDay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GateTest {
    private val today = "2026-12-29"
    private val insta = "com.instagram.android"
    private val apps = setOf(insta, "com.google.android.youtube")
    private val on = AppData(settings = Settings(gateOn = true, gateApps = apps))

    @Test
    fun bothAreOffByDefault() {
        assertFalse(Settings().gateOn)
        assertFalse(Settings().lockOn)
        assertFalse(gateNeeded(AppData(), today))
    }

    @Test
    fun gateOnlyWhileTodaysWorkoutIsOpen() {
        assertTrue(gateNeeded(on, today))
        assertFalse(gateNeeded(on.copy(settings = on.settings.copy(gateOn = false)), today))
        assertFalse(gateNeeded(on.copy(settings = on.settings.copy(gateApps = emptySet())), today))
        val done = finishWorkout(on, "A", today)
        assertFalse(gateNeeded(done, today))
        assertTrue(gateNeeded(done, "2026-12-30"))
        // Picking a second workout after finishing one doesn't bring the gate back.
        assertFalse(gateNeeded(done.copy(workout = pickWorkout(done.workout, "B", today)), today))
        // A rest day in the weekly plan: 29 December 2026 is a Tuesday.
        assertFalse(gateNeeded(on.copy(workout = on.workout.copy(scheduleOn = true, schedule = mapOf(1 to "A"))), today))
    }

    @Test
    fun gateShowsOnlyAsAChosenAppOpens() {
        val (home, a) = onFront(GateState(), "launcher", 0, true, apps)
        assertFalse(a)
        val (open, b) = onFront(home, insta, 1, true, apps)
        assertTrue(b)
        assertFalse("already in front", onFront(open, insta, 2, true, apps).second)
        assertFalse("not needed", onFront(home, insta, 1, false, apps).second)
        // Leaving the gate without a choice and coming back shows it again.
        assertTrue(onFront(onFront(open, "app.fittrack", 3, true, apps).first, insta, 4, true, apps).second)
    }

    @Test
    fun squatsOpenEverythingAndWaitingOpensOneApp() {
        val home = GateState(front = "launcher")
        val squats = squatPass(home, 0)
        for (app in apps) {
            assertFalse(onFront(squats, app, SQUAT_PASS_MS - 1, true, apps).second)
            assertTrue(onFront(squats, app, SQUAT_PASS_MS, true, apps).second)
        }
        val waited = waitPass(home, insta, 0)
        assertFalse(onFront(waited, insta, WAIT_PASS_MS - 1, true, apps).second)
        assertTrue(onFront(waited, insta, WAIT_PASS_MS, true, apps).second)
        assertTrue(onFront(waited, "com.google.android.youtube", 1, true, apps).second)
        // Running out while the app is in use doesn't interrupt it.
        val inUse = onFront(waited, insta, 1, true, apps).first
        assertFalse(onFront(inUse, insta, WAIT_PASS_MS + 1, true, apps).second)
        // The phone's clock is set an hour back: the passes still last as long as they were given for.
        for ((s, lasts) in listOf(waited to WAIT_PASS_MS, squats to SQUAT_PASS_MS)) {
            val set = clockSet(s, -3_600_000)
            assertFalse(onFront(set, insta, lasts - 3_600_001, true, apps).second)
            assertTrue(onFront(set, insta, lasts - 3_600_000, true, apps).second)
        }
    }

    @Test
    fun onlyTheAppStillInFrontIsGated() {
        val home = GateState(front = "launcher")
        assertEquals(insta, onFronts(home, listOf(insta, insta), 0, true, apps).second)
        assertEquals("left again", null, onFronts(home, listOf(insta, "launcher"), 0, true, apps).second)
        assertEquals(null, onFronts(home, emptyList(), 0, true, apps).second)
    }

    @Test
    fun theGateGoesBackOverAnAppThatLandedOnTopOfIt() {
        val fitTrack = "app.fittrack"
        val (home, _) = onFronts(GateState(), listOf("launcher"), 0, true, apps, fitTrack)
        var (s, app) = onFronts(home, listOf(insta), 1000, true, apps, fitTrack)
        assertEquals(insta, app)
        assertEquals("it gets a moment to come up", null, slippedPast(s, 1500, true, false).second)
        assertEquals("it's up", null, slippedPast(s, 3000, true, true).second)
        // The gate came to the front, and then the app's own next screen on top of it: no new opening, still held.
        s = onFronts(s, listOf(fitTrack, insta), 2100, true, apps, fitTrack).first
        val again = slippedPast(s, 2100 + GATE_AGAIN_MS, true, false)
        assertEquals(insta, again.second)
        assertEquals("one more try, a second later", null, slippedPast(again.first, 2200 + GATE_AGAIN_MS, true, false).second)
    }

    @Test
    fun aPermissionQuestionStandsOverTheAppThatAsks() {
        val question = "com.google.android.permissioncontroller"
        val fitTrack = "app.fittrack"
        val home = GateState(front = "launcher")
        // Asked as the app opens, in the same look.
        assertEquals(insta, onFronts(home, listOf(insta, question), 0, true, apps, fitTrack).second)
        // Asked over the gate: once it's answered the app itself is in front again, and the gate goes back over it.
        var s = onFronts(home, listOf(insta), 0, true, apps, fitTrack).first
        s = onFronts(s, listOf(fitTrack, question), 500, true, apps, fitTrack).first
        assertEquals(insta, s.held)
        val (answered, again) = onFronts(s, listOf(insta), 900, true, apps, fitTrack)
        assertEquals(insta, again)
        // Left with the question still open, and opened again: the gate comes once the app itself is back.
        s = onFronts(answered, listOf("launcher"), 5000, true, apps, fitTrack).first
        val (asked, none) = onFronts(s, listOf(question), 6000, true, apps, fitTrack)
        assertEquals(null, none)
        assertEquals(insta, onFronts(asked, listOf(insta), 7000, true, apps, fitTrack).second)
        // Answering it in an app that's let through changes nothing.
        val inUse = onFronts(waitPass(home, insta, 0), listOf(insta, question, insta), 1, true, apps, fitTrack)
        assertEquals(null, inUse.second)
        assertEquals("another app's question", null, onFronts(home, listOf("maps", question, "maps"), 0, true, apps, fitTrack).second)
    }

    @Test
    fun theGateDoesntFightForever() {
        var s = onFront(GateState(front = "launcher"), insta, 0, true, apps, "app.fittrack").first
        var shown = 0
        for (i in 1..60) slippedPast(s, i * GATE_AGAIN_MS, true, false).let { (next, app) -> s = next; if (app != null) shown++ }
        assertEquals(GATE_TRIES, shown)
        // Opening the app anew starts the count again.
        s = onFronts(s, listOf("launcher", insta), 100_000, true, apps, "app.fittrack").first
        assertEquals(insta, slippedPast(s, 100_000 + GATE_AGAIN_MS, true, false).second)
    }

    @Test
    fun gettingThroughOrLeavingEndsTheHold() {
        val s = onFront(GateState(front = "launcher"), insta, 0, true, apps, "app.fittrack").first
        assertEquals(insta, s.held)
        assertEquals("squats", null, slippedPast(squatPass(s, 500), 5000, true, false).second)
        assertEquals("waited", null, slippedPast(waitPass(s, insta, 500), 5000, true, false).second)
        assertEquals("the workout is done", null, slippedPast(s, 5000, false, false).second)
        val left = onFronts(s, listOf("launcher"), 500, true, apps, "app.fittrack").first
        assertEquals(null, left.held)
        assertEquals("back on the home screen", null, slippedPast(left, 5000, true, false).second)
    }

    @Test
    fun waitCountsDownFromThirty() {
        assertEquals(30, waitLeft(1000, 1000))
        assertEquals(30, waitLeft(1000, 1001))
        assertEquals(1, waitLeft(1000, 30_999))
        assertEquals(0, waitLeft(1000, 31_000))
        assertEquals(0, waitLeft(1000, 99_000))
        assertEquals("clock moved back", 30, waitLeft(1000, 0))
    }

    /** Plays [a] (m/s² at a time in seconds) at 50 readings a second, with a little sensor noise. */
    private fun play(seconds: Double, c: SquatCounter = SquatCounter(), a: (Double) -> Double): SquatCounter {
        val noise = Random(7)
        for (i in 0..(seconds * 50).toInt()) c.add(1000L + i * 20, (a(i / 50.0) + noise.nextDouble(-0.2, 0.2)).toFloat())
        return c
    }

    /** Going down [depth] metres and back up over [rep] seconds, then standing for [rest] seconds. */
    private fun squatting(depth: Double, rep: Double, rest: Double): (Double) -> Double = { t ->
        val x = t % (rep + rest)
        if (x >= rep) 0.0 else -depth / 2 * (2 * PI / rep) * (2 * PI / rep) * cos(2 * PI * x / rep)
    }

    @Test
    fun countsSquats() {
        for ((depth, rep, rest) in listOf(Triple(0.4, 2.0, 0.5), Triple(0.45, 2.5, 1.0), Triple(0.35, 1.5, 0.3), Triple(0.5, 3.0, 0.0))) {
            val c = play(GATE_SQUATS * (rep + rest) + 1, a = { t -> if (t >= GATE_SQUATS * (rep + rest)) 0.0 else squatting(depth, rep, rest)(t) })
            assertEquals("$depth m in $rep s", GATE_SQUATS, c.count)
        }
    }

    @Test
    fun shakingWalkingAndStandingDontCount() {
        assertEquals("standing", 0, play(30.0) { 0.0 }.count)
        assertEquals("shaking", 0, play(30.0) { 15 * sin(2 * PI * 4 * it) }.count)
        assertEquals("walking", 0, play(30.0) { 3 * sin(2 * PI * 1.9 * it) }.count)
        assertEquals("small bobbing", 0, play(30.0) { -0.05 / 2 * PI * PI * cos(PI * it) }.count)
    }

    @Test
    fun verticalWorksHoweverThePhoneIsHeld() {
        assertEquals(-2f, vertical(0f, -2f, 0f, 0f, 9.8f, 0f), 0.001f)
        assertEquals(-2f, vertical(0f, 5f, 2f, 0f, 0f, -9.8f), 0.001f)
        assertEquals(0f, vertical(1f, 1f, 1f, 0f, 0f, 0f), 0.001f)
    }

    @Test
    fun lockScreenSaysHowTodayIsGoing() {
        val fresh = lockStatus(AppData(), today)
        assertEquals("Workout A", fresh.title)
        assertEquals("Not started", fresh.state)
        assertEquals(plan(AppData()).kcal, fresh.kcalLeft)
        assertEquals(0, fresh.streak)

        var w = AppData().workout
        repeat(8) { w = tick(w, "A", today) }
        assertTrue(lockStatus(AppData(workout = w), today).state, Regex("\\d+ of \\d+ sets").matches(lockStatus(AppData(workout = w), today).state))

        val done = lockStatus(finishWorkout(AppData(), "A", today), today)
        assertEquals("Workout A", done.title)
        assertEquals("Done", done.state)
        assertTrue(done.done)
        assertEquals(1, done.streak)

        val rest = lockStatus(AppData(workout = AppData().workout.copy(scheduleOn = true)), today)
        assertEquals("Rest day", rest.title)
        assertEquals("", rest.state)

        val over = AppData().withDay(today) { it.copy(food = listOf(Food(1, "Feast", plan(AppData()).kcal + 120))) }
        assertEquals(-120, lockStatus(over, today).kcalLeft)
    }
}
