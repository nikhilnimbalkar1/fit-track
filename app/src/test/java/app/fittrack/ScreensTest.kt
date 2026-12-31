package app.fittrack

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import app.fittrack.anim.AnimColors
import app.fittrack.anim.Anims
import app.fittrack.anim.drawAnim
import app.fittrack.anim.poseAt
import app.fittrack.data.Activity
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.DayLog
import app.fittrack.data.ExerciseDb
import app.fittrack.data.Food
import app.fittrack.data.FoodDb
import app.fittrack.data.FoodItem
import app.fittrack.data.LiftLog
import app.fittrack.data.Profile
import app.fittrack.data.Progress
import app.fittrack.data.Regular
import app.fittrack.data.SavedMeal
import app.fittrack.data.Session
import app.fittrack.data.SetLog
import app.fittrack.data.Settings
import app.fittrack.data.Tip
import app.fittrack.data.Tips
import app.fittrack.data.Weigh
import app.fittrack.data.WorkoutState
import app.fittrack.data.weekStart
import app.fittrack.ui.App
import app.fittrack.ui.CoachScreen
import app.fittrack.ui.ProfileScreen
import app.fittrack.ui.TodayScreen
import app.fittrack.data.Store
import kotlinx.coroutines.flow.MutableStateFlow
import app.fittrack.ui.ExerciseScreen
import app.fittrack.ui.FitTheme
import app.fittrack.ui.FoodScreen
import app.fittrack.ui.GoalsScreen
import app.fittrack.ui.LibraryScreen
import app.fittrack.ui.ProgressScreen
import app.fittrack.ui.ReportScreen
import app.fittrack.ui.SettingsScreen
import app.fittrack.ui.WorkoutScreen
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import app.fittrack.data.Dishes
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import org.junit.Before
import org.junit.Rule
import androidx.compose.foundation.layout.padding
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Renders each screen with sample data into PNGs, to look at the layouts. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w384dp-h1500dp-xxhdpi")
class ScreensTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val today = Day.today()
    private val now = System.currentTimeMillis()
    private val ctx: android.content.Context get() = androidx.test.core.app.ApplicationProvider.getApplicationContext()

    @Before
    fun preload() = runBlocking {
        Anims.load(rule.activity)
        ExerciseDb.load(rule.activity)
        FoodDb.load(rule.activity)
        Unit
    }

    private fun day(n: Int) = Day.add(today, n.toLong())

    private fun sample(): AppData {
        val days = mutableMapOf<String, DayLog>()
        days[today] = DayLog(
            food = listOf(
                Food(1, "Poha with peanuts and chai", 420, 11, 62, 14, "breakfast", now - 8 * 3600_000L, listOf(FoodItem("Poha", "1 plate, about 200 g", 330, 7, 55, 10), FoodItem("Chai with sugar", "1 cup", 90, 4, 7, 4))),
                Food(5, "Boiled egg", 144, 13, 1, 10, "breakfast", now - 8 * 3600_000L + 1),
                Food(2, "Dal, rice and 2 chapatis", 610, 21, 96, 15, "lunch", now - 4 * 3600_000L),
                Food(3, "Greek yogurt", 120, 15, 8, 3, "snack", now - 3600_000L),
            ),
            act = listOf(Activity(4, "walk", "Evening walk", 35, "mod", 120, now - 1800_000L)),
            water = 5,
        )
        for (i in 1..6) days[day(-i)] = DayLog(food = listOf(Food(10L + i, "Day food", 1700 + i * 90, 110 + i * 4, 200, 60, "lunch", 0)), water = 6 + i % 3)
        val noise = listOf(0.3, -0.2, 0.4, -0.1, 0.0, 0.5, -0.3, 0.2, -0.4, 0.1)
        val weights = (0..34 step 2).map { k -> Weigh(day(-34 + k), 93.0 - k * 0.055 + noise[k / 2 % noise.size]) }
        fun s(daysAgo: Int, letter: String, kg: Double, reps: Int) = Session(
            day(-daysAgo), letter, 50, 22, 4, now - daysAgo * 86_400_000L,
            if (letter == "A") listOf(LiftLog("gs", "Goblet squat", List(4) { SetLog(reps, kg + 2, 38 + daysAgo) }), LiftLog("bp", "Flat bench press", List(4) { SetLog(reps - 1, kg, 30 + daysAgo * 2) }))
            else listOf(LiftLog("rdl", "Romanian deadlift", List(4) { SetLog(reps, kg + 2) })),
            week = 2,
        )
        return AppData(
            days = days,
            weights = weights,
            regulars = listOf(Regular(20, "Greek yogurt", 120, 15, 8, 3), Regular(21, "Boiled eggs ×2", 156, 13, 1, 11)),
            meals = listOf(SavedMeal(30, "Usual breakfast", listOf(FoodItem("Poha", "", 270, 5, 43, 9), FoodItem("Chai with sugar", "", 90, 3, 13, 3)))),
            profile = Profile(name = "Sam Rao", sex = "m", age = 31),
            workout = WorkoutState(
                letter = "A",
                programStart = day(-10),
                progress = mapOf(
                    "A" to Progress(
                        warm = setOf("wu1", "wu2", "wu3", "wu4", "wu5"), sets = mapOf("gs" to 4, "bp" to 2), startedAt = now - 25 * 60_000L,
                        logs = mapOf("gs" to List(4) { SetLog(10, 12.0) }, "bp" to listOf(SetLog(9, 10.0), SetLog(8, 10.0))),
                    ),
                ),
                kg = mapOf("gs" to 12.0),
                suggest = mapOf("row" to 11.0),
                sessions = listOf(s(13, "A", 8.0, 8), s(11, "A", 8.0, 10), s(9, "A", 10.0, 8), s(7, "B", 10.0, 9), s(5, "A", 10.0, 9), s(3, "B", 10.0, 10), s(1, "A", 10.0, 10)),
            ),
            tips = Tips("day:$today", "You have 920 kcal and 98 g protein left for the evening.", listOf(Tip("Protein-first dinner", "Have 150 g paneer bhurji with 2 rotis and a cucumber salad."), Tip("Skip the second chai", "Swap it for green tea and save about 90 kcal."), Tip("Walk after dinner", "A 20-minute walk helps you stay under target.")), now),
            apiKey = "test-key",
            setupDone = true,
        )
    }

    private fun shot(name: String, settings: Settings = Settings(), act: () -> Unit = {}, content: @Composable () -> Unit) {
        rule.mainClock.autoAdvance = false
        rule.setContent { FitTheme(settings) { Surface(color = MaterialTheme.colorScheme.surface) { content() } } }
        repeat(3) { rule.mainClock.advanceTimeByFrame() }
        act()
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        val out = File("build/shots").apply { mkdirs() }
        File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val texts = visibleTexts()
        File(out, "$name.txt").writeText(texts.joinToString("\n"))
        checkCopy(name, texts)
    }

    /**
     * The app's text rules, on every screen: no "a · b · c" strings, and no sentences of explanation. Only screens
     * whose job is to show written content (how-to steps, the coach's and the report's tips, a plan's exercise lists)
     * may have long lines.
     */
    private fun checkCopy(name: String, texts: List<String>) {
        val dotted = texts.filter { " · " in it }
        assertTrue("$name has dotted text: $dotted", dotted.isEmpty())
        val prose = setOf("18-exercise", "19-report", "20-coach", "44-program-details")
        // What the person or Gemini wrote is content, not the app's own words.
        val written = sample().tips?.let { t -> setOf(t.headline) + t.tips.flatMap { listOf(it.title, it.text) } }.orEmpty()
        if (name !in prose) {
            val long = texts.filter { it.length > 48 && it !in written }
            assertTrue("$name has long text: $long", long.isEmpty())
        }
    }

    /** Every piece of text on screen (dialogs too), one per line, in layout order. */
    private fun visibleTexts(): List<String> =
        rule.onAllNodes(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.Text), useUnmergedTree = true)
            .fetchSemanticsNodes(atLeastOneRootRequired = false)
            .flatMap { n -> n.config[androidx.compose.ui.semantics.SemanticsProperties.Text].map { it.text } }

    @Test fun app() {
        runBlocking { Store.update(rule.activity) { sample() } }
        shot("00-app-today") { App(MutableStateFlow(null)) }
    }
    @Test fun todayDark() = shot("01-today-dark", Settings(theme = "orange", mode = "dark")) { TodayScreen(sample(), SnackbarHostState()) }
    @Test fun workout() = shot("02-workout") { WorkoutScreen(sample(), SnackbarHostState()) }
    @Test fun workoutRestDark() = shot("03-workout-rest-dark", Settings(theme = "forest", mode = "dark")) {
        val d = sample()
        WorkoutScreen(d.copy(workout = d.workout.copy(restEnd = now + 75_000, restStart = now - 45_000, restLabel = "Flat bench press, set 3 of 4")), SnackbarHostState())
    }
    @Test fun workoutRestLight() = shot("58-workout-rest") {
        val d = sample()
        WorkoutScreen(d.copy(workout = d.workout.copy(restEnd = now + 40_000, restStart = now - 50_000, restLabel = "Flat bench press, set 3 of 4")), SnackbarHostState())
    }
    @Test fun workoutRingDark() = shot("59-workout-ring-dark", Settings(mode = "dark")) { WorkoutScreen(sample(), SnackbarHostState()) }
    @Test fun workoutRingEmber() = shot("66-workout-ring-ember", Settings(theme = "orange", mode = "dark")) { WorkoutScreen(sample(), SnackbarHostState()) }
    @Test fun workoutRingEmberLight() = shot("67-workout-ring-ember-light", Settings(theme = "orange")) {
        val d = sample()
        val w = app.fittrack.data.focusOn(app.fittrack.data.applyProgram(d.workout, "bw", null), "A", "t_bwa_plank", today)
        WorkoutScreen(d.copy(workout = app.fittrack.data.startTimedSet(w, 45, now - 30_000)), SnackbarHostState())
    }
    @Test fun drawer() = shot("60-side-menu") { app.fittrack.ui.AppDrawer(sample(), "coach") {} }
    @Test fun drawerDark() = shot("61-side-menu-dark", Settings(theme = "ocean", mode = "dark")) { app.fittrack.ui.AppDrawer(sample(), null) {} }
    private fun stepsOnPhone() {
        val sm = rule.activity.getSystemService(android.hardware.SensorManager::class.java)
        org.robolectric.Shadows.shadowOf(sm).addSensor(org.robolectric.shadows.ShadowSensor.newInstance(android.hardware.Sensor.TYPE_STEP_COUNTER))
        org.robolectric.Shadows.shadowOf(rule.activity.application).grantPermissions(android.Manifest.permission.ACTIVITY_RECOGNITION)
    }
    private fun walked(d: AppData) = d.copy(steps = app.fittrack.data.StepState(
        on = true, goal = 8000, toCalories = true, day = today, base = 120_000, last = 126_240,
        days = (1..6).associate { day(-it) to listOf(9120, 4310, 8410, 11020, 7350, 6080)[it - 1] },
    ))
    @Test fun todaySteps() { stepsOnPhone(); shot("62-today-steps") { TodayScreen(walked(sample()), SnackbarHostState()) } }
    @Test fun todayStepsOff() { stepsOnPhone(); shot("63-today-steps-off", Settings(mode = "dark")) { TodayScreen(sample(), SnackbarHostState()) } }
    @Test fun progressBody() { stepsOnPhone(); shot("64-progress-body") { ProgressScreen(walked(sample()), SnackbarHostState(), start = "body") } }
    @Test fun progressStrengthDark() = shot("65-progress-strength-dark", Settings(theme = "berry", mode = "dark")) { ProgressScreen(sample(), SnackbarHostState(), start = "strength") }
    @Test fun workoutSetTimer() = shot("23-workout-set-timer") {
        val d = sample()
        WorkoutScreen(d.copy(workout = d.workout.copy(setStart = now - 34_000)), SnackbarHostState())
    }
    @Test fun progressStrength() = shot("24-progress-strength") { ProgressScreen(sample(), SnackbarHostState(), start = "strength") }
    @Test fun progressFood() = shot("103-progress-food") { ProgressScreen(sample(), SnackbarHostState(), start = "food") }

    /** A year of weigh-ins on the way up to the goal: the charts show the years. */
    @Test fun progressGaining() = shot("104-progress-gaining", Settings(mode = "dark")) {
        val d = sample()
        ProgressScreen(d.copy(profile = d.profile.copy(startKg = 60.0, goalKg = 70.0), weights = (0..60).map { Weigh(day(-6 * (60 - it)), 60 + it * 0.12) }), SnackbarHostState())
    }
    @Test fun history() = shot("100-history") { app.fittrack.ui.HistoryScreen(sample()) }
    @Test fun finishedWorkout() = shot("101-finished-workout") { sample().let { app.fittrack.ui.SessionScreen(it, SnackbarHostState(), it.workout.sessions.last().t) } }
    @Test fun finishedWorkoutDark() = shot("102-finished-workout-dark", Settings(mode = "dark")) { sample().let { app.fittrack.ui.SessionScreen(it, SnackbarHostState(), it.workout.sessions.last().t) } }
    @Test fun settingsWorkouts() = shot("25-settings-workouts") { SettingsScreen(sample(), SnackbarHostState(), "workouts") }
    @Test fun settingsAi() = shot("26-settings-ai") { SettingsScreen(sample(), SnackbarHostState(), "ai") }
    @Test fun workoutDeload() = shot("04-workout-deload", Settings(theme = "ocean")) {
        val d = sample()
        WorkoutScreen(d.copy(workout = d.workout.copy(programStart = day(-23), progress = emptyMap(), letter = "B")), SnackbarHostState())
    }
    @Test fun gate() = shot("90-gate") { app.fittrack.ui.GateScreen(sample().let { it.copy(workout = it.workout.copy(progress = emptyMap())) }, "Instagram", true, {}, {}, {}) }
    @Test fun gateDark() = shot("91-gate-dark", Settings(mode = "dark")) { app.fittrack.ui.GateScreen(sample(), "Instagram", true, {}, {}, {}) }
    @Test fun gateSquats() = shot("92-gate-squats") { app.fittrack.ui.GateSquats(6) {} }
    @Test fun gateWait() = shot("93-gate-wait") { app.fittrack.ui.GateWait(sample(), "Instagram", 18, {}, {}) }
    @Test @Config(qualifiers = ON_ITS_SIDE) fun gateSideways() = shot("109-gate-sideways") { app.fittrack.ui.GateScreen(sample(), "Instagram", true, {}, {}, {}) }
    @Test @Config(qualifiers = ON_ITS_SIDE) fun gateSquatsSideways() = shot("110-gate-squats-sideways") { app.fittrack.ui.GateSquats(6) {} }
    @Test @Config(qualifiers = ON_ITS_SIDE) fun gateWaitSideways() = shot("111-gate-wait-sideways") { app.fittrack.ui.GateWait(sample(), "Instagram", 18, {}, {}) }
    @Test fun settingsIgnore() = shot("94-settings-ignore") {
        SettingsScreen(sample().let { it.copy(settings = it.settings.copy(gateOn = true, gateApps = setOf("a", "b", "c"), lockOn = true)) }, SnackbarHostState(), "ignore")
    }
    @Test fun settingsIgnoreOffDark() = shot("95-settings-ignore-off-dark", Settings(mode = "dark")) { SettingsScreen(sample(), SnackbarHostState(), "ignore") }
    @Test fun food() = shot("05-food") { FoodScreen(sample(), SnackbarHostState(), null, {}) }
    @Test fun foodDark() = shot("06-food-dark", Settings(theme = "berry", mode = "dark", black = true)) { FoodScreen(sample(), SnackbarHostState(), null, {}) }
    @Test fun progress() = shot("07-progress") { ProgressScreen(sample(), SnackbarHostState()) }
    @Test fun profile() = shot("08-profile") { ProfileScreen(sample()) }
    @Test fun profileDark() = shot("09-profile-dark", Settings(theme = "slate", mode = "dark")) { ProfileScreen(sample()) }
    @Test fun goals() = shot("10-goals") { GoalsScreen(sample(), SnackbarHostState()) }
    @Test fun settings() = shot("11-settings") { SettingsScreen(sample(), SnackbarHostState(), null) }
    @Test fun settingsAppearance() = shot("12-settings-appearance") { SettingsScreen(sample(), SnackbarHostState(), "appearance") }
    @Test fun settingsNotifications() = shot("13-settings-notifications", Settings(mode = "dark")) { SettingsScreen(sample().let { it.copy(settings = it.settings.copy(remindMeals = true, remindWater = true)) }, SnackbarHostState(), "notifications") }
    @Test fun settingsFood() = shot("14-settings-food") { SettingsScreen(sample(), SnackbarHostState(), "food") }
    @Test fun settingsBackup() = shot("15-settings-backup") { SettingsScreen(sample(), SnackbarHostState(), "backup") }
    @Test fun settingsAbout() = shot("16-settings-about") { SettingsScreen(sample(), SnackbarHostState(), "about") }

    @Test fun appExits(): Unit {
        val am = org.robolectric.Shadows.shadowOf(ctx.getSystemService(android.app.ActivityManager::class.java))
        listOf(android.app.ApplicationExitInfo.REASON_USER_REQUESTED to "remove task", android.app.ApplicationExitInfo.REASON_CRASH to "crash", android.app.ApplicationExitInfo.REASON_LOW_MEMORY to "")
            .forEachIndexed { i, (r, why) ->
                am.addApplicationExitInfo(org.robolectric.shadows.ShadowActivityManager.ApplicationExitInfoBuilder.newBuilder()
                    .setProcessName(ctx.packageName).setReason(r).setTimestamp(now - i * 3_600_000L).setDescription(why).build())
            }
        app.fittrack.system.Crashes.record(ctx, IllegalStateException("Can't write to the backup folder"), "Error, kept running")
        shot("69-app-exits") { SettingsScreen(sample(), SnackbarHostState(), "exits") }
    }
    @Test fun library() = shot("17-library") { LibraryScreen(sample(), SnackbarHostState(), emptyList()) }
    @Test fun exercise() = shot("18-exercise") { ExerciseScreen(sample(), SnackbarHostState(), "Dumbbell_Bench_Press", listOf("swap", "bp", "Flat bench press")) }
    @Test fun report() = shot("19-report") { ReportScreen(sample(), weekStart(day(-7))) }
    @Test fun coach() = shot("20-coach") { CoachScreen(sample()) }
    @Test fun workoutDone() = shot("21-workout-done") {
        val d = sample()
        WorkoutScreen(d.copy(workout = d.workout.copy(letter = "B", due = day(1), progress = emptyMap(), sessions = d.workout.sessions + Session(today, "A", 51, 23, 5, now))), SnackbarHostState())
    }
    @Test fun firstRun() = shot("22-first-run") { TodayScreen(AppData(), SnackbarHostState()) }

    private fun planned(): AppData {
        val d = sample()
        var w = app.fittrack.data.materialize(d.workout)
        w = app.fittrack.data.renamePlan(w, "A", "Upper body")
        w = app.fittrack.data.renamePlan(w, "B", "Lower body")
        val (w2, id) = app.fittrack.data.addPlan(w, "Push day")
        w = app.fittrack.data.addCustom(w2, id, "Overhead press", 4, "6–8", 10.0, "standing_press", "Standing_Dumbbell_Press")
        w = app.fittrack.data.addCustom(w, id, "Push-ups", 3, "12–15", 0.0, "push_up", "Pushups")
        w = app.fittrack.data.setPlanWarmup(w, id, true)
        return d.copy(workout = w.copy(scheduleOn = true, schedule = mapOf(1 to "A", 3 to "B", 5 to id, 6 to "A")))
    }
    @Test fun setupWelcome() = shot("34-setup-welcome") { app.fittrack.ui.SetupScreen(AppData()) }
    @Test fun setupExisting() = shot("35-setup-existing", Settings(mode = "dark")) { app.fittrack.ui.SetupScreen(sample().copy(setupDone = false)) }
    @Test fun setupGoal() = shot("36-setup-goal") { app.fittrack.ui.SetupScreen(sample().copy(setupDone = false), startStep = 2) }
    @Test fun setupYou() = shot("105-setup-you") { app.fittrack.ui.SetupScreen(AppData(), startStep = 1) }
    @Test fun setupHabits() = shot("106-setup-habits") { app.fittrack.ui.SetupScreen(AppData(), startStep = 4) }
    @Test fun setupLook() = shot("107-setup-look", Settings(mode = "dark")) { app.fittrack.ui.SetupScreen(AppData(), startStep = 5) }
    @Test fun setupKey() = shot("108-setup-key") { app.fittrack.ui.SetupScreen(AppData(), startStep = 6) }
    @Test fun setupTraining() = shot("37-setup-training") { app.fittrack.ui.SetupScreen(AppData(), startStep = 3) }
    @Test fun setupDone() = shot("38-setup-tour", Settings(theme = "forest")) { app.fittrack.ui.SetupScreen(sample(), startStep = 7) }
    @Test fun planSuperset() = shot("39-plan-superset") {
        val d = planned()
        var w = app.fittrack.data.linkNext(d.workout, "C", app.fittrack.data.liftsOf(d.workout, "C", today).first().id)
        w = app.fittrack.data.addWarm(w, "C", app.fittrack.data.WARM_MOVES.first { it.name == "Plank" })
        app.fittrack.ui.PlanScreen(d.copy(workout = w), SnackbarHostState(), "C")
    }
    @Test fun workoutNoPlans() = shot("40-workout-empty") { WorkoutScreen(sample().let { it.copy(workout = app.fittrack.data.applyProgram(it.workout, "empty", null)) }, SnackbarHostState()) }
    @Test fun plan() = shot("27-plan") { app.fittrack.ui.PlanScreen(planned(), SnackbarHostState(), null) }
    @Test fun planEditor() = shot("28-plan-editor") { app.fittrack.ui.PlanScreen(planned(), SnackbarHostState(), "C") }
    @Test fun workoutRestDay() = shot("29-workout-rest-day", Settings(mode = "dark")) {
        val d = planned()
        WorkoutScreen(d.copy(workout = d.workout.copy(schedule = d.workout.schedule - app.fittrack.data.weekday(today), progress = emptyMap())), SnackbarHostState())
    }
    @Test fun workoutFocus() = shot("32-workout-focus", Settings(theme = "orange")) {
        val d = sample()
        WorkoutScreen(d.copy(workout = app.fittrack.data.focusOn(d.workout, "A", "row", today)), SnackbarHostState())
    }
    @Test fun workoutFinisher() = shot("33-workout-finisher", Settings(mode = "dark")) {
        val d = sample()
        WorkoutScreen(d.copy(workout = app.fittrack.data.focusOn(d.workout, "A", "fin", today).copy(finisherEnd = now + 300_000)), SnackbarHostState())
    }
    @Test fun workoutPicked() = shot("31-workout-picked") {
        val d = planned()
        WorkoutScreen(d.copy(workout = app.fittrack.data.pickWorkout(d.workout, "C", today)), SnackbarHostState())
    }

    /** Today's workout just after its first exercise is finished: it waits for the next to be started. */
    private fun held(d: AppData): app.fittrack.data.WorkoutState {
        var w = d.workout
        repeat(80) { if (app.fittrack.data.progressOf(w, "A").hold == null) w = app.fittrack.data.tick(w, "A", today) }
        return w
    }
    @Test fun workoutHeld() = shot("41-workout-held") { val d = sample(); WorkoutScreen(d.copy(workout = held(d)), SnackbarHostState()) }
    @Test fun workoutHeldRest() = shot("42-workout-held-rest", Settings(theme = "forest", mode = "dark")) {
        val d = sample(); WorkoutScreen(d.copy(workout = held(d).copy(restEnd = now + 60_000, restLabel = "Flat bench press")), SnackbarHostState())
    }
    @Test fun workoutCountdown() = shot("48-workout-countdown", Settings(theme = "ocean")) {
        val d = sample()
        val w = app.fittrack.data.focusOn(app.fittrack.data.applyProgram(d.workout, "bw", null), "A", "t_bwa_plank", today)
        WorkoutScreen(d.copy(workout = app.fittrack.data.startTimedSet(w, 45, now - 17_000)), SnackbarHostState())
    }
    @Test fun workoutGetReady() = shot("49-workout-get-ready", Settings(mode = "dark")) {
        val d = sample()
        val w = app.fittrack.data.applyProgram(d.workout, "hiit", null)
        WorkoutScreen(d.copy(workout = app.fittrack.data.startTimedSet(app.fittrack.data.focusOn(w, "A", "t_hia_jumpsquat", today), 40, now - 2_000)), SnackbarHostState())
    }
    @Test fun programs() = shot("43-programs") { app.fittrack.ui.ProgramsScreen(sample(), SnackbarHostState()) }
    @Test fun programDetails() = shot("44-program-details") {
        val p = app.fittrack.data.PROGRAMS.first { it.key == "split" }
        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.padding(androidx.compose.ui.unit.Dp(24f))) { app.fittrack.ui.ProgramDetails(p, p.days, {}, 2) }
    }
    @Test fun workoutBodyweight() = shot("45-workout-bodyweight", Settings(theme = "ocean")) {
        val d = sample()
        val w = app.fittrack.data.applyProgram(d.workout, "bw", null)
        WorkoutScreen(d.copy(workout = app.fittrack.data.focusOn(w, "A", "t_bwa_plank", today)), SnackbarHostState())
    }
    @Test fun planHome() = shot("46-plan-home", Settings(mode = "dark")) { app.fittrack.ui.PlanScreen(sample(), SnackbarHostState(), null) }
    @Test fun programsBodyweight() = shot("47-programs-bodyweight", Settings(theme = "berry")) {
        val d = sample(); app.fittrack.ui.SetupScreen(d.copy(setupDone = false), startStep = 3)
    }

    // Sheets and dialogs open in windows of their own: their pictures aren't taken, but their text is checked.
    @Test fun foodSheet() = shot("50-food-sheet") { app.fittrack.ui.FoodSheet(sample(), today, "lunch", kotlinx.coroutines.MainScope(), SnackbarHostState()) {} }

    private fun measured() = sample().let { it.copy(settings = it.settings.copy(dishes = Dishes(plateCm = 26, thaliCm = 31, bowlCm = 12))) }
    @Test fun settingsDishes() = shot("84-settings-dishes") { SettingsScreen(measured(), SnackbarHostState(), "food") }
    @Test fun settingsDishesDark() = shot("85-settings-dishes-dark", Settings(mode = "dark")) { SettingsScreen(measured(), SnackbarHostState(), "food") }

    /** Log food after the camera, and with [side] after its side photo too. */
    private fun foodPhotos(name: String, settings: Settings, side: Boolean) {
        val camera = FakeCamera(rule.activity)
        fun settle(what: String) {
            val until = System.currentTimeMillis() + 10_000
            while (rule.onAllNodes(androidx.compose.ui.test.hasContentDescription(what)).fetchSemanticsNodes().isEmpty()) {
                assertTrue("No $what: ${camera.trouble()}", System.currentTimeMillis() < until)
                Thread.sleep(40)
                androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                rule.mainClock.advanceTimeByFrame()
            }
        }
        shot(name, settings, act = {
            settle("Your meal photo")
            if (side) {
                rule.onNode(androidx.compose.ui.test.hasText("Add side photo", substring = true)).performClick()
                settle("Your side photo")
            }
            repeat(30) { rule.mainClock.advanceTimeByFrame() }
        }) {
            camera.Provide {
                androidx.compose.foundation.layout.Column(
                    Modifier.padding(16.dp),
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
                ) { app.fittrack.ui.FoodPane(measured(), today, true, "lunch", kotlinx.coroutines.MainScope(), SnackbarHostState()) {} }
            }
        }
    }
    @Test fun foodPhoto() = foodPhotos("86-food-photo", Settings(), side = false)
    @Test fun foodPhotoDark() = foodPhotos("87-food-photo-dark", Settings(mode = "dark"), side = false)
    @Test fun foodPhotoSide() = foodPhotos("88-food-photo-side", Settings(), side = true)
    @Test fun foodPhotoSideDark() = foodPhotos("89-food-photo-side-dark", Settings(mode = "dark"), side = true)

    @Test fun activityPage() = shot("51-activity") { app.fittrack.ui.ActivityScreen(sample(), SnackbarHostState()) }
    @Test fun activityPageDark() = shot("68-activity-dark", Settings(mode = "dark")) { app.fittrack.ui.ActivityScreen(sample().copy(days = emptyMap()), SnackbarHostState()) }
    @Test fun activityDialog() = shot("52-activity-dialog") { app.fittrack.ui.ActivityDialog(sample().days.getValue(today).act.first(), {}, {}, {}) }
    @Test fun setDialog() = shot("54-set-dialog") { app.fittrack.ui.SetDialog("Set 2", SetLog(10, 12.0), 1.0, {}, {}, {}) }
    @Test fun daySheet() = shot("56-day-sheet") { app.fittrack.ui.DaySheet(2, app.fittrack.data.plansOf(planned().workout), null, {}) {} }
    @Test fun planRotation() = shot("57-plan-every-day") { app.fittrack.ui.PlanScreen(planned().let { it.copy(workout = it.workout.copy(scheduleOn = false)) }, SnackbarHostState(), null) }
    @Test fun switcher() = shot("55-switcher") {
        app.fittrack.ui.WorkoutSwitcher(app.fittrack.data.plansOf(planned().workout), "A", "B", {}, {}, {})
    }

    /** A workout with typed sets, some done out of order, as the list shows it. */
    private fun typed(): AppData {
        val W = app.fittrack.data.SetSpec(app.fittrack.data.SetType.Warmup, "12")
        val N = app.fittrack.data.SetSpec()
        val D = app.fittrack.data.SetSpec(app.fittrack.data.SetType.Drop, "12–15")
        val d = sample()
        var w = app.fittrack.data.editRows(d.workout.copy(programOn = false), "A", "bp", listOf(W, N, N, N, D))
        w = w.copy(progress = mapOf("A" to Progress(warm = setOf("wu1", "wu2", "wu3", "wu4", "wu5"), sets = mapOf("gs" to 4), logs = mapOf("gs" to List(4) { SetLog(10, 12.0) }), startedAt = now)))
        w = app.fittrack.data.tickSet(w, "A", "bp", 1, today, SetLog(12, 6.0))
        w = app.fittrack.data.tickSet(w, "A", "bp", 2, today, SetLog(10, 12.0))
        w = app.fittrack.data.tickSet(w, "A", "bp", 4, today, SetLog(9, 12.0))
        w = app.fittrack.data.addSetToday(w, "A", "row", today)
        return d.copy(workout = w, settings = Settings(workoutList = true))
    }
    @Test fun workoutList() = shot("70-workout-list") { WorkoutScreen(typed(), SnackbarHostState()) }
    @Test fun workoutListDark() = shot("71-workout-list-dark", Settings(mode = "dark")) {
        val d = typed()
        WorkoutScreen(d.copy(workout = d.workout.copy(restEnd = now + 75_000, restStart = now - 15_000)), SnackbarHostState())
    }
    private fun bench() = app.fittrack.data.liftsOf(typed().workout, "A", today).first { it.id == "bp" }
    @Test fun setType() = shot("72-set-type") { app.fittrack.ui.Domain(app.fittrack.ui.Tab.Workout) { app.fittrack.ui.SetTypeContent(bench(), 3, {}, {}) } }
    @Test fun setTypeDark() = shot("73-set-type-dark", Settings(mode = "dark")) { app.fittrack.ui.Domain(app.fittrack.ui.Tab.Workout) { app.fittrack.ui.SetTypeContent(bench(), 5, {}, {}) } }
    @Composable private fun Finish() = app.fittrack.ui.Domain(app.fittrack.ui.Tab.Workout) {
        app.fittrack.ui.FinishContent("Push day", app.fittrack.data.planChanges(typed().workout, "A", today), 3, app.fittrack.anim.rememberAnims(), {}, {})
    }
    @Test fun finishSave() = shot("74-finish-save") { Finish() }
    @Test fun finishSaveDark() = shot("75-finish-save-dark", Settings(mode = "dark")) { Finish() }
    @Test fun setEditor() = shot("76-plan-sets") { app.fittrack.ui.PlanScreen(typed(), SnackbarHostState(), "A", "bp") }
    @Test fun setEditorDark() = shot("77-plan-sets-dark", Settings(mode = "dark")) { app.fittrack.ui.PlanScreen(typed(), SnackbarHostState(), "A", "bp") }
    @Test fun targetDialog() = shot("78-set-target") { app.fittrack.ui.TargetDialog(bench(), 5, 1.0, {}) { _, _, _ -> } }

    /** Every animation at three moments, drawn by the app's engine, to compare with the preview sheets. */
    @Test
    fun animationSheet() {
        val anims = runBlocking { Anims.load(rule.activity) }.values.filter { "@" !in it.key }
        val cell = 200
        val cols = 3
        val img = ImageBitmap(cell * cols * 2, cell * ((anims.size + 1) / 2))
        val canvas = androidx.compose.ui.graphics.Canvas(img)
        val colors = app.fittrack.anim.animColorsFor(Color.White, Color(0xFF22222E), Color(0xFF55556A))
        canvas.drawRect(0f, 0f, img.width.toFloat(), img.height.toFloat(), androidx.compose.ui.graphics.Paint().apply { color = Color.White })
        anims.forEachIndexed { i, a ->
            listOf(0f, a.out * 0.5f, a.out).forEachIndexed { k, u ->
                val x = ((i % 2) * cols + k) * cell
                val y = (i / 2) * cell
                canvas.save()
                canvas.translate(x.toFloat(), y.toFloat())
                CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, canvas, Size(cell.toFloat(), cell.toFloat())) { drawAnim(a, poseAt(a, u), colors, effort = app.fittrack.anim.effortAt(a, u)) }
                canvas.restore()
            }
        }
        val out = File("build/shots").apply { mkdirs() }
        File(out, "30-animations.png").outputStream().use { img.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
