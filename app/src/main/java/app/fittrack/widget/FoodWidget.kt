package app.fittrack.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.components.CircleIconButton
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.fittrack.ACTION_ADD_FOOD
import app.fittrack.ACTION_ADD_MEAL
import app.fittrack.ACTION_CAMERA
import app.fittrack.R
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.MEALS
import app.fittrack.data.MEAL_NAMES
import app.fittrack.data.Store
import app.fittrack.data.addWater
import app.fittrack.data.dayLog
import app.fittrack.data.fmt
import app.fittrack.data.plan
import app.fittrack.data.target
import app.fittrack.data.totals
import kotlin.math.abs

/** Calories left and water today, with Log food opening the camera and a glass of water one tap away. */
class FoodWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        Store.load(context)
        provideContent {
            val d by Store.data.collectAsState()
            d?.let { FoodWaterBody(it, Day.today()) }
        }
    }
}

class FoodWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FoodWidget()
}

/** Adds (or with a negative [Glasses], takes away) glasses of water today. */
class WaterAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val n = parameters[Glasses] ?: 1
        Store.update(context) { addWater(it, Day.today(), n) }
    }

    companion object {
        val Glasses = ActionParameters.Key<Int>("glasses")
    }
}

internal fun addGlass(n: Int) = actionRunCallback<WaterAction>(actionParametersOf(WaterAction.Glasses to n))

/** Today's numbers for the widgets. */
internal class Today(d: AppData, val day: String) {
    private val log = dayLog(d, day)
    val totals = totals(log.food)
    val target = target(d, day, plan(d))
    val left = target - totals.kcal
    val water = log.water
    val goal = d.settings.waterGoal.coerceAtLeast(1)
    val meals = MEALS.map { m -> m to log.food.filter { it.meal == m }.sumOf { it.kcal } }
}

/** The widget's layout for its size: two tiles side by side, one over the other, food alone, or a slim row. */
@Composable
fun FoodWaterBody(d: AppData, day: String) {
    val size = LocalSize.current
    val p = WPalette(d.settings)
    val t = Today(d, day)
    val slim = size.height < 110.dp
    val wide = size.width >= 250.dp
    val tall = size.height >= 300.dp
    when {
        slim -> Row(GlanceModifier.fillMaxSize().cornerRadius(24.dp).background(p.card).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FoodPill(p, t, GlanceModifier.defaultWeight().fillMaxHeight())
            if (wide) {
                Spacer(GlanceModifier.width(8.dp))
                WaterPill(p, t, GlanceModifier.defaultWeight().fillMaxHeight())
            }
        }
        !wide && !tall -> FoodTile(p, t, GlanceModifier.fillMaxSize(), size.height, round = 24.dp)
        !wide -> Column(GlanceModifier.fillMaxSize().cornerRadius(24.dp).background(p.card).padding(8.dp)) {
            val each = (size.height - 24.dp) / 2
            FoodTile(p, t, GlanceModifier.fillMaxWidth().defaultWeight(), each)
            Spacer(GlanceModifier.height(8.dp))
            WaterTile(p, t, GlanceModifier.fillMaxWidth().defaultWeight(), each, size.width - 16.dp)
        }
        else -> Column(GlanceModifier.fillMaxSize().cornerRadius(24.dp).background(p.card).padding(8.dp)) {
            val tiles = if (tall) minOf(220.dp, size.height * 0.55f) else size.height - 16.dp
            Row(GlanceModifier.fillMaxWidth().height(tiles)) {
                FoodTile(p, t, GlanceModifier.defaultWeight().fillMaxHeight(), tiles)
                Spacer(GlanceModifier.width(8.dp))
                WaterTile(p, t, GlanceModifier.defaultWeight().fillMaxHeight(), tiles, (size.width - 24.dp) / 2)
            }
            if (tall) Meals(p, t, size.height - tiles - 24.dp)
        }
    }
}

@Composable
private fun Label(icon: Int, text: String, tint: ColorProvider, modifier: GlanceModifier = GlanceModifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Image(ImageProvider(icon), contentDescription = null, modifier = GlanceModifier.size(16.dp), colorFilter = ColorFilter.tint(tint))
        Text(" $text", style = TextStyle(color = tint, fontSize = 14.sp, fontWeight = FontWeight.Medium), maxLines = 1)
    }
}

/** The big serif number, drawn as a picture in the app's own type. */
@Composable
private fun Hero(text: String, sp: Float, tint: ColorProvider, says: String) {
    val pic = Art.serif(LocalContext.current, text, sp)
    Image(
        ImageProvider(pic.bitmap), contentDescription = says, colorFilter = ColorFilter.tint(tint),
        modifier = GlanceModifier.size(pic.wDp.dp, pic.hDp.dp),
    )
}

private fun Today.leftWords() = if (left < 0) "kcal over" else "kcal left"

@Composable
private fun logFood(): Action = actionStartActivity(Widgets.open(LocalContext.current, ACTION_CAMERA))

@Composable
private fun openFood(): Action = actionStartActivity(Widgets.open(LocalContext.current, ACTION_ADD_FOOD))

@Composable
internal fun FoodTile(p: WPalette, t: Today, modifier: GlanceModifier, height: Dp, round: Dp = 20.dp) {
    val over = t.left < 0
    val roomy = height >= 170.dp
    Column(modifier.cornerRadius(round).background(p.foodSoft).padding(14.dp).clickable(openFood())) {
        Label(R.drawable.ic_w_food, "Food", p.onFoodSoft)
        Spacer(GlanceModifier.height(8.dp))
        Hero(fmt(abs(t.left)), if (height >= 150.dp) 40f else 30f, if (over) p.error else p.ink, "${fmt(abs(t.left))} ${t.leftWords()}")
        Spacer(GlanceModifier.height(4.dp))
        Text(
            if (over) "kcal over ${fmt(t.target)}" else "kcal left of ${fmt(t.target)}",
            style = TextStyle(color = if (over) p.error else p.onFoodSoft, fontSize = 13.sp), maxLines = 1,
        )
        if (roomy) {
            Row(GlanceModifier.padding(top = 2.dp)) {
                listOf("P" to t.totals.p, "C" to t.totals.c, "F" to t.totals.f).forEach { (k, v) ->
                    Text("$k ", style = TextStyle(color = p.onFoodSoft, fontSize = 13.sp), maxLines = 1)
                    Text("$v   ", style = TextStyle(color = p.onFoodSoft, fontSize = 13.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                }
            }
        }
        Spacer(GlanceModifier.defaultWeight())
        PillButton("Log food", R.drawable.ic_w_camera, logFood(), p.food, p.onFood, GlanceModifier.fillMaxWidth())
    }
}

/** A filled, rounded button with an icon and a word; tighter than Glance's own, so a short word fits on one line. */
@Composable
private fun PillButton(text: String, icon: Int, onClick: Action, bg: ColorProvider, fg: ColorProvider, modifier: GlanceModifier, says: String? = null) {
    Row(
        modifier.height(44.dp).cornerRadius(22.dp).background(bg).clickable(onClick).padding(horizontal = 10.dp)
            .let { m -> says?.let { m.semantics { contentDescription = it } } ?: m },
        horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(ImageProvider(icon), contentDescription = null, modifier = GlanceModifier.size(18.dp), colorFilter = ColorFilter.tint(fg))
        if (text.isNotEmpty()) {
            Spacer(GlanceModifier.width(4.dp))
            Text(text, style = TextStyle(color = fg, fontSize = 15.sp, fontWeight = FontWeight.Medium), maxLines = 1)
        }
    }
}

@Composable
private fun GlassPic(p: WPalette, t: Today, hDp: Dp) {
    val g = Art.glass(LocalContext.current, hDp.value, t.water.toFloat() / t.goal)
    Box(GlanceModifier.size(g.body.wDp.dp, g.body.hDp.dp).semantics { contentDescription = "${t.water} of ${t.goal} glasses" }) {
        listOf(g.body to p.glass, g.water to p.water, g.rim to p.onWaterSoft).forEach { (pic, tint) ->
            Image(ImageProvider(pic.bitmap), contentDescription = null, colorFilter = ColorFilter.tint(tint), modifier = GlanceModifier.size(pic.wDp.dp, pic.hDp.dp))
        }
    }
}

@Composable
private fun Count(p: WPalette, t: Today, size: Int = 15) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text("${t.water}", style = TextStyle(color = p.onWaterSoft, fontSize = size.sp, fontWeight = FontWeight.Bold), maxLines = 1)
        Text("/${t.goal}", style = TextStyle(color = p.onWaterSoft, fontSize = size.sp), maxLines = 1)
    }
}

@Composable
internal fun WaterTile(p: WPalette, t: Today, modifier: GlanceModifier, height: Dp, width: Dp, round: Dp = 20.dp) {
    // On a narrow tile the add button keeps its plus and drops the word, so neither gets cut.
    val word = width - 28.dp - 40.dp - 6.dp >= 92.dp
    // What's left for the glass once the label and the buttons have their room.
    val glass = (height - 28.dp - 20.dp - 48.dp - 16.dp).coerceIn(36.dp, 128.dp)
    Column(modifier.cornerRadius(round).background(p.waterSoft).padding(14.dp)) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Label(R.drawable.ic_w_drop, "Water", p.onWaterSoft, GlanceModifier.defaultWeight())
            Count(p, t)
        }
        Box(GlanceModifier.fillMaxWidth().defaultWeight(), contentAlignment = Alignment.Center) { GlassPic(p, t, glass) }
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(
                ImageProvider(R.drawable.ic_w_remove), "Remove a glass", addGlass(-1), GlanceModifier.size(40.dp),
                enabled = t.water > 0, backgroundColor = p.waterButton, contentColor = p.onWaterSoft,
            )
            Spacer(GlanceModifier.width(6.dp))
            PillButton(if (word) "Glass" else "", R.drawable.ic_w_add, addGlass(1), p.water, p.onWater, GlanceModifier.defaultWeight(), says = "Add a glass of water")
        }
    }
}

@Composable
private fun FoodPill(p: WPalette, t: Today, modifier: GlanceModifier) {
    Row(modifier.cornerRadius(18.dp).background(p.foodSoft).padding(start = 14.dp, end = 8.dp).clickable(openFood()), verticalAlignment = Alignment.CenterVertically) {
        Column(GlanceModifier.defaultWeight()) {
            Hero(fmt(abs(t.left)), 26f, if (t.left < 0) p.error else p.ink, "${fmt(abs(t.left))} ${t.leftWords()}")
            Text(t.leftWords(), style = TextStyle(color = if (t.left < 0) p.error else p.onFoodSoft, fontSize = 13.sp), maxLines = 1)
        }
        CircleIconButton(ImageProvider(R.drawable.ic_w_camera), "Log food", logFood(), GlanceModifier.size(44.dp), backgroundColor = p.food, contentColor = p.onFood)
    }
}

@Composable
internal fun WaterPill(p: WPalette, t: Today, modifier: GlanceModifier) {
    Row(modifier.cornerRadius(18.dp).background(p.waterSoft).padding(start = 10.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        GlassPic(p, t, 40.dp)
        Spacer(GlanceModifier.width(8.dp))
        Column(GlanceModifier.defaultWeight()) {
            Count(p, t, 17)
            Text("glasses", style = TextStyle(color = p.onWaterSoft, fontSize = 13.sp), maxLines = 1)
        }
        CircleIconButton(
            ImageProvider(R.drawable.ic_w_add), "Add a glass of water", addGlass(1), GlanceModifier.size(44.dp),
            backgroundColor = p.water, contentColor = p.onWater,
        )
    }
}

/** Today's meals; one with nothing logged yet has an Add button for it. */
@Composable
private fun Meals(p: WPalette, t: Today, room: Dp) {
    val row = (room / t.meals.size).coerceIn(36.dp, 52.dp)
    Column(GlanceModifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        t.meals.forEach { (meal, kcal) ->
            Box(GlanceModifier.fillMaxWidth().height(1.dp).background(p.line)) {}
            Row(
                GlanceModifier.fillMaxWidth().height(row).clickable(actionStartActivity(Widgets.open(LocalContext.current, ACTION_ADD_MEAL + meal))),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(MEAL_NAMES.getValue(meal), style = TextStyle(color = p.ink, fontSize = 15.sp), maxLines = 1, modifier = GlanceModifier.defaultWeight())
                if (kcal > 0) {
                    Text("${fmt(kcal)} kcal", style = TextStyle(color = p.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                } else {
                    Row(GlanceModifier.cornerRadius(14.dp).background(p.foodSoft).padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Image(ImageProvider(R.drawable.ic_w_add), contentDescription = null, modifier = GlanceModifier.size(14.dp), colorFilter = ColorFilter.tint(p.onFoodSoft))
                        Text(" Add", style = TextStyle(color = p.onFoodSoft, fontSize = 14.sp, fontWeight = FontWeight.Medium), maxLines = 1)
                    }
                }
            }
        }
    }
}
