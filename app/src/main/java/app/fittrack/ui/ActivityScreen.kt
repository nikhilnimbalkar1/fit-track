package app.fittrack.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.fittrack.ai.AiError
import app.fittrack.ai.Gemini
import app.fittrack.ai.Prompts
import app.fittrack.data.Activity
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.ExLog
import app.fittrack.data.INTENSITY_NAMES
import app.fittrack.data.Store
import app.fittrack.data.WORKOUT_TYPES
import app.fittrack.data.currentKg
import app.fittrack.data.fmt
import app.fittrack.data.metKcal
import app.fittrack.data.newId
import app.fittrack.data.withDay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** The page for logging a walk, a run, a sport or a workout done elsewhere: pick it, set the time and effort, log. */
@Composable
fun ActivityScreen(d: AppData, snack: SnackbarHostState) = Domain(Tab.Workout) { ActivityScreenIn(d, snack) }

private data class ExRow(val n: String = "", val sets: String = "", val reps: String = "", val kg: String = "")

/** Quick lengths under the minutes stepper. */
private val QUICK_MINUTES = listOf(15, 30, 45, 60, 90)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActivityScreenIn(d: AppData, snack: SnackbarHostState) {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val local = rememberCoroutineScope()
    val today = Day.today()
    var day by rememberSaveable { mutableStateOf(today) }
    var type by rememberSaveable { mutableStateOf("walk") }
    var minutes by rememberSaveable { mutableIntStateOf(30) }
    var intensity by rememberSaveable { mutableStateOf("mod") }
    var name by rememberSaveable { mutableStateOf("") }
    var own by rememberSaveable { mutableStateOf("") }
    var editing by rememberSaveable { mutableStateOf(false) }
    var describing by rememberSaveable { mutableStateOf(false) }
    var describe by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val ex = remember { mutableStateListOf<ExRow>() }
    val auto = metKcal(type, intensity, minutes, currentKg(d))
    val kcal = own.toIntOrNull() ?: auto
    val typeName = WORKOUT_TYPES.getValue(type).name
    val recent = remember(d) {
        val seen = mutableSetOf<String>()
        d.days.keys.filter { it <= today }.sortedDescending().take(30).flatMap { k -> d.days.getValue(k).act.sortedByDescending { it.t } }
            .filter { seen.add(it.name.lowercase() + "|" + it.type + "|" + it.min) }.take(6)
    }

    fun save(a: Activity) {
        nav.scope.launch {
            Store.update(ctx, undoable = true) { it.withDay(day) { l -> l.copy(act = l.act + a) } }
            snack.undoable(ctx, "${a.name} logged")
        }
        nav.pop()
    }

    fun log() {
        val list = ex.filter { it.n.isNotBlank() }.map { ExLog(it.n.trim(), it.sets.toIntOrNull(), it.reps.toIntOrNull(), it.kg.toDoubleOrNull()) }
        save(Activity(newId(), type, name.trim().ifEmpty { typeName }, minutes, intensity, kcal, System.currentTimeMillis(), list, if (own.isNotBlank()) "own" else "manual"))
    }

    val label = when (type) {
        "gym", "other", "sport" -> "Log $minutes min"
        else -> "Log $minutes min ${typeName.lowercase()}"
    }
    ScreenScaffold(
        "Log activity", onBack = nav.pop, edgeToEdgeBottom = true,
        bottomBar = { Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) { BigButton(label, ::log, icon = Icons.Filled.Add, height = 56.dp) } },
    ) {
        item {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                val days = (0..2).map { Day.add(today, -it.toLong()) }
                days.forEachIndexed { i, x ->
                    SegmentedButton(selected = day == x, onClick = { day = x }, shape = SegmentedButtonDefaults.itemShape(i, days.size)) {
                        Text(Day.label(x, today), maxLines = 1)
                    }
                }
            }
        }
        if (recent.isNotEmpty()) {
            item { Header("Again") }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(recent, key = { it.id }) { a -> AgainCard(a) { save(a.copy(id = newId(), t = System.currentTimeMillis(), src = "again")) } }
                }
            }
        }
        item { Header("What did you do") }
        item {
            // Four to a row: every kind fits on screen at once.
            val kinds = WORKOUT_TYPES.entries.toList()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                kinds.chunked(4).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (k, t) -> KindTile(t.name, k, selected = type == k, Modifier.weight(1f)) { type = k } }
                        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        item {
            FitCard(padding = 16.dp) {
                BigStepper("Minutes", "$minutes", onMinus = { minutes = (minutes - 5).coerceAtLeast(5) }, onPlus = { minutes = (minutes + 5).coerceAtMost(600) }, minusEnabled = minutes > 5)
                FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QUICK_MINUTES.forEach { m -> FilterChip(selected = minutes == m, onClick = { minutes = m }, label = { Text("$m") }, modifier = Modifier.heightIn(min = 48.dp)) }
                }
                HorizontalDivider(Modifier.padding(vertical = 14.dp), color = MaterialTheme.colorScheme.outlineVariant)
                Text("EFFORT", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    val ins = listOf("easy", "mod", "hard")
                    ins.forEachIndexed { i, k ->
                        SegmentedButton(selected = intensity == k, onClick = { intensity = k }, shape = SegmentedButtonDefaults.itemShape(i, ins.size), modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(INTENSITY_NAMES.getValue(k), maxLines = 1)
                        }
                    }
                }
            }
        }
        item {
            // The calories, worked out from the kind, time, effort and weight; Edit puts in your own number.
            val c = MaterialTheme.colorScheme
            FitCard(color = c.primaryContainer, padding = 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = c.onPrimaryContainer, modifier = Modifier.size(28.dp))
                    if (editing) {
                        OutlinedTextField(
                            own, { own = digits(it, 4) }, label = { Text("kcal burned") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f).padding(start = 12.dp),
                        )
                        TextButton(onClick = { editing = false }) { Text("Done") }
                    } else {
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(fmt(kcal), style = MaterialTheme.typography.displaySmall.copy(fontSize = 32.sp, lineHeight = 38.sp), color = c.onPrimaryContainer)
                            Text(if (own.isNotBlank()) "kcal, your number" else "kcal burned", style = MaterialTheme.typography.bodyMedium, color = c.onPrimaryContainer)
                        }
                        if (own.isNotBlank()) TextButton(onClick = { own = "" }) { Text("Reset") }
                        TextButton(onClick = { editing = true }) { Text("Edit") }
                    }
                }
            }
        }
        item {
            OutlinedTextField(
                name, { name = it.take(40) }, label = { Text("Name") }, placeholder = { Text(if (type == "gym") "Leg day" else typeName) },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
        }
        if (type == "gym" || ex.isNotEmpty()) {
            item { Header("Exercises") }
            ex.forEachIndexed { i, row ->
                item(key = "ex$i") {
                    FitCard(padding = 12.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(row.n, { ex[i] = row.copy(n = it.take(40)) }, label = { Text("Exercise") }, singleLine = true, modifier = Modifier.weight(1f))
                            IconButton(onClick = { ex.removeAt(i) }) { Icon(Icons.Filled.Close, contentDescription = "Remove exercise ${i + 1}") }
                        }
                        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(row.sets, { ex[i] = row.copy(sets = digits(it, 2)) }, label = { Text("Sets") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                            OutlinedTextField(row.reps, { ex[i] = row.copy(reps = digits(it, 3)) }, label = { Text("Reps") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                            OutlinedTextField(row.kg, { ex[i] = row.copy(kg = decimal(it, 5)) }, label = { Text("kg") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            item { OutlinedButton(onClick = { ex += ExRow() }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Icon(Icons.Filled.Add, contentDescription = null); Text("  Add exercise") } }
        }
        if (d.apiKey.isNotBlank()) {
            item {
                // Say it in your own words and Gemini fills in the kind, time, effort and exercises.
                FitCard(padding = 0.dp) {
                    Surface(onClick = { describing = !describing }, color = MaterialTheme.colorScheme.surfaceContainer) {
                        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Describe it", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(start = 12.dp))
                            Icon(if (describing) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, contentDescription = if (describing) "Hide" else "Show")
                        }
                    }
                    if (describing) Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = describe, onValueChange = { describe = it.take(400) },
                            placeholder = { Text("45 min gym: bench 3×10 at 20 kg") }, minLines = 2, modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedButton(
                            enabled = describe.isNotBlank() && !busy,
                            onClick = {
                                error = null
                                busy = true
                                local.launch {
                                    try {
                                        val r = Gemini.ask(d, Prompts.workout(d, describe))
                                        val t = r.optString("type").lowercase()
                                        if (t !in WORKOUT_TYPES) {
                                            error = r.optString("note").ifBlank { "That didn't look like a workout." }
                                        } else {
                                            type = t
                                            r.optInt("minutes", 0).takeIf { it > 0 }?.let { minutes = it.coerceIn(5, 600) }
                                            intensity = Prompts.intensityOf(r.optString("intensity"))
                                            name = r.optString("title").take(40)
                                            r.optInt("kcal", 0).takeIf { it > 0 }?.let { own = it.toString() }
                                            ex.clear()
                                            r.optJSONArray("exercises")?.let { arr ->
                                                for (i in 0 until minOf(arr.length(), 20)) {
                                                    val o = arr.optJSONObject(i) ?: continue
                                                    val n = o.optString("name")
                                                    if (n.isNotBlank()) ex += ExRow(
                                                        n, o.optInt("sets", 0).takeIf { it > 0 }?.toString() ?: "", o.optInt("reps", 0).takeIf { it > 0 }?.toString() ?: "",
                                                        if (o.isNull("kg")) "" else o.optDouble("kg", 0.0).takeIf { it > 0 }?.toString() ?: "",
                                                    )
                                                }
                                            }
                                            describing = false
                                        }
                                    } catch (x: AiError) {
                                        error = x.message
                                    } catch (x: CancellationException) {
                                        throw x
                                    } catch (x: Exception) {
                                        error = "Something went wrong. Try again."
                                    } finally {
                                        busy = false
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                        ) {
                            if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                            Text("  Fill in")
                        }
                    }
                }
            }
        }
        error?.let { e -> item { Text(e, color = MaterialTheme.colorScheme.error) } }
    }
}

/** One kind of activity to pick: its icon over its name, filled in its part's colour when picked. */
@Composable
private fun KindTile(label: String, key: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(
        onClick = onClick, modifier = modifier.heightIn(min = 84.dp).semantics { this.selected = selected; role = Role.RadioButton },
        shape = MaterialTheme.shapes.large, color = if (selected) c.primaryContainer else c.surfaceContainer,
        border = if (selected) BorderStroke(2.dp, c.primary) else BorderStroke(1.dp, c.outlineVariant),
    ) {
        Column(Modifier.padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(activityIcon(key), contentDescription = null, tint = if (selected) c.onPrimaryContainer else c.primary, modifier = Modifier.size(28.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) c.onPrimaryContainer else c.onSurface, maxLines = 1, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

/** A recent activity: one tap logs it again. */
@Composable
private fun AgainCard(a: Activity, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(
        onClick = onClick, modifier = Modifier.width(168.dp), shape = MaterialTheme.shapes.large, color = c.surfaceContainer,
        border = BorderStroke(1.dp, c.outlineVariant),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(activityIcon(a.type), size = 36.dp)
                Spacer(Modifier.weight(1f))
                Icon(Icons.Filled.Add, contentDescription = "Log again", tint = c.primary)
            }
            Text(a.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 10.dp))
            Text(if (a.min > 0) "${a.min} min" else "${fmt(a.kcal)} kcal", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, maxLines = 1)
        }
    }
}
