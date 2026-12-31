package app.fittrack.widget

import androidx.compose.runtime.key
import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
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
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import app.fittrack.ACTION_WORKOUT
import app.fittrack.R
import app.fittrack.anim.Anim
import app.fittrack.anim.Anims
import app.fittrack.data.AppData
import app.fittrack.data.Change
import app.fittrack.data.Day
import app.fittrack.data.Store
import app.fittrack.data.WorkoutCard
import app.fittrack.data.doneOnWidget
import app.fittrack.data.finishQuietly
import app.fittrack.data.resume
import app.fittrack.data.rollOver
import app.fittrack.data.skipOnWidget
import app.fittrack.data.todayLetter
import app.fittrack.data.workoutCard
import app.fittrack.system.Timers
import app.fittrack.ui.isDark

/** What comes next in today's workout, with its picture; sets are ticked off without opening the app. */
class WorkoutWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        Store.load(context)
        val anims = runCatching { Anims.load(context) }.getOrDefault(emptyMap())
        Widgets.lookAgain(context)
        provideContent {
            val d by Store.data.collectAsState()
            val at by Widgets.at.collectAsState()
            key(at.size) { d?.let { WorkoutBody(it, at.day, at.ms, anims) } }
        }
    }
}

class WorkoutWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WorkoutWidget()
}

/** Sets the rest's alarm to match what a button on the widget changed. */
private fun follow(context: Context, x: Change) {
    val w = x.after.workout
    if (w == x.before.workout) return
    Timers.cancel(context, Timers.SET)
    val end = w.restEnd?.takeIf { it > System.currentTimeMillis() }
    if (end == null) Timers.cancel(context, Timers.REST) else if (end != x.before.workout.restEnd) Timers.start(context, Timers.REST, end, "Resting", "Rest's over", w.restLabel)
}

class DoneSetAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) =
        follow(context, Store.change(context) { doneOnWidget(it, Day.today()) })
}

class SkipAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) =
        follow(context, Store.change(context) { skipOnWidget(it, Day.today()) })
}

class ResumeAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val today = Day.today()
        Store.update(context) { rollOver(it, today).let { d -> todayLetter(d.workout, today)?.let { l -> d.copy(workout = resume(d.workout, l, today)) } ?: d } }
    }
}

class FinishAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val today = Day.today()
        follow(context, Store.change(context) { rollOver(it, today).let { d -> todayLetter(d.workout, today)?.let { l -> finishQuietly(d, l, today) } ?: d } })
    }
}

private val PAD = 14.dp
private val GAP = 10.dp

/** The widget's layout for its size: a row, or a tile with the picture beside the words or under them. */
@Composable
fun WorkoutBody(d: AppData, day: String, now: Long, anims: Map<String, Anim>) {
    val ctx = LocalContext.current
    val size = LocalSize.current
    val p = WPalette(d.settings)
    val card = workoutCard(d, day, now)
    val anim = card.anim?.let { anims[it] }
    val open = actionStartActivity(Widgets.open(ctx, ACTION_WORKOUT))
    val dark = isDark(d.settings, ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES)
    val run = when (card.step) {
        WorkoutCard.Step.Done -> actionRunCallback<DoneSetAction>()
        WorkoutCard.Step.Start -> actionRunCallback<ResumeAction>()
        WorkoutCard.Step.Finish -> actionRunCallback<FinishAction>()
        else -> open
    }
    val box = GlanceModifier.fillMaxSize().cornerRadius(24.dp).background(p.workSoft).clickable(open)

    @Composable
    fun Picture(w: Dp, h: Dp) {
        val pic = Art.move(ctx, anim ?: return, w.value, h.value, dark, d.settings.black)
        Image(ImageProvider(pic.bitmap), contentDescription = null, modifier = GlanceModifier.size(w, h))
    }

    if (size.height < SLIM) {
        val pic = if (anim != null && size.width >= 250.dp) (size.height - 16.dp).coerceAtMost(84.dp) else 0.dp
        val side = if (pic > 0.dp) pic + GAP else 8.dp
        // On the narrowest widget the exercise's name needs the button's room; a tap opens the workout.
        val step = card.step?.takeIf { size.width - 16.dp - side - 56.dp >= 72.dp }
        val knob = minOf(48.dp, size.height - 16.dp)
        val round = if (step != null) 8.dp + knob else 0.dp
        Row(box.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (pic > 0.dp) Picture(pic, pic)
            Spacer(GlanceModifier.width(side - pic))
            Column(GlanceModifier.defaultWeight()) {
                val wide = (size.width - 16.dp - side - round).value
                val most = size.height.value - 24f
                // The name gets smaller, as long as it stays whole, so that the set's words fit under it.
                val less = most - lineHeight(ctx, 13).value
                val title = Art.words(ctx, card.title, 20f, 15f, wide, lines = 2, most = if (Art.fits(ctx, card.title, 15f, wide, lines = 2, most = less)) less else most)
                Tinted(title, p.ink, card.title)
                if (title.hDp <= less + 0.01f) Text(card.details.firstOrNull() ?: card.label, style = TextStyle(color = p.onWorkSoft, fontSize = type(13)), maxLines = 1)
            }
            step?.let { s ->
                Spacer(GlanceModifier.width(8.dp))
                CircleIconButton(ImageProvider(icon(s)), s.words, run, GlanceModifier.size(knob), backgroundColor = p.work, contentColor = p.onWork)
            }
        }
        return
    }

    val inner = size.width - PAD * 2
    val line = lineHeight(ctx, 14).value
    val bars = if (card.sets > 0) listOf(true, false) else listOf(false)
    // What the words and the picture share, once the label, the bar and the button have their room.
    fun left(bar: Boolean) = size.height - PAD * 2 - lineHeight(ctx, if (card.sets > 0) 15 else 14) - 8.dp - (if (bar) 6.dp + GAP else 0.dp) - (if (card.step != null) BUTTON + GAP else 0.dp)
    // A tall widget has more room for the picture under the words than beside them.
    val beside = anim != null && size.width >= 230.dp && left(bars.first()) < 230.dp
    val picture = if (beside) minOf(inner * 0.42f, 150.dp) else 0.dp
    val wide = (inner - (if (beside) picture + GAP else 0.dp)).value
    // The lines each of the words takes: on a narrow widget "Workout B tomorrow" needs two. Without room for all of them the last go first.
    val lines = card.details.map { if (wordWidth(ctx, it, 14).value <= wide) 1 else 2 }
    // What to do in the set matters more than a large name, or than the bar, which only repeats the count.
    val fit = (lines.size downTo 1).map { lines.take(it) }.firstNotNullOfOrNull { l ->
        bars.firstOrNull { Art.fits(ctx, card.title, 17f, wide, lines = 2, most = left(it).value - 4f - l.sum() * line) }?.let { it to l }
    }
    val bar = fit?.first ?: bars.first()
    val room = left(bar)
    val details = card.details.zip(fit?.second.orEmpty())
    val under = details.sumOf { it.second } * line + (if (details.isEmpty()) 0f else 4f)
    val title = Art.words(ctx, card.title, 24f, 17f, wide, lines = 2, most = room.value - under)
    val below = room - (title.hDp + under).dp - GAP
    Column(box.padding(PAD)) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val free = inner - 20.dp - (if (card.sets > 0) wordWidth(ctx, "${card.sets}/${card.sets}", 15) + 8.dp else 0.dp)
            // Whole, or in short, or most of a long name of the person's own. A few letters of it say nothing: then there's only the icon.
            val label = listOf(card.label, card.brief).firstOrNull { wordWidth(ctx, it, 14) <= free }
                ?: cut(ctx, card.label, 14, free).takeIf { it.length > 8 && card.brief == card.label }
            Label(R.drawable.ic_w_dumbbell, label ?: card.label, p.onWorkSoft, GlanceModifier.defaultWeight(), if (label != null) Dp.Infinity else 0.dp)
            if (card.sets > 0) Count(card.done, card.sets, p.onWorkSoft)
        }
        Spacer(GlanceModifier.height(8.dp))
        Row(GlanceModifier.fillMaxWidth().defaultWeight()) {
            Column(GlanceModifier.defaultWeight()) {
                Tinted(title, p.ink, card.title)
                if (details.isNotEmpty()) Spacer(GlanceModifier.height(4.dp))
                details.forEach { (t, n) -> Text(t, style = TextStyle(color = p.onWorkSoft, fontSize = type(14)), maxLines = n) }
                if (anim != null && !beside && below >= 72.dp) {
                    Spacer(GlanceModifier.height(GAP))
                    Picture(inner, below)
                }
            }
            if (beside) {
                Spacer(GlanceModifier.width(GAP))
                Picture(picture, room)
            }
        }
        if (bar) {
            Spacer(GlanceModifier.height(GAP))
            Box(GlanceModifier.fillMaxWidth().height(6.dp).cornerRadius(3.dp).background(p.card)) {
                if (card.done > 0) Box(GlanceModifier.width(inner * (card.done.toFloat() / card.sets)).height(6.dp).cornerRadius(3.dp).background(p.work)) {}
            }
        }
        card.step?.let { s ->
            Spacer(GlanceModifier.height(GAP))
            Buttons(card, s, run, inner, p)
        }
    }
}

private fun icon(s: WorkoutCard.Step) = when (s) {
    WorkoutCard.Step.Start -> R.drawable.ic_w_play
    WorkoutCard.Step.Timer -> R.drawable.ic_w_timer
    else -> R.drawable.ic_w_check
}

/** The main button, with Skip beside it as a word, an arrow, or left out, whichever there's room for. */
@Composable
private fun Buttons(card: WorkoutCard, s: WorkoutCard.Step, run: Action, width: Dp, p: WPalette) {
    val ctx = LocalContext.current
    val skipWord = pillWidth(ctx, "Skip", icon = false)
    val least = pillWidth(ctx, s.short, icon = false)
    val skip = when {
        !card.skip || width < least + 8.dp + BUTTON -> 0.dp
        width < least + 8.dp + skipWord -> BUTTON
        else -> skipWord
    }
    val main = width - (if (skip > 0.dp) skip + 8.dp else 0.dp)
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        PillButton(if (pillWidth(ctx, s.words, icon = false) <= main) s.words else s.short, icon(s), run, p.work, p.onWork, GlanceModifier.defaultWeight(), main)
        if (skip > 0.dp) {
            Spacer(GlanceModifier.width(8.dp))
            val go = actionRunCallback<SkipAction>()
            if (skip == BUTTON) CircleIconButton(ImageProvider(R.drawable.ic_w_skip), "Skip", go, GlanceModifier.size(BUTTON), backgroundColor = p.workButton, contentColor = p.onWorkSoft)
            else PillButton("Skip", null, go, p.workButton, p.onWorkSoft, GlanceModifier.width(skip), skip)
        }
    }
}
