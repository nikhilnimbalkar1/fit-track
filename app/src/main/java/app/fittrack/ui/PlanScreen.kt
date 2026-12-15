package app.fittrack.ui

import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.fittrack.anim.rememberAnims
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.FINISHERS
import app.fittrack.data.Lift
import app.fittrack.data.Store
import app.fittrack.data.WorkoutPlan
import app.fittrack.data.WorkoutState
import app.fittrack.data.addPlan
import app.fittrack.data.deletePlan
import app.fittrack.data.editLift
import app.fittrack.data.moveLift
import app.fittrack.data.pickWorkout
import app.fittrack.data.planName
import app.fittrack.data.plansOf
import app.fittrack.data.removeCustom
import app.fittrack.data.renamePlan
import app.fittrack.data.setPlanFinisher
import app.fittrack.data.setPlanWarmup
import app.fittrack.data.setSchedule
import app.fittrack.data.weekday
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

/** About how long a workout takes: warm-up, sets with their rest, and the finisher. */
fun estimateMinutes(p: WorkoutPlan): Int {
    val sets = p.lifts.sumOf { l -> l.sets * (45 + if (l.group == null) l.rest else l.rest / 2) }
    return ((if (p.warmup) 5 else 0) + sets / 60 + (p.finisher?.let { FINISHERS[it]?.minutes } ?: 0)).coerceAtLeast(5)
}

fun planSummary(p: WorkoutPlan): String =
    if (p.lifts.isEmpty()) "No exercises yet" else "${p.lifts.size} exercise" + (if (p.lifts.size == 1) "" else "s") + " · ${p.lifts.sumOf { it.sets }} sets · about ${estimateMinutes(p)} min"

private fun dayName(dow: Int) = DayOfWeek.of(dow).getDisplayName(TextStyle.FULL, Locale.ENGLISH)

/** The workout's letter in a coloured circle. */
@Composable
fun PlanBadge(id: String, selected: Boolean = false) {
    val c = MaterialTheme.colorScheme
    Box(Modifier.size(44.dp).clip(CircleShape).background(if (selected) c.primary else c.primaryContainer), contentAlignment = Alignment.Center) {
        Text(id, style = MaterialTheme.typography.titleLarge, color = if (selected) c.onPrimary else c.onPrimaryContainer)
    }
}

/** "plan": the person's workouts and which days they're done on. "plan/<id>": one workout's editor. */
@Composable
fun PlanScreen(d: AppData, snack: SnackbarHostState, id: String?) {
    if (id != null) PlanEditor(d, snack, id) else PlanHome(d, snack)
}

@Composable
private fun PlanHome(d: AppData, snack: SnackbarHostState) {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val w = d.workout
    val plans = plansOf(w)
    var naming by remember { mutableStateOf(false) }
    fun change(message: String = "", f: (WorkoutState) -> WorkoutState) = nav.scope.launch {
        Store.update(ctx, undoable = true) { it.copy(workout = f(it.workout)) }
        if (message.isNotEmpty()) snack.undoable(ctx, message)
    }
    ScreenScaffold("Plan", onBack = nav.pop, edgeToEdgeBottom = true) {
        item {
            val today = Day.today()
            DateStrip(
                (0..6).map { Day.add(today, it.toLong()) }, today, today,
                onPick = { day -> app.fittrack.data.letterOn(w, day, today)?.let { nav.push("plan/$it") } },
                badge = { dayBadge(w, it, today) },
            )
        }
        item { Header("Your workouts") }
        plans.forEach { p ->
            item(key = "p-" + p.id) {
                FitCard(onClick = { nav.push("plan/${p.id}") }, padding = 16.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PlanBadge(p.id)
                        Column(Modifier.weight(1f).padding(start = 14.dp)) {
                            Text(planName(p), style = MaterialTheme.typography.titleMedium)
                            Text(planSummary(p), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            val days = (1..7).filter { w.scheduleOn && w.schedule[it] == p.id }
                            if (days.isNotEmpty()) Text(days.joinToString(", ") { dayName(it).take(3) }, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 2.dp))
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item { BigButton("New workout", { naming = true }, icon = Icons.Filled.Add, tonal = true, height = 56.dp) }
        item {
            Group(title = "Schedule") {
                row { SwitchItem(it, "Same days every week", if (w.scheduleOn) "Each weekday has its workout or a rest day" else "Off: every day is the next workout, A, B, A, B…", w.scheduleOn) { v -> change { x -> x.copy(scheduleOn = v, schedule = if (v && x.schedule.isEmpty()) defaultSchedule(plans) else x.schedule) } } }
                if (w.scheduleOn) {
                    (1..7).forEach { dow ->
                        row { shape ->
                            var open by remember { mutableStateOf(false) }
                            val current = w.schedule[dow]
                            val isToday = weekday(Day.today()) == dow
                            GroupItem(shape, onClick = { open = true }) {
                                Column(Modifier.weight(1f)) {
                                    Text(dayName(dow), style = MaterialTheme.typography.titleMedium)
                                    if (isToday) Text("Today", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                }
                                Box {
                                    FilledTonalButton(onClick = { open = true }) {
                                        Text(current?.let { c -> plans.firstOrNull { it.id == c }?.let { planName(it) } } ?: "Rest", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                                    }
                                    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                                        plans.forEach { p ->
                                            DropdownMenuItem(text = { Text(planName(p)) }, leadingIcon = { Icon(Icons.Filled.FitnessCenter, contentDescription = null) }, onClick = { open = false; change { x -> setSchedule(x, dow, p.id) } })
                                        }
                                        DropdownMenuItem(text = { Text("Rest") }, leadingIcon = { Icon(Icons.Filled.SelfImprovement, contentDescription = null) }, onClick = { open = false; change { x -> setSchedule(x, dow, null) } })
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            Group { row { ListRow(it, "Exercise library", "887 exercises to add or swap in", icon = Icons.AutoMirrored.Filled.MenuBook, onClick = { nav.push("library") }) } }
        }
        item {
            Text(
                "On any day you can still pick a different workout with Change on the Workout tab; the plan picks up again the next day.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
    if (naming) {
        NameDialog("New workout", "", onDismiss = { naming = false }) { name ->
            naming = false
            nav.scope.launch {
                var newId = ""
                Store.update(ctx, undoable = true) { x -> val (nw, id) = addPlan(x.workout, name); newId = id; x.copy(workout = nw) }
                nav.push("plan/$newId")
            }
        }
    }
}

/** Mon, Wed, Fri, … through the workouts; the other days rest. */
fun defaultSchedule(plans: List<WorkoutPlan>): Map<Int, String> {
    if (plans.isEmpty()) return emptyMap()
    val days = if (plans.size >= 4) listOf(1, 2, 4, 5, 6) else listOf(1, 3, 5)
    return days.mapIndexed { i, dow -> dow to plans[i % plans.size].id }.toMap()
}

@Composable
fun NameDialog(title: String, start: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf(start) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                name, { name = it.take(30) }, label = { Text("Name") }, placeholder = { Text("e.g. Push day") }, singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done), modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { TextButton(onClick = { onSave(name) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlanEditor(d: AppData, snack: SnackbarHostState, id: String) {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val anims = rememberAnims()
    val w = d.workout
    val p = plansOf(w).firstOrNull { it.id == id }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Lift?>(null) }
    fun change(message: String = "", f: (WorkoutState) -> WorkoutState) = nav.scope.launch {
        Store.update(ctx, undoable = true) { it.copy(workout = f(it.workout)) }
        if (message.isNotEmpty()) snack.undoable(ctx, message)
    }
    if (p == null) {
        ScreenScaffold("Workout", onBack = nav.pop) { item { Empty(Icons.Filled.FitnessCenter, "Workout deleted", "Go back to your plan.") } }
        return
    }
    ScreenScaffold(
        planName(p), onBack = nav.pop, edgeToEdgeBottom = true,
        actions = { if (plansOf(w).size > 1) IconButton(onClick = { deleting = true }) { Icon(Icons.Filled.Delete, contentDescription = "Delete this workout") } },
        bottomBar = {
            BigButton("Do this workout today", {
                nav.scope.launch {
                    Store.update(ctx) { x -> x.copy(workout = pickWorkout(x.workout, id, Day.today())) }
                    nav.tab(TAB_WORKOUT)
                }
            }, Modifier.padding(16.dp), icon = Icons.Filled.PlayArrow, enabled = p.lifts.isNotEmpty())
        },
    ) {
        item {
            Group {
                row { ListRow(it, "Name", planName(p), onClick = { renaming = true }) }
                row { SwitchItem(it, "Warm-up", "Five moves before the first set", p.warmup) { v -> change { x -> setPlanWarmup(x, id, v) } } }
                row {
                    GroupItem(it) {
                        Column(Modifier.weight(1f)) {
                            Text("Finisher", style = MaterialTheme.typography.titleMedium)
                            Text("8 minutes, as many rounds as you can", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = p.finisher == null, onClick = { change { x -> setPlanFinisher(x, id, null) } }, label = { Text("None") })
                                FINISHERS.keys.forEach { k -> FilterChip(selected = p.finisher == k, onClick = { change { x -> setPlanFinisher(x, id, k) } }, label = { Text("Finisher $k") }) }
                            }
                        }
                    }
                }
            }
        }
        item { Header("Exercises", action = "Add", onAction = { nav.push("library/add/$id") }) }
        if (p.lifts.isEmpty()) item { Empty(Icons.Filled.FitnessCenter, "No exercises yet", "Add some from the exercise library.") }
        p.lifts.forEachIndexed { i, l ->
            item(key = "l-" + l.id) {
                var menu by remember { mutableStateOf(false) }
                FitCard(onClick = { editing = l }, padding = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AnimBox(l.anim?.let { anims[it] }, Modifier.size(56.dp), background = MaterialTheme.colorScheme.surfaceContainerHighest, interactive = false)
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(l.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text("${l.sets} × ${l.reps} · ${l.rest} s rest" + (l.group?.let { " · $it" } ?: ""), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "More for ${l.name}") }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(text = { Text("Sets, reps and rest") }, onClick = { menu = false; editing = l })
                                if (i > 0) DropdownMenuItem(text = { Text("Move up") }, onClick = { menu = false; change { x -> moveLift(x, id, l.id, -1) } })
                                if (i < p.lifts.size - 1) DropdownMenuItem(text = { Text("Move down") }, onClick = { menu = false; change { x -> moveLift(x, id, l.id, 1) } })
                                DropdownMenuItem(text = { Text("Remove") }, onClick = { menu = false; change("Removed ${l.name}") { x -> removeCustom(x, id, l.id) } })
                            }
                        }
                    }
                }
            }
        }
        item { BigButton("Add exercise", { nav.push("library/add/$id") }, icon = Icons.Filled.Add, tonal = true, height = 56.dp) }
        if (p.lifts.isNotEmpty()) item {
            Text(planSummary(p), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp))
        }
    }
    if (renaming) NameDialog("Rename workout", p.name, onDismiss = { renaming = false }) { name -> renaming = false; change { x -> renamePlan(x, id, name) } }
    editing?.let { l -> LiftEditDialog(l, onDismiss = { editing = null }) { sets, reps, rest -> editing = null; change { x -> editLift(x, id, l.id, sets, reps, rest) } } }
    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text("Delete ${planName(p)}?") },
            text = { Text("Its exercises and today's progress go; finished workouts stay in your history. Days it was planned on become rest days.") },
            confirmButton = { TextButton(onClick = { deleting = false; nav.pop(); change("Deleted ${planName(p)}") { x -> deletePlan(x, id) } }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancel") } },
        )
    }
}

/** Sets, reps and rest for one exercise of a saved workout. */
@Composable
fun LiftEditDialog(l: Lift, onDismiss: () -> Unit, onSave: (Int, String, Int) -> Unit) {
    var sets by remember { mutableStateOf(l.sets) }
    var reps by remember { mutableStateOf(l.reps) }
    var rest by remember { mutableStateOf(l.rest) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(l.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Sets", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Stepper("$sets", { sets = (sets - 1).coerceAtLeast(1) }, { sets = (sets + 1).coerceAtMost(20) }, "sets", minusEnabled = sets > 1)
                }
                OutlinedTextField(reps, { reps = it.take(14) }, label = { Text("Reps") }, supportingText = { Text("A number or a range, such as 10 or 8–12") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("5", "6–8", "8–10", "8–12", "10–12", "12–15", "15–20").forEach { r -> FilterChip(selected = reps == r, onClick = { reps = r }, label = { Text(r) }) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Rest", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(start = 8.dp))
                    Stepper("${rest} s", { rest = (rest - 15).coerceAtLeast(0) }, { rest = (rest + 15).coerceAtMost(600) }, "rest", minusEnabled = rest > 0)
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(sets, reps, rest) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
