package app.fittrack.ui

import app.fittrack.data.GoalWay
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import app.fittrack.data.nextLine
import app.fittrack.data.isRestDay
import app.fittrack.data.planName
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.fittrack.anim.rememberAnims
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.Next
import app.fittrack.data.Store
import app.fittrack.data.addWater
import app.fittrack.data.dayLog
import app.fittrack.data.dec2
import app.fittrack.data.fmt
import app.fittrack.data.kg1
import app.fittrack.data.greeting
import app.fittrack.data.liftsOf
import app.fittrack.data.mealNow
import app.fittrack.data.nextUp
import app.fittrack.data.phaseOn
import app.fittrack.data.plan
import app.fittrack.data.progressOf
import app.fittrack.data.setsDone
import app.fittrack.data.streak
import app.fittrack.data.target
import app.fittrack.data.todayLetter
import app.fittrack.data.totals
import app.fittrack.data.trend
import app.fittrack.data.trendRate
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

@Composable
fun TodayScreen(d: AppData, snack: SnackbarHostState) = Domain(Tab.Today) { TodayScreenIn(d, snack) }

/** TodayScreen in its part's colour; [Domain] above sets it. */
@Composable
private fun TodayScreenIn(d: AppData, snack: SnackbarHostState) {
    val nav = LocalNav.current
    val today = today()
    val hour = rememberHour()
    val notices = rememberNotices(d)
    val first = d.profile.name.trim().substringBefore(' ')
    val state = rememberLazyListState()
    // Each card takes the colour of the part it belongs to: calories are Food's, the workout is Workout's.
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), state = state, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item(key = "band") {
                TabHeader(
                    greeting(hour) + if (first.isNotEmpty()) ", $first" else "", nav.menu, Modifier.bleed(16.dp).padding(bottom = 4.dp),
                    label = LocalDate.parse(today).format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)).uppercase(Locale.ENGLISH),
                )
            }
            notices.forEach { n -> item(key = n.title) { NoticeCard(n) } }
            item { Domain(Tab.Food) { CaloriesCard(d, today) { nav.tab(TAB_FOOD) } } }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Domain(Tab.Food) { QuickAction("Log food", Icons.Filled.Add, Modifier.weight(1f)) { nav.food(mealNow()) } }
                    Domain(Tab.Workout) { QuickAction("Activity", Icons.AutoMirrored.Filled.DirectionsRun, Modifier.weight(1f)) { nav.push("activity") } }
                    Domain(Tab.Progress) { QuickAction("Weigh in", Icons.Filled.MonitorWeight, Modifier.weight(1f)) { nav.weigh(true) } }
                }
            }
            item { Domain(Tab.Workout) { WorkoutTodayCard(d, today) { nav.tab(TAB_WORKOUT) } } }
            item {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Domain(Tab.Food) { WaterTile(d, today, Modifier.weight(1f).fillMaxHeight()) }
                    Domain(Tab.Progress) { WeightTile(d, today, Modifier.weight(1f).fillMaxHeight()) { nav.weigh(false) } }
                }
            }
            item { Domain(Tab.Progress) { StepsCard(d, today) } }
            item { CoachCard(d, today) { nav.push("coach") } }
            item { Domain(Tab.Food) { WeekCard(d, today, onReport = { nav.push("report") }) } }
        }
        StatusScrim(state)
    }
}

/** A ring that fills as the day's calories are eaten; red once over, unless the goal is to [gain]. */
@Composable
fun CalorieRing(eaten: Int, target: Int, size: Dp, stroke: Dp, gain: Boolean, content: @Composable () -> Unit) {
    val c = MaterialTheme.colorScheme
    val over = eaten > target && !gain
    val track = c.onSurface.copy(alpha = 0.08f)
    val fill = if (over) c.error else c.primary
    val share = if (target > 0) min(1f, eaten.toFloat() / target) else 0f
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = stroke.toPx()
            val tl = Offset(s / 2, s / 2)
            val sz = Size(this.size.width - s, this.size.height - s)
            drawArc(track, -90f, 360f, false, topLeft = tl, size = sz, style = Stroke(s, cap = StrokeCap.Round))
            if (share > 0f) drawArc(fill, -90f, 360f * share, false, topLeft = tl, size = sz, style = Stroke(s, cap = StrokeCap.Round))
        }
        content()
    }
}

@Composable
private fun CaloriesCard(d: AppData, today: String, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val pl = plan(d)
    val log = dayLog(d, today)
    val t = totals(log.food)
    val tg = target(d, today, pl)
    val left = tg - t.kcal
    val on = c.onSurface
    FitCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CalorieRing(t.kcal, tg, 132.dp, 12.dp, gain = pl.way == GoalWay.Gain) {
                Tight { Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(fmt(abs(left)), style = MaterialTheme.typography.displaySmall.copy(fontSize = 34.sp, lineHeight = 38.sp), color = on)
                    Text(if (left < 0) "kcal over" else "kcal left", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                } }
            }
            Spacer(Modifier.width(20.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MiniStat(Icons.Filled.Restaurant, "Eaten", fmt(t.kcal))
                MiniStat(Icons.Filled.LocalFireDepartment, "Burned", fmt(app.fittrack.data.burned(d, today)))
                MiniStat(Icons.Filled.CheckCircle, "Target", fmt(tg))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            MacroBar("Protein", t.p, pl.prot, Modifier.weight(1f))
            MacroBar("Carbs", t.c, pl.carb, Modifier.weight(1f))
            MacroBar("Fat", t.f, pl.fat, Modifier.weight(1f))
        }
    }
}

@Composable
private fun MiniStat(icon: ImageVector, label: String, value: String) {
    val c = MaterialTheme.colorScheme
    val on = c.onSurface
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = c.primary, modifier = Modifier.size(18.dp))
        Column(Modifier.padding(start = 8.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, color = on)
        }
    }
}

@Composable
private fun QuickAction(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = modifier, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            Tight { Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 6.dp), maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}

@Composable
private fun WorkoutTodayCard(d: AppData, today: String, onOpen: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val anims = rememberAnims()
    val w = d.workout
    val letter = todayLetter(w, today)
    val phase = phaseOn(w, today)
    val days = streak(w, today)
    val run: @Composable () -> Unit = { if (days > 0) Tight(1f) { Pill("$days-day streak", c.tertiaryContainer, c.onTertiaryContainer, Icons.Filled.LocalFireDepartment) } }
    val narrow = narrowScreen()
    FitCard(onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Filled.FitnessCenter)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                val rest = letter == null && isRestDay(w, today, today)
                val none = app.fittrack.data.letters(w).isEmpty()
                Fit(if (none) "No workouts yet" else if (letter != null) planName(w, letter) else if (rest) "Rest day" else "Workout done", MaterialTheme.typography.titleMedium, lines = 3)
                if (phase?.deload == true) Text("Deload week", style = MaterialTheme.typography.bodyMedium, color = c.tertiary)
                if (narrow && days > 0) Box(Modifier.padding(top = 6.dp)) { run() }
            }
            if (!narrow) run()
        }
        if (letter == null) {
            val s = w.sessions.lastOrNull { it.day == today }
            if (s != null) Stats(sessionStats(s), Modifier.padding(top = 16.dp))
            nextLine(w, today)?.let { Text("Next: $it", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 12.dp)) }
            return@FitCard
        }
        val p = progressOf(w, letter)
        val lifts = liftsOf(w, letter, today)
        val total = lifts.sumOf { it.sets }
        val done = lifts.sumOf { minOf(setsDone(p, it), it.sets) }
        val next = nextUp(w, letter, today)
        val (title, sub, anim) = when (next) {
            is Next.WarmUp -> Triple(next.warm.name, "Warm-up", next.warm.anim)
            is Next.Lifting -> Triple(next.lift.name, app.fittrack.data.setTitle(next.lift, next.setNo), next.lift.anim)
            is Next.Fin -> Triple("Finisher", "${next.finisher.minutes} min", next.finisher.parts.firstOrNull()?.anim)
            Next.Done -> Triple("All sets done", "", null)
        }
        Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Up next", style = MaterialTheme.typography.labelLarge, color = c.primary)
                Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            }
            anims[anim]?.let { a -> AnimBox(a, Modifier.size(88.dp), background = c.surfaceContainerHighest) }
        }
        LinearProgressIndicator(
            progress = { if (total > 0) done.toFloat() / total else 0f },
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp).height(8.dp).clip(CircleShape),
            trackColor = c.surfaceContainerHighest, drawStopIndicator = {},
        )
        BigButton(if (w.setStart != null) "Set in progress" else if (done > 0 || p.warm.isNotEmpty()) "Continue workout" else "Start workout", onOpen, Modifier.padding(top = 12.dp), icon = Icons.Filled.FitnessCenter)
    }
}

@Composable
private fun WaterTile(d: AppData, today: String, modifier: Modifier) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = MaterialTheme.colorScheme
    val n = dayLog(d, today).water
    val goal = d.settings.waterGoal
    FitCard(modifier, padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.WaterDrop, contentDescription = null, tint = c.primary, modifier = Modifier.size(18.dp))
            Text(" Water", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant, modifier = Modifier.weight(1f))
        }
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.Bottom) {
            Text("$n", style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp, lineHeight = 32.sp))
            Text(" / $goal", style = MaterialTheme.typography.titleMedium, color = c.onSurfaceVariant, modifier = Modifier.weight(1f).padding(bottom = 2.dp))
            FilledTonalIconButton(onClick = { scope.launch { Store.update(ctx) { addWater(it, today, 1) } } }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.Add, contentDescription = "Add a glass of water")
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            for (i in 1..goal.coerceAtMost(12)) Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(if (i <= n) c.primary else c.surfaceContainerHighest))
        }
    }
}

@Composable
private fun WeightTile(d: AppData, today: String, modifier: Modifier, onClick: () -> Unit) {
    val tr = remember(d.weights) { trend(d.weights) }
    val rate = trendRate(tr, today)
    val c = MaterialTheme.colorScheme
    FitCard(modifier, onClick = onClick, padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.MonitorWeight, contentDescription = null, tint = c.primary, modifier = Modifier.size(18.dp))
            Text(" Weight", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
        }
        Text(tr.lastOrNull()?.let { "${kg1(Math.round(it.kg * 10) / 10.0)} kg" } ?: "–", style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp, lineHeight = 32.sp), modifier = Modifier.padding(top = 6.dp))
        Text(
            rate?.let { (if (it > 0.005) "+" else if (it < -0.005) "−" else "±") + dec2(Math.round(abs(it) * 100) / 100.0) + " kg a week" } ?: "",
            style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp),
        )
    }
}

@Composable
private fun CoachCard(d: AppData, today: String, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val tips = d.tips?.takeIf { it.key == "day:$today" }
    FitCard(onClick = onClick, color = c.secondaryContainer) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Filled.AutoAwesome, tint = c.onSecondary, background = c.secondary)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text("Coach", style = MaterialTheme.typography.titleMedium, color = c.onSecondaryContainer)
                if (tips != null) Text(tips.headline, style = MaterialTheme.typography.bodyMedium, color = c.onSecondaryContainer, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun WeekCard(d: AppData, today: String, onReport: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val pl = plan(d)
    val days = (6 downTo 0).map { Day.add(today, -it.toLong()) }
    val vals = days.map { totals(dayLog(d, it).food).kcal }
    val trained = days.map { day -> d.workout.sessions.any { it.day == day } || dayLog(d, day).act.isNotEmpty() }
    val top = max(pl.kcal * 1.25, (vals.maxOrNull() ?: 0).toDouble())
    FitCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Last 7 days", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            TextButton(onClick = onReport) { Text("Weekly report") }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            days.forEachIndexed { i, day ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.width(22.dp).height(72.dp).clip(RoundedCornerShape(11.dp)).background(c.surfaceContainerHighest), contentAlignment = Alignment.BottomCenter) {
                        val v = vals[i]
                        if (v > 0) Box(
                            Modifier.fillMaxWidth().fillMaxHeight((v / top).toFloat().coerceIn(0.08f, 1f)).clip(RoundedCornerShape(11.dp))
                                .background(if (v > target(d, day, pl) && pl.way != GoalWay.Gain) c.error else c.primary),
                        )
                    }
                    Box(Modifier.padding(top = 6.dp).size(6.dp).clip(CircleShape).background(if (trained[i]) c.tertiary else c.surfaceContainerHighest))
                    Tight { Text(if (day == today) "Today" else Day.initial(day), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, maxLines = 1, softWrap = false, modifier = Modifier.padding(top = 2.dp)) }
                }
            }
        }
    }
}
