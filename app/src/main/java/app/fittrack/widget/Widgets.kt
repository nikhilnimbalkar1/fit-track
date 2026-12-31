package app.fittrack.widget

import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import app.fittrack.system.Reminders
import app.fittrack.data.Store
import app.fittrack.data.Day
import app.fittrack.system.Crashes
import app.fittrack.system.LockScreen

import android.content.Context
import android.content.Intent
import app.fittrack.data.Settings
import app.fittrack.ui.Tab
import app.fittrack.ui.Paper
import androidx.compose.ui.graphics.Color
import androidx.glance.color.ColorProvider
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import app.fittrack.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

object Widgets {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default + Crashes.background)

    /** The day and time the widgets show, and the phone's text and display size they're laid out for. */
    class At(val day: String, val ms: Long, val size: String = "")

    private val time = MutableStateFlow(At(Day.today(), System.currentTimeMillis()))
    internal val at: StateFlow<At> = time

    /** Reads the clock and the phone's sizes again, so a widget that's still being drawn for an earlier change follows them too. */
    internal fun lookAgain(context: Context) {
        val c = context.resources.configuration
        time.value = At(Day.today(), System.currentTimeMillis(), "${c.fontScale} ${c.densityDpi}")
    }

    /** After any change, and when the day changes or a rest ends: redraws the widgets and the lock screen, and takes away reminders for what's done. */
    fun refresh(context: Context) {
        val app = context.applicationContext
        LockScreen.refresh(app)
        lookAgain(app)
        scope.launch {
            Store.data.value?.let { d -> runCatching { Reminders.tidy(app, d) } }
            runCatching { WorkoutWidget().updateAll(app) }
            runCatching { FoodWidget().updateAll(app) }
            runCatching { WaterWidget().updateAll(app) }
        }
    }

    fun open(context: Context, action: String): Intent =
        Intent(context, MainActivity::class.java).setAction(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
}

/**
 * The widgets' own colours: Paper's white card, Food's saffron, Workout's sage, and a calm blue for water,
 * each light or dark as the app's theme setting says (following the phone unless set).
 */
class WPalette(private val s: Settings) {
    private fun pick(l: Color, d: Color) = ColorProvider(day = if (s.mode == "dark") d else l, night = if (s.mode == "light") l else d)
    private val lt = Paper.scheme(false, Tab.Food)
    private val dk = Paper.scheme(true, Tab.Food, s.black)
    private val fl = Paper.colors(Tab.Food, false)
    private val fd = Paper.colors(Tab.Food, true)
    private val wl = Paper.colors(Tab.Workout, false)
    private val wd = Paper.colors(Tab.Workout, true)

    val card = pick(lt.surfaceContainer, dk.surfaceContainer)
    val ink = pick(lt.onSurface, dk.onSurface)
    val ink2 = pick(lt.onSurfaceVariant, dk.onSurfaceVariant)
    val line = pick(lt.outlineVariant, dk.outlineVariant)
    val error = pick(lt.error, dk.error)
    val food = pick(fl.accent, fd.accent)
    val onFood = pick(fl.onAccent, fd.onAccent)
    val foodSoft = pick(fl.soft, fd.soft)
    val onFoodSoft = pick(fl.onSoft, fd.onSoft)
    val water = pick(Color(0xFF2E6FA7), Color(0xFF8DBBE8))
    val onWater = pick(Color.White, Color(0xFF10263A))
    val waterSoft = pick(Color(0xFFE3EEF7), Color(0xFF22303D))
    val onWaterSoft = pick(Color(0xFF1F4F7A), Color(0xFFBFD9F2))
    val waterButton = pick(Color.White, Color(0xFF34475A))
    val glass = pick(Color.White.copy(alpha = 0.75f), Color(0xFF2A3846))
    val work = pick(wl.accent, wd.accent)
    val onWork = pick(wl.onAccent, wd.onAccent)
    val workSoft = pick(wl.soft, wd.soft)
    val onWorkSoft = pick(wl.onSoft, wd.onSoft)
    val workButton = pick(Color.White, Color(0xFF38493E))
}
