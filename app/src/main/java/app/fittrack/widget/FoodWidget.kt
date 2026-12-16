package app.fittrack.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.glance.Button
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import app.fittrack.ACTION_ADD_FOOD
import app.fittrack.ACTION_CAMERA
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.Store
import app.fittrack.data.dayLog
import app.fittrack.data.fmt
import app.fittrack.data.plan
import app.fittrack.data.target
import app.fittrack.data.totals
import kotlin.math.abs

class FoodWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        Store.load(context)
        provideContent {
            val d by Store.data.collectAsState()
            Themed(context, d, app.fittrack.ui.Tab.Food) { d?.let { FoodBody(context, it) } }
        }
    }
}

class FoodWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FoodWidget()
}

@Composable
private fun FoodBody(context: Context, d: AppData) {
    val today = Day.today()
    val pl = plan(d)
    val t = totals(dayLog(d, today).food)
    val tg = target(d, today, pl)
    val left = tg - t.kcal
    val roomy = LocalSize.current.height >= 140.dp
    val add = actionStartActivity(Widgets.open(context, ACTION_ADD_FOOD))
    val photo = actionStartActivity(Widgets.open(context, ACTION_CAMERA))
    Column(cardModifier.clickable(add)) {
        WLabel("Calories today")
        WTitle("${fmt(abs(left))} ${if (left < 0) "kcal over" else "kcal left"}", 24)
        if (roomy) WDetail("${fmt(t.kcal)} of ${fmt(tg)} kcal")
        LinearProgressIndicator(
            progress = if (tg > 0) (t.kcal.toFloat() / tg).coerceIn(0f, 1f) else 0f,
            modifier = GlanceModifier.fillMaxWidth().height(8.dp).padding(top = 4.dp),
            color = if (left < 0) GlanceTheme.colors.error else GlanceTheme.colors.primary,
            backgroundColor = GlanceTheme.colors.secondaryContainer,
        )
        Spacer(GlanceModifier.defaultWeight())
        Row(GlanceModifier.fillMaxWidth()) {
            Button("Log food", add, GlanceModifier.defaultWeight())
            Spacer(GlanceModifier.width(8.dp))
            Button("Photo", photo, colors = secondaryColors())
        }
    }
}
