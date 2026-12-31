package app.fittrack

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.inspector.WindowInspector
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MainTestClock
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.robolectric.Shadows.shadowOf
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

/**
 * A phone as wide as Android first tries to make a dialog. On a wider one Robolectric measures a dialog twice every time, once at
 * each width, and one with a text field never comes to rest.
 */
internal const val NARROW = "w320dp-h780dp-xxhdpi"

/** An ordinary phone turned on its side. */
internal const val ON_ITS_SIDE = "w832dp-h384dp-land-xxhdpi"

/** As when the app was closed: the store has nothing in memory, and reads its file again. */
internal fun closeStore() {
    for (name in listOf("state", "trouble")) {
        val f = Store::class.java.getDeclaredField(name).apply { isAccessible = true }.get(Store)
        @Suppress("UNCHECKED_CAST")
        (f as MutableStateFlow<Any?>).value = null
    }
}

/** How the threads for files and sums describe themselves when none is at work and nothing is waiting. */
private val IDLE = Regex("CPU = 0, blocking = 0,.*global CPU queue size = 0, global blocking queue size = 0")

/** Waits until the threads that read and write files have nothing left to do. */
private fun othersDone() {
    val pool = (Dispatchers.Default as ExecutorCoroutineDispatcher).executor
    val until = System.currentTimeMillis() + 5_000
    var quiet = 0
    // Twice in a row, as a thread may be between taking up a job and saying that it's busy.
    while (quiet < 2 && System.currentTimeMillis() < until) {
        if (IDLE.containsMatchIn(pool.toString())) quiet++ else quiet = 0
        Thread.sleep(1)
    }
}

/**
 * One frame, after what changed has been noticed and a new window has been laid out. Compose passes on what a tap changed by a
 * message to the main thread. One that an earlier test's end threw away stops that for every test after it, so it's done here.
 */
internal fun MainTestClock.frame() {
    Snapshot.sendApplyNotifications()
    shadowOf(Looper.getMainLooper()).idle()
    advanceTimeByFrame()
}

/** Lets saves finish and the screen catch up; the animations don't run on their own here. */
internal fun MainTestClock.settle() = repeat(8) {
    othersDone()
    frame()
}

/** What the tests that tap through the app share: a phone with the real store underneath, and ways to tap, type and wait. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
abstract class Flows {
    /** With this dispatcher the screen's own work takes turns on one thread, as on a phone, and not on whichever thread read a file for it. */
    @get:Rule(order = 0)
    val rule = createAndroidComposeRule<ComponentActivity>(StandardTestDispatcher())

    /** A test that fails leaves a picture of the screen and its words in build/shots. */
    @get:Rule(order = 1)
    val evidence = object : TestWatcher() {
        override fun failed(e: Throwable, d: Description) {
            val out = File("build/shots").apply { mkdirs() }
            val name = "fail-${d.testClass.simpleName}-${d.methodName}"
            runCatching {
                // The page, then the sheets and dialogs over it.
                val windows = WindowInspector.getGlobalWindowViews()
                val b = Bitmap.createBitmap(windows.first().width, windows.first().height, Bitmap.Config.ARGB_8888)
                for (w in windows) {
                    val at = IntArray(2).also { w.getLocationOnScreen(it) }
                    w.draw(Canvas(b).apply { translate(at[0].toFloat(), at[1].toFloat()) })
                }
                File(out, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
            runCatching {
                val all = rule.onAllNodes(SemanticsMatcher("anything") { true }).fetchSemanticsNodes()
                File(out, "$name.txt").writeText(all.mapNotNull { n ->
                    val words = n.config.getOrElseNullable(SemanticsProperties.Text) { null }.orEmpty().map { it.text } +
                        n.config.getOrElseNullable(SemanticsProperties.ContentDescription) { null }.orEmpty().map { "<$it>" } +
                        listOfNotNull(n.config.getOrElseNullable(SemanticsProperties.EditableText) { null }?.let { "[${it.text}]" })
                    if (words.isEmpty()) null else "${n.boundsInRoot} ${words.joinToString(" ")}"
                }.joinToString("\n"))
            }
        }
    }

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

    /** That many minutes ago, but never yesterday: the tests also run just after midnight. */
    protected fun ago(minutes: Int): Long = maxOf(System.currentTimeMillis() - minutes * 60_000L, at(today, 0))

    /** Shows [screen] with whatever the store holds, so every saved change shows up on screen as in the app. */
    protected fun show(screen: @Composable (AppData) -> Unit) {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val d by Store.data.collectAsState()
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

    protected fun settle() = rule.mainClock.settle()

    /** Lets a page, sheet or dialog slide in. */
    protected fun frames() {
        repeat(60) { rule.mainClock.frame() }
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
     * Scrolls whatever [node] is in until all of it shows and nothing lies over it, unless it's pinned and outside what scrolls.
     * (The test library's own performScrollTo waits for a clock that moves by itself.)
     */
    protected fun reach(node: SemanticsNodeInteraction): SemanticsNodeInteraction {
        var last = Float.NaN
        repeat(12) {
            val n = node.fetchSemanticsNode()
            val page = generateSequence(n.parent) { it.parent }
                .firstOrNull { SemanticsActions.ScrollBy in it.config && SemanticsProperties.VerticalScrollAxisRange in it.config } ?: return node
            val view = page.boundsInRoot
            val end = foot(page)
            val top = n.positionInRoot.y
            val bottom = top + n.size.height
            val by = when {
                top < view.top -> top - view.top - EDGE
                bottom > end -> minOf(bottom - end + EDGE, top - view.top)
                else -> return node
            }
            // At the end of the page: only a message that goes away by itself can still be in the way.
            if (top == last) return node.also { messageGone() }
            last = top
            scroll(page, by)
        }
        return node
    }

    /** Where what can be seen of [page] ends: a message with Undo or a button that stays in place may lie over its foot. */
    private fun foot(page: SemanticsNode): Float {
        val view = page.boundsInRoot
        val message = SemanticsMatcher("a message") { SemanticsProperties.LiveRegion in it.config && SemanticsActions.Dismiss in it.config }
        return rule.onAllNodes(hasClickAction() or message).fetchSemanticsNodes()
            .filter { it.root === page.root && it.boundsInRoot.overlaps(view) && it.boundsInRoot.top > view.center.y }
            .filter { n -> generateSequence(n) { it.parent }.none { it.id == page.id } }
            .minOfOrNull { it.boundsInRoot.top } ?: view.bottom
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
        frames()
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
            Thread.sleep(10)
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
