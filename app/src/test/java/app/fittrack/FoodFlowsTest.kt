package app.fittrack

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.DayLog
import app.fittrack.data.Food
import app.fittrack.data.FoodItem
import app.fittrack.data.Regular
import app.fittrack.data.totals
import app.fittrack.ui.FoodScreen
import app.fittrack.ui.LocalFresh
import app.fittrack.ui.LocalToday
import app.fittrack.ui.SettingsScreen
import app.fittrack.ui.Taps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Logging food and water, putting a logged food right, and moving between days, on a phone of the usual size. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w384dp-h780dp-xxhdpi")
class FoodFlowsTest : Flows() {
    private fun AppData.on(day: String): DayLog = days[day] ?: DayLog()

    private fun dal(id: Long, meal: String = "lunch") = Food(
        id, "Dal tadka", 200, 10, 30, 6, meal, System.currentTimeMillis(), listOf(FoodItem("Dal tadka", "1 bowl", 200, 10, 30, 6)), "list",
    )

    @Test
    fun undoingAFoodKeepsTheWaterLoggedSince() {
        open(sam)
        tap("Food"); frames()
        // The button is on screen at once, and the one for water never lies under it.
        inView("Log food")
        press("More water")
        waitFor("a glass") { it.on(today).water == 1 }
        val button = rule.onNodeWithText("Log food").getBoundsInRoot()
        val water = rule.onNodeWithContentDescription("More water").assertIsDisplayed().getBoundsInRoot()
        assertTrue("$water is under $button", water.bottom <= button.top)

        rule.onNodeWithText("Log food").performClick(); frames()
        type("What did you eat?", "2 rotis, dal")
        tap("Add from the food list", substring = true); frames()
        tap("Log it"); frames()
        waitFor("the food") { it.on(today).food.size == 1 }
        assertTrue(seen("Undo"))
        press("More water")
        press("More water")
        waitFor("two more glasses") { it.on(today).water == 3 }
        rule.onNodeWithText("Undo").performClick(); settle()
        waitFor("the food taken back") { it.on(today).food.isEmpty() }
        assertEquals("the water stays", 3, saved().on(today).water)
    }

    /** What logs the food stays on the screen under a list that's longer than it. */
    @Test
    fun aLongListOfFoodsIsLoggedWithoutScrolling() {
        open(sam)
        tap("Food"); frames()
        rule.onNodeWithText("Log food").performClick(); frames()
        type("What did you eat?", "2 rotis, dal, a bowl of curd, 2 eggs, banana, tea, rice, poha")
        rule.onNodeWithText("Add from the food list", substring = true).assertIsDisplayed().performClick(); frames()
        inView("Log it")
        assertTrue("an amount is two facts", seen("2 pieces") && seen("80 g") && !seen("·", substring = true))
        rule.onNodeWithText("Log it").performClick(); frames()
        waitFor("all of it") { it.on(today).food.singleOrNull()?.items?.size == 8 }
    }

    @Test
    fun aLoggedFoodGetsAnotherAmountAndMeal() {
        seed(sam.copy(days = mapOf(today to DayLog(food = listOf(dal(1))))))
        show { FoodScreen(it, SnackbarHostState(), null) {} }
        tap("Dal tadka"); frames()
        assertTrue(seen("1×"))
        press("More of it"); press("More of it")
        assertTrue("twice as much", seen("400"))
        rule.onNode(hasText("Dinner") and isSelectable()).performClick(); settle()
        rule.onNodeWithText("Save").performClick(); frames()
        waitFor("the change") { it.on(today).food.single().kcal == 400 }
        val f = saved().on(today).food.single()
        assertEquals("dinner", f.meal)
        assertEquals(listOf(20, 60, 12), listOf(f.p, f.c, f.f))
        assertEquals("its parts too", 400, f.items.single().kcal)
        assertEquals("the same entry", 1L, f.id)
    }

    @Test
    fun theCaloriesOfALoggedFoodCanBeTyped() {
        seed(sam.copy(days = mapOf(today to DayLog(food = listOf(dal(1))))))
        show { FoodScreen(it, SnackbarHostState(), null) {} }
        tap("Dal tadka"); frames()
        type("200", "")
        // Nothing to save without a number.
        rule.onNodeWithText("Save").performClick(); settle()
        assertEquals(200, saved().on(today).food.single().kcal)
        type("kcal", "300")
        type("Food", "Dal makhani")
        rule.onNodeWithText("Save").performClick(); frames()
        waitFor("the change") { it.on(today).food.single().kcal == 300 }
        assertEquals("Dal makhani", saved().on(today).food.single().name)
        assertEquals(15, saved().on(today).food.single().p)
    }

    @Test
    fun aNewDayStartsOnTodayAndAnOlderOneStaysOnlyWhileItsLookedAt() {
        val monday = "2026-12-28"
        val tuesday = "2026-12-29"
        var now by mutableStateOf(monday)
        var fresh by mutableIntStateOf(0)
        seed(sam.copy(days = mapOf("2026-12-01" to DayLog(food = listOf(dal(1))), "2026-12-26" to DayLog(food = listOf(dal(2))))))
        show { d -> CompositionLocalProvider(LocalToday provides now, LocalFresh provides fresh) { FoodScreen(d, SnackbarHostState(), null) {} } }
        fun chosen(day: String) = rule.onAllNodes(hasContentDescription(Day.label(day, now), substring = true) and isSelected()).fetchSemanticsNodes().isNotEmpty()
        assertTrue("opens on today", chosen(monday))

        // Two days back, to look: it stays.
        rule.onNode(hasContentDescription(Day.label("2026-12-26", now), substring = true)).performClick(); settle()
        assertTrue(chosen("2026-12-26"))
        settle()
        assertTrue(chosen("2026-12-26"))
        // The tab is opened again: today.
        fresh++
        settle()
        assertTrue("today again", chosen(monday))

        // Past midnight, with an older day on screen: the new day, and what's logged goes there.
        rule.onNode(hasContentDescription(Day.label("2026-12-26", now), substring = true)).performClick(); settle()
        now = tuesday
        settle()
        assertTrue("the new day", chosen(tuesday))
        press("More water")
        waitFor("a glass on the new day") { it.on(tuesday).water == 1 }
        assertNull(saved().days[monday])
        // The first day with food can still be reached, four weeks back.
        press("Choose a day"); frames()
        assertTrue(seen("Open"))
    }

    @Test
    fun aFoodTakenOutOfAnEstimateLeavesItsName() {
        open(sam)
        tap("Food"); frames()
        rule.onNodeWithText("Log food").performClick(); frames()
        type("What did you eat?", "2 rotis, dal, curd")
        tap("Add from the food list", substring = true); frames()
        val foods = rule.onAllNodes(hasContentDescription("Remove ", substring = true)).fetchSemanticsNodes().size
        assertEquals(3, foods)
        val dal = rule.onAllNodes(hasContentDescription("Remove ", substring = true)).fetchSemanticsNodes()[1].config.first { it.key.name == "ContentDescription" }.value.toString()
        rule.onNode(hasContentDescription("Remove ", substring = true) and hasContentDescription(dal.removePrefix("[").removeSuffix("]"))).performClick(); settle()
        tap("Log it"); frames()
        waitFor("the meal") { it.on(today).food.size == 1 }
        val f = saved().on(today).food.single()
        assertEquals(2, f.items.size)
        assertEquals(f.items.joinToString(", ") { it.n }, f.name)
        assertEquals(f.items.sumOf { it.kcal }, totals(listOf(f)).kcal)
    }

    @Test
    fun aQuickDoubleTapOnAFavouriteLogsItOnce() {
        Taps.GAP_MS = 600L
        seed(sam.copy(regulars = listOf(Regular(5, "Masala chai", 90))))
        show { FoodScreen(it, SnackbarHostState(), null) {} }
        bringUp(hasText("Masala chai", substring = true))
        val chip = rule.onAllNodes(hasText("Masala chai", substring = true)).onFirst()
        chip.performClick()
        chip.performClick()
        settle()
        waitFor("the chai") { it.on(today).food.isNotEmpty() }
        settle()
        assertEquals(1, saved().on(today).food.size)
    }

    @Test
    fun aPlateWidthThatCantBeRightSaysSo() {
        seed(sam)
        show { d -> SettingsScreen(d, SnackbarHostState(), "food") }
        type("Plate", "99")
        tapAway("Bowl")
        assertTrue("says what works", seen("5 to 60 cm"))
        assertNull(saved().settings.dishes.plateCm)
        type("Plate", "28")
        waitFor("the plate") { it.settings.dishes.plateCm == 28 }
        assertTrue(!seen("5 to 60 cm"))
    }

    /** Puts the cursor in the field named [field], and so leaves the one before. */
    private fun tapAway(field: String) {
        rule.onNode(hasText(field) and hasSetTextAction()).performClick()
        settle()
    }
}
