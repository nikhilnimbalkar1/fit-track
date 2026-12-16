package app.fittrack.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.fittrack.data.AppData
import app.fittrack.data.KITS
import app.fittrack.data.PROGRAMS
import app.fittrack.data.Program
import app.fittrack.data.Store
import app.fittrack.data.applyProgram
import app.fittrack.data.planName
import app.fittrack.data.plansOf
import app.fittrack.data.programPlans
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

fun kitIcon(kit: String): ImageVector = when (kit) {
    "bw" -> Icons.Filled.AccessibilityNew
    "core" -> Icons.Filled.SelfImprovement
    else -> Icons.Filled.FitnessCenter
}

fun programIcon(p: Program): ImageVector = if (p.key == "hiit") Icons.Filled.Bolt else kitIcon(p.kit)

/** "3 days a week · Beginner". */
fun programLine(p: Program): String = listOfNotNull(
    p.days.size.takeIf { it > 0 }?.let { "$it day" + (if (it == 1) "" else "s") + " a week" },
    p.level.ifEmpty { null },
).joinToString(" · ")

/** The names of a program's workouts, in order. */
fun programWorkouts(p: Program): String = programPlans(p.key).joinToString(" · ") { planName(it) }

/** Dumbbells, Bodyweight, Core: which plans or workouts to show, as one row of segments. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KitChips(kit: String, onKit: (String) -> Unit, modifier: Modifier = Modifier) {
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        KITS.forEachIndexed { i, (k, label) ->
            SegmentedButton(
                selected = kit == k, onClick = { onKit(k) }, shape = SegmentedButtonDefaults.itemShape(i, KITS.size),
                icon = { SegmentedButtonDefaults.Icon(kit == k) { Icon(kitIcon(k), contentDescription = null, modifier = Modifier.size(SegmentedButtonDefaults.IconSize)) } },
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(label, maxLines = 1) }
        }
    }
}

/** One ready-made plan as a card: name, days and level, what it is, and its workouts. */
@Composable
fun ProgramCard(p: Program, selected: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val on = if (selected) c.onPrimaryContainer else c.onSurface
    val soft = if (selected) c.onPrimaryContainer else c.onSurfaceVariant
    FitCard(onClick = onClick, color = if (selected) c.primaryContainer else c.surfaceContainer, border = if (selected) BorderStroke(2.dp, c.primary) else null, padding = 16.dp) {
        Row(verticalAlignment = Alignment.Top) {
            if (selected) IconBadge(programIcon(p), tint = c.onPrimary, background = c.primary) else IconBadge(programIcon(p))
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(p.name, style = MaterialTheme.typography.titleMedium, color = on)
                val line = programLine(p)
                if (line.isNotEmpty()) Text(line, style = MaterialTheme.typography.labelLarge, color = if (selected) c.onPrimaryContainer else c.primary, modifier = Modifier.padding(top = 2.dp))
                Text(p.about, style = MaterialTheme.typography.bodyMedium, color = soft, modifier = Modifier.padding(top = 4.dp))
                val names = programWorkouts(p)
                if (names.isNotEmpty()) Text(names, style = MaterialTheme.typography.bodySmall, color = soft, modifier = Modifier.padding(top = 6.dp))
            }
            if (selected) Icon(Icons.Filled.CheckCircle, contentDescription = "Chosen", tint = c.onPrimaryContainer)
        }
    }
}

/** Monday to Sunday as chips. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DayChips(days: List<Int>, onChange: (List<Int>) -> Unit, enabled: Boolean = true) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        (1..7).forEach { dow ->
            FilterChip(
                selected = enabled && dow in days, enabled = enabled,
                onClick = { onChange(if (dow in days) days - dow else (days + dow).sorted()) },
                label = { Text(DayOfWeek.of(dow).getDisplayName(TextStyle.SHORT, Locale.ENGLISH)) },
                modifier = Modifier.heightIn(min = 44.dp),
            )
        }
    }
}

/** "programs": every ready-made plan, by what it needs. Choosing one replaces the workouts; the history stays. */
@Composable
fun ProgramsScreen(d: AppData, snack: SnackbarHostState) {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    var kit by rememberSaveable { mutableStateOf("db") }
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    ScreenScaffold("Ready-made plans", onBack = nav.pop) {
        item {
            Text(
                "Each plan sets up its workouts and training days. You can change any of it afterwards.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        item { KitChips(kit, { kit = it }) }
        PROGRAMS.filter { it.kit == kit }.forEach { p ->
            item(key = p.key) { ProgramCard(p, selected = false) { picked = p.key } }
        }
    }
    picked?.let { key ->
        val p = PROGRAMS.first { it.key == key }
        val current = plansOf(d.workout).size
        UseProgramDialog(p, current, onDismiss = { picked = null }) { days ->
            picked = null
            nav.scope.launch {
                Store.update(ctx, undoable = true) { it.copy(workout = applyProgram(it.workout, key, days)) }
                nav.pop()
                snack.undoable(ctx, "Now on ${p.name}")
            }
        }
    }
}

/** A plan's workouts with their exercises, its training days, and what choosing it replaces. */
@Composable
fun ProgramDetails(p: Program, days: List<Int>, onDays: (List<Int>) -> Unit, current: Int, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        programPlans(p.key).forEach { w ->
            Column {
                Text(planName(w), style = MaterialTheme.typography.titleSmall)
                Text(w.lifts.joinToString(", ") { it.name }, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
        }
        Text("Training days", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 6.dp))
        DayChips(days, onDays)
        if (current > 0) {
            Text(
                "This replaces your $current workout" + (if (current == 1) "" else "s") + ". Finished workouts and your history stay.",
                style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant,
            )
        }
    }
}

/** Shows the plan's workouts and lets the training days be chosen before it replaces the current workouts. */
@Composable
fun UseProgramDialog(p: Program, current: Int, onDismiss: () -> Unit, onUse: (List<Int>) -> Unit) {
    var days by rememberSaveable(p.key) { mutableStateOf(p.days) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(programIcon(p), contentDescription = null) },
        title = { Text(p.name) },
        text = { ProgramDetails(p, days, { days = it }, current, Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton(onClick = { onUse(days) }, enabled = days.isNotEmpty()) { Text("Use this plan") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
