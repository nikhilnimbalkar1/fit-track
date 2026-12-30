package app.fittrack

import org.junit.rules.ExternalResource
import androidx.test.platform.app.InstrumentationRegistry
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import app.fittrack.anim.Anims
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.ExerciseDb
import app.fittrack.data.FoodDb
import app.fittrack.data.Profile
import app.fittrack.data.Settings
import app.fittrack.data.Store
import app.fittrack.ui.App
import app.fittrack.ui.FitTheme
import app.fittrack.ui.Taps
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.robolectric.Shadows.shadowOf
import java.time.LocalDate
import java.time.ZoneId

/** As when the app was closed: the store has nothing in memory, and reads its file again. */
internal fun closeStore() {
    for (name in listOf("state", "trouble")) {
        val f = Store::class.java.getDeclaredField(name).apply { isAccessible = true }.get(Store)
        @Suppress("UNCHECKED_CAST")
        (f as MutableStateFlow<Any?>).value = null
    }
}

/** What the tests that tap through the app share: a phone with the real store underneath, and ways to tap, type and wait. */
abstract class Flows {
    /** Touched with a finger, as on a phone: a mouse would give what it presses the focus, and the page would move for that. */
    @get:Rule(order = 0)
    val finger = object : ExternalResource() {
        override fun before() = InstrumentationRegistry.getInstrumentation().setInTouchMode(true)
    }

    @get:Rule(order = 1)
    val probe = Probe()

    @get:Rule(order = 2)
    val rule = createAndroidComposeRule<ComponentActivity>()

    protected val today = Day.today()

    @Before
    fun preload() = runBlocking {
        // Tests tap faster than people do.
        Taps.GAP_MS = 0L
        Anims.load(rule.activity)
        ExerciseDb.load(rule.activity)
        FoodDb.load(rule.activity)
        Unit
    }

    protected fun seed(d: AppData) = runBlocking { Store.update(rule.activity) { d } }

    protected fun saved(): AppData = Store.data.value!!

    /** Someone who has finished the setup, with nothing logged yet. */
    protected val sam = AppData(setupDone = true, profile = Profile(name = "Sam Rao", startKg = 80.0), settings = Settings(sounds = false))

    /** The moment it's [hour] o'clock on [day], here. */
    protected fun at(day: String, hour: Int): Long = LocalDate.parse(day).atTime(hour, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /** Shows [screen] with whatever the store holds, so every saved change shows up on screen as in the app. */
    protected fun show(screen: @Composable (AppData) -> Unit) {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val d by Store.data.collectAsState()
            val mode = androidx.compose.ui.platform.LocalInputModeManager.current
            androidx.compose.runtime.SideEffect { probe.say("input mode ${mode.inputMode}, view in touch mode ${runCatching { (rule.activity as android.app.Activity).window.decorView.isInTouchMode }.getOrNull()}") }
            FitTheme(Settings()) { Surface(color = MaterialTheme.colorScheme.surface) { d?.let { screen(it) } } }
        }
        settle()
    }

    /** The whole app with [d] saved, opened from its icon or with [launch]. */
    protected fun open(d: AppData, launch: String? = null) {
        seed(d)
        show { App(MutableStateFlow(launch)) }
        frames()
    }

    /** Lets saves finish and the screen catch up; the animations don't run on their own here. */
    protected fun settle() {
        repeat(6) {
            Thread.sleep(40)
            shadowOf(Looper.getMainLooper()).idle()
            rule.mainClock.advanceTimeByFrame()
        }
    }

    /** Lets a page, sheet or dialog slide in. */
    protected fun frames() {
        repeat(60) { rule.mainClock.advanceTimeByFrame() }
        settle()
    }

    protected fun tap(text: String, substring: Boolean = false) {
        bringUp(hasText(text, substring = substring))
        reach(rule.onNodeWithText(text, substring = substring)).performClick()
        settle()
    }

    /** Presses the button that a screen reader calls [label]. */
    protected fun press(label: String) {
        bringUp(hasContentDescription(label))
        reach(rule.onAllNodesWithContentDescription(label).onFirst()).performClick()
        settle()
    }

    /**
     * Scrolls whatever [node] is in until all of it shows, unless it's pinned and outside what scrolls. (The test library's own
     * performScrollTo waits for a clock that moves by itself.)
     */
    protected fun reach(node: SemanticsNodeInteraction): SemanticsNodeInteraction {
        repeat(10) {
            val n = node.fetchSemanticsNode()
            val page = generateSequence(n.parent) { it.parent }
                .firstOrNull { SemanticsActions.ScrollBy in it.config && SemanticsProperties.VerticalScrollAxisRange in it.config } ?: return node
            val view = page.boundsInRoot
            val top = n.positionInRoot.y
            val bottom = top + n.size.height
            val by = when {
                top < view.top -> top - view.top - EDGE
                bottom > view.bottom -> minOf(bottom - view.bottom + EDGE, top - view.top)
                else -> return node
            }
            scroll(page, by)
        }
        return node
    }

    /** Types [text] into the field named [field], over what's there. */
    protected fun type(field: String, text: String) {
        bringUp(hasText(field) and hasSetTextAction())
        reach(rule.onNode(hasText(field) and hasSetTextAction())).performTextReplacement(text)
        settle()
    }

    /** Scrolls the page on top until [m] is composed, for things further down than the first screen. */
    protected fun bringUp(m: SemanticsMatcher) {
        val scrolls = SemanticsMatcher("scrolls up and down") { SemanticsActions.ScrollBy in it.config && SemanticsProperties.VerticalScrollAxisRange in it.config }
        repeat(20) {
            if (rule.onAllNodes(m).fetchSemanticsNodes().isNotEmpty()) return
            // The last one that's on the screen: a page lies over its tab, and a sheet over both.
            val page = rule.onAllNodes(scrolls).fetchSemanticsNodes().lastOrNull { it.boundsInRoot.width > 1 && it.boundsInRoot.height > 1 }
            if (page != null) scroll(page, page.boundsInRoot.height * 0.6f) else settle()
        }
        assertTrue("Couldn't find ${m.description}", rule.onAllNodes(m).fetchSemanticsNodes().isNotEmpty())
    }

    /** Scrolls in one step and runs the frames of it: the test clock doesn't move on its own here. */
    private fun scroll(page: SemanticsNode, by: Float) {
        rule.runOnUiThread { page.config[SemanticsActions.ScrollBy].action?.invoke(0f, by) }
        repeat(60) { rule.mainClock.advanceTimeByFrame() }
        settle()
    }

    /** Lets a message with Undo go away, so it doesn't lie over what's tapped next. */
    protected fun messageGone() {
        repeat(700) { rule.mainClock.advanceTimeByFrame() }
        settle()
    }

    protected fun waitFor(what: String, check: (AppData) -> Boolean) {
        val until = System.currentTimeMillis() + 5_000
        while (!check(saved())) {
            assertTrue("Timed out waiting for $what", System.currentTimeMillis() < until)
            settle()
        }
    }

    protected fun seen(text: String, substring: Boolean = false) = rule.onAllNodes(hasText(text, substring = substring), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    /** Whether something a screen reader calls [what] is there. */
    protected fun shown(what: String) = rule.onAllNodesWithContentDescription(what).fetchSemanticsNodes().isNotEmpty()

    /** That [text] is on the screen as it is, without scrolling. */
    protected fun inView(text: String) = rule.onNodeWithText(text).assertIsDisplayed()

    private companion object {
        /** Scrolls this much further, so what's reached isn't right at the edge. */
        const val EDGE = 40f
    }
}
