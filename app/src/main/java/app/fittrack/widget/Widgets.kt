package app.fittrack.widget

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.glance.color.ColorProviders as GlanceColors
import androidx.glance.material3.ColorProviders
import app.fittrack.data.AppData
import app.fittrack.data.Settings
import app.fittrack.ui.schemeFor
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

/** The app's theme for the widgets; null keeps Glance's own wallpaper colours. */
fun glanceColors(context: Context, s: Settings): GlanceColors? {
    if (s.theme == "dynamic" && s.mode == "system" && !s.black && Build.VERSION.SDK_INT >= 31) return null
    return ColorProviders(light = schemeFor(context, s, dark = s.mode == "dark"), dark = schemeFor(context, s, dark = s.mode != "light"))
}

@Composable
internal fun Themed(context: Context, d: AppData?, content: @Composable () -> Unit) {
    val colors = d?.let { glanceColors(context, it.settings) }
    if (colors != null) GlanceTheme(colors = colors, content = content) else GlanceTheme(content = content)
}

object Widgets {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Redraws both home-screen widgets after any change. */
    fun refresh(context: Context) {
        val app = context.applicationContext
        scope.launch {
            runCatching { WorkoutWidget().updateAll(app) }
            runCatching { FoodWidget().updateAll(app) }
        }
    }

    fun open(context: Context, action: String): Intent =
        Intent(context, MainActivity::class.java).setAction(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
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
