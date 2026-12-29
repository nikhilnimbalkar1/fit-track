package app.fittrack

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.test.core.app.ApplicationProvider
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.DayLog
import app.fittrack.data.Food
import app.fittrack.data.Profile
import app.fittrack.data.Weigh
import app.fittrack.data.addWater
import app.fittrack.data.Lift
import app.fittrack.data.SetLog
import app.fittrack.data.SetSpec
import app.fittrack.data.SetType
import app.fittrack.data.Store
import app.fittrack.data.WorkoutPlan
import app.fittrack.data.WorkoutState
import app.fittrack.data.doneRows
import app.fittrack.data.progressOf
import app.fittrack.data.tickSet
import app.fittrack.data.withRows
import app.fittrack.widget.FoodWaterBody
import app.fittrack.widget.WaterBody
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.roundToInt

/** Renders the home-screen widgets the way a launcher does (Glance's RemoteViews, applied to real views) into PNGs. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h900dp-xxhdpi")
class WidgetsTest {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val today = Day.today()
    private val now = System.currentTimeMillis()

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

    /** Every text in a view tree, in order. */
    private fun texts(v: View): List<String> = when (v) {
        is TextView -> listOfNotNull(v.text?.toString()?.trim()?.takeIf { it.isNotEmpty() })
        is ViewGroup -> (0 until v.childCount).flatMap { texts(v.getChildAt(it)) }
        else -> emptyList()
    }

    @OptIn(ExperimentalGlanceRemoteViewsApi::class)
    private fun shot(name: String, w: Int, h: Int, dark: Boolean = false, content: @Composable () -> Unit): List<String> {
        val conf = Configuration(ctx.resources.configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or (if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO)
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
        val bmp = Bitmap.createBitmap(pw + pad * 2, ph + pad * 2, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(if (dark) 0xFF1B1F24.toInt() else 0xFFAEBBB2.toInt())
        canvas.translate(pad.toFloat(), pad.toFloat())
        parent.draw(canvas)
        val out = File("build/shots").apply { mkdirs() }
        File(out, "widget-$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        // The look, cut to the widget alone, for the launcher's widget list.
        File(out, "widget-$name-bare.png").outputStream().use { Bitmap.createBitmap(bmp, pad, pad, pw, ph).compress(Bitmap.CompressFormat.PNG, 100, it) }
        val t = texts(parent)
        File(out, "widget-$name.txt").writeText(t.joinToString("\n"))
        assertTrue("$name has dotted text: $t", t.none { " · " in it })
        assertTrue("$name has long text: $t", t.none { it.length > 24 })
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
        // Narrow tiles: the add button keeps its plus and drops the word rather than cutting it.
        val tall = shot("food-2x4", 175, 404) { FoodWaterBody(d, today) }
        assertTrue(tall.containsAll(listOf("Log food", "Water")) && "Glass" !in tall)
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

    @Test
    fun aGlassIsAddedAndTakenAway() {
        val d = sample(water = 0)
        val one = addWater(d, today, 1)
        assertEquals(1, one.days.getValue(today).water)
        // Taking one away never goes below none.
        assertEquals(0, addWater(addWater(one, today, -1), today, -1).days.getValue(today).water)
    }

    @Test
    fun doneOnTheWorkoutWidgetTakesTheNextOpenSet() = runBlocking {
        val rows = listOf(SetSpec(SetType.Warmup), SetSpec(), SetSpec(SetType.Drop))
        val plan = WorkoutPlan("A", "Push", listOf(withRows(Lift("bp", "Bench", 3, "8–10", 20.0, rest = 90), rows)), warmup = false)
        // Set 1 of the list was done first, out of order; the widget goes on with the warm-up, then the drop set.
        val w = tickSet(WorkoutState(programOn = false, plans = listOf(plan)), "A", "bp", 2, today, SetLog(9, 20.0))
        Store.update(ctx) { sample().copy(workout = w) }
        val id = object : androidx.glance.GlanceId {}
        val none = androidx.glance.action.actionParametersOf()
        app.fittrack.widget.DoneSetAction().onAction(ctx, id, none)
        val one = Store.data.value!!.workout
        assertEquals(listOf(0, 1), doneRows(progressOf(one, "A"), "bp"))
        assertEquals("no rest before the drop set", null, one.restEnd)
        app.fittrack.widget.DoneSetAction().onAction(ctx, id, none)
        assertEquals(3, progressOf(Store.data.value!!.workout, "A").sets["bp"])
        app.fittrack.widget.FinishAction().onAction(ctx, id, none)
        val s = Store.data.value!!.workout.sessions.last()
        assertEquals(listOf(SetType.Warmup, SetType.Normal, SetType.Drop), s.lifts.single().sets.map { it.type })
    }
}
