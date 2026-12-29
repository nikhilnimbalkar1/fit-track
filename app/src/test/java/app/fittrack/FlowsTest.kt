package app.fittrack

import app.fittrack.data.Profile
import kotlinx.coroutines.flow.MutableStateFlow
import app.fittrack.ui.App
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.fittrack.anim.Anims
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.ExerciseDb
import app.fittrack.data.FoodDb
import app.fittrack.data.Settings
import app.fittrack.data.Store
import app.fittrack.data.WorkoutState
import app.fittrack.data.applyProgram
import app.fittrack.data.focusOn
import app.fittrack.data.liftsOf
import app.fittrack.data.plansOf
import app.fittrack.data.progressOf
import app.fittrack.data.startTimedSet
import app.fittrack.ui.FitTheme
import app.fittrack.ui.ProgramsScreen
import app.fittrack.ui.WorkoutScreen
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import android.os.Looper
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextReplacement
import app.fittrack.ai.Gemini
import app.fittrack.ai.GeminiTransport
import app.fittrack.ai.Reply
import app.fittrack.data.Dishes
import app.fittrack.ui.FoodPane
import kotlinx.coroutines.MainScope
import org.json.JSONArray
import org.json.JSONObject

/**
 * Taps through the main flows on real screens, with the real store underneath: what the person sees after each tap
 * and what ends up saved.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w384dp-h1500dp-xxhdpi")
class FlowsTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val today = Day.today()

    @Before
    fun preload() = runBlocking {
        Anims.load(rule.activity)
        ExerciseDb.load(rule.activity)
        FoodDb.load(rule.activity)
        Unit
    }

    private fun seed(d: AppData) = runBlocking { Store.update(rule.activity) { d } }

    private fun saved(): AppData = Store.data.value!!

    /** Shows [screen] with whatever the store holds, so every saved change shows up on screen as in the app. */
    private fun show(screen: @Composable (AppData) -> Unit) {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val d by Store.data.collectAsState()
            FitTheme(Settings()) { Surface(color = MaterialTheme.colorScheme.surface) { d?.let { screen(it) } } }
        }
        settle()
    }

    /** Lets saves finish and the screen catch up; the animations don't run on their own here. */
    private fun settle() {
        repeat(6) {
            Thread.sleep(40)
            shadowOf(Looper.getMainLooper()).idle()
            rule.mainClock.advanceTimeByFrame()
        }
    }

    private fun tap(text: String, substring: Boolean = false) {
        bringUp(hasText(text, substring = substring))
        rule.onNodeWithText(text, substring = substring).performScrollTo().performClick()
        settle()
    }

    /** Scrolls the page's list until [m] is composed, for things further down than the first screen. */
    private fun bringUp(m: androidx.compose.ui.test.SemanticsMatcher) {
        // Swipes, with frames run in between: the test clock doesn't move on its own here, so scrolling has to be stepped.
        repeat(12) {
            if (rule.onAllNodes(m).fetchSemanticsNodes().isNotEmpty()) return
            rule.onAllNodes(androidx.compose.ui.test.hasScrollToNodeAction()).onFirst().performTouchInput { swipeUp(durationMillis = 200) }
            repeat(30) { rule.mainClock.advanceTimeByFrame() }
            settle()
        }
        assertTrue("Couldn't scroll to $m", rule.onAllNodes(m).fetchSemanticsNodes().isNotEmpty())
    }

    private fun waitFor(what: String, check: (AppData) -> Boolean) {
        val until = System.currentTimeMillis() + 5_000
        while (!check(saved())) {
            assertTrue("Timed out waiting for $what", System.currentTimeMillis() < until)
            settle()
        }
    }

    private fun seen(text: String) = rule.onAllNodes(hasText(text), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun anActivityIsLoggedFromTodayInThreeTaps() {
        seed(AppData(setupDone = true, profile = Profile(name = "Sam Rao", startKg = 80.0), settings = Settings(sounds = false)))
        show { App(MutableStateFlow(null)) }
        // Today has three quick buttons now: no Photo, since Log food opens the camera choice itself.
        assertTrue(!seen("Photo"))
        tap("Activity")
        repeat(60) { rule.mainClock.advanceTimeByFrame() }
        settle()
        assertTrue(seen("Log activity"))
        tap("Run")
        rule.onNodeWithContentDescription("More minutes").performClick()
        settle()
        // The log button is pinned under the page, outside the scrolling list.
        rule.onNodeWithText("Log 35 min run").performClick()
        settle()
        repeat(60) { rule.mainClock.advanceTimeByFrame() }
        waitFor("the run") { d -> d.days[Day.today()]?.act?.any { it.type == "run" && it.min == 35 } == true }
        val run = saved().days.getValue(Day.today()).act.single()
        assertEquals("Run", run.name)
        assertEquals(app.fittrack.data.metKcal("run", "mod", 35, 80.0), run.kcal)
        // Back on Today, where it started.
        assertTrue(seen("Weigh in"))
    }

    @Test
    fun aMealOnTheFoodWidgetOpensLogFoodForThatMeal() {
        seed(AppData(setupDone = true, profile = Profile(name = "Sam Rao"), settings = Settings(sounds = false)))
        show { App(MutableStateFlow(ACTION_ADD_MEAL + "dinner")) }
        repeat(60) { rule.mainClock.advanceTimeByFrame() }
        settle()
        assertTrue(seen("Log food"))
        // The Food tab behind the sheet says Dinner too; the sheet's Dinner chip is the selected one.
        assertEquals(1, rule.onAllNodes(hasText("Dinner") and androidx.compose.ui.test.isSelected()).fetchSemanticsNodes().size)
    }

    @Test
    fun theSideMenuStaysClosedWhenTheAppOpensBeforeItsDataIsRead() {
        seed(AppData(setupDone = true, profile = Profile(name = "Sam Rao"), settings = Settings(sounds = false)))
        // On a cold start the first frames come before the saved data is read.
        val late = MutableStateFlow<AppData?>(null)
        rule.mainClock.autoAdvance = false
        rule.setContent { FitTheme(Settings()) { Surface(color = MaterialTheme.colorScheme.surface) { App(MutableStateFlow(null), late) } } }
        settle()
        late.value = saved()
        repeat(60) { rule.mainClock.advanceTimeByFrame() }
        settle()
        rule.onNodeWithText("Exercise library").assertIsNotDisplayed()
        rule.onNodeWithText("Backup and restore").assertIsNotDisplayed()
        rule.onAllNodesWithContentDescription("Open menu").onFirst().assertIsDisplayed()
    }

    @Test
    fun theAppExitsPageOpensFromAboutAndCopiesItsDetails() {
        seed(AppData(setupDone = true, profile = Profile(name = "Sam Rao"), settings = Settings(sounds = false)))
        show { App(MutableStateFlow(null)) }
        rule.onAllNodesWithContentDescription("Open menu").onFirst().performClick()
        repeat(60) { rule.mainClock.advanceTimeByFrame() }
        settle()
        rule.onNodeWithText("About").performClick()
        repeat(60) { rule.mainClock.advanceTimeByFrame() }
        settle()
        tap("App exits")
        repeat(60) { rule.mainClock.advanceTimeByFrame() }
        settle()
        assertTrue(seen("Recent exits"))
        tap("Copy details")
        assertTrue(seen("Copied"))
        val clip = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>().getSystemService(android.content.ClipboardManager::class.java).primaryClip
        assertTrue(clip?.getItemAt(0)?.text.toString().startsWith("FitTrack"))
    }

    @Test
    fun theSideMenuOpensThePagesThatAreNotTabs() {
        seed(AppData(setupDone = true, profile = Profile(name = "Sam Rao"), settings = Settings(sounds = false)))
        show { App(MutableStateFlow(null)) }
        fun openMenu() {
            rule.onAllNodesWithContentDescription("Open menu").onFirst().performClick()
            repeat(60) { rule.mainClock.advanceTimeByFrame() }
            settle()
        }
        // The profile picture is gone from the tabs: the menu holds the profile and everything else.
        openMenu()
        rule.onNodeWithText("Exercise library").assertIsDisplayed()
        rule.onNodeWithText("Backup and restore").assertIsDisplayed()
        rule.onNodeWithText("Exercise library").performClick()
        repeat(60) { rule.mainClock.advanceTimeByFrame() }
        settle()
        rule.onNodeWithContentDescription("Back").assertIsDisplayed()
        rule.onNodeWithText("Exercise library").assertIsNotDisplayed()
        // Back returns to the tab, and the menu opens from there again.
        rule.onNodeWithContentDescription("Back").performClick()
        repeat(60) { rule.mainClock.advanceTimeByFrame() }
        settle()
        openMenu()
        rule.onNodeWithText("Settings").assertIsDisplayed()
        rule.onNodeWithText("Settings").performClick()
        repeat(60) { rule.mainClock.advanceTimeByFrame() }
        settle()
        assertTrue(seen("Appearance"))
        // The other tabs have the menu button too.
        rule.onNodeWithContentDescription("Back").performClick()
        repeat(60) { rule.mainClock.advanceTimeByFrame() }
        settle()
        rule.onNodeWithText("Food").performClick()
        settle()
        openMenu()
        rule.onNodeWithText("Sam Rao").assertIsDisplayed()
    }

    @Test
    fun anExerciseEndsThenTheNextWaitsForStart() {
        val w = applyProgram(WorkoutState(), "beginner", null)
        val first = liftsOf(w, "A", today).first()
        val second = liftsOf(w, "A", today)[1]
        seed(AppData(setupDone = true, workout = focusOn(w, "A", first.id, today), settings = Settings(timeSets = false, sounds = false)))
        show { WorkoutScreen(it, SnackbarHostState()) }

        // Sets in the middle of the exercise start a rest by themselves.
        tap("Log set")
        waitFor("set 1") { progressOf(it.workout, "A").sets[first.id] == 1 }
        assertTrue("rest after set 1", saved().workout.restEnd != null)
        tap("Skip rest")
        waitFor("rest skipped") { it.workout.restEnd == null }
        repeat(first.sets - 1) { k ->
            tap("Log set")
            waitFor("set ${k + 2}") { progressOf(it.workout, "A").sets[first.id] == k + 2 }
            if (k < first.sets - 2) { tap("Skip rest"); waitFor("rest skipped") { it.workout.restEnd == null } }
        }

        // The last set: done, nothing running, the next one shown and waiting.
        waitFor("pause") { progressOf(it.workout, "A").hold == first.id }
        assertNull(saved().workout.restEnd)
        assertNull(saved().workout.setStart)
        assertTrue("shows the finished exercise", seen("DONE"))
        assertTrue("offers the next one", seen("Start ${second.name}"))

        // Rest first, then start: the pause ends and the next exercise is up.
        tap("Rest 1:30 first", substring = true)
        waitFor("rest first") { it.workout.restEnd != null && progressOf(it.workout, "A").hold == first.id }
        tap("Start ${second.name}")
        waitFor("next started") { progressOf(it.workout, "A").hold == null && it.workout.restEnd == null }
        assertTrue(seen("UP NEXT"))
        assertTrue(seen(second.name))
    }

    @Test
    fun aTimedMoveLogsItselfWhenTheCountdownEnds() {
        val w = applyProgram(WorkoutState(), "bw", null)
        val plank = liftsOf(w, "A", today).first { it.name == "Forearm plank" }
        // The countdown ended a moment ago, as if the phone had been in a pocket.
        val started = startTimedSet(focusOn(w, "A", plank.id, today), 30, now = System.currentTimeMillis() - 40_000)
        seed(AppData(setupDone = true, workout = started, settings = Settings(sounds = false)))
        show { WorkoutScreen(it, SnackbarHostState()) }
        waitFor("the plank to log itself") { progressOf(it.workout, "A").sets[plank.id] == 1 }
        val log = progressOf(saved().workout, "A").logs.getValue(plank.id).single()
        assertEquals(30, log.reps)
        assertEquals(30, log.sec)
        assertNull(saved().workout.setStart)
    }

    @Test
    fun aTimedMoveCountsDownAfterGetReady() {
        val w = applyProgram(WorkoutState(), "bw", null)
        val plank = liftsOf(w, "A", today).first { it.name == "Forearm plank" }
        seed(AppData(setupDone = true, workout = focusOn(w, "A", plank.id, today), settings = Settings(sounds = false)))
        show { WorkoutScreen(it, SnackbarHostState()) }
        assertTrue(seen("SECONDS"))
        assertTrue("no weight for a plank", !seen("KG"))
        tap("Start 30 s")
        waitFor("countdown") { it.workout.setStart != null && it.workout.setEnd != null }
        assertTrue(seen("GET READY"))
        val d = saved().workout
        assertEquals(30_000L, d.setEnd!! - d.setStart!!)
        tap("Stop timer")
        waitFor("stopped") { it.workout.setStart == null }
        assertEquals(null, progressOf(saved().workout, "A").sets[plank.id])
    }

    @Test
    fun aReadyMadePlanReplacesTheWorkouts() {
        seed(AppData(setupDone = true))
        show { ProgramsScreen(it, SnackbarHostState()) }
        tap("Bodyweight")
        tap("Bodyweight full body")
        assertTrue("shows its workouts first", seen("Bodyweight A") && seen("Bodyweight B"))
        rule.onAllNodesWithText("Use this plan")[0].performClick()
        settle()
        waitFor("the plan") { plansOf(it.workout).map { p -> p.name } == listOf("Bodyweight A", "Bodyweight B") }
        assertEquals(mapOf(1 to "A", 3 to "B", 5 to "A"), saved().workout.schedule)
    }

    @Test
    fun myOwnWorkoutGetsItsDaysSupersetsAndFinisherInTheEditor() {
        // A new workout of my own with three exercises, and the plan following set days.
        var w = applyProgram(WorkoutState(), "ab", listOf(1, 3, 5))
        val (withMine, mine) = app.fittrack.data.addPlan(w, "Arms and abs")
        w = app.fittrack.data.addCustom(app.fittrack.data.addCustom(app.fittrack.data.addCustom(withMine, mine, "Curl", 3, "10", 6.0), mine, "Dips", 3, "10", 0.0), mine, "Plank", 3, "30 s", 0.0)
        seed(AppData(setupDone = true, workout = w, settings = Settings(sounds = false)))
        show { app.fittrack.ui.PlanScreen(it, SnackbarHostState(), mine) }

        // Days: Tuesday and Saturday, then Monday taken over from workout A.
        rule.onNode(hasContentDescription("Tuesday")).performClick(); settle()
        rule.onNode(hasContentDescription("Saturday")).performClick(); settle()
        waitFor("two days") { app.fittrack.data.daysOf(it.workout, mine) == listOf(2, 6) }
        rule.onNode(hasContentDescription("Monday, now Workout A")).performClick(); settle()
        waitFor("Monday moved") { app.fittrack.data.daysOf(it.workout, mine) == listOf(1, 2, 6) && it.workout.schedule[1] == mine }

        // Supersets: join curl and dips, then dips and plank, then split them again.
        bringUp(hasContentDescription("Superset Curl with Dips"))
        rule.onNode(hasContentDescription("Superset Curl with Dips")).performScrollTo().performClick(); settle()
        waitFor("a superset") { liftsOf(it.workout, mine, today).let { l -> l[0].group != null && l[0].group == l[1].group && l[2].group == null } }
        assertTrue(seen("Superset"))
        bringUp(hasContentDescription("Superset Dips with Plank"))
        rule.onNode(hasContentDescription("Superset Dips with Plank")).performScrollTo().performClick(); settle()
        waitFor("a tri-set") { liftsOf(it.workout, mine, today).map { l -> l.group }.toSet().size == 1 }
        assertTrue(seen("Tri-set"))
        bringUp(hasContentDescription("Split Curl and Dips"))
        rule.onNode(hasContentDescription("Split Curl and Dips")).performScrollTo().performClick(); settle()
        waitFor("split") { liftsOf(it.workout, mine, today).let { l -> l[0].group == null && l[1].group != null && l[1].group == l[2].group } }

        // Finisher: chosen by what it is.
        tap("Plank, mountain climbers, bicycle crunches")
        waitFor("finisher") { app.fittrack.data.planOf(it.workout, mine)?.finisher == "core" }
        tap("None")
        waitFor("no finisher") { app.fittrack.data.planOf(it.workout, mine)?.finisher == null }
    }

    @Test
    fun aDayOfTheWeekCanBeGivenAWorkoutOrRest() {
        seed(AppData(setupDone = true, workout = applyProgram(WorkoutState(), "ppl", listOf(1, 3, 5)), settings = Settings(sounds = false)))
        show { app.fittrack.ui.PlanScreen(it, SnackbarHostState(), null) }
        rule.onNode(hasContentDescription("Tuesday, rest")).performClick(); settle()
        rule.onAllNodesWithText("Legs").onLast().performClick(); settle()
        waitFor("Tuesday is legs") { it.workout.schedule[2] == "C" }
        rule.onNode(hasContentDescription("Monday, Push")).performClick(); settle()
        rule.onNodeWithText("Rest").performClick(); settle()
        waitFor("Monday rests") { it.workout.schedule[1] == null }
        // Every day in turn: no set days to pick, and the row shows the order.
        tap("Every day")
        waitFor("rotation") { !it.workout.scheduleOn }
        assertTrue("no day pickers", rule.onAllNodes(hasContentDescription("Wednesday")).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun eachKindOfPlanIsListedUnderItsKit() {
        seed(AppData(setupDone = true))
        show { ProgramsScreen(it, SnackbarHostState()) }
        assertTrue(seen("Push / Pull / Legs"))
        tap("Core")
        assertTrue(seen("Core strength"))
        assertTrue(!seen("Push / Pull / Legs"))
        tap("Bodyweight")
        assertTrue(seen("HIIT circuits"))
    }

    @Test
    fun dishWidthsAreSavedAsTheyAreTypedAndASlipSavesNone() {
        seed(AppData(setupDone = true, settings = Settings(sounds = false)))
        show { d -> app.fittrack.ui.SettingsScreen(d, SnackbarHostState(), "food") }
        fun type(field: String, v: String) {
            rule.onNode(hasText(field) and hasSetTextAction()).performTextReplacement(v)
            settle()
        }
        type("Plate", "26")
        type("Bowl", "12")
        waitFor("both widths") { it.settings.dishes == Dishes(plateCm = 26, bowlCm = 12) }
        type("Plate", "2")
        waitFor("no plate for 2 cm") { it.settings.dishes == Dishes(bowlCm = 12) }
        type("Plate", "")
        type("Bowl", "")
        waitFor("nothing saved") { it.settings.dishes == Dishes() }
    }

    /** Opens Log food with the camera, over a Gemini that records what it's sent and always answers with one roti. */
    private fun logByPhoto(d: AppData, sent: MutableList<String>, camera: FakeCamera) {
        this.camera = camera
        Gemini.reset()
        Gemini.transport = object : GeminiTransport {
            override fun generate(model: String, key: String, body: String, timeoutMs: Int): Reply {
                sent += body
                return Reply(200, """{"candidates":[{"content":{"parts":[{"text":"{\"title\":\"Roti\",\"items\":[{\"name\":\"Roti\",\"kcal\":120}]}"}]}}]}""")
            }
            override fun listModels(key: String) = Reply(500, "")
        }
        seed(d)
        show { x ->
            camera.Provide {
                Column(Modifier.verticalScroll(rememberScrollState())) { FoodPane(x, today, true, "lunch", MainScope(), SnackbarHostState()) {} }
            }
        }
        waitToSee("Your meal photo")
    }

    private fun shown(what: String) = rule.onAllNodesWithContentDescription(what).fetchSemanticsNodes().isNotEmpty()

    private var camera: FakeCamera? = null

    private fun waitToSee(what: String) {
        val until = System.currentTimeMillis() + 10_000
        while (!shown(what)) { assertTrue("Never saw $what: ${camera?.trouble()}", System.currentTimeMillis() < until); settle() }
    }

    private fun estimate(sent: List<String>): JSONArray {
        val n = sent.size
        tap("Estimate with Gemini", substring = true)
        val until = System.currentTimeMillis() + 10_000
        while (sent.size == n || !seen("Log it")) { assertTrue("No estimate", System.currentTimeMillis() < until); settle() }
        return JSONObject(sent.last()).getJSONArray("contents").getJSONObject(0).getJSONArray("parts")
    }

    private val hungry = AppData(setupDone = true, apiKey = "k", settings = Settings(sounds = false))

    @Test
    fun aSidePhotoAndDishWidthsGoToGeminiWithTheMeal() {
        val transport = Gemini.transport
        try {
            val sent = mutableListOf<String>()
            val camera = FakeCamera(rule.activity)
            logByPhoto(hungry.copy(settings = hungry.settings.copy(dishes = Dishes(thaliCm = 31))), sent, camera)
            tap("Add side photo", substring = true)
            waitToSee("Your side photo")
            assertEquals(listOf("meal.jpg", "side.jpg"), camera.shots)
            assertTrue(!seen("  Add side photo"))
            val parts = estimate(sent)
            assertEquals("the prompt and two photos", 3, parts.length())
            assertTrue(parts.getJSONObject(0).getString("text").contains("thali 31 cm"))
            val photos = (1..2).map { parts.getJSONObject(it).getJSONObject("inline_data").getString("data") }
            assertTrue("two different photos", photos[0] != photos[1])
        } finally {
            Gemini.transport = transport
        }
    }

    @Test
    fun withoutASidePhotoOnlyTheMealIsSent() {
        val transport = Gemini.transport
        try {
            val sent = mutableListOf<String>()
            val camera = FakeCamera(rule.activity)
            logByPhoto(hungry, sent, camera)
            // A side photo can come from the gallery, and be taken off again.
            rule.onNodeWithContentDescription("Side photo from gallery").performClick()
            waitToSee("Your side photo")
            assertEquals(1, camera.picks)
            rule.onNodeWithContentDescription("Remove side photo").performClick()
            settle()
            assertTrue(!shown("Your side photo") && shown("Your meal photo"))
            val parts = estimate(sent)
            assertEquals("the prompt and one photo", 2, parts.length())
            assertTrue(!parts.getJSONObject(0).getString("text").contains("two photos"))
        } finally {
            Gemini.transport = transport
        }
    }

    @Test
    fun removingTheMealPhotoRemovesItsSidePhotoToo() {
        val transport = Gemini.transport
        try {
            logByPhoto(hungry, mutableListOf(), FakeCamera(rule.activity))
            tap("Add side photo", substring = true)
            waitToSee("Your side photo")
            rule.onNodeWithContentDescription("Remove photo").performClick()
            settle()
            assertTrue(!shown("Your meal photo") && !shown("Your side photo"))
            // The next meal starts without the last one's side photo.
            tap("Camera")
            waitToSee("Your meal photo")
            assertTrue(!shown("Your side photo"))
        } finally {
            Gemini.transport = transport
        }
    }

    private fun press(label: String) {
        bringUp(hasContentDescription(label))
        rule.onAllNodesWithContentDescription(label).onFirst().performClick()
        settle()
    }

    private fun frames() { repeat(60) { rule.mainClock.advanceTimeByFrame() }; settle() }

    /** "Push day": bench 3 × 8–10 at 20 kg, then a plank. */
    private fun pushDay() = WorkoutState(programOn = false, plans = listOf(app.fittrack.data.WorkoutPlan("A", "Push day", listOf(
        app.fittrack.data.Lift("bp", "Bench press", 3, "8–10", 20.0, rest = 90),
        app.fittrack.data.Lift("pl", "Plank", 2, "30 s", 0.0, rest = 60),
    ), warmup = false)))

    @Test
    fun setsAreTickedInAnyOrderInTheListAndChangesAreSavedOnFinishing() {
        seed(AppData(setupDone = true, workout = pushDay(), settings = Settings(timeSets = false, sounds = false)))
        show { WorkoutScreen(it, SnackbarHostState()) }
        tap("List")
        waitFor("the list") { it.settings.workoutList }

        // The third set first, then the open one with 2 kg more.
        press("Mark set 3 of 3 done")
        waitFor("set 3") { app.fittrack.data.doneRows(progressOf(it.workout, "A"), "bp") == listOf(2) }
        assertTrue("a rest starts", saved().workout.restEnd != null)
        press("Skip rest")
        waitFor("rest skipped") { it.workout.restEnd == null }
        press("More kg"); press("More kg")
        tap("Done")
        waitFor("set 1") { app.fittrack.data.logOf(progressOf(it.workout, "A"), "bp", 1)?.kg == 22.0 }
        assertEquals(20.0, app.fittrack.data.logOf(progressOf(saved().workout, "A"), "bp", 3)!!.kg, 1e-9)

        // Take the third one back, do the rest at 22 kg, and add a set.
        press("Set 3 of 3 done")
        waitFor("set 3 undone") { progressOf(it.workout, "A").sets["bp"] == 1 }
        tap("Done")
        waitFor("set 2") { progressOf(it.workout, "A").sets["bp"] == 2 }
        tap("Set")
        waitFor("a fourth set") { liftsOf(it.workout, "A", today).first().sets == 4 }
        tap("Done")
        waitFor("set 3 again") { progressOf(it.workout, "A").sets["bp"] == 3 }

        tap("Finish")
        frames()
        assertTrue(seen("Save to Push day?"))
        assertTrue(seen("20 kg to 22 kg"))
        assertTrue(seen("3 sets to 4 sets"))
        rule.onNodeWithText("Save changes").performClick()
        waitFor("the finished workout") { it.workout.sessions.size == 1 }
        val next = liftsOf(saved().workout, "A", Day.add(today, 1)).first()
        assertEquals(22.0, next.kg, 1e-9)
        assertEquals(4, next.sets)
    }

    @Test
    fun aSetsTypeIsChangedFromItsBadge() {
        seed(AppData(setupDone = true, workout = pushDay(), settings = Settings(timeSets = false, sounds = false, workoutList = true)))
        show { WorkoutScreen(it, SnackbarHostState()) }
        press("Set 1 of 3")
        frames()
        rule.onNodeWithText("Warm-up").performClick()
        waitFor("a warm-up set") { app.fittrack.data.rowAt(liftsOf(it.workout, "A", today).first(), 1).type == app.fittrack.data.SetType.Warmup }
        frames()
        assertTrue(seen("W"))
        assertTrue("the plan is untouched", plansOf(saved().workout).first().lifts.first().rows == null)
    }

    @Test
    fun aTimedSetCountsDownInTheList() {
        seed(AppData(setupDone = true, workout = pushDay(), settings = Settings(timeSets = false, sounds = false, workoutList = true)))
        show { WorkoutScreen(it, SnackbarHostState()) }
        tap("Plank")
        waitFor("the plank is up") { progressOf(it.workout, "A").focus == "pl" }
        tap("Start 30 s")
        waitFor("countdown") { it.workout.setEnd != null }
        assertTrue(seen("Get ready"))
        tap("Stop")
        waitFor("stopped") { it.workout.setStart == null }
        // Started again and left alone: over by now, so it logs itself.
        seed(saved().copy(workout = startTimedSet(saved().workout, 30, now = System.currentTimeMillis() - 40_000)))
        waitFor("the plank to log itself") { progressOf(it.workout, "A").sets["pl"] == 1 }
        assertEquals(30, app.fittrack.data.logOf(progressOf(saved().workout, "A"), "pl", 1)!!.sec)
    }

    @Test
    fun setsGetTheirOwnTargetsInThePlan() {
        seed(AppData(setupDone = true, workout = pushDay(), settings = Settings(sounds = false)))
        show { app.fittrack.ui.PlanScreen(it, SnackbarHostState(), "A", "bp") }
        press("Set 2 of 3, 20 kg. Change")
        frames()
        press("More kg")
        rule.onNodeWithText("Save").performClick()
        waitFor("set 2 at 21 kg") { d -> plansOf(d.workout).first().lifts.first().rows?.map { it.kg } == listOf(null, 21.0, null) }
        frames()
        press("Set 1 of 3, 8–10 reps. Change")
        frames()
        press("More to")
        rule.onNodeWithText("Same for all sets").performClick()
        waitFor("one target for all") { d -> plansOf(d.workout).first().lifts.first().let { it.rows == null && it.reps == "8–11" } }
        frames()
        tap("Add set")
        waitFor("four sets") { d -> plansOf(d.workout).first().lifts.first().sets == 4 }
        press("More rest")
        waitFor("more rest") { d -> plansOf(d.workout).first().lifts.first().rest == 105 }
    }
}
