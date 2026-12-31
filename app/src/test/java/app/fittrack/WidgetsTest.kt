package app.fittrack

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.test.core.app.ApplicationProvider
import app.fittrack.anim.Anims
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.DayLog
import app.fittrack.data.Food
import app.fittrack.data.Lift
import app.fittrack.data.Profile
import app.fittrack.data.SetLog
import app.fittrack.data.SetSpec
import app.fittrack.data.SetType
import app.fittrack.data.Store
import app.fittrack.data.Weigh
import app.fittrack.data.WorkoutPlan
import app.fittrack.data.WorkoutState
import app.fittrack.data.addWater
import app.fittrack.data.doneRows
import app.fittrack.data.finishWorkout
import app.fittrack.data.liftsOf
import app.fittrack.data.progressOf
import app.fittrack.data.renamePlan
import app.fittrack.data.resume
import app.fittrack.data.tick
import app.fittrack.data.tickSet
import app.fittrack.data.weekday
import app.fittrack.data.withRows
import app.fittrack.widget.FoodWaterBody
import app.fittrack.widget.WaterBody
import app.fittrack.widget.WorkoutBody
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Renders the home-screen widgets the way a launcher does (Glance's RemoteViews, applied to real views) into PNGs. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h900dp-xxhdpi")
class WidgetsTest {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val today = Day.today()
    private val now = System.currentTimeMillis()
    private val anims by lazy { runBlocking { Anims.load(ctx) } }

    private fun sample(water: Int = 5, extra: Int = 0) = AppData(
        days = mapOf(
            today to DayLog(
                food = listOf(
                    Food(1, "Poha with peanuts and chai", 380, 11, 62, 14, "breakfast", now - 8 * 3600_000L),
                    Food(2, "Dal, rice and 2 chapatis", 680, 31, 96, 15, "lunch", now - 4 * 3600_000L),
                    Food(3, "Greek yogurt and banana", 234 + extra, 18, 9, 13, "snack", now - 3600_000L),
                ),
                water = water,
            ),
        ),
        weights = listOf(Weigh(today, 82.0)),
        profile = Profile(name = "Sam Rao", sex = "m", age = 31, startKg = 82.0),
        setupDone = true,
    )

    /** The texts a widget shows, in order; [says] is what a screen reader reads out for its pictures and buttons. */
    private class Shown(private val texts: List<String>, val says: List<String>) : List<String> by texts {
        override fun toString() = "$texts, read out $says"
    }

    /** Every view in a tree that's showing, with where it is from the top left corner of the widget. */
    private fun views(v: View, x: Int = 0, y: Int = 0): List<Pair<View, Rect>> {
        if (v.visibility != View.VISIBLE) return emptyList()
        val at = Rect(x + v.left, y + v.top, x + v.right, y + v.bottom)
        return listOf(v to at) + if (v is ViewGroup) (0 until v.childCount).flatMap { views(v.getChildAt(it), at.left, at.top) } else emptyList()
    }

    /** What doesn't show whole: a word cut short, or a text, picture or button that sticks out of the widget or of its tile. */
    private fun cutOff(all: List<Pair<View, Rect>>, w: Int, h: Int): List<String> = all.mapNotNull { (v, at) ->
        val name = (v as? TextView)?.text?.toString() ?: v.contentDescription?.toString() ?: v.javaClass.simpleName
        val l = (v as? TextView)?.layout
        val room = (v.parent as? ViewGroup)?.let { p ->
            all.firstOrNull { it.first === p }?.second?.let { Rect(it.left + p.paddingLeft, it.top + p.paddingTop, it.right - p.paddingRight, it.bottom - p.paddingBottom) }
        }
        when {
            room != null && (at.left < room.left - 2 || at.top < room.top - 2 || at.right > room.right + 2 || at.bottom > room.bottom + 2) -> "$name at $at sticks out of its place $room"
            v !is TextView && v !is ImageView -> null
            at.left < -1 || at.top < -1 || at.right > w + 1 || at.bottom > h + 1 -> "$name sticks out at $at of $w×$h"
            l == null -> null
            name.endsWith("…") && name.trim().length <= 8 -> "$name is only a few letters"
            (0 until l.lineCount).any { l.getEllipsisCount(it) > 0 } -> "$name is cut short"
            (0 until l.lineCount).any { l.getLineWidth(it) > v.width - v.totalPaddingLeft - v.totalPaddingRight + 1 } -> "$name is wider than its room"
            l.height > v.height + 2 -> "$name is higher than its room"
            else -> null
        }
    }

    @OptIn(ExperimentalGlanceRemoteViewsApi::class)
    private fun shot(name: String, w: Int, h: Int, dark: Boolean = false, font: Float = 1f, picture: Boolean = true, wrong: MutableList<String>? = null, content: @Composable () -> Unit): Shown {
        val conf = Configuration(ctx.resources.configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or (if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO)
            fontScale = font
        }
        val c = ctx.createConfigurationContext(conf)
        val rv = runBlocking { GlanceRemoteViews().compose(c, DpSize(w.dp, h.dp)) { content() }.remoteViews }
        val density = c.resources.displayMetrics.density
        val pw = (w * density).roundToInt()
        val ph = (h * density).roundToInt()
        val pad = (12 * density).roundToInt()
        val parent = FrameLayout(c)
        val v = rv.apply(c, parent)
        parent.addView(v, FrameLayout.LayoutParams(pw, ph))
        parent.measure(View.MeasureSpec.makeMeasureSpec(pw, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(ph, View.MeasureSpec.EXACTLY))
        parent.layout(0, 0, pw, ph)
        val all = views(v)
        val t = Shown(
            all.mapNotNull { (it.first as? TextView)?.text?.toString()?.trim()?.takeIf { x -> x.isNotEmpty() } },
            all.mapNotNull { it.first.contentDescription?.toString() },
        )
        assertTrue("$name has dotted text: $t", t.none { " · " in it })
        // The person's own names can be longer than anything FitTrack writes there, and end in dots where they don't fit.
        assertTrue("$name has long text: $t", t.none { it.length > 24 && !LONG.startsWith(it.removeSuffix("…")) })
        if (wrong != null) wrong += cutOff(all, pw, ph).map { "$name: $it" } else assertEquals("$name shows everything whole", emptyList<String>(), cutOff(all, pw, ph))
        if (!picture) return t
        val bmp = Bitmap.createBitmap(pw + pad * 2, ph + pad * 2, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(if (dark) 0xFF1B1F24.toInt() else 0xFFAEBBB2.toInt())
        canvas.translate(pad.toFloat(), pad.toFloat())
        parent.draw(canvas)
        val out = File("build/shots").apply { mkdirs() }
        File(out, "widget-$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        // The look, cut to the widget alone, for the launcher's widget list.
        File(out, "widget-$name-bare.png").outputStream().use { Bitmap.createBitmap(bmp, pad, pad, pw, ph).compress(Bitmap.CompressFormat.PNG, 100, it) }
        File(out, "widget-$name.txt").writeText((t + t.says.map { "[$it]" }).joinToString("\n"))
        return t
    }

    @Test
    fun foodAndWaterFitsEverySize() {
        val d = sample()
        // The common launcher grid on a phone: about 90 dp a cell across and 100 dp down, less the widget's margins.
        val wide = shot("food-4x2", 362, 196) { FoodWaterBody(d, today) }
        assertTrue(wide.containsAll(listOf("Food", "Water", "Log food", "Glass")))
        assertTrue(wide.any { it.startsWith("kcal left of") })
        val big = shot("food-4x4", 362, 404) { FoodWaterBody(d, today) }
        assertTrue(big.containsAll(listOf("Breakfast", "Lunch", "Snacks", "Dinner", "380 kcal")))
        // Dinner isn't logged yet, so it offers to add it.
        assertTrue(big.any { it.trim() == "Add" })
        val slim = shot("food-4x1", 362, 92) { FoodWaterBody(d, today) }
        assertTrue(slim.containsAll(listOf("kcal left", "glasses")))
        val small = shot("food-2x2", 175, 196) { FoodWaterBody(d, today) }
        assertTrue("Log food" in small && "Water" !in small)
        val tall = shot("food-2x4", 175, 404) { FoodWaterBody(d, today) }
        assertTrue("$tall", tall.containsAll(listOf("Log food", "Water")))
        // Narrow tiles: the add button keeps its plus and drops the word rather than cutting it.
        assertTrue("Glass" !in shot("food-4x2-small-phone", 300, 170) { FoodWaterBody(d, today) })
        shot("food-4x2-dark", 362, 196, dark = true) { FoodWaterBody(d, today) }
        shot("food-4x4-dark", 362, 404, dark = true) { FoodWaterBody(d, today) }
    }

    @Test
    fun overTargetAndAFullGlassShow() {
        val over = shot("food-over", 362, 196) { FoodWaterBody(sample(water = 8, extra = 1500), today) }
        assertTrue(over.any { it.startsWith("kcal over") })
        assertTrue("8" in over)
        val empty = shot("water-empty", 175, 196) { WaterBody(sample(water = 0), today) }
        assertTrue(empty.containsAll(listOf("Water", "0", "/8", "Glass")))
    }

    @Test
    fun waterWidgetFitsEverySize() {
        val d = sample()
        assertTrue(shot("water-2x2", 175, 196) { WaterBody(d, today) }.containsAll(listOf("Water", "5", "/8", "Glass")))
        assertTrue("glasses" in shot("water-2x1", 175, 92) { WaterBody(d, today) })
        shot("water-2x2-dark", 175, 196, dark = true) { WaterBody(d, today) }
    }

    /** Two cells wide on a launcher with five or six across: the buttons lose a word before they get cut. */
    @Test
    fun theNarrowestWidgetsHaveWholeButtons() {
        val d = sample()
        val food = shot("food-narrow", 110, 170, font = 1.3f) { FoodWaterBody(d, today) }
        assertTrue("$food ${food.says}", "Log" in food && "Log food" in food.says)
        val tall = shot("food-narrow-tall", 110, 330) { FoodWaterBody(d, today) }
        assertTrue("$tall ${tall.says}", "Log food" in tall.says && "Add a glass of water" in tall.says)
        assertTrue("Remove a glass" in shot("food-250", 250, 275, font = 1.3f) { FoodWaterBody(d, today) }.says)
        // One cell high: the number gets smaller beside the button, and the word goes before it's cut.
        shot("food-low", 148, 92) { FoodWaterBody(sample(extra = 9000), today) }
        assertTrue("glasses" !in shot("water-low", 175, 60, font = 1.3f) { WaterBody(d, today) })
        val water = shot("water-narrow", 110, 230) { WaterBody(d, today) }
        assertTrue("${water.says}", "Add a glass of water" in water.says && "Remove a glass" !in water.says)
        assertTrue("Remove a glass" in shot("water-135", 135, 230) { WaterBody(d, today) }.says)
        val work = work("narrow", 110, 230, training(1), font = 1.3f)
        assertTrue("$work ${work.says}", "Set 2 of 4" in work && ("A" in work || "Workout A" in work.says))
        assertTrue("A" in work("narrow-name", 135, 230, training(1)))
        // Two cells wide, the time it's rest until is whole.
        val rest = work("narrow-rest", 175, 230, training(1, rest = true))
        assertTrue("$rest", rest.any { it.startsWith("Until ") || it.startsWith("Rest until ") })
        work("narrow-finish", 110, 230, training(total).let { it.copy(workout = tick(it.workout, "A", today, now = now)) }, font = 1.3f)
    }

    @Test
    fun aGlassIsAddedAndTakenAway() {
        val d = sample(water = 0)
        val one = addWater(d, today, 1)
        assertEquals(1, one.days.getValue(today).water)
        // Taking one away never goes below none.
        assertEquals(0, addWater(addWater(one, today, -1), today, -1).days.getValue(today).water)
    }

    // Sizes a launcher gives on a phone, from two cells wide and one high up to the whole width.
    private val usual = listOf(
        110 to 60, 175 to 92, 270 to 92, 362 to 92, 300 to 152, 135 to 170, 300 to 170, 345 to 186, 175 to 196, 270 to 196, 362 to 196,
        175 to 300, 362 to 300, 175 to 310, 362 to 310, 175 to 404, 362 to 404, 600 to 196,
    )

    // With WIDGET_SIZES=1 every size between the smallest and the largest, in small steps. That takes a few minutes, so it's only for a change to a widget's layout.
    private val sizes = if (System.getenv("WIDGET_SIZES") != "1") usual else
        listOf(110, 122, 135, 148, 160, 175, 190, 205, 220, 235, 250, 270, 290, 310, 335, 362, 400, 500, 700).flatMap { w ->
            listOf(60, 68, 76, 84, 92, 104, 116, 128, 140, 149, 150, 160, 170, 183, 196, 212, 230, 250, 275, 300, 330, 365, 404, 500, 700).map { h -> w to h }
        }

    /** What's wrong, each fault once with the sizes it shows in. */
    private fun told(wrong: List<String>): String = wrong.groupBy({ it.replace(Regex("-\\d+x\\d+-"), " ").replace(Regex(" (at )?Rect\\([^)]*\\)"), "") }, { Regex("\\d+x\\d+").find(it)!!.value })
        .map { (what, where) -> "$what: ${where.joinToString(" ")}" }.joinToString("\n")

    /** How many sets the built-in workout A has. */
    private val total = liftsOf(WorkoutState(programOn = false), "A", today).sumOf { it.sets }

    /** Today's built-in workout A with the warm-up and [sets] sets done. */
    private fun training(sets: Int = 0, rest: Boolean = false, change: (WorkoutState) -> WorkoutState = { it }): AppData {
        var w = WorkoutState(programOn = false)
        repeat(5) { w = tick(w, "A", today, now = now - 60_000) }
        repeat(sets) { w = tick(if (progressOf(w, "A").hold != null) resume(w, "A", today) else w, "A", today, now = now - 60_000) }
        if (progressOf(w, "A").hold != null && !rest) w = resume(w, "A", today)
        return sample().copy(workout = change(w.copy(restEnd = if (rest) now + 60_000 else null)))
    }

    private fun work(name: String, w: Int, h: Int, d: AppData, dark: Boolean = false, font: Float = 1f, picture: Boolean = true, wrong: MutableList<String>? = null) =
        shot("workout-$name", w, h, dark, font, picture, wrong) { WorkoutBody(d, today, now, anims) }

    @Test
    fun theWorkoutWidgetShowsWhatsNextWithItsPicture() {
        val wide = work("4x2", 362, 196, training(1))
        assertTrue("$wide", wide.containsAll(listOf("Workout A", "Set 2 of 4", "8–10 × 10 kg", "Done", "Skip", "1", "/$total")))
        assertTrue("the exercise's name is drawn, and read out: ${wide.says}", "Goblet squat" in wide.says)
        val bar = work("4x1", 362, 92, training(1))
        assertTrue("$bar ${bar.says}", "Set 2 of 4" in bar && listOf("Goblet squat", "Done").all { it in bar.says })
        work("4x2-dark", 362, 196, training(6), dark = true)
        work("2x2", 175, 196, training(1))
        work("3x2", 270, 196, training(6))
        work("2x4", 175, 404, training(1))
        work("4x4", 362, 404, training(6))
        work("4x4-dark", 362, 404, training(1), dark = true)
        work("2x1", 175, 92, training(1))
        work("4x1-dark", 362, 92, training(1), dark = true)
    }

    /** A name gets smaller before the set's words are left out, and the bar goes before they do. */
    @Test
    fun theWorkoutWidgetSaysWhatToDoWithALongerNameToo() {
        for ((w, h) in listOf(175 to 170, 175 to 196, 230 to 196, 270 to 196, 290 to 170, 300 to 180, 345 to 170, 345 to 200)) for (font in listOf(1f, 1.3f)) for (n in listOf(1, 6)) {
            val s = work("set-$n-${w}x$h-$font", w, h, training(n), font = font, picture = font == 1f && n == 6)
            assertTrue("$w by $h at $font: $s", "Set ${if (n == 1) 2 else 3} of 4" in s)
            if (h >= 190) assertTrue("$w by $h at $font: $s", (if (n == 1) "8–10 × 10 kg" else "6–10 × 10 kg") in s)
        }
        val low = work("set-low", 175, 62, training(1))
        assertTrue("$low", "Set 2 of 4" in low && "Goblet squat" in low.says)
    }

    @Test
    fun theWorkoutWidgetSaysWhereTheDayIs() {
        assertTrue(work("rest", 362, 196, training(1, rest = true)).any { it.startsWith("Rest until") })
        assertTrue("Start" in work("start", 362, 196, training(4, rest = true)))
        val all = training(total)
        val over = work("finisher", 362, 196, all)
        assertTrue("$over ${over.says}", "Open timer" in over && "Finisher" in over.says)
        val done = all.copy(workout = tick(all.workout, "A", today, now = now))
        assertTrue("Finish workout" in work("finish", 362, 196, done))
        val finished = finishWorkout(done, "A", today, now)
        val after = work("done", 362, 196, finished)
        assertTrue("$after ${after.says}", "Done today" in after && "Workout A" in after.says && "Workout B tomorrow" in after)
        assertTrue("Workout B tomorrow" in work("done-narrow", 135, 170, finished))
        val off = sample().copy(workout = WorkoutState(scheduleOn = true, schedule = mapOf(weekday(Day.add(today, 1)) to "A")))
        val rest = work("rest-day", 362, 196, off)
        assertTrue("$rest ${rest.says}", "Rest day" in rest && "Workout A tomorrow" in rest.says)
        assertTrue("No workouts yet" in work("none", 362, 196, sample().copy(workout = WorkoutState(plans = emptyList()))))
    }

    @Test
    fun theWorkoutWidgetIsWholeInEverySizeAndTextSize() {
        val long = training(1) { w -> renamePlan(w, "A", LONG).let { x -> x.copy(plans = x.plans!!.map { p -> p.copy(lifts = p.lifts.map { l -> l.copy(name = "Single-arm overhead triceps extension") }) }) } }
        val all = training(total)
        val states = mapOf(
            "lift" to training(1), "rest" to training(1, rest = true), "start" to training(4, rest = true), "warm-up" to sample().copy(workout = WorkoutState()), "long" to long,
            "finisher" to all, "finish" to all.copy(workout = tick(all.workout, "A", today, now = now)), "done" to finishWorkout(training(6), "A", today, now),
        )
        val wrong = mutableListOf<String>()
        for ((w, h) in sizes) for ((name, d) in states) for (font in listOf(1f, 1.3f, 2f)) work("$name-${w}x$h-$font", w, h, d, font = font, picture = w == 110 && h == 60, wrong = wrong)
        assertEquals("everything shows whole", "", told(wrong))
    }

    @Test
    fun foodAndWaterAreWholeWithLargeText() {
        val wrong = mutableListOf<String>()
        val days = mapOf("" to sample(water = 12, extra = 9000), "-usual" to sample(), "-empty" to sample().copy(days = emptyMap()))
        for ((w, h) in sizes) for ((name, d) in days) for (font in listOf(1f, 1.3f, 2f)) {
            shot("food$name-${w}x$h-$font", w, h, font = font, picture = w == 110 && h == 60, wrong = wrong) { FoodWaterBody(d, today) }
            shot("water$name-${w}x$h-$font", w, h, font = font, picture = w == 110 && h == 60, wrong = wrong) { WaterBody(d, today) }
        }
        assertEquals("everything shows whole", "", told(wrong))
    }

    @Test
    fun doneOnTheWorkoutWidgetTakesTheNextOpenSet() = runBlocking {
        val rows = listOf(SetSpec(SetType.Warmup), SetSpec(), SetSpec(SetType.Drop))
        val plan = WorkoutPlan("A", "Push", listOf(withRows(Lift("bp", "Bench", 3, "8–10", 20.0, rest = 90), rows)), warmup = false)
        // The middle set was done first; the widget goes on with the warm-up, then the drop set.
        val w = tickSet(WorkoutState(programOn = false, plans = listOf(plan)), "A", "bp", 2, today, SetLog(9, 20.0))
        Store.update(ctx) { sample().copy(workout = w) }
        val id = object : androidx.glance.GlanceId {}
        val none = androidx.glance.action.actionParametersOf()
        // Two taps right after each other count as one, so there's a pause before each.
        Thread.sleep(750)
        app.fittrack.widget.DoneSetAction().onAction(ctx, id, none)
        val one = Store.data.value!!.workout
        assertEquals(listOf(0, 1), doneRows(progressOf(one, "A"), "bp"))
        assertTrue("a rest after the warm-up", one.restEnd != null)
        app.fittrack.widget.DoneSetAction().onAction(ctx, id, none)
        assertEquals("a double tap", 2, progressOf(Store.data.value!!.workout, "A").sets["bp"])
        Thread.sleep(750)
        app.fittrack.widget.DoneSetAction().onAction(ctx, id, none)
        assertEquals(3, progressOf(Store.data.value!!.workout, "A").sets["bp"])
        app.fittrack.widget.FinishAction().onAction(ctx, id, none)
        val s = Store.data.value!!.workout.sessions.last()
        assertEquals(listOf(SetType.Warmup, SetType.Normal, SetType.Drop), s.lifts.single().sets.map { it.type })
    }

    private companion object {
        /** As long as a workout's name can get in the plan. */
        const val LONG = "Chest, shoulders and triceps"
    }
}
