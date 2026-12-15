package app.fittrack.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cookie
import androidx.compose.material.icons.filled.DinnerDining
import androidx.compose.material.icons.filled.LunchDining
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.fittrack.data.Activity
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.Food
import app.fittrack.data.INTENSITY_NAMES
import app.fittrack.data.MEALS
import app.fittrack.data.MEAL_NAMES
import app.fittrack.data.Plan
import app.fittrack.data.Quick
import app.fittrack.data.Regular
import app.fittrack.data.SavedMeal
import app.fittrack.data.addWater
import app.fittrack.data.dec2
import app.fittrack.data.logMeal
import app.fittrack.data.mealFrom
import app.fittrack.data.Store
import app.fittrack.data.Totals
import app.fittrack.data.WORKOUT_TYPES
import app.fittrack.data.dayLog
import app.fittrack.data.fmt
import app.fittrack.data.isRegular
import app.fittrack.data.kg1
import app.fittrack.data.mealNow
import app.fittrack.data.newId
import app.fittrack.data.plan
import app.fittrack.data.quickList
import app.fittrack.data.target
import app.fittrack.data.totals
import app.fittrack.data.withDay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.min

private fun timeOf(t: Long): String = if (t <= 0) "" else DateTimeFormatter.ofPattern("h:mm a").format(Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()))

@Composable
fun FoodScreen(d: AppData, snack: SnackbarHostState, request: String?, onRequestHandled: () -> Unit) {
    val nav = LocalNav.current
    val openGoals = { nav.push("goals") }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = Day.today()
    var day by rememberSaveable { mutableStateOf(today) }
    if (day > today) day = today
    var sheet by remember { mutableStateOf<String?>(null) }
    var foodDetail by remember { mutableStateOf<Food?>(null) }
    var actDetail by remember { mutableStateOf<Activity?>(null) }
    var editQuick by remember { mutableStateOf(false) }
    var savingMeal by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(request) {
        if (request != null) {
            day = today
            sheet = request
            onRequestHandled()
        }
    }
    val pl = plan(d)
    val log = dayLog(d, day)
    val t = totals(log.food)
    val tg = target(d, day, pl)
    val quick = quickList(d, today)

    fun save(message: String, f: (AppData) -> AppData) {
        scope.launch {
            Store.update(ctx, undoable = true, change = f)
            snack.undoable(ctx, message)
        }
    }
    fun logFood(name: String, kcal: Int, p: Int?, c: Int?, f: Int?, items: List<app.fittrack.data.FoodItem>, src: String) {
        val meal = if (day == today) mealNow() else "snack"
        val food = Food(newId(), name, kcal, p, c, f, meal, System.currentTimeMillis(), items, src)
        save("$name · ${fmt(kcal)} kcal") { it.withDay(day) { l -> l.copy(food = l.food + food) } }
    }

    ScreenScaffold(
        "Food",
        actions = { ProfileAction(d) },
        floating = {
            ExtendedFloatingActionButton(
                onClick = { sheet = "food" },
                icon = { Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(28.dp)) },
                text = { Text("Log food", style = MaterialTheme.typography.titleMedium) },
                modifier = Modifier.height(64.dp),
            )
        },
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
    ) {
        item {
            val days = (13 downTo 0).map { Day.add(today, -it.toLong()) }
            DateStrip(days, day, today, onPick = { day = it }, badge = { x ->
                val k = totals(dayLog(d, x).food).kcal
                if (k > 0) (if (k >= 1000) dec2(Math.round(k / 100.0) / 10.0) + "k" else "$k") else null
            })
        }
        item { Hero(t, tg, pl, log.act) }
        if (!pl.setup) {
            item {
                FitCard(onClick = openGoals, color = MaterialTheme.colorScheme.secondaryContainer, padding = 16.dp) {
                    Text(
                        "Add your sex and age in your profile for an accurate daily target. Until then it assumes a 30-year-old man.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
        item {
            WaterCard(log.water, d.settings.waterGoal, d.settings.glassMl) { n ->
                scope.launch { Store.update(ctx) { addWater(it, day, n - log.water) } }
            }
        }
        if (quick.isNotEmpty() || d.meals.isNotEmpty()) {
            item {
                QuickAdd(
                    quick, d.meals, editQuick, d.regulars.isNotEmpty() || d.meals.isNotEmpty(), onToggleEdit = { editQuick = !editQuick },
                    onMeal = { m ->
                        if (editQuick) save("Removed ${m.name}") { it.copy(meals = it.meals.filter { x -> x.id != m.id }) }
                        else save("${m.name} · ${fmt(m.parts.sumOf { it.kcal })} kcal") { logMeal(it, day, m, if (day == today) mealNow() else "snack") }
                    },
                ) { q ->
                    if (editQuick) {
                        if (q.regularId != null) save("Removed from quick add") { it.copy(regulars = it.regulars.filter { r -> r.id != q.regularId }) }
                    } else {
                        logFood(q.name, q.kcal, q.p, q.c, q.f, q.items, "quick")
                    }
                }
            }
        }
        item { Header("Meals", action = "${fmt(t.kcal)} kcal") }
        MEALS.forEach { m ->
            val list = log.food.filter { it.meal == m }.sortedBy { it.t }
            item(key = m) { MealCard(m, list, d, onAdd = { sheet = m }, onSave = if (list.size > 1) ({ savingMeal = m }) else null) { foodDetail = it } }
        }
        item { WorkoutsCard(log.act, onOpen = { actDetail = it }, onAdd = { sheet = "workout" }) }
    }

    sheet?.let { s -> AddSheet(d, day, s, scope, snack, onClose = { sheet = null }) }

    savingMeal?.let { m ->
        var name by remember { mutableStateOf("My " + MEAL_NAMES.getValue(m).lowercase()) }
        val foods = log.food.filter { it.meal == m }
        AlertDialog(
            onDismissRequest = { savingMeal = null },
            title = { Text("Save as a meal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(foods.joinToString(", ") { it.name } + " · ${fmt(foods.sumOf { it.kcal })} kcal", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(name, { name = it.take(30) }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("Log it again in one tap from quick add.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    savingMeal = null
                    save("Saved ${name.trim()}") { it.copy(meals = it.meals + mealFrom(name, foods)) }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { savingMeal = null }) { Text("Cancel") } },
        )
    }

    foodDetail?.let { e ->
        val reg = isRegular(d, e.name)
        AlertDialog(
            onDismissRequest = { foodDetail = null },
            title = { Text(e.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${fmt(e.kcal)} kcal", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(listOfNotNull(e.p?.let { "P $it g" }, e.c?.let { "C $it g" }, e.f?.let { "F $it g" }, MEAL_NAMES[e.meal], timeOf(e.t).ifEmpty { null }).joinToString(" · "))
                    if (e.items.size > 1) e.items.forEach { i ->
                        Row(Modifier.fillMaxWidth()) {
                            Column(Modifier.weight(1f)) {
                                Text(i.n, fontWeight = FontWeight.SemiBold)
                                if (i.q.isNotEmpty()) Text(i.q, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(fmt(i.kcal))
                        }
                    }
                    Row(Modifier.fillMaxWidth().clickable {
                        foodDetail = null
                        if (reg) save("Removed from quick add") { it.copy(regulars = it.regulars.filterNot { r -> r.name.equals(e.name, true) }) }
                        else save("Saved to quick add") { it.copy(regulars = it.regulars + Regular(newId(), e.name, e.kcal, e.p, e.c, e.f)) }
                    }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (reg) Icons.Filled.Star else Icons.Filled.StarBorder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(if (reg) "  In quick add" else "  Add to quick add")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    foodDetail = null
                    logFood(e.name, e.kcal, e.p, e.c, e.f, e.items, "again")
                }) { Icon(Icons.Filled.Refresh, contentDescription = null); Text(" Log again") }
            },
            dismissButton = {
                TextButton(onClick = {
                    foodDetail = null
                    save("Deleted ${e.name}") { it.withDay(day) { l -> l.copy(food = l.food.filter { x -> x.id != e.id }) } }
                }) { Icon(Icons.Filled.Delete, contentDescription = null); Text(" Delete") }
            },
        )
    }

    actDetail?.let { a ->
        AlertDialog(
            onDismissRequest = { actDetail = null },
            title = { Text(a.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${fmt(a.kcal)} kcal burned", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(listOfNotNull(WORKOUT_TYPES[a.type]?.name, if (a.min > 0) "${a.min} min" else null, INTENSITY_NAMES[a.intensity], timeOf(a.t).ifEmpty { null }).joinToString(" · "))
                    a.ex.forEach { x ->
                        Row(Modifier.fillMaxWidth()) {
                            Text(x.n, modifier = Modifier.weight(1f))
                            Text(listOfNotNull(if (x.sets != null && x.reps != null) "${x.sets} × ${x.reps}" else x.sets?.let { "$it sets" }, x.kg?.let { "${kg1(it)} kg" }).joinToString(" · ").ifEmpty { "–" })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    actDetail = null
                    val copy = a.copy(id = newId(), t = System.currentTimeMillis(), src = "again")
                    save("${a.name} · ${fmt(a.kcal)} kcal burned") { it.withDay(day) { l -> l.copy(act = l.act + copy) } }
                }) { Text("Log again") }
            },
            dismissButton = {
                TextButton(onClick = {
                    actDetail = null
                    save("Deleted ${a.name}") { it.withDay(day) { l -> l.copy(act = l.act.filter { x -> x.id != a.id }) } }
                }) { Text("Delete") }
            },
        )
    }
}

@Composable
private fun Hero(t: Totals, tg: Int, pl: Plan, acts: List<Activity>) {
    val left = tg - t.kcal
    val over = left < 0
    val c = MaterialTheme.colorScheme
    val burned = acts.sumOf { it.kcal }
    val minutes = acts.sumOf { it.min }
    FitCard(color = c.primaryContainer) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
                val track = c.onPrimaryContainer.copy(alpha = 0.14f)
                val fill = if (over) c.error else c.primary
                val share = if (tg > 0) min(1f, t.kcal.toFloat() / tg) else 0f
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 18.dp.toPx()
                    val tl = Offset(stroke / 2, stroke / 2)
                    val sz = Size(size.width - stroke, size.height - stroke)
                    drawArc(track, -90f, 360f, false, topLeft = tl, size = sz, style = Stroke(stroke, cap = StrokeCap.Round))
                    if (share > 0f) drawArc(fill, -90f, 360f * share, false, topLeft = tl, size = sz, style = Stroke(stroke, cap = StrokeCap.Round))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(fmt(abs(left)), style = MaterialTheme.typography.displayMedium, color = c.onPrimaryContainer)
                    Text(if (over) "kcal over" else "kcal left", style = MaterialTheme.typography.titleSmall, color = c.onPrimaryContainer)
                    Text("${fmt(t.kcal)} / ${fmt(tg)}", style = MaterialTheme.typography.bodySmall, color = c.onPrimaryContainer)
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                MacroBar("Protein", t.p, pl.prot, Modifier.weight(1f))
                MacroBar("Carbs", t.c, pl.carb, Modifier.weight(1f))
                MacroBar("Fat", t.f, pl.fat, Modifier.weight(1f))
            }
            if (burned > 0) {
                Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = c.onPrimaryContainer, modifier = Modifier.size(18.dp))
                    Text(
                        " ${fmt(burned)} kcal burned" + (if (minutes > 0) " · $minutes min" else "") + (if (tg > pl.kcal) " · +${fmt(tg - pl.kcal)} to target" else ""),
                        style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = c.onPrimaryContainer,
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickAdd(quick: List<Quick>, meals: List<SavedMeal>, edit: Boolean, hasRegulars: Boolean, onToggleEdit: () -> Unit, onMeal: (SavedMeal) -> Unit, onTap: (Quick) -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Quick add", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(start = 4.dp))
            if (hasRegulars) TextButton(onClick = onToggleEdit) { Text(if (edit) "Done" else "Edit") }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(meals, key = { "m" + it.id }) { m ->
                AssistChip(
                    onClick = { onMeal(m) },
                    label = { Text("${m.name} · ${fmt(m.parts.sumOf { it.kcal })}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.Filled.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    trailingIcon = { Icon(if (edit) Icons.Filled.Close else Icons.Filled.Add, contentDescription = if (edit) "Remove" else "Add", modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.widthIn(max = 260.dp),
                )
            }
            items(quick.filter { !edit || it.regularId != null }) { q ->
                AssistChip(
                    onClick = { onTap(q) },
                    label = { Text("${q.name} · ${fmt(q.kcal)}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = if (q.regularId != null) ({ Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(16.dp)) }) else null,
                    trailingIcon = { Icon(if (edit) Icons.Filled.Close else Icons.Filled.Add, contentDescription = if (edit) "Remove" else "Add", modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.widthIn(max = 260.dp),
                )
            }
        }
    }
}

private val MEAL_ICONS = mapOf("breakfast" to Icons.Filled.WbSunny, "lunch" to Icons.Filled.LunchDining, "snack" to Icons.Filled.Cookie, "dinner" to Icons.Filled.DinnerDining)

@Composable
private fun MealCard(meal: String, list: List<Food>, d: AppData, onAdd: () -> Unit, onSave: (() -> Unit)?, onOpen: (Food) -> Unit) {
    val c = MaterialTheme.colorScheme
    val name = MEAL_NAMES.getValue(meal)
    FitCard(padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(MEAL_ICONS.getValue(meal))
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(name, style = MaterialTheme.typography.titleMedium)
                Text(if (list.isEmpty()) "Nothing yet" else "${fmt(list.sumOf { it.kcal })} kcal · P ${list.sumOf { it.p ?: 0 }} g", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            }
            if (onSave != null) IconButton(onClick = onSave) { Icon(Icons.Filled.BookmarkAdd, contentDescription = "Save $name as a meal", tint = c.onSurfaceVariant) }
            FilledTonalIconButton(onClick = onAdd) { Icon(Icons.Filled.Add, contentDescription = "Add to $name") }
        }
        if (list.isNotEmpty()) Column(Modifier.padding(top = 8.dp)) {
            list.forEach { e ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onOpen(e) }.padding(horizontal = 4.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (isRegular(d, e.name)) Icon(Icons.Filled.Star, contentDescription = "In quick add", tint = c.primary, modifier = Modifier.size(16.dp).padding(end = 2.dp))
                    Text(e.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 4.dp))
                    Text(fmt(e.kcal), style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}

@Composable
private fun WaterCard(glasses: Int, goal: Int, glassMl: Int, onSet: (Int) -> Unit) {
    val c = MaterialTheme.colorScheme
    FitCard(padding = 16.dp) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.WaterDrop, contentDescription = null, tint = c.primary, modifier = Modifier.size(20.dp))
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text("Water", style = MaterialTheme.typography.titleMedium)
                    Text("${dec2(glasses * glassMl / 1000.0)} L of ${dec2(goal * glassMl / 1000.0)}", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1)
                }
                Stepper("$glasses", { onSet(glasses - 1) }, { onSet(glasses + 1) }, "water", minusEnabled = glasses > 0)
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (i in 1..maxOf(goal, glasses).coerceAtMost(16)) {
                    Box(
                        Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(5.dp))
                            .background(if (i <= glasses) c.primary else c.surfaceContainerHighest)
                            .clickable { onSet(if (i == glasses) i - 1 else i) },
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkoutsCard(acts: List<Activity>, onOpen: (Activity) -> Unit, onAdd: () -> Unit) {
    FitCard(padding = 16.dp) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Filled.LocalFireDepartment, tint = MaterialTheme.colorScheme.onTertiaryContainer, background = MaterialTheme.colorScheme.tertiaryContainer)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text("Activity", style = MaterialTheme.typography.titleMedium)
                    Text(if (acts.isEmpty()) "Walks, runs and workouts" else "${fmt(acts.sumOf { it.kcal })} kcal burned", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            acts.sortedBy { it.t }.forEach { a ->
                Row(Modifier.fillMaxWidth().clickable { onOpen(a) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.FitnessCenter, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text(a.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 8.dp))
                    if (a.min > 0) Text("${a.min} min   ", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(fmt(a.kcal), fontWeight = FontWeight.Bold)
                }
            }
            Row(Modifier.fillMaxWidth().clickable { onAdd() }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text(if (acts.isEmpty()) "  Log a workout" else "  Add another workout", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
