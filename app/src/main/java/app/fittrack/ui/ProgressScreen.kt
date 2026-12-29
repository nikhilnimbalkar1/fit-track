package app.fittrack.ui

import kotlin.math.abs
import app.fittrack.data.pace
import app.fittrack.data.goalShare
import app.fittrack.data.goalLeft
import app.fittrack.data.Ranges
import app.fittrack.data.GoalWay
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.TextButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.fittrack.data.AppData
import app.fittrack.data.Session
import app.fittrack.data.WeekReport
import app.fittrack.data.bests
import app.fittrack.data.loggedLifts
import app.fittrack.data.strengthSeries
import app.fittrack.data.setTimeSeries
import app.fittrack.data.workSeries
import app.fittrack.data.mmss
import app.fittrack.data.Day
import app.fittrack.data.Store
import app.fittrack.data.Weigh
import app.fittrack.data.dayLog
import app.fittrack.data.dec2
import app.fittrack.data.trend
import app.fittrack.data.trendRate
import app.fittrack.data.weekReport
import app.fittrack.data.weekStart
import app.fittrack.data.fmt
import app.fittrack.data.kg1
import app.fittrack.data.plan
import app.fittrack.data.target
import app.fittrack.data.totals
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun ProgressScreen(d: AppData, snack: SnackbarHostState, weigh: Weighing? = null, onRequestHandled: () -> Unit = {}, start: String = "body") = Domain(Tab.Progress) { ProgressScreenIn(d, snack, weigh, onRequestHandled, start) }

/** Opening Progress for the weight, from Today or the widget: to look at it, or ready to type a new one. */
enum class Weighing { Look, Type }

/** Where the weight card is in the list, for "Weigh in" elsewhere in the app. */
private const val AT_WEIGHT = 3

/** ProgressScreen in its part's colour; [Domain] above sets it. */
@Composable
private fun ProgressScreenIn(d: AppData, snack: SnackbarHostState, weigh: Weighing?, onRequestHandled: () -> Unit, start: String) {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val today = today()
    val pl = plan(d)
    val p = d.profile
    val cur = pl.cur
    val lost = p.startKg - cur
    val list = rememberLazyListState()
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var kgText by rememberSaveable { mutableStateOf("") }
    var kgDay by rememberDay(today)
    var tried by rememberSaveable { mutableStateOf(false) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var showAll by rememberSaveable { mutableStateOf(false) }
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    val week = (6 downTo 0).map { Day.add(today, -it.toLong()) }
    val tr = remember(d.weights) { trend(d.weights) }
    val rate = trendRate(tr, today)
    val report = remember(d, today) { weekReport(d, weekStart(today), today) }

    var section by rememberSaveable { mutableStateOf(start) }
    // Asked for the weight: the Body page, wherever Progress was left, and the weight field ready to type in.
    LaunchedEffect(weigh) {
        if (weigh == null) return@LaunchedEffect
        section = "body"
        withFrameNanos { }
        list.scrollToItem(if (weigh == Weighing.Type) AT_WEIGHT else 0)
        if (weigh == Weighing.Type) {
            withFrameNanos { }
            runCatching { focus.requestFocus() }
            keyboard?.show()
        }
        onRequestHandled()
    }
    fun setWeight(day: String, kg: Double, message: String) = nav.scope.launch {
        snack.undoable(ctx, message, Store.change(ctx) { it.copy(weights = (it.weights.filter { w -> w.day != day } + Weigh(day, kg)).sortedBy { w -> w.day }) })
    }
    fun log() {
        if (!inRange(kgText, Ranges.KG)) { tried = true; return }
        val kg = tenth(kgText.toDouble())
        setWeight(kgDay, kg, "Logged ${kg1(kg)} kg")
        kgText = ""
        tried = false
        kgDay = today
        keyboard?.hide()
    }

    // The section switch sits in the lavender band, under the title: white for the one shown.
    val band = tabColors()
    ScreenScaffold("Progress", listState = list, onMenu = nav.menu, headerExtra = {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            val opts = listOf("body" to "Body", "strength" to "Strength", "food" to "Food")
            val colors = SegmentedButtonDefaults.colors(
                activeContainerColor = MaterialTheme.colorScheme.surfaceContainer, activeContentColor = MaterialTheme.colorScheme.primary,
                activeBorderColor = band.onBand.copy(alpha = 0.18f), inactiveContainerColor = Color.Transparent,
                inactiveContentColor = band.onBand, inactiveBorderColor = band.onBand.copy(alpha = 0.18f),
            )
            opts.forEachIndexed { i, (k, label) ->
                SegmentedButton(selected = section == k, onClick = { section = k }, shape = SegmentedButtonDefaults.itemShape(i, opts.size), colors = colors) { Tight { Text(label, maxLines = 1) } }
            }
        }
    }) {
        when (section) {
            "body" -> {
                item {
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatTile("Trend", "${kg1(tenth(tr.lastOrNull()?.kg ?: cur))} kg", Modifier.weight(1f).fillMaxHeight(), highlight = true,
                            note = rate?.let { (if (it > 0.005) "+" else if (it < -0.005) "−" else "±") + dec2((abs(it) * 100).roundToInt() / 100.0) + " kg a week" })
                        StatTile(if (lost < 0) "Gained" else "Lost", "${kg1(abs(tenth(lost)))} kg", Modifier.weight(1f).fillMaxHeight())
                    }
                }
                item {
                    val share = goalShare(d)
                    val left = goalLeft(d)
                    FitCard {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text("${(share * 100).roundToInt()}%", style = MaterialTheme.typography.displaySmall.copy(fontSize = 28.sp, lineHeight = 36.sp))
                            Text("  to ${kg1(p.goalKg)} kg", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
                        }
                        LinearProgressIndicator(progress = { share.toFloat() }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(10.dp).clip(CircleShape), trackColor = MaterialTheme.colorScheme.surfaceContainerHighest, drawStopIndicator = {})
                        if (left >= 0.05) Facts("${kg1(tenth(left))} kg to ${if (pl.way == GoalWay.Gain) "gain" else "go"}", Day.monthYear(goalDay(today, left, pace(p, pl.way))), Modifier.padding(top = 10.dp))
                        else Text("Goal reached", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp))
                    }
                }
                item {
                    FitCard(padding = 16.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Weigh in", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            TextButton(onClick = { picking = true }) {
                                Icon(Icons.Filled.CalendarMonth, contentDescription = "Choose the day", modifier = Modifier.size(20.dp))
                                Text(Day.label(kgDay, today), modifier = Modifier.padding(start = 8.dp))
                            }
                        }
                        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            NumberField("Weight, kg", kgText, { kgText = it }, Ranges.KG, "kg", Modifier.weight(1f), tried = tried, placeholder = kg1(cur), focus = focus, onDone = ::log)
                            // As tall as the field's box, which starts under the room for its label.
                            Button(onClick = ::log, modifier = Modifier.padding(top = 8.dp).height(56.dp)) { Text("Log") }
                        }
                    }
                }
                item {
                    FitCard {
                        Text("Weight", style = MaterialTheme.typography.titleMedium)
                        WeightChart(d.weights, tr, p.goalKg, pace(p, pl.way), p.startKg, pl.way, today)
                    }
                }
                val all = d.weights.sortedByDescending { it.day }
                if (all.isNotEmpty()) item { Header("Weigh-ins", action = if (all.size > FEW) (if (showAll) "Show less" else "Show all") else null, onAction = { showAll = !showAll }) }
                if (showAll && all.size > FEW) {
                    // Every weigh-in, a block for each month.
                    all.groupBy { it.day.take(7) }.forEach { (month, ws) ->
                        item(key = month) { WeighIns(ws, today, title = Day.monthYear(ws.first().day)) { opened = it.day } }
                    }
                } else if (all.isNotEmpty()) item { WeighIns(all.take(FEW), today) { opened = it.day } }
            }
            "strength" -> {
                item { MusclesCard(d.workout, today) }
                item { StrengthCard(d.workout.sessions) }
                val work = workSeries(d.workout.sessions)
                if (work.isNotEmpty()) {
                    item {
                        FitCard {
                            Text("Time under work", style = MaterialTheme.typography.titleMedium)
                            if (work.size >= 2) LineChart(work)
                            Stats(listOf(mmss((work.last().second * 60).roundToInt()) to "last workout", mmss((work.map { it.second }.average() * 60).roundToInt()) to "average"), Modifier.padding(top = 8.dp))
                        }
                    }
                }
                val top = bests(d.workout.sessions).values.sortedByDescending { it.e1rm }
                if (top.isNotEmpty()) {
                    item { Header("Personal bests") }
                    item {
                        Group {
                            top.forEach { b ->
                                row { ListRow(it, b.name, Day.short(b.day), icon = Icons.Filled.EmojiEvents, iconTint = MaterialTheme.colorScheme.onTertiaryContainer, iconBg = MaterialTheme.colorScheme.tertiaryContainer, trailing = { Text(setText(b.set), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary) }) }
                            }
                        }
                    }
                }
                if (d.steps.on || d.steps.days.isNotEmpty()) item { StepsWeekCard(d, today) }
                item {
                    FitCard {
                        Text("Activity", style = MaterialTheme.typography.titleMedium)
                        val acts = week.map { dayLog(d, it).act }
                        Row(Modifier.fillMaxWidth().padding(top = 12.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatTile("Sessions", "${acts.sumOf { it.size }}", Modifier.weight(1f).fillMaxHeight())
                            StatTile("Minutes", fmt(acts.sumOf { l -> l.sumOf { it.min } }), Modifier.weight(1f).fillMaxHeight())
                            StatTile("Burned", fmt(acts.sumOf { l -> l.sumOf { it.kcal } }), Modifier.weight(1f).fillMaxHeight())
                        }
                        Row(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                            week.forEachIndexed { i, day ->
                                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(Day.initial(day), style = MaterialTheme.typography.labelMedium)
                                    Box(
                                        Modifier.padding(top = 4.dp).size(26.dp).clip(CircleShape)
                                            .background(if (acts[i].isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest),
                                    )
                                    val m = acts[i].sumOf { it.min }
                                    Text(if (m > 0) "${m}m" else "", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                item { WeekCard(report) { nav.push("report") } }
                item {
                    FitCard {
                        Text("Last 7 days", style = MaterialTheme.typography.titleMedium)
                        val vals = week.map { totals(dayLog(d, it).food).kcal }
                        val scale = max(pl.kcal * 1.3, (vals.maxOrNull() ?: 0).toDouble())
                        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            week.forEachIndexed { i, day ->
                                val over = pl.way != GoalWay.Gain && vals[i] > target(d, day, pl)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(Day.weekday(day), modifier = Modifier.width(40.dp))
                                    Box(Modifier.weight(1f).height(18.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                                        if (vals[i] > 0) Box(Modifier.fillMaxHeight().fillMaxWidth((vals[i] / scale).toFloat().coerceIn(0f, 1f)).clip(CircleShape).background(if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary))
                                    }
                                    Text(if (vals[i] > 0) fmt(vals[i]) else "–", textAlign = TextAlign.End, style = MaterialTheme.typography.titleSmall, modifier = Modifier.width(60.dp))
                                }
                            }
                        }
                        val logged = vals.filter { it > 0 }
                        Stats(listOfNotNull(if (logged.isNotEmpty()) fmt(logged.average()) to "average" else null, fmt(pl.kcal) to "target"), Modifier.padding(top = 12.dp))
                    }
                }
            }
        }
    }
    if (picking) DayPickerDialog(kgDay, today, onDismiss = { picking = false }, action = "Choose") { kgDay = it; picking = false }
    d.weights.firstOrNull { it.day == opened }?.let { w ->
        WeighDialog(
            w, today, onDismiss = { opened = null },
            onSave = { kg -> opened = null; if (kg != w.kg) setWeight(w.day, kg, "Changed to ${kg1(kg)} kg") },
            onDelete = {
                opened = null
                nav.scope.launch { snack.undoable(ctx, "Weigh-in deleted", Store.change(ctx) { x -> x.copy(weights = x.weights.filter { y -> y.day != w.day }) }) }
            },
        )
    }
}

/** How many weigh-ins show before "Show all". */
private const val FEW = 4

private fun tenth(x: Double) = (x * 10).roundToInt() / 10.0

/** When the goal is reached with [left] kilos to go at [pace] kilos a week. */
private fun goalDay(from: String, left: Double, pace: Double): String = Day.add(from, ceil(left / pace * 7).toLong())

@Composable
private fun WeighIns(ws: List<Weigh>, today: String, title: String? = null, onOpen: (Weigh) -> Unit) {
    Group(title = title) {
        ws.forEach { w -> row { ListRow(it, "${kg1(w.kg)} kg", Day.label(w.day, today), onClick = { onOpen(w) }) } }
    }
}

/** One weigh-in, to correct or delete. */
@Composable
private fun WeighDialog(w: Weigh, today: String, onDismiss: () -> Unit, onSave: (Double) -> Unit, onDelete: () -> Unit) {
    var text by rememberSaveable(w.day) { mutableStateOf(kg1(w.kg)) }
    var tried by rememberSaveable(w.day) { mutableStateOf(false) }
    val save = { if (inRange(text, Ranges.KG)) onSave(tenth(text.toDouble())) else tried = true }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(Day.label(w.day, today)) },
        text = { NumberField("Weight, kg", text, { text = it }, Ranges.KG, "kg", Modifier.fillMaxWidth(), tried = tried, onDone = save) },
        confirmButton = { TextButton(onClick = save) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDelete) { Text("Delete") } },
    )
}

/** Weigh-ins over time, the goal as a dashed line and a dotted line to the goal date at the planned pace. */
@Composable
private fun WeightChart(points: List<Weigh>, tr: List<Weigh>, goal: Double, pace: Double, startKg: Double, way: GoalWay, today: String) = Tight(1.3f) {
    val pts = points.sortedBy { it.day }.ifEmpty { listOf(Weigh(today, startKg)) }
    val last = pts.last()
    val left = when (way) { GoalWay.Lose -> max(0.0, last.kg - goal); GoalWay.Gain -> max(0.0, goal - last.kg); GoalWay.Hold -> 0.0 }
    val eta = goalDay(last.day, left, pace)
    val t0 = pts.first().day
    // Show the data plus a stretch ahead; a goal months away is pointed at, not drawn to scale.
    val ahead = max(Day.between(t0, last.day), 28L)
    val tEnd = if (Day.between(t0, eta) > Day.between(t0, last.day) + ahead) Day.add(last.day, ahead) else eta
    val span = max(Day.between(t0, tEnd), 14L)
    val kgs = pts.map { it.kg } + tr.map { it.kg } + goal
    val hi = ceil(kgs.max() + 1)
    val lo = floor(kgs.min() - 1)
    val line = MaterialTheme.colorScheme.primary
    val goalColor = MaterialTheme.colorScheme.tertiary
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    // The years show once the chart covers more than one.
    val years = t0.take(4) != tEnd.take(4)
    val end = if (left <= 0) Day.short(last.day, years) else if (tEnd != eta) "goal ~" + Day.monthYear(eta) else "~" + Day.short(eta, years)
    TimeChart(t0, span, Day.short(t0, years), end, lo, hi, 5, Modifier.height(220.dp).padding(top = 8.dp), label = { it.toInt().toString() }) { x, y, measurer, small ->
        drawLine(goalColor, Offset(x(t0), y(goal)), Offset(x(Day.add(t0, span)), y(goal)), 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))
        val goalLabel = measurer.measure("Goal ${kg1(goal)}", small.copy(color = goalColor, fontWeight = FontWeight.Bold))
        drawText(goalLabel, topLeft = Offset(x(Day.add(t0, span)) - goalLabel.size.width, y(goal) - goalLabel.size.height - 2.dp.toPx()))
        if (left > 0) {
            val f = Day.between(last.day, tEnd).toDouble() / max(1L, Day.between(last.day, eta))
            drawLine(soft, Offset(x(last.day), y(last.kg)), Offset(x(tEnd), y(last.kg + (goal - last.kg) * f)), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 10f)))
        }
        if (tr.size >= 2) {
            pts.forEach { drawCircle(soft.copy(alpha = 0.55f), 3.dp.toPx(), Offset(x(it.day), y(it.kg))) }
            val path = Path()
            tr.forEachIndexed { i, w -> if (i == 0) path.moveTo(x(w.day), y(w.kg)) else path.lineTo(x(w.day), y(w.kg)) }
            drawPath(path, line, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawCircle(line, 5.dp.toPx(), Offset(x(tr.last().day), y(tr.last().kg)))
        } else {
            pts.forEach { drawCircle(line, 4.dp.toPx(), Offset(x(it.day), y(it.kg))) }
        }
    }
    if (points.isEmpty()) Text("No weigh-ins yet", style = MaterialTheme.typography.bodySmall, color = soft)
}

/**
 * The frame of a chart over time: about [lines] level lines with their values at the side, the first and last day under
 * it, and an upright line with the year at each New Year in between. [draw] gets where a day and a value go.
 */
@Composable
private fun TimeChart(
    t0: String, span: Long, from: String, to: String, lo: Double, hi: Double, lines: Int, modifier: Modifier, label: (Double) -> String,
    draw: DrawScope.(x: (String) -> Float, y: (Double) -> Float, measurer: TextMeasurer, small: TextStyle) -> Unit,
) {
    val measurer = rememberTextMeasurer()
    val grid = MaterialTheme.colorScheme.outlineVariant
    val small = TextStyle(fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    val step = max(1, ceil((hi - lo) / lines).toInt())
    val values = generateSequence(lo) { it + step }.takeWhile { it <= hi }.toList()
    Canvas(modifier.fillMaxWidth()) {
        val words = values.map { measurer.measure(label(it), small) }
        val first = measurer.measure(from, small)
        val last = measurer.measure(to, small)
        val left = words.maxOf { it.size.width } + 10.dp.toPx()
        val right = size.width - 8.dp.toPx()
        val top = 12.dp.toPx()
        val bottom = size.height - first.size.height - 6.dp.toPx()
        val x = { day: String -> left + Day.between(t0, day).toFloat() / span * (right - left) }
        val y = { v: Double -> top + ((hi - v) / (hi - lo)).toFloat() * (bottom - top) }
        values.forEachIndexed { i, v ->
            drawLine(grid, Offset(left, y(v)), Offset(right, y(v)), 1f)
            drawText(words[i], topLeft = Offset(0f, y(v) - words[i].size.height / 2f))
        }
        val under = bottom + 4.dp.toPx()
        val gap = 6.dp.toPx()
        Day.newYears(t0, Day.add(t0, span)).forEach { day ->
            drawLine(grid, Offset(x(day), top), Offset(x(day), bottom), 1.dp.toPx())
            val year = measurer.measure(day.take(4), small)
            val at = x(day) - year.size.width / 2f
            if (at > left + first.size.width + gap && at + year.size.width < right - last.size.width - gap) drawText(year, topLeft = Offset(at, under))
        }
        drawText(first, topLeft = Offset(left, under))
        drawText(last, topLeft = Offset(right - last.size.width, under))
        draw(x, y, measurer, small)
    }
}

@Composable
private fun WeekCard(r: WeekReport, onOpen: () -> Unit) {
    FitCard {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("This week", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = onOpen) { Text("Weekly report") }
            }
            Stats(listOfNotNull(
                if (r.daysLogged > 0) fmt(r.avgKcal) to "kcal a day" else null,
                "${r.workouts}" to if (r.workouts == 1) "workout" else "workouts",
                r.trendChange?.let { (if (it > 0) "+" else if (it < 0) "−" else "±") + kg1(kotlin.math.abs(it)) to "kg trend" },
            ))
        }
    }
}

@Composable
private fun StrengthCard(sessions: List<Session>) {
    val lifts = remember(sessions) { loggedLifts(sessions) }
    var pick by rememberSaveable { mutableStateOf<String?>(null) }
    val id = pick?.takeIf { p -> lifts.any { it.first == p } } ?: lifts.firstOrNull()?.first
    FitCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Strength", style = MaterialTheme.typography.titleMedium)
            if (id == null) {
                Text("No lifts logged yet", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                return@Column
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(lifts, key = { it.first }) { (lid, name) -> FilterChip(selected = lid == id, onClick = { pick = lid }, label = { Text(name) }) }
            }
            val series = remember(sessions, id) { strengthSeries(sessions, id) }
            val best = remember(sessions) { bests(sessions) }[id]
            if (series.size >= 2) LineChart(series)
            val times = remember(sessions, id) { setTimeSeries(sessions, id) }
            if (times.isNotEmpty()) {
                Text("Average set time", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                if (times.size >= 2) LineChart(times, label = { mmss(it.toInt()) })
                Stats(listOfNotNull(mmss(times.last().second.toInt()) to "last time", if (times.size >= 2) mmss(times.first().second.toInt()) to "first" else null))
            }
            if (best != null) {
                Stats(listOf(setText(best.set) to "best set", "${kg1((best.e1rm * 10).roundToInt() / 10.0)} kg" to "est. 1-rep max"), Modifier.padding(top = 8.dp))
            }
        }
    }
}

/** A plain line over time, for the strength and time charts. */
@Composable
fun LineChart(points: List<Pair<String, Double>>, label: (Double) -> String = { it.toInt().toString() }) = Tight(1.3f) {
    val line = MaterialTheme.colorScheme.primary
    val lo = floor(points.minOf { it.second } - 1)
    val hi = ceil(points.maxOf { it.second } + 1)
    val t0 = points.first().first
    val t1 = points.last().first
    val years = t0.take(4) != t1.take(4)
    TimeChart(t0, max(1L, Day.between(t0, t1)), Day.short(t0, years), Day.short(t1, years), lo, hi, 4, Modifier.height(160.dp), label) { x, y, _, _ ->
        val path = Path()
        points.forEachIndexed { i, (d, v) -> if (i == 0) path.moveTo(x(d), y(v)) else path.lineTo(x(d), y(v)) }
        drawPath(path, line, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        points.forEach { (d, v) -> drawCircle(line, 4.dp.toPx(), Offset(x(d), y(v))) }
    }
}
