package app.fittrack

import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.Modifier
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.Box
import android.content.res.Configuration
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.FoodItem
import app.fittrack.data.Lift
import app.fittrack.data.PROGRAMS
import app.fittrack.data.Regular
import app.fittrack.data.SavedMeal
import app.fittrack.data.SetupDraft
import app.fittrack.data.Store
import app.fittrack.data.Weigh
import app.fittrack.data.WorkoutPlan
import app.fittrack.data.WorkoutState
import app.fittrack.data.plansOf
import app.fittrack.ui.App
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The guided setup, the first time and again later, and the settings, on a phone of the usual size. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w384dp-h780dp-xxhdpi")
class SettingsFlowsTest : Flows() {
    private val own = WorkoutState(programOn = false, plans = listOf(WorkoutPlan("A", "Garage day", listOf(Lift("mine", "Sandbag carry", 3, "10", 20.0)))))

    /** Settings, then the guided setup, past its welcome page. */
    private fun openSetup(d: AppData) {
        open(d)
        press("Open menu"); frames()
        tap("Settings"); frames()
        tap("Guided setup"); frames()
        tap("Keep my data"); frames()
        assertTrue(seen("1 of 7"))
    }

    private fun next() { rule.onNodeWithText("Next").performClick(); frames() }

    /** The app in a window of [size], with the Plan page open and read to its end, so that its title has slid away. */
    private fun planReadToItsEnd(size: () -> Pair<Int, Int>) {
        seed(sam)
        val launch = MutableStateFlow<String?>(null)
        show {
            val (w, h) = size()
            val conf = Configuration(LocalConfiguration.current).apply { screenWidthDp = w; screenHeightDp = if (w > 384) 384 else 780 }
            CompositionLocalProvider(LocalConfiguration provides conf) { Box(Modifier.requiredSize(w.dp, h.dp)) { App(launch) } }
        }
        frames()
        press("Open menu"); frames()
        tap("Plan"); frames()
        fun list() = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and hasAnyDescendant(hasText("Your workouts")))
        val below = list().fetchSemanticsNode().boundsInRoot.top
        repeat(2) { list().performTouchInput { swipeUp(durationMillis = 200) }; frames() }
        assertTrue("the title slid away", list().fetchSemanticsNode().boundsInRoot.top < below)
    }

    /** A large title slides further than a low screen's title is high, so what had slid away may not be kept for the other way round. */
    @Test
    fun aPageReadToItsEndStaysOpenWhenThePhoneIsTurned() {
        var size by mutableStateOf(384 to 780)
        planReadToItsEnd { size }
        size = 780 to 384; frames()
        assertTrue(shown("Back"))
        size = 384 to 780; frames()
        assertTrue(shown("Back") && seen("Your workouts"))
    }

    /** As when the phone is turned with the keyboard open: for a moment there's less room than the title had slid away. */
    @Test
    fun aPageReadToItsEndStaysOpenWithHardlyAnyRoom() {
        var size by mutableStateOf(384 to 780)
        planReadToItsEnd { size }
        for (h in listOf(140, 100, 40, 0, 780)) { size = 384 to h; frames() }
        assertTrue(shown("Back"))
        size = 780 to 384; frames()
        rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and hasAnyDescendant(hasText("Your workouts"))).performTouchInput { swipeUp(durationMillis = 200) }; frames()
        for (h in listOf(60, 20, 0)) { size = 780 to h; frames() }
        size = 384 to 780; frames()
        assertTrue(shown("Back") && seen("Your workouts"))
    }

    @Test
    fun theSetupCanBeLeftWithEverythingAsItWas() {
        val d = sam.copy(profile = sam.profile.copy(sex = "m"), weights = listOf(Weigh(today, 80.0)), workout = own)
        openSetup(d)
        val before = saved()
        // Nothing filled in yet: it closes at once.
        press("Leave the setup"); frames()
        assertTrue(seen("Guided setup") && !seen("1 of 7"))

        tap("Guided setup"); frames()
        tap("Keep my data"); frames()
        type("Your name", "Alex")
        next()
        type("Weight now, kg", "95")
        press("Leave the setup"); frames()
        assertTrue(seen("Leave the setup?"))
        rule.onNodeWithText("Stay").performClick(); frames()
        assertTrue(seen("2 of 7"))
        press("Leave the setup"); frames()
        rule.onNodeWithText("Leave").performClick(); frames()
        assertTrue(seen("Guided setup") && !seen("2 of 7"))
        assertEquals("nothing has changed", before, saved())
    }

    @Test
    fun theSetupGoesOnWhereItWasAfterTheAppCloses() {
        seed(AppData())
        var start by mutableIntStateOf(0)
        show { key(start) { App(MutableStateFlow(null)) } }
        frames()
        tap("Let's go"); frames()
        type("Your name", "Sam")
        tap("Male")
        type("Height, cm", "176")
        next()
        type("Weight now, kg", "82.5")
        type("Goal, kg", "75")
        next()
        waitFor("the third page kept") { it.setup?.step == 3 }
        assertTrue("not set up yet", !saved().setupDone && saved().weights.isEmpty())

        // The app is closed and opened again.
        start++
        frames(); frames()
        assertTrue(seen("3 of 7"))
        press("Back"); frames()
        rule.onNode(hasText("82.5") and hasSetTextAction()).assertExists()
        press("Back"); frames()
        rule.onNode(hasText("Sam") and hasSetTextAction()).assertExists()
    }

    @Test
    fun whatsMissingIsSaidNextToIt() {
        seed(AppData())
        show { App(MutableStateFlow(null)) }
        frames()
        tap("Let's go"); frames()
        next()
        assertTrue("still on the first page", seen("1 of 7"))
        assertTrue(seen("Choose one"))
        assertTrue("the height", seen("100 to 250 cm"))
        type("Your name", "Sam"); tap("Female"); type("Height, cm", "1760")
        next()
        assertTrue("1760 cm isn't taken for 176", seen("1 of 7"))
        type("Height, cm", "176")
        next()
        assertTrue(seen("2 of 7"))
    }

    @Test
    fun trainingWithBodyweightGivesABodyweightPlan() {
        seed(AppData(setup = SetupDraft(step = 3, name = "Sam", sex = "m", height = "176", weight = "82.5", goal = "75")))
        show { App(MutableStateFlow(null)) }
        frames()
        assertTrue(seen("3 of 7"))
        tap("Bodyweight"); frames()
        repeat(4) { next() }
        assertTrue(seen("You're set"))
        tap("Start using FitTrack"); frames()
        waitFor("the setup done") { it.setupDone }
        val plan = PROGRAMS.first { it.kit == "bw" }
        assertEquals(plan.templates.size, plansOf(saved().workout).size)
        assertTrue("no dumbbells: ${plansOf(saved().workout).map { it.name }}", plansOf(saved().workout).flatMap { it.lifts }.all { it.kg == 0.0 })
        assertEquals(listOf(Weigh(today, 82.5)), saved().weights)
        assertNull("what was filled in isn't kept twice", saved().setup)
        assertTrue("on Today", seen("Log food"))
    }

    @Test
    fun aWeightTypedInTheSetupIsTodaysAndTheWorkoutsStay() {
        val old = Weigh(Day.add(today, -30), 84.0)
        openSetup(sam.copy(profile = sam.profile.copy(sex = "m", startKg = 84.0), weights = listOf(old, Weigh(today, 80.0)), workout = own))
        next()
        type("Weight now, kg", "79.2")
        repeat(5) { next() }
        rule.onNodeWithText("Save").performClick(); frames()
        waitFor("the new weight") { it.weights == listOf(old, Weigh(today, 79.2)) }
        assertEquals("the goal still counts from the first weight", 84.0, saved().profile.startKg, 0.0)
        assertEquals(own.plans, saved().workout.plans)
        rule.onNodeWithText("Undo").performClick(); settle()
        waitFor("today's weight as it was") { it.weights == listOf(old, Weigh(today, 80.0)) }
    }

    @Test
    fun theWelcomePageSaysWhenTheDataCouldNotBeRead() {
        val files = rule.activity.filesDir
        seed(sam)
        File(files, "fittrack.json").writeText("not the data")
        File(files, "fittrack.json.bak").delete()
        closeStore()
        runBlocking { Store.load(rule.activity) }
        show { App(MutableStateFlow(null)) }
        frames()
        assertTrue(seen("Welcome to FitTrack") && seen("Your data couldn't be read") && seen("Restore"))
        assertFalse("one button for it is enough", seen("Restore a backup"))
        assertEquals("not the data", Store.damaged(rule.activity).readText())
        closeStore()
        files.listFiles()?.forEach { it.delete() }
    }

    @Test
    fun startingFreshAsksFirst() {
        val d = sam.copy(weights = listOf(Weigh(today, 80.0)))
        open(d)
        press("Open menu"); frames()
        tap("Settings"); frames()
        tap("Guided setup"); frames()
        tap("Start fresh"); frames()
        assertTrue(seen("Delete everything?"))
        rule.onNodeWithText("Cancel").performClick(); frames()
        assertEquals(d.weights, saved().weights)
    }

    @Test
    fun aKeyThatIsntSavedYetIsAskedAbout() {
        open(sam)
        press("Open menu"); frames()
        tap("Settings"); frames()
        tap("AI assistant"); frames()
        type("Gemini API key", "a made up key")
        press("Back"); frames()
        assertTrue(seen("Save your changes?"))
        tap("Discard"); frames()
        assertTrue(seen("Backup and restore"))
        assertEquals("", saved().apiKey)

        tap("AI assistant"); frames()
        type("Gemini API key", "a made up key")
        press("Back"); frames()
        // The dialog's button lies over the page's.
        rule.onAllNodesWithText("Save").onLast().performClick(); frames()
        waitFor("the key") { it.apiKey == "a made up key" }
        assertTrue(seen("Backup and restore"))

        tap("AI assistant"); frames()
        press("Back"); frames()
        assertTrue("nothing to save", !seen("Save your changes?") && seen("Backup and restore"))
    }

    @Test
    fun removedMealsAndFavouritesCanComeBack() {
        val meal = SavedMeal(7, "Usual breakfast", listOf(FoodItem("Poha", "1 plate", 250, 6, 45, 5)))
        val nuts = Regular(8, "Nuts", 180)
        open(sam.copy(meals = listOf(meal), regulars = listOf(nuts)))
        press("Open menu"); frames()
        tap("Settings"); frames()
        tap("Food and water"); frames()
        press("Remove Nuts")
        waitFor("the favourite gone") { it.regulars.isEmpty() }
        press("Remove Usual breakfast")
        waitFor("the meal gone") { it.meals.isEmpty() }
        frames()
        assertTrue(seen("Removed Usual breakfast") && !seen("Removed Nuts"))
        rule.onNodeWithText("Undo").performClick(); settle()
        waitFor("only the last one back") { it.meals == listOf(meal) && it.regulars.isEmpty() }
    }
}
