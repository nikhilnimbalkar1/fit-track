package app.fittrack.widget

import androidx.compose.runtime.key
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import app.fittrack.data.AppData
import app.fittrack.data.Store

/** Glasses of water today in a glass that fills up, with buttons to add or take one away. */
class WaterWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        Store.load(context)
        Widgets.lookAgain(context)
        provideContent {
            val d by Store.data.collectAsState()
            val at by Widgets.at.collectAsState()
            key(at.size) { d?.let { WaterBody(it, at.day) } }
        }
    }
}

class WaterWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WaterWidget()
}

@Composable
fun WaterBody(d: AppData, day: String) {
    val size = LocalSize.current
    val p = WPalette(d.settings)
    val t = Today(d, day)
    if (size.height < SLIM) {
        Box(GlanceModifier.fillMaxSize().cornerRadius(24.dp).background(p.card).padding(8.dp)) {
            WaterPill(p, t, GlanceModifier.fillMaxSize(), size.height - 16.dp, size.width - 16.dp)
        }
    } else {
        WaterTile(p, t, GlanceModifier.fillMaxSize(), size.height, size.width, round = 24.dp)
    }
}
