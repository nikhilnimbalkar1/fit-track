package app.fittrack

import app.fittrack.data.AppData
import app.fittrack.data.Food
import app.fittrack.data.FoodDb
import app.fittrack.data.FoodSearch
import app.fittrack.data.addWater
import app.fittrack.data.logMeal
import app.fittrack.data.mealFrom
import app.fittrack.data.portion
import app.fittrack.data.withDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.roundToInt

class FoodTest {
    private val fs = FoodSearch(FoodDb.parse(File("src/main/assets/foods.json").readText()))
    private val today = "2026-12-15"

    private fun one(text: String): Pair<String, Double> {
        val r = fs.parse(text)
        assertTrue("$text: ${r.unknown}", r.unknown.isEmpty())
        val p = r.items.single()
        return p.food.n to p.mult
    }

    @Test
    fun listIsSound() {
        assertTrue(fs.foods.size >= 200)
        assertEquals(fs.foods.size, fs.foods.map { it.n.lowercase() }.toSet().size)
        for (f in fs.foods) {
            assertTrue(f.n, f.k >= 0 && f.g > 0 && f.u > 0)
            if (f.k >= 20 && f.cat != "Drinks") {
                val calc = 4 * f.p + 4 * f.cb + 9 * f.f
                assertTrue("${f.n}: ${f.k} vs $calc", f.k / calc in 0.85..1.15)
            }
        }
    }

    @Test
    fun knowsRegionalIndianFoods() {
        // Maharashtrian, South Indian, Gujarati, Bengali and North Indian dishes, by name and by their other names.
        assertEquals("Neer dosa" to 2.0, one("2 neer dosa"))
        assertEquals("Sol kadhi" to 1.0, one("solkadhi"))
        assertEquals("Kokum sharbat" to 1.0, one("kokum sharbat"))
        assertEquals("Bombil fry" to 1.0, one("bombay duck fry"))
        assertEquals("Ragi roti" to 2.0, one("2 nachni bhakri"))
        assertEquals("Tamarind rice" to 1.0, one("puliyogare"))
        assertEquals("Dahi vada" to 1.0, one("2 dahi bhalla")) // a serving is two
        assertEquals("Karanji" to 3.0, one("3 gujiya"))
        assertEquals("Kerala parotta" to 2.0, one("2 malabar parotta"))
        assertEquals("Machher jhol" to 1.0, one("fish jhol"))
        assertEquals("Zunka" to 1.0, one("zunka"))
        assertEquals("Pithla" to 1.0, one("pithla"))
        val meal = fs.parse("2 bhakri, zunka, thecha and kokum sharbat")
        assertTrue(meal.items.map { it.food.n }.containsAll(listOf("Jowar bhakri", "Zunka", "Kokum sharbat")))
        assertTrue(FoodDb.parse(File("src/main/assets/foods.json").readText()).size >= 380)
    }

    @Test
    fun readsAMeal() {
        val r = fs.parse("2 rotis, dal and a bowl of curd")
        assertTrue(r.unknown.isEmpty())
        assertEquals(listOf("Roti" to 2.0, "Dal tadka" to 1.0, "Curd" to 1.0), r.items.map { it.food.n to it.mult })
        assertEquals(510, r.items.sumOf { it.item().kcal })
        assertEquals("2 pieces · 80 g", r.items[0].item().q)
    }

    @Test
    fun quantitiesAndUnits() {
        assertEquals("Paneer" to 2.0, one("200g paneer"))
        assertEquals("Paneer" to 1.5, one("150 grams of paneer"))
        assertEquals("Poha" to 0.5, one("half plate poha"))
        assertEquals("Idli" to 3.0, one("3 idlis"))
        assertEquals("Steamed rice" to 1.0, one("1 cup rice"))
        assertEquals("Almonds" to 0.5, one("5 almonds"))
        assertEquals("Boiled egg" to 2.0, one("2 eggs"))
        assertEquals("Omelette" to 1.5, one("3 egg omelette"))
        assertEquals("Chai with sugar" to 1.0, one("chai"))
        assertEquals("Toned milk" to 2.0, one("2 glasses of milk"))
        assertEquals("Ghee" to 3.0, one("1 tbsp ghee"))
        assertEquals("Dal chawal" to 1.0, one("dal rice"))
        assertEquals("Pani puri" to 0.5, one("3 pani puri"))
        assertEquals("Boiled egg" to 2.6, one("2 large eggs"))
        assertEquals("Peanuts" to 1.0, one("peanuts"))
        assertEquals("Roti" to 0.5, one("1/2 roti"))
    }

    @Test
    fun unknownFoodsGoToGemini() {
        val r = fs.parse("2 rotis and quinoa salad")
        assertEquals(listOf("Roti"), r.items.map { it.food.n })
        assertEquals(listOf("quinoa salad"), r.unknown)
        assertTrue(fs.parse("").items.isEmpty())
    }

    @Test
    fun search() {
        assertEquals("Roti", fs.search("roti").first().n)
        assertEquals("Paneer", fs.search("pan").first().n)
        assertEquals("Roti", fs.best("rotis")?.n)
        assertEquals("Chicken curry", fs.best("chicken")?.n)
        assertNull(fs.best("zzz"))
    }

    @Test
    fun portions() {
        val roti = fs.byName("Roti")!!
        assertEquals("2 pieces · 80 g", portion(roti, 2.0))
        assertEquals("½ piece · 20 g", portion(roti, 0.5))
        assertEquals("150 g", portion(fs.byName("Paneer")!!, 1.5))
        assertEquals("1 glass · 250 ml", portion(fs.byName("Toned milk")!!, 1.0))
        assertEquals("1.5 bowls · 225 g", portion(fs.byName("Dal tadka")!!, 1.5))
    }

    @Test
    fun savedMealsAndWater() {
        val foods = listOf(Food(1, "Poha", 270, 5, 43, 9, "breakfast", 10), Food(2, "Chai with sugar", 90, 3, 13, 3, "breakfast", 20))
        val d = AppData().withDay(today) { it.copy(food = foods) }
        val m = mealFrom(" Usual breakfast ", foods)
        assertEquals("Usual breakfast", m.name)
        assertEquals(listOf("Poha", "Chai with sugar"), m.parts.map { it.n })
        val d2 = logMeal(d, "2026-12-16", m, "breakfast")
        assertEquals(360, d2.days["2026-12-16"]!!.food.sumOf { it.kcal })
        assertEquals(2, d2.days["2026-12-16"]!!.food.map { it.id }.toSet().size)

        val wet = addWater(AppData(), today, 3)
        assertEquals(3, wet.days[today]!!.water)
        assertTrue("a day with only water is kept", today in wet.days)
        val dry = addWater(wet, today, -9)
        assertTrue("back to nothing, the day goes", today !in dry.days)
    }

    @Test
    fun scalingRoundsMacros() {
        val p = fs.parse("1.5 cup rice").items.single()
        val i = p.item()
        assertEquals((195 * 1.5).roundToInt(), i.kcal)
        assertEquals((43 * 1.5).roundToInt(), i.c)
    }
}
