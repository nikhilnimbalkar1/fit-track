package app.fittrack.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.TextButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.fittrack.data.AppData
import app.fittrack.data.Session
import app.fittrack.data.WeekReport
import app.fittrack.data.bests
import app.fittrack.data.loggedLifts
import app.fittrack.data.reportLine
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
fun ProgressScreen(d: AppData, snack: SnackbarHostState, start: String = "body") {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = Day.today()
    val pl = plan(d)
    val p = d.profile
    val cur = pl.cur
    val lost = p.startKg - cur
    val toGo = max(0.0, cur - p.goalKg)
    val weeks = toGo / p.rate
    val eta = Day.add(today, ceil(weeks * 7).toLong())
    val pct = if (p.startKg > p.goalKg) (lost / (p.startKg - p.goalKg) * 100).coerceIn(0.0, 100.0) else 100.0
    var kgText by remember { mutableStateOf("") }
    var showAll by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Weigh?>(null) }
    var kgError by remember { mutableStateOf<String?>(null) }
    val week = (6 downTo 0).map { Day.add(today, -it.toLong()) }
    val nav = LocalNav.current
    val tr = remember(d.weights) { trend(d.weights) }
    val rate = trendRate(tr, today)
    val report = remember(d, today) { weekReport(d, weekStart(today), today) }

    var section by rememberSaveable { mutableStateOf(start) }
    ScreenScaffold("Progress", actions = { ProfileAction(d) }) {
        item {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                val opts = listOf("body" to "Body", "strength" to "Strength", "food" to "Food")
                opts.forEachIndexed { i, (k, label) ->
                    SegmentedButton(selected = section == k, onClick = { section = k }, shape = SegmentedButtonDefaults.itemShape(i, opts.size)) { Text(label) }
                }
            }
        }
        when (section) {
            "body" -> {
                item {
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatTile("Trend", tr.lastOrNull()?.let { "${kg1((it.kg * 10).roundToInt() / 10.0)} kg" } ?: "${kg1(cur)} kg", Modifier.weight(1f).fillMaxHeight(), highlight = true,
                            note = rate?.let { (if (it > 0.005) "+" else if (it < -0.005) "−" else "±") + dec2((kotlin.math.abs(it) * 100).roundToInt() / 100.0) + " kg a week" } ?: "Last weigh-in ${kg1(cur)} kg")
                        StatTile(if (lost < 0) "Gained" else "Lost", "${kg1(kotlin.math.abs((lost * 10).roundToInt() / 10.0))} kg", Modifier.weight(1f).fillMaxHeight(), note = "since ${kg1(p.startKg)} kg")
                    }
                }
                item {
                    FitCard {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text("${pct.roundToInt()}%", style = MaterialTheme.typography.headlineMedium)
                            Text("  of the way to ${kg1(p.goalKg)} kg", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
                        }
                        LinearProgressIndicator(progress = { (pct / 100).toFloat() }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(10.dp).clip(CircleShape), trackColor = MaterialTheme.colorScheme.surfaceContainerHighest, drawStopIndicator = {})
                        Text(
                            if (toGo > 0) "${kg1((toGo * 10).roundToInt() / 10.0)} kg to go · about ${ceil(weeks).toInt()} weeks, by ${Day.monthYear(eta)}" else "Goal reached",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp),
                        )
                    }
                }
                item {
                    FitCard(padding = 16.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedTextField(
                                kgText, { kgText = decimal(it, 5); kgError = null },
                                label = { Text("Today's weight, kg") }, singleLine = true,
                                isError = kgError != null, supportingText = kgError?.let { { Text(it) } },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                            )
                            Button(onClick = {
                                val kg = kgText.toDoubleOrNull()?.let { (it * 10).roundToInt() / 10.0 }
                                if (kg == null || kg <= 25 || kg >= 350) {
                                    kgError = "Enter a weight in kg"
                                } else {
                                    kgText = ""
                                    scope.launch {
                                        Store.update(ctx, undoable = true) { it.copy(weights = it.weights.filter { w -> w.day != today } + Weigh(today, kg)) }
                                        snack.undoable(ctx, "Logged ${kg1(kg)} kg")
                                    }
                                }
                            }, modifier = Modifier.height(56.dp)) { Text("Log") }
                        }
                    }
                }
                item {
                    FitCard {
                        Text("Weight", style = MaterialTheme.typography.titleMedium)
                        WeightChart(d.weights, tr, p.goalKg, p.rate, p.startKg, today)
                    }
                }
                val all = d.weights.sortedByDescending { it.day }
                val ws = if (showAll) all.take(60) else all.take(4)
                if (ws.isNotEmpty()) {
                    item { Header("Weigh-ins", action = if (all.size > 4) (if (showAll) "Show less" else "Show all") else null, onAction = { showAll = !showAll }) }
                    item {
                        Group {
                            ws.forEach { w ->
                                row { ListRow(it, "${kg1(w.kg)} kg", Day.label(w.day, today), onClick = { deleting = w }) }
                            }
                        }
                    }
                }
            }
            "strength" -> {
                item { StrengthCard(d.workout.sessions) }
                val work = workSeries(d.workout.sessions)
                if (work.isNotEmpty()) {
                    item {
                        FitCard {
                            Text("Time under work", style = MaterialTheme.typography.titleMedium)
                            Text("Minutes spent in timed sets each workout", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (work.size >= 2) LineChart(work)
                            Text("Last workout ${mmss((work.last().second * 60).roundToInt())} · average ${mmss((work.map { it.second }.average() * 60).roundToInt())}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                }
                val top = bests(d.workout.sessions).values.sortedByDescending { it.e1rm }
                if (top.isNotEmpty()) {
                    item { Header("Personal bests") }
                    item {
                        Group {
                            top.forEach { b ->
                                row { ListRow(it, b.name, "${setText(b.set)} · ${Day.short(b.day)}", icon = Icons.Filled.EmojiEvents, iconTint = MaterialTheme.colorScheme.onTertiaryContainer, iconBg = MaterialTheme.colorScheme.tertiaryContainer, trailing = { Text("${kg1((b.e1rm * 10).roundToInt() / 10.0)} kg", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary) }) }
                            }
                        }
                    }
                }
                item {
                    FitCard {
                        Text("Activity · last 7 days", style = MaterialTheme.typography.titleMedium)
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
                                val over = vals[i] > target(d, day, pl)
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
                        Text(
                            if (logged.isNotEmpty()) "Average ${fmt(logged.average())} kcal · target ${fmt(pl.kcal)}" else "Target ${fmt(pl.kcal)} kcal",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
        }
    }
    deleting?.let { w ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("${kg1(w.kg)} kg") },
            text = { Text("Weighed ${Day.label(w.day, today).replaceFirstChar { it.lowercase() }}.") },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    scope.launch {
                        Store.update(ctx, undoable = true) { x -> x.copy(weights = x.weights.filter { y -> y.day != w.day }) }
                        snack.undoable(ctx, "Weigh-in deleted")
                    }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Keep") } },
        )
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier = Modifier, highlight: Boolean = false) {
    val c = MaterialTheme.colorScheme
    ElevatedCard(modifier, colors = CardDefaults.elevatedCardColors(containerColor = if (highlight) c.primaryContainer else c.surfaceContainer)) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = if (highlight) c.onPrimaryContainer else c.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = if (highlight) c.onPrimaryContainer else c.onSurface)
        }
    }
}

/** Weigh-ins over time, the goal as a dashed line and a dotted line to the goal date at the planned pace. */
@Composable
private fun WeightChart(points: List<Weigh>, tr: List<Weigh>, goal: Double, rate: Double, startKg: Double, today: String) {
    val pts = points.sortedBy { it.day }.ifEmpty { listOf(Weigh(today, startKg)) }
    val last = pts.last()
    val weeks = max(0.0, (last.kg - goal) / rate)
    val eta = Day.add(last.day, ceil(weeks * 7).toLong())
    val t0 = pts.first().day
    // Show the data plus a stretch ahead; a goal months away is pointed at, not drawn to scale.
    val ahead = max(Day.between(t0, last.day), 28L)
    val tEnd = if (Day.between(t0, eta) > Day.between(t0, last.day) + ahead) Day.add(last.day, ahead) else eta
    val span = max(Day.between(t0, tEnd), 14L).toFloat()
    val kgs = pts.map { it.kg } + tr.map { it.kg } + goal
    val ymax = ceil(kgs.max() + 1)
    val ymin = floor(kgs.min() - 1)
    val measurer = rememberTextMeasurer()
    val line = MaterialTheme.colorScheme.primary
    val goalColor = MaterialTheme.colorScheme.tertiary
    val grid = MaterialTheme.colorScheme.outlineVariant
    val label = MaterialTheme.colorScheme.onSurfaceVariant
    val small = TextStyle(fontSize = 11.sp, color = label)
    Canvas(Modifier.fillMaxWidth().height(220.dp).padding(top = 8.dp)) {
        val left = 32.dp.toPx()
        val right = 8.dp.toPx()
        val top = 12.dp.toPx()
        val bottom = 22.dp.toPx()
        fun x(day: String) = left + Day.between(t0, day) / span * (size.width - left - right)
        fun y(v: Double) = top + ((ymax - v) / (ymax - ymin)).toFloat() * (size.height - top - bottom)
        val step = max(1, ceil((ymax - ymin) / 5).toInt())
        var v = ymin
        while (v <= ymax) {
            drawLine(grid, Offset(left, y(v)), Offset(size.width - right, y(v)), 1f)
            drawText(measurer, v.toInt().toString(), Offset(0f, y(v) - 8.dp.toPx()), small)
            v += step
        }
        drawLine(goalColor, Offset(left, y(goal)), Offset(size.width - right, y(goal)), 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))
        val goalLabel = measurer.measure("Goal ${kg1(goal)}", small.copy(color = goalColor, fontWeight = FontWeight.Bold))
        drawText(goalLabel, topLeft = Offset(size.width - right - goalLabel.size.width, y(goal) - goalLabel.size.height - 2.dp.toPx()))
        if (weeks > 0) {
            val f = Day.between(last.day, tEnd).toDouble() / max(1L, Day.between(last.day, eta))
            drawLine(label, Offset(x(last.day), y(last.kg)), Offset(x(tEnd), y(last.kg + (goal - last.kg) * f)), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 10f)))
        }
        if (tr.size >= 2) {
            pts.forEach { drawCircle(label.copy(alpha = 0.55f), 3.dp.toPx(), Offset(x(it.day), y(it.kg))) }
            val path = Path()
            tr.forEachIndexed { i, w -> if (i == 0) path.moveTo(x(w.day), y(w.kg)) else path.lineTo(x(w.day), y(w.kg)) }
            drawPath(path, line, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawCircle(line, 5.dp.toPx(), Offset(x(tr.last().day), y(tr.last().kg)))
        } else {
            pts.forEach { drawCircle(line, 4.dp.toPx(), Offset(x(it.day), y(it.kg))) }
        }
        drawText(measurer, Day.short(t0), Offset(left, size.height - bottom + 4.dp.toPx()), small)
        val end = measurer.measure(if (weeks > 0) (if (tEnd != eta) "goal ~" + Day.monthYear(eta) else "~" + Day.short(eta)) else Day.short(last.day), small)
        drawText(end, topLeft = Offset(size.width - right - end.size.width, size.height - bottom + 4.dp.toPx()))
    }
    if (points.isEmpty()) Text("Log a weigh-in to start the line.", style = MaterialTheme.typography.bodySmall, color = label)
    @Suppress("UNUSED_VARIABLE") val unused = Color.Unspecified
}

@Composable
private fun WeekCard(r: WeekReport, onOpen: () -> Unit) {
    FitCard {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("This week", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = onOpen) { Text("Weekly report") }
            }
            Text(reportLine(r).ifEmpty { "Nothing logged yet this week." }, style = MaterialTheme.typography.bodyLarge)
            if (r.daysLogged > 0) Text("On target ${r.onTarget} of ${r.daysLogged} days · protein ${r.avgProtein} of ${r.proteinTarget} g a day", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                Text("Log reps and weights in your workouts and each lift's strength shows here.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                return@Column
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(lifts, key = { it.first }) { (lid, name) -> FilterChip(selected = lid == id, onClick = { pick = lid }, label = { Text(name) }) }
            }
            val series = remember(sessions, id) { strengthSeries(sessions, id) }
            val best = remember(sessions) { bests(sessions) }[id]
            if (series.size >= 2) LineChart(series) else Text("One more session of this lift draws the line.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val times = remember(sessions, id) { setTimeSeries(sessions, id) }
            if (times.isNotEmpty()) {
                Text("Average set time", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                if (times.size >= 2) LineChart(times, label = { mmss(it.toInt()) })
                Text(
                    "Last time ${mmss(times.last().second.toInt())} a set" + if (times.size >= 2) ", first ${mmss(times.first().second.toInt())}. Slower sets at the same weight and reps mean more time under tension." else ".",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (best != null) {
                Text("Best set: ${setText(best.set)} on ${Day.short(best.day)}", fontWeight = FontWeight.SemiBold)
                Text("Estimated one-rep max ${kg1((best.e1rm * 10).roundToInt() / 10.0)} kg. The line shows each session's best estimate.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** A plain line over time, for the strength and time charts. */
@Composable
fun LineChart(points: List<Pair<String, Double>>, label: (Double) -> String = { it.toInt().toString() }) {
    val measurer = rememberTextMeasurer()
    val line = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    val small = TextStyle(fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    val lo = floor(points.minOf { it.second } - 1)
    val hi = ceil(points.maxOf { it.second } + 1)
    val t0 = points.first().first
    val span = max(1L, Day.between(t0, points.last().first)).toFloat()
    Canvas(Modifier.fillMaxWidth().height(160.dp)) {
        val left = 32.dp.toPx()
        val bottom = 20.dp.toPx()
        val top = 8.dp.toPx()
        fun x(d: String) = left + Day.between(t0, d) / span * (size.width - left - 8.dp.toPx())
        fun y(v: Double) = top + ((hi - v) / (hi - lo)).toFloat() * (size.height - top - bottom)
        val step = max(1, ceil((hi - lo) / 4).toInt())
        var v = lo
        while (v <= hi) {
            drawLine(grid, Offset(left, y(v)), Offset(size.width, y(v)), 1f)
            drawText(measurer, label(v), Offset(0f, y(v) - 8.dp.toPx()), small)
            v += step
        }
        val path = Path()
        points.forEachIndexed { i, (d, kg) -> if (i == 0) path.moveTo(x(d), y(kg)) else path.lineTo(x(d), y(kg)) }
        drawPath(path, line, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        points.forEach { (d, kg) -> drawCircle(line, 4.dp.toPx(), Offset(x(d), y(kg))) }
        drawText(measurer, Day.short(t0), Offset(left, size.height - bottom + 4.dp.toPx()), small)
        val end = measurer.measure(Day.short(points.last().first), small)
        drawText(end, topLeft = Offset(size.width - end.size.width, size.height - bottom + 4.dp.toPx()))
    }
}
