package app.fittrack.ui

import app.fittrack.data.GoalWay
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.WeekReport
import app.fittrack.data.dayLog
import app.fittrack.data.dec2
import app.fittrack.data.fmt
import app.fittrack.data.kg1
import app.fittrack.data.mmss
import app.fittrack.data.plan
import app.fittrack.data.target
import app.fittrack.data.totals
import app.fittrack.data.weekReport
import app.fittrack.data.weekStart
import kotlin.math.abs
import kotlin.math.max

/** Plain rules, no AI: up to two things to try next week. A week that has only just begun gets none. */
fun nextWeekTips(r: WeekReport): List<String> {
    val out = mutableListOf<String>()
    if (r.daysLogged in 1..4) out += "You logged ${r.daysLogged} of 7 days. Logging every day, even roughly, is what makes the target work."
    if (r.daysLogged > 0 && r.onTarget * 2 < r.daysLogged) out += when (r.way) {
        GoalWay.Gain -> "Most days ended under the target. A shake or a handful of nuts between meals adds up."
        GoalWay.Hold -> "Most days were well off the target. Keep meals close to the same size each day."
        GoalWay.Lose -> "You went over on most days. Plan the evening meal first, so the day's last calories are already counted."
    }
    if (r.daysLogged > 0 && r.avgProtein < r.proteinTarget * 0.85) out += "Protein averaged ${r.avgProtein} of ${r.proteinTarget} g. Add curd, paneer, eggs or a shake to two meals."
    if (r.workouts * 2 < r.planned) out += "${r.workouts} workout" + (if (r.workouts == 1) "" else "s") + " this week. Even a short session keeps the streak and the weights moving."
    r.trendChange?.let {
        if (it > 0.2 && r.way == GoalWay.Lose) out += "The trend went up ${kg1(it)} kg. A week like this happens; check the weekend days first."
        if (it < -0.2 && r.way == GoalWay.Gain) out += "The trend went down ${kg1(-it)} kg. Eat a little more, most of all on training days."
    }
    if (r.waterGoal > 0 && r.waterAvg > 0 && r.waterAvg < r.waterGoal * 0.7) out += "Water averaged ${dec2(Math.round(r.waterAvg * 10) / 10.0)} glasses. Keep a bottle at your desk."
    if (out.isEmpty() && r.daysLogged > 0) out += "A solid week. Keep the same routine and let the trend do its work."
    return out.take(2)
}

@Composable
fun ReportScreen(d: AppData, start0: String?) = Domain(Tab.Progress) { ReportScreenIn(d, start0) }

/** ReportScreen in its part's colour; [Domain] above sets it. */
@Composable
private fun ReportScreenIn(d: AppData, start0: String?) {
    val nav = LocalNav.current
    val today = today()
    val thisWeek = weekStart(today)
    var start by rememberSaveable { mutableStateOf(start0 ?: thisWeek) }
    val r = remember(d, start, today) { weekReport(d, start, today) }
    val pl = plan(d)
    val c = MaterialTheme.colorScheme
    ScreenScaffold("Weekly report", onBack = nav.pop, edgeToEdgeBottom = true) { item {
        FitCard(padding = 4.dp) { DayNav(
            if (start == thisWeek) "This week" else "${Day.short(start)} – ${Day.short(Day.add(start, 6))}",
            canBack = true, canForward = start < thisWeek,
            onBack = { start = Day.add(start, -7) }, onForward = { start = Day.add(start, 7) }, step = "week",
        ) }
        Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FitCard(color = c.primaryContainer, padding = 16.dp) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Big("kcal a day", if (r.daysLogged > 0) fmt(r.avgKcal) else "–", "target ${fmt(r.target)}")
                    Big("Workouts", "${r.workouts}", "${r.sets} sets")
                    Big("Trend", r.trendChange?.let { (if (it > 0) "+" else if (it < 0) "−" else "±") + kg1(abs(it)) } ?: "–", "kg this week")
                }
            }
            FitCard {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Food", style = MaterialTheme.typography.titleMedium)
                    val days = (0..6).map { Day.add(start, it.toLong()) }
                    val vals = days.map { if (it > today) -1 else totals(dayLog(d, it).food).kcal }
                    val scale = max(pl.kcal * 1.3, (vals.maxOrNull() ?: 0).toDouble())
                    days.forEachIndexed { i, day ->
                        val v = vals[i]
                        val over = v > 0 && v > target(d, day, pl) && pl.way != GoalWay.Gain
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(Day.weekday(day), modifier = Modifier.width(40.dp))
                            Box(Modifier.weight(1f).height(16.dp).clip(RoundedCornerShape(6.dp)).background(c.surfaceContainerHighest)) {
                                if (v > 0) Box(Modifier.fillMaxHeight().fillMaxWidth((v / scale).toFloat().coerceIn(0f, 1f)).clip(RoundedCornerShape(6.dp)).background(if (over) c.error else c.primary))
                            }
                            Text(if (v > 0) fmt(v) else "–", textAlign = TextAlign.End, modifier = Modifier.width(60.dp))
                        }
                    }
                    if (r.daysLogged > 0) Stats(listOfNotNull(
                        "${r.daysLogged}/${days.count { it <= today }}" to "logged",
                        "${r.onTarget}" to "on target",
                        "${r.avgProtein} g" to "protein",
                        if (r.waterAvg > 0) dec2(Math.round(r.waterAvg * 10) / 10.0) to "glasses" else null,
                    ), Modifier.padding(top = 8.dp))
                }
            }
            FitCard {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Training", style = MaterialTheme.typography.titleMedium)
                    Stats(listOfNotNull("${r.workouts}" to if (r.workouts == 1) "workout" else "workouts", "${r.minutes}" to "min", fmt(r.burned) to "kcal", if (r.workSec > 0) mmss(r.workSec) to "timed" else null))
                    if (r.activities > 0) Stats(listOf("${r.activities}" to if (r.activities == 1) "activity" else "activities", "${r.activeMin}" to "min"))
                    run {
                        r.records.forEach { name ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = c.tertiary, modifier = Modifier.size(18.dp))
                                Text("  New best: $name", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
            if (r.trendStart != null && r.trendEnd != null) {
                FitCard {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Body", style = MaterialTheme.typography.titleMedium)
                        Text("Trend weight ${kg1(Math.round(r.trendStart * 10) / 10.0)} → ${kg1(Math.round(r.trendEnd * 10) / 10.0)} kg")
                    }
                }
            }
            val tips = nextWeekTips(r)
            if (tips.isNotEmpty()) {
                FitCard(color = c.secondaryContainer) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("For next week", style = MaterialTheme.typography.titleMedium)
                        tips.forEach { t ->
                            Row {
                                Icon(Icons.Filled.Lightbulb, contentDescription = null, tint = c.primary, modifier = Modifier.size(18.dp))
                                Text("  $t")
                            }
                        }
                    }
                }
            }
        }
    } }
}

@Composable
private fun Big(label: String, value: String, sub: String) {
    val on = MaterialTheme.colorScheme.onPrimaryContainer
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = on)
        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp, lineHeight = 32.sp), fontWeight = FontWeight.Bold, color = on)
        Text(sub, style = MaterialTheme.typography.bodySmall, color = on)
    }
}
