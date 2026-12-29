package app.fittrack.widget

import app.fittrack.system.Crashes
import app.fittrack.system.LockScreen

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.glance.color.ColorProviders as GlanceColors
import androidx.glance.material3.ColorProviders
import app.fittrack.data.AppData
import app.fittrack.data.Settings
import app.fittrack.ui.schemeFor
import app.fittrack.ui.Tab
import app.fittrack.ui.Paper
import androidx.compose.ui.graphics.Color
import androidx.glance.color.ColorProvider
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ButtonDefaults
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import app.fittrack.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** The app's Paper colours for a widget, in [tab]'s colour: the food widget is Food's, the workout widget Workout's. */
fun glanceColors(context: Context, s: Settings, tab: Tab): GlanceColors =
    ColorProviders(light = schemeFor(context, s, dark = s.mode == "dark", tab = tab), dark = schemeFor(context, s, dark = s.mode != "light", tab = tab))

@Composable
internal fun Themed(context: Context, d: AppData?, tab: Tab, content: @Composable () -> Unit) {
    GlanceTheme(colors = glanceColors(context, d?.settings ?: Settings(), tab), content = content)
}

object Widgets {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default + Crashes.background)

    /** Redraws the home-screen widgets, and the lock screen if it's on, after any change. */
    fun refresh(context: Context) {
        val app = context.applicationContext
        LockScreen.refresh(app)
        scope.launch {
            runCatching { WorkoutWidget().updateAll(app) }
            runCatching { FoodWidget().updateAll(app) }
            runCatching { WaterWidget().updateAll(app) }
        }
    }

    fun open(context: Context, action: String): Intent =
        Intent(context, MainActivity::class.java).setAction(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
}

/**
 * The food and water widgets' own colours: Paper's white card, Food's saffron, and a calm blue for water,
 * each light or dark as the app's theme setting says (following the phone unless set).
 */
class WPalette(private val s: Settings) {
    private fun pick(l: Color, d: Color) = ColorProvider(day = if (s.mode == "dark") d else l, night = if (s.mode == "light") l else d)
    private val lt = Paper.scheme(false, Tab.Food)
    private val dk = Paper.scheme(true, Tab.Food, s.black)
    private val fl = Paper.colors(Tab.Food, false)
    private val fd = Paper.colors(Tab.Food, true)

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
}

internal val cardModifier: GlanceModifier
    @Composable get() = GlanceModifier.fillMaxSize().cornerRadius(24.dp).background(GlanceTheme.colors.widgetBackground).padding(16.dp)

@Composable
internal fun WLabel(text: String) =
    Text(text, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 13.sp), maxLines = 1)

@Composable
internal fun WTitle(text: String, size: Int = 20) =
    Text(text, style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = size.sp, fontWeight = FontWeight.Bold), maxLines = 2)

@Composable
internal fun WDetail(text: String) =
    Text(text, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 14.sp), maxLines = 2)

@Composable
internal fun secondaryColors() = ButtonDefaults.buttonColors(backgroundColor = GlanceTheme.colors.secondaryContainer, contentColor = GlanceTheme.colors.onSecondaryContainer)

@Suppress("unused")
@Composable
private fun Unused() = Column(GlanceModifier) {}
