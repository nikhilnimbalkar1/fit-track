package app.fittrack.ui

import androidx.compose.runtime.key
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.RadioButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.material.icons.filled.CheckCircle
import app.fittrack.system.Sounds
import app.fittrack.data.*
import androidx.compose.material3.Switch
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Edit
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.AutoAwesome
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
    if (p.lifts.isEmpty()) "No exercises yet" else "${p.lifts.size} exercise" + (if (p.lifts.size == 1) "" else "s")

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
fun PlanScreen(d: AppData, snack: SnackbarHostState, id: String?) = Domain(Tab.Workout) { PlanScreenIn(d, snack, id) }

/** PlanScreen in its part's colour; [Domain] above sets it. */
@Composable
private fun PlanScreenIn(d: AppData, snack: SnackbarHostState, id: String?) {
    if (id != null) PlanEditor(d, snack, id) else PlanHome(d, snack)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlanHome(d: AppData, snack: SnackbarHostState) {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val w = d.workout
    val plans = plansOf(w)
    val today = Day.today()
    var naming by remember { mutableStateOf(false) }
    var pickingDay by rememberSaveable { mutableStateOf<Int?>(null) }
    fun change(message: String = "", f: (WorkoutState) -> WorkoutState) = nav.scope.launch {
        Store.update(ctx, undoable = true) { it.copy(workout = f(it.workout)) }
        if (message.isNotEmpty()) snack.undoable(ctx, message)
    }
    ScreenScaffold("Plan", onBack = nav.pop, edgeToEdgeBottom = true) {
        if (plans.isNotEmpty()) {
            item {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf(true to "Set days", false to "Every day").forEachIndexed { i, (on, label) ->
                        SegmentedButton(
                            selected = w.scheduleOn == on, shape = SegmentedButtonDefaults.itemShape(i, 2), modifier = Modifier.heightIn(min = 48.dp),
                            onClick = { change { x -> x.copy(scheduleOn = on, schedule = if (on && x.schedule.isEmpty()) defaultSchedule(plans) else x.schedule) } },
                        ) { Text(label) }
                    }
                }
            }
            item { WeekRow(w, today, onPick = if (w.scheduleOn) ({ dow -> pickingDay = dow }) else null) }
        }
        item { Header("Your workouts") }
        if (plans.isEmpty()) item { Empty(Icons.Filled.FitnessCenter, "No workouts yet") }
        plans.forEach { p ->
            item(key = "p-" + p.id) {
                FitCard(onClick = { nav.push("plan/${p.id}") }, padding = 16.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PlanBadge(p.id)
                        Column(Modifier.weight(1f).padding(start = 14.dp)) {
                            Text(planName(p), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Facts(planSummary(p), if (p.lifts.isEmpty()) null else "${estimateMinutes(p)} min")
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (w.scheduleOn) DayPicker(w, p.id, Modifier.padding(top = 12.dp), showOthers = false) { dow -> change { x -> toggleDay(x, p.id, dow) } }
                }
            }
        }
        item { BigButton("New workout", { naming = true }, icon = Icons.Filled.Add, tonal = true, height = 56.dp) }
        item {
            Group {
                row { ListRow(it, "Ready-made plans", null, icon = Icons.Filled.AutoAwesome, onClick = { nav.push("programs") }) }
                row { ListRow(it, "Exercise library", null, icon = Icons.AutoMirrored.Filled.MenuBook, onClick = { nav.push("library") }) }
            }
        }
    }
    pickingDay?.let { dow ->
        DaySheet(dow, plans, w.schedule[dow].takeIf { w.scheduleOn }, onDismiss = { pickingDay = null }) { letter ->
            pickingDay = null
            change { x -> setDay(x, dow, letter) }
        }
    }
    if (naming) {
        NewWorkoutDialog(onDismiss = { naming = false }) { name, template ->
            naming = false
            nav.scope.launch {
                var newId = ""
                Store.update(ctx, undoable = true) { x ->
                    val (nw, id) = if (template != null) addTemplate(x.workout, template) else addPlan(x.workout, name)
                    newId = id; x.copy(workout = nw)
                }
                nav.push("plan/$newId")
            }
        }
    }
}

private val DAY_INITIALS = listOf("M", "T", "W", "T", "F", "S", "S")

/** Monday to Sunday with each day's workout letter (a dash for rest); tapping a day chooses its workout. */
@Composable
fun WeekRow(w: WorkoutState, today: String, onPick: ((Int) -> Unit)?) {
    val c = MaterialTheme.colorScheme
    val todayDow = weekday(today)
    // With set days the row is the weekly plan; with every day it's the next seven days in turn.
    val cells: List<Pair<Int, String?>> =
        if (w.scheduleOn) (1..7).map { it to w.schedule[it]?.takeIf { l -> l in letters(w) } }
        else (0..6).map { k -> Day.add(today, k.toLong()).let { day -> weekday(day) to letterOn(w, day, today) } }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        cells.forEachIndexed { i, (dow, letter) ->
            val isToday = if (w.scheduleOn) dow == todayDow else i == 0
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                    .background(if (isToday) c.secondaryContainer else c.surfaceContainer)
                    .then(if (onPick != null) Modifier.clickable(onClickLabel = "Choose the workout for ${dayName(dow)}") { onPick(dow) } else Modifier)
                    .semantics(mergeDescendants = true) { contentDescription = dayName(dow) + ", " + (letter?.let { l -> planName(w, l) } ?: "rest") }
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(DayOfWeek.of(dow).getDisplayName(TextStyle.SHORT, Locale.ENGLISH), style = MaterialTheme.typography.labelMedium, color = if (isToday) c.onSecondaryContainer else c.onSurfaceVariant)
                Box(
                    Modifier.padding(top = 6.dp).size(32.dp).clip(CircleShape).background(if (letter != null) c.primary else Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(letter ?: "–", style = MaterialTheme.typography.titleSmall, color = if (letter != null) c.onPrimary else c.onSurfaceVariant)
                }
            }
        }
    }
}

/**
 * M T W T F S S as round toggles for one workout: filled on its days. A day another workout has shows that
 * workout's letter under it; tapping it moves the day here.
 */
@Composable
fun DayPicker(w: WorkoutState, letter: String, modifier: Modifier = Modifier, showOthers: Boolean = true, onToggle: (Int) -> Unit) {
    val c = MaterialTheme.colorScheme
    val ls = letters(w)
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        (1..7).forEach { dow ->
            val on = w.scheduleOn && w.schedule[dow] == letter
            val other = w.schedule[dow]?.takeIf { w.scheduleOn && it != letter && it in ls }
            Column(
                Modifier.clip(RoundedCornerShape(12.dp))
                    .toggleable(value = on, role = Role.Checkbox) { Sounds.click(); onToggle(dow) }
                    .semantics { contentDescription = dayName(dow) + (other?.let { o -> ", now " + planName(w, o) } ?: "") }
                    .padding(2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.size(38.dp).clip(CircleShape)
                        .background(if (on) c.primary else c.surfaceContainerHighest),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(DAY_INITIALS[dow - 1], style = MaterialTheme.typography.titleSmall, color = if (on) c.onPrimary else c.onSurfaceVariant)
                }
                if (showOthers) Text(other ?: " ", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}

/** What one weekday holds: one of the workouts, or rest. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DaySheet(dow: Int, plans: List<WorkoutPlan>, current: String?, onDismiss: () -> Unit, onPick: (String?) -> Unit) {
    val c = MaterialTheme.colorScheme
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(dayName(dow), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(bottom = 8.dp))
            plans.forEach { p ->
                val on = p.id == current
                FitCard(onClick = { onPick(p.id) }, color = if (on) c.primaryContainer else c.surfaceContainer, border = if (on) BorderStroke(2.dp, c.primary) else null, padding = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PlanBadge(p.id, selected = on)
                        Text(planName(p), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(start = 14.dp))
                        if (on) Icon(Icons.Filled.CheckCircle, contentDescription = "Chosen", tint = c.onPrimaryContainer)
                    }
                }
            }
            val rest = current == null
            FitCard(onClick = { onPick(null) }, color = if (rest) c.primaryContainer else c.surfaceContainer, border = if (rest) BorderStroke(2.dp, c.primary) else null, padding = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Filled.SelfImprovement, size = 44.dp)
                    Text("Rest", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(start = 14.dp))
                    if (rest) Icon(Icons.Filled.CheckCircle, contentDescription = "Chosen", tint = c.onPrimaryContainer)
                }
            }
        }
    }
}

/** Name a new empty workout, or start from a ready-made one. */
@Composable
fun NewWorkoutDialog(onDismiss: () -> Unit, onCreate: (String, String?) -> Unit) {
    var name by remember { mutableStateOf("") }
    var kit by remember { mutableStateOf("db") }
    val c = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New workout") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    name, { name = it.take(30) }, label = { Text("Name") }, placeholder = { Text("Arms and abs") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done), modifier = Modifier.fillMaxWidth(),
                )
                Text("Ready-made", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
                KitChips(kit, { kit = it })
                TEMPLATES.filter { it.kit == kit }.forEach { t ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onCreate(t.name, t.key) }.padding(vertical = 10.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(t.name, style = MaterialTheme.typography.titleSmall)
                            Text(t.lifts.joinToString(", ") { it.name }, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(Icons.Filled.Add, contentDescription = "Add ${t.name}", tint = c.primary)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onCreate(name, null) }) { Text("Create empty") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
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
                name, { name = it.take(30) }, label = { Text("Name") }, placeholder = { Text("Push day") }, singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done), modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { TextButton(onClick = { onSave(name) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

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
    var addingWarm by remember { mutableStateOf(false) }
    var warmAmount by remember { mutableStateOf<Warm?>(null) }
    fun change(message: String = "", f: (WorkoutState) -> WorkoutState) = nav.scope.launch {
        Store.update(ctx, undoable = true) { it.copy(workout = f(it.workout)) }
        if (message.isNotEmpty()) snack.undoable(ctx, message)
    }
    if (p == null) {
        ScreenScaffold("Workout", onBack = nav.pop) { item { Empty(Icons.Filled.FitnessCenter, "Workout deleted") } }
        return
    }
    val c = MaterialTheme.colorScheme
    ScreenScaffold(
        planName(p), onBack = nav.pop, edgeToEdgeBottom = true,
        actions = {
            IconButton(onClick = { renaming = true }) { Icon(Icons.Filled.Edit, contentDescription = "Rename this workout") }
            IconButton(onClick = { deleting = true }) { Icon(Icons.Filled.Delete, contentDescription = "Delete this workout") }
        },
        bottomBar = {
            BigButton("Do this workout today", {
                nav.scope.launch {
                    Store.update(ctx) { x -> x.copy(workout = pickWorkout(x.workout, id, Day.today())) }
                    nav.tab(TAB_WORKOUT)
                }
            }, Modifier.padding(16.dp), icon = Icons.Filled.PlayArrow, enabled = p.lifts.isNotEmpty())
        },
    ) {
        // Days first: which weekdays this workout is on.
        item { SectionHead("Days") }
        item { FitCard(padding = 12.dp) { DayPicker(w, id) { dow -> change { x -> toggleDay(x, id, dow) } } } }

        // Exercises, with a link between every two: joined ones are a superset and share one card.
        item { SectionHead("Exercises") { TextButton(onClick = { nav.push("library/add/$id") }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Add") } } }
        if (p.lifts.isEmpty()) item { Empty(Icons.Filled.FitnessCenter, "No exercises yet") }
        val all = p.lifts
        val bs = blocks(all)
        bs.forEachIndexed { bi, block ->
            item(key = "b-" + block.first().id) {
                val row: @Composable (Lift) -> Unit = { l ->
                    val i = all.indexOf(l)
                    var menu by remember { mutableStateOf(false) }
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClickLabel = "Edit sets, reps and rest") { editing = l }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        AnimBox(l.anim?.let { anims[it] }, Modifier.size(52.dp), background = c.surfaceContainerHighest, interactive = false)
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(l.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Facts("${l.sets} × ${l.reps}", "${l.rest} s rest")
                        }
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "More for ${l.name}") }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(text = { Text("Sets, reps and rest") }, onClick = { menu = false; editing = l })
                                if (i > 0) DropdownMenuItem(text = { Text("Move up") }, onClick = { menu = false; change { x -> moveLift(x, id, l.id, -1) } })
                                if (i < all.size - 1) DropdownMenuItem(text = { Text("Move down") }, onClick = { menu = false; change { x -> moveLift(x, id, l.id, 1) } })
                                DropdownMenuItem(text = { Text("Remove") }, onClick = { menu = false; change("Removed ${l.name}") { x -> removeCustom(x, id, l.id) } })
                            }
                        }
                    }
                }
                if (block.size > 1) {
                    FitCard(border = BorderStroke(2.dp, c.primary), padding = 12.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)) {
                            Icon(Icons.Filled.Link, contentDescription = null, tint = c.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(blockName(block.size), style = MaterialTheme.typography.labelLarge, color = c.primary)
                        }
                        block.forEachIndexed { k, l ->
                            key(l.id) { row(l) }
                            if (k < block.size - 1) LinkButton(linked = true, a = l.name, b = block[k + 1].name) { change { x -> splitAfter(x, id, l.id) } }
                        }
                    }
                } else {
                    FitCard(padding = 12.dp) { row(block.first()) }
                }
            }
            if (bi < bs.size - 1) {
                val a = block.last(); val b = bs[bi + 1].first()
                item(key = "link-" + a.id) { LinkButton(linked = false, a = a.name, b = b.name) { change { x -> linkNext(x, id, a.id) } } }
            }
        }
        item { BigButton("Add exercise", { nav.push("library/add/$id") }, icon = Icons.Filled.Add, tonal = true, height = 52.dp) }

        // Warm-up: its own moves, in order.
        item { SectionHead("Warm-up") { Switch(checked = p.warmup, onCheckedChange = { v -> change { x -> setPlanWarmup(x, id, v) } }) } }
        if (p.warmup) {
            val moves = p.warm ?: WARM
            moves.forEachIndexed { i, m ->
                item(key = "w-" + m.id) {
                    var menu by remember { mutableStateOf(false) }
                    FitCard(onClick = { warmAmount = m }, padding = 12.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AnimBox(m.anim?.let { anims[it] }, Modifier.size(48.dp), background = c.surfaceContainerHighest, interactive = false)
                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                Text(m.name, style = MaterialTheme.typography.titleMedium)
                                Text(m.amount, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                            }
                            Box {
                                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "More for ${m.name}") }
                                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                    DropdownMenuItem(text = { Text("Change amount") }, onClick = { menu = false; warmAmount = m })
                                    if (i > 0) DropdownMenuItem(text = { Text("Move up") }, onClick = { menu = false; change { x -> moveWarm(x, id, m.id, -1) } })
                                    if (i < moves.size - 1) DropdownMenuItem(text = { Text("Move down") }, onClick = { menu = false; change { x -> moveWarm(x, id, m.id, 1) } })
                                    DropdownMenuItem(text = { Text("Remove") }, onClick = { menu = false; change("Removed ${m.name}") { x -> removeWarm(x, id, m.id) } })
                                }
                            }
                        }
                    }
                }
            }
            item { BigButton("Add warm-up move", { addingWarm = true }, icon = Icons.Filled.Add, tonal = true, height = 52.dp) }
        }

        // Finisher: none, or a short circuit named by its moves.
        item { SectionHead("Finisher") }
        item {
            Group {
                row { FinisherOption(it, "None", null, p.finisher == null) { change { x -> setPlanFinisher(x, id, null) } } }
                FINISHERS.forEach { (k, f) ->
                    row { FinisherOption(it, finisherName(f), "${f.minutes} min, as many rounds as you can", p.finisher == k) { change { x -> setPlanFinisher(x, id, k) } } }
                }
            }
        }
    }
    if (renaming) NameDialog("Rename workout", p.name, onDismiss = { renaming = false }) { name -> renaming = false; change { x -> renamePlan(x, id, name) } }
    editing?.let { l -> LiftEditDialog(l, onDismiss = { editing = null }) { sets, reps, rest -> editing = null; change { x -> editLift(x, id, l.id, sets, reps, rest) } } }
    warmAmount?.let { m ->
        AmountDialog(m.name, m.amount, onDismiss = { warmAmount = null }) { a -> warmAmount = null; change { x -> editWarm(x, id, m.id, a) } }
    }
    if (addingWarm) {
        WarmPicker(anims, have = (p.warm ?: WARM).map { it.name }.toSet(), onDismiss = { addingWarm = false }) { m -> addingWarm = false; change("Added ${m.name} to the warm-up") { x -> addWarm(x, id, m) } }
    }
    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text("Delete ${planName(p)}?") },
            text = { Text("Finished workouts stay in your history.") },
            confirmButton = { TextButton(onClick = { deleting = false; nav.pop(); change("Deleted ${planName(p)}") { x -> deletePlan(x, id) } }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancel") } },
        )
    }
}

/** A section's title on the left and an optional control on the right. */
@Composable
private fun SectionHead(title: String, trailing: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 12.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

/** The link between two exercises: "Superset" joins them, "Unlink" splits them again. */
@Composable
private fun LinkButton(linked: Boolean, a: String, b: String, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        TextButton(
            onClick = { Sounds.click(); onClick() }, modifier = Modifier.heightIn(min = 40.dp).semantics { contentDescription = if (linked) "Split $a and $b" else "Superset $a with $b" },
            colors = ButtonDefaults.textButtonColors(contentColor = if (linked) c.onSurfaceVariant else c.primary),
        ) {
            Icon(if (linked) Icons.Filled.LinkOff else Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (linked) "Unlink" else "Superset", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun FinisherOption(shape: Shape, title: String, sub: String?, selected: Boolean, onClick: () -> Unit) {
    GroupItem(shape, onClick = onClick, role = Role.RadioButton) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        RadioButton(selected = selected, onClick = null)
    }
}

/** How much of a warm-up move: "30 sec", "10 reps", "10 / leg". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AmountDialog(name: String, start: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var amount by remember { mutableStateOf(start) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(amount, { amount = it.take(20) }, label = { Text("How much") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("30 sec", "45 sec", "60 sec", "10 reps", "15 reps", "20 reps", "10 / leg").forEach { a -> FilterChip(selected = amount == a, onClick = { amount = a }, label = { Text(a) }) }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(amount) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Choose a warm-up move from the animated ones, or type your own. */
@Composable
fun WarmPicker(anims: Map<String, app.fittrack.anim.Anim>, have: Set<String>, onDismiss: () -> Unit, onPick: (Warm) -> Unit) {
    var own by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("30 sec") }
    val c = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add warm-up move") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                WARM_MOVES.filter { it.name !in have }.forEach { m ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onPick(m) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        AnimBox(m.anim?.let { anims[it] }, Modifier.size(44.dp), background = c.surfaceContainerHighest, interactive = false)
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(m.name, style = MaterialTheme.typography.titleSmall)
                            Text(m.amount, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                        }
                        Icon(Icons.Filled.Add, contentDescription = "Add ${m.name}", tint = c.primary)
                    }
                }
                Text("Or your own", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
                OutlinedTextField(own, { own = it.take(30) }, label = { Text("Move") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(amount, { amount = it.take(20) }, label = { Text("How much") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(enabled = own.isNotBlank(), onClick = { onPick(Warm("wu" + newId(), own.trim(), amount.trim().ifEmpty { "30 sec" })) }) { Text("Add") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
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
                OutlinedTextField(reps, { reps = it.take(14) }, label = { Text("Reps") }, singleLine = true, modifier = Modifier.fillMaxWidth())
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
