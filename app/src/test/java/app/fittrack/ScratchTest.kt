package app.fittrack

import android.content.Context
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.platform.AndroidUiDispatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import app.fittrack.anim.Anims
import app.fittrack.data.AppData
import app.fittrack.data.Settings
import app.fittrack.ui.FitTheme
import app.fittrack.ui.GateScreen
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.lang.reflect.Field
import kotlin.coroutines.ContinuationInterceptor

/** To be taken out again: does the gate's test miss its second tap when Compose's messenger has stopped, as it did once on GitHub? */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w384dp-h832dp-xxhdpi")
class ScratchTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()
    private val main: Any get() = AndroidUiDispatcher.Main[ContinuationInterceptor]!!
    private val busy: Field get() = generateSequence<Class<*>>(main.javaClass) { it.superclass }.flatMap { it.declaredFields.asSequence() }
        .first { it.name == "scheduledTrampolineDispatch" }.apply { isAccessible = true }

    @After
    fun putBack() = busy.setBoolean(main, false)

    private fun seen(text: String) = rule.onAllNodes(hasText(text), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun taps(stopped: Boolean, passOn: Boolean): String {
        fun settle() = repeat(4) {
            if (passOn) Snapshot.sendApplyNotifications()
            shadowOf(Looper.getMainLooper()).idle()
            rule.mainClock.advanceTimeByFrame()
        }
        runBlocking { Anims.load(ApplicationProvider.getApplicationContext<Context>()) }
        rule.mainClock.autoAdvance = false
        rule.setContent { FitTheme { GateScreen(AppData(settings = Settings(gateOn = true), setupDone = true), "Instagram", true, {}, {}, {}) } }
        settle()
        if (stopped) busy.setBoolean(main, true)
        rule.onNodeWithText("Do 10 squats").performClick()
        settle()
        val first = seen("of 10")
        if (first) rule.onNodeWithText("Back").performClick()
        settle()
        return "first tap $first, second tap ${seen("Wait 30 seconds")}"
    }

    @Test fun goingAsBefore() = assertEquals("first tap true, second tap true", taps(stopped = false, passOn = false))
    @Test fun stoppedAsBefore() = assertEquals("first tap true, second tap false", taps(stopped = true, passOn = false))
    @Test fun stoppedAsNow() = assertEquals("first tap true, second tap true", taps(stopped = true, passOn = true))
}
