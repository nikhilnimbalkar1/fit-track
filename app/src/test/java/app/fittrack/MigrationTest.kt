package app.fittrack

import app.fittrack.data.AppData
import app.fittrack.data.finishWorkout
import app.fittrack.data.liftsOf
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
