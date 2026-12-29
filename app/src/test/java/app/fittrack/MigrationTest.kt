package app.fittrack

import app.fittrack.data.AppData
import app.fittrack.data.finishWorkout
import app.fittrack.data.liftsOf
import app.fittrack.data.Next
import app.fittrack.data.SetLog
import app.fittrack.data.doneRows
import app.fittrack.data.logOf
import app.fittrack.data.nextUp
import app.fittrack.data.previousSet
import app.fittrack.data.setIsDone
import app.fittrack.data.tickSet
import app.fittrack.system.Barcodes
import app.fittrack.ui.Paper
import app.fittrack.ui.Tab
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Data saved by version 1.0 must open in 1.1; plus the parts that need Android classes (org.json). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MigrationTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val v1 = """{"version":1,"days":{"2026-12-14":{"food":[{"id":1,"name":"Poha","kcal":300,"p":null,"c":null,"f":null,"meal":"breakfast","t":0,"items":[],"src":"manual"}],"act":[]}},
        "weights":[{"day":"2026-12-10","kg":92.5}],"regulars":[],
        "profile":{"sex":"m","age":31,"heightCm":180.3,"startKg":93.0,"goalKg":80.0,"activity":1.375,"rate":0.5,"ownKcal":null,"eatBack":0.0},
        "workout":{"letter":"B","due":null,"progress":{"B":{"warm":["wu1"],"sets":{"rdl":2},"skipped":[],"rounds":0,"fin":false,"startedAt":123}},
        "kg":{"rdl":12.0},"custom":{"C":[{"id":"c1","name":"Dips","sets":3,"reps":"8–12","kg":0.0,"group":null,"rest":60,"tip":"","custom":true}]},
        "sessions":[{"day":"2026-12-13","letter":"A","minutes":50,"sets":22,"rounds":4,"t":5}],"finisherEnd":null},
        "tips":null,"apiKey":"k","model":"gemini-flash-latest"}"""

    @Test
    fun version1DataOpens() {
        val d = json.decodeFromString(AppData.serializer(), v1)
        assertEquals(1, d.version)
        assertEquals(0, d.days["2026-12-14"]!!.water)
        assertTrue(d.meals.isEmpty())
        assertEquals("dynamic", d.settings.theme)
        assertEquals("no dish widths until they're entered", app.fittrack.data.Dishes(), d.settings.dishes)
        assertTrue(d.workout.programOn)
        assertNull(d.workout.programStart)
        assertEquals(1.0, d.workout.step, 1e-9)
        assertTrue(d.workout.progress["B"]!!.logs.isEmpty())
        assertTrue(d.workout.sessions.single().lifts.isEmpty())
        assertEquals("Dips", liftsOf(d.workout, "C", "2026-12-15").last().name)

        val done = finishWorkout(d, "B", "2026-12-15")
        val rdl = done.workout.sessions.last().lifts.single()
        assertEquals("rdl", rdl.id)
        assertEquals("sets ticked in 1.0 get default logs", 2, rdl.sets.size)
        assertEquals(12.0, rdl.sets.first().kg, 1e-9)

        val again = json.decodeFromString(AppData.serializer(), json.encodeToString(AppData.serializer(), done))
        assertEquals(done, again)
    }

    /** What 2.5.2 saves in the middle of a workout: a workout of the person's own, an added set for today, and logs. */
    private val v252 = """{"version":2,"workout":{"letter":"A","due":"2026-12-29",
        "plans":[{"id":"A","name":"Push day","lifts":[
            {"id":"bp","name":"Flat bench press","sets":4,"reps":"6–10","kg":10.0,"group":null,"rest":90,"tip":"","custom":false,"anim":"bench_press","ex":"Dumbbell_Bench_Press","load":null},
            {"id":"c1","name":"Lateral raise","sets":3,"reps":"12–15","kg":4.0,"group":"g1","rest":60,"tip":"","custom":true,"anim":null,"ex":null,"load":null},
            {"id":"c2","name":"Dips","sets":3,"reps":"8–12","kg":0.0,"group":"g1","rest":60,"tip":"","custom":true,"anim":null,"ex":null,"load":null}],
            "warmup":true,"finisher":"A","warm":null}],
        "progress":{"A":{"warm":["wu1"],"sets":{"bp":2},"skipped":["c2"],"rounds":0,"fin":false,"startedAt":123,
            "logs":{"bp":[{"reps":9,"kg":12.0,"sec":41},{"reps":8,"kg":12.0,"sec":null}]},"extra":{"bp":1},"focus":"bp","hold":null}},
        "kg":{"bp":12.0},"programOn":false,"suggest":{"c1":5.0},"restEnd":null,
        "sessions":[{"day":"2026-12-27","letter":"A","minutes":50,"sets":4,"rounds":0,"t":5,"lifts":[{"id":"bp","name":"Flat bench press","sets":[{"reps":10,"kg":12.0,"sec":40},{"reps":9,"kg":12.0,"sec":null}]}],"week":2}]},
        "settings":{"timeSets":false,"sounds":true}}"""

    @Test
    fun version252DataOpensMidWorkout() {
        val today = "2026-12-29"
        val d = json.decodeFromString(AppData.serializer(), v252)
        val w = d.workout
        val bp = liftsOf(w, "A", today).first()
        assertEquals("today's added set is still there", 5, bp.sets)
        assertEquals(12.0, bp.kg, 1e-9)
        assertNull("plain sets stay a plain count", bp.rows)
        val p = w.progress.getValue("A")
        assertEquals(listOf(true, true, false, false, false), (1..5).map { setIsDone(p, "bp", it) })
        assertEquals(SetLog(9, 12.0, 41), logOf(p, "bp", 1))
        assertEquals(3, (nextUp(w, "A", today) as Next.Lifting).setNo)
        assertEquals(SetLog(9, 12.0), previousSet(w, bp, 2))
        assertTrue("the set ring stays until the list is chosen", !d.settings.workoutList)

        // A set done out of order keeps the two old logs as they were.
        val w4 = tickSet(w, "A", "bp", 5, today, SetLog(12, 8.0))
        assertEquals(listOf(SetLog(9, 12.0, 41), SetLog(8, 12.0), SetLog(12, 8.0)), w4.progress.getValue("A").logs["bp"])
        assertEquals(listOf(0, 1, 4), doneRows(w4.progress.getValue("A"), "bp"))

        // Finished without any question, as the widget does: every log is in the session and the plan is as it was.
        val done = finishWorkout(d.copy(workout = w4), "A", today).workout
        assertEquals(d.workout.sessions, done.sessions.dropLast(1))
        assertEquals(listOf(9, 8, 12), done.sessions.last().lifts.single().sets.map { it.reps })
        assertEquals(d.workout.plans, done.plans)
        assertEquals(d.workout.kg, done.kg)

        val again = json.decodeFromString(AppData.serializer(), json.encodeToString(AppData.serializer(), d.copy(workout = w4)))
        assertEquals(d.copy(workout = w4), again)
    }

    @Test
    fun openFoodFactsAnswer() {
        val ok = """{"code":"8901","status":1,"product":{"product_name":"Masala Oats","brands":"Saffola, Marico","serving_size":"40 g","serving_quantity":40,
            "nutriments":{"energy-kcal_100g":385,"proteins_100g":11.2,"carbohydrates_100g":63,"fat_100g":9.5}}}"""
        val p = Barcodes.parse("8901", ok)!!
        assertEquals("Saffola Masala Oats", p.name)
        assertEquals(385.0, p.kcal100, 1e-9)
        assertEquals(40.0, p.servingG!!, 1e-9)
        val kj = """{"status":1,"product":{"product_name":"Biscuits","nutriments":{"energy_100g":2092}}}"""
        assertEquals(500.0, Barcodes.parse("1", kj)!!.kcal100, 0.5)
        assertNull(Barcodes.parse("2", """{"status":0,"status_verbose":"product not found"}"""))
        assertNull("no calories", Barcodes.parse("3", """{"status":1,"product":{"product_name":"Water","nutriments":{}}}"""))
    }

    private fun contrast(a: Color, b: Color): Double {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }

    @Test
    fun paperIsReadable() {
        for (dark in listOf(false, true)) for (tab in Tab.entries) {
            val s = Paper.scheme(dark, tab)
            val t = Paper.colors(tab, dark)
            val where = "$tab ${if (dark) "dark" else "light"}"
            assertTrue(where, contrast(s.onPrimary, s.primary) >= 4.5)
            assertTrue(where, contrast(s.onPrimaryContainer, s.primaryContainer) >= 4.5)
            assertTrue(where, contrast(s.onSurface, s.surface) >= 7)
            assertTrue(where, contrast(s.onSurfaceVariant, s.surfaceContainer) >= 4.5)
            assertTrue(where, contrast(s.onSurfaceVariant, s.surface) >= 4.5)
            assertTrue(where, contrast(s.onTertiaryContainer, s.tertiaryContainer) >= 4.5)
            // Accent text, rings and bars on cards and on the page.
            assertTrue(where, contrast(s.primary, s.surfaceContainer) >= 4.5)
            assertTrue(where, contrast(s.primary, s.surface) >= 4.5)
            // The header band: its title, small caps and icons.
            assertTrue(where, contrast(t.onBand, t.band) >= 7)
            assertTrue(where, contrast(t.label, t.band) >= 4.5)
            assertEquals(where, dark, s.surface.luminance() < 0.2f)
        }
        val black = Paper.scheme(true, Tab.Today, black = true)
        assertEquals(Color.Black, black.surface)
        assertTrue(contrast(black.onSurface, black.surface) >= 7)
    }
}
