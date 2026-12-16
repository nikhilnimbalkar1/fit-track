package app.fittrack.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.bests
import app.fittrack.data.bmi
import app.fittrack.data.dec2
import app.fittrack.data.firstDay
import app.fittrack.data.fmt
import app.fittrack.data.kg1
import app.fittrack.data.plan
import app.fittrack.data.streak
import app.fittrack.data.trend
import kotlin.math.abs
import kotlin.math.roundToInt

private val ACTIVITY_NAMES = mapOf(1.2 to "Desk job", 1.375 to "Light", 1.55 to "Moderate", 1.725 to "Very active")

@Composable
fun ProfileScreen(d: AppData) {
    val nav = LocalNav.current
    val today = Day.today()
    val p = d.profile
    val pl = plan(d)
    val tr = remember(d.weights) { trend(d.weights) }
    val now = tr.lastOrNull()?.kg ?: pl.cur
    val lost = p.startKg - pl.cur
    val since = firstDay(d)
    val best = remember(d.workout.sessions) { bests(d.workout.sessions).values.sortedByDescending { it.e1rm }.take(3) }
    ScreenScaffold("Profile", onBack = nav.pop, edgeToEdgeBottom = true) {
        item {
            Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Avatar(p.name, 96.dp) { nav.push("goals") }
                Text(p.name.ifBlank { "Add your name" }, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 12.dp))
                Text(
                    listOfNotNull(
                        p.age?.let { "$it years" },
                        when (p.sex) { "m" -> "Male"; "f" -> "Female"; else -> null },
                        since?.let { "FitTrack since " + Day.monthYear(it) },
                    ).joinToString(" · ").ifEmpty { "Tell FitTrack about you for an accurate target" },
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                )
                FilledTonalButton(onClick = { nav.push("goals") }, modifier = Modifier.padding(top = 12.dp)) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                    Text("Edit profile and goals")
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("Workouts", "${d.workout.sessions.size}", Modifier.weight(1f).fillMaxHeight(), note = "finished")
                StatTile("Streak", "${streak(d.workout.sessions, today)}", Modifier.weight(1f).fillMaxHeight(), note = "days")
                StatTile(if (lost >= 0) "Lost" else "Gained", kg1((abs(lost) * 10).roundToInt() / 10.0), Modifier.weight(1f).fillMaxHeight(), note = "kg so far")
            }
        }
        item {
            FitCard(onClick = { nav.push("goals") }, padding = 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Body and goals", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Text("Edit", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                val cells = listOf(
                    "Height" to "${kg1(p.heightCm)} cm",
                    "Weight" to "${kg1((now * 10).roundToInt() / 10.0)} kg",
                    "Goal" to "${kg1(p.goalKg)} kg",
                    "BMI" to dec2((bmi(now, p.heightCm) * 10).roundToInt() / 10.0),
                    "Activity" to (ACTIVITY_NAMES[p.activity] ?: dec2(p.activity)),
                    "Target" to "${fmt(pl.kcal)} kcal",
                )
                cells.chunked(3).forEach { rowCells ->
                    Row(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                        rowCells.forEach { (label, value) ->
                            Column(Modifier.weight(1f)) {
                                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(value, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                            }
                        }
                    }
                }
                Text(
                    "${dec2(p.rate)} kg a week · protein ${pl.prot} g · carbs ${pl.carb} g · fat ${pl.fat} g",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp),
                )
            }
        }
        if (best.isNotEmpty()) {
            item {
                Group(title = "Personal bests") {
                    best.forEach { b ->
                        row { ListRow(it, b.name, "${setText(b.set)} on ${Day.short(b.day)}", icon = Icons.Filled.EmojiEvents, iconTint = MaterialTheme.colorScheme.onTertiaryContainer, iconBg = MaterialTheme.colorScheme.tertiaryContainer, trailing = { Value("${kg1((b.e1rm * 10).roundToInt() / 10.0)} kg") }) }
                    }
                }
            }
        }
        item {
            Group(title = "More") {
                row { ListRow(it, "Settings", "Look, reminders, workouts, data", icon = Icons.Filled.Settings, onClick = { nav.push("settings") }) }
                row { ListRow(it, "Coach", "Tips from Gemini for today or the week", icon = Icons.Filled.AutoAwesome, onClick = { nav.push("coach") }) }
                row { ListRow(it, "Weekly report", "Food, training and weight, week by week", icon = Icons.Filled.Assessment, onClick = { nav.push("report") }) }
                row { ListRow(it, "Exercise library", "870+ exercises with how-tos", icon = Icons.AutoMirrored.Filled.MenuBook, onClick = { nav.push("library") }) }
                row { ListRow(it, "Backup and restore", d.settings.lastBackup?.let { "Last backup ${Day.label(it)}" } ?: "Keep a copy of your data", icon = Icons.Filled.Backup, onClick = { nav.push("settings/backup") }) }
                row { ListRow(it, "About", "Version 1.7", icon = Icons.Filled.Info, onClick = { nav.push("settings/about") }) }
            }
        }
    }
}

@Composable
private fun Value(text: String) = Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
