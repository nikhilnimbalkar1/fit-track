package app.fittrack

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import app.fittrack.anim.Anims
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.LockStatus
import app.fittrack.data.Settings
import app.fittrack.data.Store
import app.fittrack.data.finishWorkout
import app.fittrack.system.Gate
import app.fittrack.system.LockScreen
import app.fittrack.system.Reminders
import app.fittrack.ui.FitTheme
import app.fittrack.ui.GateScreen
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
import java.io.File

/** The app gate and the lock screen with Android's own services underneath. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w384dp-h832dp-xxhdpi")
class NudgeTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val insta = "com.instagram.android"
    private val gated = AppData(settings = Settings(gateOn = true, gateApps = setOf(insta)), setupDone = true)
    private val shown = mutableListOf<Bitmap?>()
    private val real = LockScreen.setWallpaper

    @Before
    fun fresh() {
        Gate.reset()
        LockScreen.setWallpaper = { _, bmp -> shown += bmp }
        runBlocking {
            Anims.load(ctx)
            Store.update(ctx) { AppData(setupDone = true) }
        }
    }

    @After
    fun putBack() {
        LockScreen.setWallpaper = real
        LockScreen.appOpen = false
        Gate.reset()
    }

    @Suppress("DEPRECATION")
    private fun open(app: String, at: Long) =
        shadowOf(ctx.getSystemService(UsageStatsManager::class.java)).addEvent(app, at, UsageEvents.Event.MOVE_TO_FOREGROUND)

    @Test
    fun gateSeesAChosenAppOpen() {
        val t = System.currentTimeMillis()
        Gate.forget(t)
        open("com.android.launcher", t + 10)
        assertNull(Gate.look(ctx, gated, t + 20))
        open(insta, t + 30)
        assertEquals(insta, Gate.look(ctx, gated, t + 40))
        assertNull("the same opening isn't seen twice", Gate.look(ctx, gated, t + 50))
        open("com.android.launcher", t + 60)
        open(insta, t + 70)
        Gate.waited(insta, t + 75)
        assertNull("waited for", Gate.look(ctx, gated, t + 80))
    }

    @Test
    fun gateGoesOnAfterThePhonesClockIsSet() {
        val video = "com.google.android.youtube"
        val both = gated.copy(settings = gated.settings.copy(gateApps = setOf(insta, video)))
        val t = System.currentTimeMillis()
        val hour = 3_600_000L
        Gate.forget(t, 0)
        open(insta, t + 10)
        assertEquals(insta, Gate.look(ctx, both, t + 20, 20))
        Gate.waited(insta, t + 25)
        // Set an hour back: what's opened from then on is still seen, and the ten minutes go on.
        open("com.android.launcher", t - hour + 30)
        open(insta, t - hour + 40)
        assertNull(Gate.look(ctx, both, t - hour + 50, 50))
        open(video, t - hour + 60)
        assertEquals(video, Gate.look(ctx, both, t - hour + 70, 70))
        // Set two hours ahead. Android moves the times of all it noted along, and none of it counts as opened anew.
        for ((app, at) in listOf(insta to 10, "com.android.launcher" to 30, insta to 40, video to 60)) open(app, t + hour + at)
        assertNull(Gate.look(ctx, both, t + hour + 80, 80))
        // Set back again while the screen was off.
        Gate.forget(t + 100, 100, back = 50)
        open(video, t + 60)
        assertEquals(video, Gate.look(ctx, both, t + 110, 110))
    }

    @Test
    fun gateStaysOutOfTheWayOnceTheWorkoutIsDone() {
        val t = System.currentTimeMillis()
        Gate.forget(t)
        open(insta, t + 10)
        assertNull(Gate.look(ctx, finishWorkout(gated, "A", Day.today()), t + 20))
    }

    @Test
    fun aGateThatCantShowSaysSoOnceADay() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val nm = app.getSystemService(NotificationManager::class.java)!!
        fun said() = nm.activeNotifications.map { it.notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString() }.count { it == "App gate isn't working" }
        runBlocking {
            // The new day looks at it: a permission was taken away.
            Store.update(ctx) { gated }
            Reminders.newDay(ctx)
            assertEquals(1, said())
            Reminders.newDay(ctx)
            assertEquals("one is enough", 1, said())
            val off = Store.update(ctx) { gated.copy(settings = gated.settings.copy(gateOn = false)) }
            Gate.sync(ctx, off)
            assertEquals("switched off, there's nothing to say", 0, said())
        }
    }

    @Test
    fun withoutPermissionsTheServiceDoesntStart() {
        assertFalse(Gate.ready(ctx, gated))
        Gate.sync(ctx, gated)
        assertNull(shadowOf(rule.activity.application).nextStartedService)
    }

    /** Lets the screen catch up with a tap. What it changed is passed on here: Compose does that by a message, which an earlier test's end may have thrown away. */
    private fun settle() = repeat(4) {
        Snapshot.sendApplyNotifications()
        shadowOf(Looper.getMainLooper()).idle()
        rule.mainClock.advanceTimeByFrame()
    }

    private fun seen(text: String) = rule.onAllNodes(hasText(text), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun gateOffersAllThreeWaysThrough() {
        var started = 0
        rule.mainClock.autoAdvance = false
        rule.setContent { FitTheme { GateScreen(gated, "Instagram", true, onStart = { started++ }, onSquats = {}, onWaited = {}) } }
        settle()
        assertTrue(seen("Before Instagram"))
        assertTrue(seen("Workout A"))
        rule.onNodeWithText("Do 10 squats").performClick()
        settle()
        assertTrue(seen("of 10"))
        rule.onNodeWithText("Back").performClick()
        settle()
        rule.onNodeWithText("Wait 30 seconds").performClick()
        settle()
        assertTrue(seen("seconds"))
        rule.onNodeWithText("Start workout").performClick()
        settle()
        assertEquals(1, started)
    }

    @Test
    @Config(qualifiers = ON_ITS_SIDE)
    fun onItsSideEveryButtonOfTheGateIsOnTheScreen() {
        rule.mainClock.autoAdvance = false
        rule.setContent { FitTheme { GateScreen(gated, "Instagram", true, onStart = {}, onSquats = {}, onWaited = {}) } }
        settle()
        wholeOnScreen("Workout A", "Start workout", "Do 10 squats", "Wait 30 seconds")
        rule.onNodeWithText("Do 10 squats").performClick()
        settle()
        wholeOnScreen("Squats", "of 10", "Back")
        rule.onNodeWithText("Back").performClick()
        settle()
        rule.onNodeWithText("Wait 30 seconds").performClick()
        settle()
        wholeOnScreen("Workout A", "seconds", "Start workout", "Do 10 squats")
    }

    private fun wholeOnScreen(vararg texts: String) {
        val page = rule.onRoot().fetchSemanticsNode().size
        for (t in texts) {
            val n = rule.onNodeWithText(t).fetchSemanticsNode()
            val top = n.positionInRoot.y
            assertTrue("$t lies from $top to ${top + n.size.height} on a screen of ${page.height}", top >= 0 && top + n.size.height <= page.height)
        }
    }

    @Test
    fun squatsAreHiddenWithoutTheSensors() {
        rule.mainClock.autoAdvance = false
        rule.setContent { FitTheme { GateScreen(gated, "Instagram", false, {}, {}, {}) } }
        settle()
        assertFalse(seen("Do 10 squats"))
        assertTrue(seen("Wait 30 seconds"))
    }

    @Test
    fun lockScreenIsDrawnOnlyWhenItChangesAndClearedWhenOff() = runBlocking {
        // The app counts as open here, so only the calls below draw.
        LockScreen.appOpen = true
        assertFalse("off by default", LockScreen.update(ctx))
        Store.update(ctx) { it.copy(settings = it.settings.copy(lockOn = true)) }
        assertTrue(LockScreen.update(ctx))
        assertNotNull(shown.last())
        assertFalse("nothing changed", LockScreen.update(ctx))
        Store.update(ctx) { finishWorkout(it, "A", Day.today()) }
        assertTrue(LockScreen.update(ctx))
        Store.update(ctx) { it.copy(settings = it.settings.copy(lockOn = false)) }
        assertTrue(LockScreen.update(ctx))
        assertNull(shown.last())
        assertEquals(3, shown.size)
    }

    /** A plain landscape to stand in for a photo. */
    private fun photo(): Bitmap = Bitmap.createBitmap(900, 1400, Bitmap.Config.ARGB_8888).also { b ->
        val c = Canvas(b)
        c.drawColor(0xFFB9CAD0.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        listOf(0xFF8FA5AA to 640f, 0xFF5F7C7B to 850f, 0xFF3C5A54 to 1050f, 0xFF26403B to 1230f).forEachIndexed { i, (color, y) ->
            p.color = color.toInt()
            for (k in -1..3) c.drawCircle(k * 340f + i * 120f, y + 330f, 380f, p)
        }
    }

    private fun save(name: String, b: Bitmap) =
        File(File("build/shots").apply { mkdirs() }, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }

    @Test
    fun lockScreenPictures() {
        val s = LockStatus(Day.today(), "Workout A", "Not started", false, 756, 4)
        val light = LockScreen.draw(ctx, s, false, photo(), 1080, 2340)
        assertEquals(1080, light.width)
        assertEquals(2340, light.height)
        save("80-lock", light)
        save("81-lock-dark", LockScreen.draw(ctx, s.copy(state = "8 of 22 sets"), true, photo(), 1080, 2340))
        save("82-lock-plain", LockScreen.draw(ctx, s.copy(title = "Chest, shoulders and triceps day", state = "Done", done = true, kcalLeft = -120, streak = 12), false, null, 1080, 2340))
        save("83-lock-rest", LockScreen.draw(ctx, s.copy(title = "Rest day", state = "", streak = 0, kcalLeft = 1420), false, photo(), 1080, 2340))
    }
}
