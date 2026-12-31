package app.fittrack

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import app.fittrack.data.Activity
import app.fittrack.data.Day
import app.fittrack.data.DayLog
import app.fittrack.data.ExEntry
import app.fittrack.data.ExerciseDb
import app.fittrack.data.LiftLog
import app.fittrack.data.Profile
import app.fittrack.data.Session
import app.fittrack.data.SetLog
import app.fittrack.data.Weigh
import app.fittrack.data.WorkoutState
import app.fittrack.ui.Taps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Weighing in, the goals, activities and the weekly report, on a phone of the usual size. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w384dp-h780dp-xxhdpi")
class ProgressFlowsTest : Flows() {
    private val yesterday = Day.add(today, -1)

    private fun weightField() = rule.onNode(hasText("Weight, kg") and hasSetTextAction())

    /** Picks [day] in the calendar that's open at today. */
    private fun pick(day: String) {
        if (day.take(7) != today.take(7)) { press("Change to previous month"); frames() }
        val name = LocalDate.parse(day).format(DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.US))
        rule.onNode(hasText(name, substring = true)).performClick()
        settle()
    }

    @Test
    fun weighInOpensTheWeightWhereverProgressWasLeft() {
        open(sam)
        tap("Progress"); frames()
        tap("Strength"); frames()
        tap("Today"); frames()
        tap("Weigh in"); frames()
        weightField().assertIsDisplayed().assertIsFocused()
        type("Weight, kg", "79.5")
        tap("Log")
        waitFor("the weight") { it.weights == listOf(Weigh(today, 79.5)) }
        assertTrue(seen("Logged 79.5 kg"))
    }

    @Test
    fun aWeightCanBeLoggedForAnotherDayAndAnImpossibleOneIsRefused() {
        open(sam.copy(weights = listOf(Weigh(today, 80.0))))
        tap("Progress"); frames()
        type("Weight, kg", "400")
        tap("Log")
        assertTrue(seen("25 to 350 kg"))
        assertEquals("nothing is saved in its place", listOf(Weigh(today, 80.0)), saved().weights)

        type("Weight, kg", "80.6")
        press("Choose the day"); frames()
        pick(yesterday)
        tap("Choose"); frames()
        assertTrue(seen("Yesterday"))
        tap("Log")
        waitFor("yesterday's weight") { it.weights == listOf(Weigh(yesterday, 80.6), Weigh(today, 80.0)) }
        messageGone()
        // The next one is for today again.
        type("Weight, kg", "79.8")
        tap("Log")
        waitFor("today's weight") { it.weights == listOf(Weigh(yesterday, 80.6), Weigh(today, 79.8)) }
    }

    @Test
    @Config(qualifiers = NARROW)
    fun aWeighInCanBePutRightDeletedAndBroughtBack() {
        val before = listOf(Weigh(Day.add(today, -40), 84.0), Weigh(Day.add(today, -3), 81.2), Weigh(today, 80.4))
        open(sam.copy(weights = before))
        tap("Progress"); frames()
        tap("81.2 kg"); frames()
        // The dialog's field has the weight in it; the page's own, behind it, is empty.
        rule.onNode(hasText("81.2") and hasSetTextAction()).assertIsDisplayed().performTextReplacement("80.9")
        tap("Save"); frames()
        waitFor("the corrected weight") { it.weights[1].kg == 80.9 && it.weights.size == 3 }
        assertTrue(seen("Changed to 80.9 kg"))
        messageGone()

        tap("80.9 kg"); frames()
        tap("Delete"); frames()
        waitFor("the weigh-in gone") { it.weights.size == 2 }
        rule.onNodeWithText("Undo").performClick(); settle()
        waitFor("the weigh-in back in its place") { d -> d.weights.map { it.kg } == listOf(84.0, 80.9, 80.4) }
    }

    @Test
    @Config(qualifiers = NARROW)
    fun allWeighInsAreThereByMonth() {
        val all = (0L until 12L).map { Weigh(Day.add(today, -7 * it), 80 + it / 2.0) }.sortedBy { it.day }
        open(sam.copy(weights = all))
        tap("Progress"); frames()
        bringUp(hasText("Show all"))
        assertTrue("only the newest at first", !seen("85.5 kg"))
        tap("Show all"); frames()
        val oldest = all.first()
        bringUp(hasText(Day.monthYear(oldest.day)))
        tap("85.5 kg"); frames()
        tap("Delete"); frames()
        waitFor("the oldest gone") { oldest !in it.weights && it.weights.size == 11 }
    }

    @Test
    fun aGoalAboveTheWeightIsToGain() {
        open(sam.copy(profile = Profile(name = "Sam", startKg = 60.0, goalKg = 70.0), weights = listOf(Weigh(yesterday, 60.0), Weigh(today, 62.0))))
        tap("Progress"); frames()
        assertTrue(seen("20%"))
        assertTrue(seen("8 kg to gain"))
        assertTrue(!seen("Goal reached"))
        assertTrue(seen("Gained"))
    }

    @Test
    fun musclesAreCountedBeforeTheLibraryWasEverOpened() {
        // As after a fresh start: the list of exercises isn't read yet.
        ExerciseDb::class.java.getDeclaredField("cache").apply { isAccessible = true }.set(ExerciseDb, null as List<ExEntry>?)
        val chest = LiftLog("bp", "Bench press", List(3) { SetLog(10, 20.0) })
        open(sam.copy(workout = WorkoutState(programOn = false, sessions = listOf(Session(today, "A", 30, 3, 0, System.currentTimeMillis(), listOf(chest))))))
        tap("Progress"); frames()
        tap("Strength"); frames()
        // Each muscle's name is followed by its sets.
        val card = rule.onNodeWithText("Chest", useUnmergedTree = true).fetchSemanticsNode().parent!!
        val texts = card.children.flatMap { it.config.getOrElse(SemanticsProperties.Text) { emptyList() } }.map { it.text }
        assertEquals("sets for the chest", "3", texts[texts.indexOf("Chest") + 1])
        assertEquals("sets for the back", "0", texts[texts.indexOf("Back") + 1])
    }

    @Test
    fun leavingTheProfileWithChangesAsks() {
        open(sam)
        press("Open menu"); frames()
        tap("Profile"); frames()
        tap("Edit profile"); frames()
        type("Height, cm", "1000")
        rule.onNodeWithText("Save").performClick(); frames()
        assertTrue(seen("100 to 250 cm"))
        assertEquals(sam.profile, saved().profile)

        type("Height, cm", "176")
        press("Back"); frames()
        assertTrue(seen("Save your changes?"))
        tap("Discard"); frames()
        assertTrue(seen("Edit profile"))
        assertEquals("nothing is kept", sam.profile, saved().profile)

        tap("Edit profile"); frames()
        // Nothing changed: it closes without a question.
        press("Back"); frames()
        assertTrue(!seen("Save your changes?") && !seen("Height, cm"))
        tap("Edit profile"); frames()
        type("Height, cm", "176")
        press("Back"); frames()
        // The dialog's button lies over the page's.
        rule.onAllNodesWithText("Save").onLast().performClick(); frames()
        waitFor("the height") { it.profile.heightCm == 176.0 }
        assertTrue(seen("Edit profile"))
    }

    @Test
    fun aProfileThatIsntTouchedClosesWithoutAQuestion() {
        // As an older version may have saved it: a space after the name, and more decimals than the page shows.
        val p = sam.profile.copy(name = "Sam Rao ", heightCm = 170.55, goalKg = 72.25)
        open(sam.copy(profile = p))
        press("Open menu"); frames()
        tap("Profile"); frames()
        tap("Edit profile"); frames()
        press("Back"); frames()
        assertTrue(!seen("Save your changes?") && !seen("Height, cm"))
        tap("Edit profile"); frames()
        type("Age", "31")
        rule.onNodeWithText("Save").performClick(); frames()
        waitFor("only what was typed changes") { it.profile == p.copy(name = "Sam Rao", age = 31) }
    }

    @Test
    fun theReportGoesByWeeksAndCountsWalksApart() {
        val now = System.currentTimeMillis()
        val walk = Activity(1, "walk", "Walk", 30, "mod", 120, now - 3_600_000)
        open(sam.copy(
            days = mapOf(today to DayLog(act = listOf(walk))),
            workout = WorkoutState(sessions = listOf(Session(today, "A", 42, 20, 3, now))),
        ), ACTION_REPORT)
        assertTrue(seen("This week"))
        rule.onNodeWithContentDescription("Next week").assertIsNotEnabled()
        assertTrue("one workout", seen("workout") && !seen("workouts"))
        assertTrue("one activity", seen("activity"))
        assertTrue(seen("42") && seen("30"))
        press("Previous week"); frames()
        assertTrue(!seen("This week"))
        assertTrue(!seen("activity"))
        press("Next week"); frames()
        assertTrue(seen("This week"))
    }

    @Test
    fun anActivityGoesToTheChosenDayOnce() {
        Taps.GAP_MS = 600L
        open(sam)
        tap("Activity"); frames()
        tap("Yesterday")
        tap("Run")
        press("More minutes")
        val log = rule.onNodeWithText("Log 35 min run").assertIsDisplayed()
        log.performClick()
        log.performClick()
        frames()
        waitFor("the run") { it.days[yesterday]?.act?.size == 1 }
        settle()
        assertEquals("one tap too many logs nothing more", 1, saved().days[yesterday]!!.act.size)
        assertEquals(35, saved().days[yesterday]!!.act.single().min)
        assertNull(saved().days[today]?.act?.firstOrNull())
        assertTrue("back on Today", !seen("What did you do"))
    }

    @Test
    fun yourOwnCaloriesForAnActivityAreTypedStraightAway() {
        open(sam)
        tap("Activity"); frames()
        tap("Run")
        tap("Edit")
        val field = hasText("kcal burned") and hasSetTextAction()
        rule.onNode(field).assertIsFocused()
        type("kcal burned", "412")
        tap("Done")
        assertTrue("the number typed counts", seen("412"))
        tap("Log 30 min run"); frames()
        waitFor("the run") { it.days[today]?.act?.singleOrNull()?.kcal == 412 }
    }
}
