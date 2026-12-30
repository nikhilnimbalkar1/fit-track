package app.fittrack.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.lazy.rememberLazyListState
import app.fittrack.data.GoalWay
import app.fittrack.data.firstDay
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.Food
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
import app.fittrack.data.dayLog
import app.fittrack.data.burned
import app.fittrack.data.fmt
import app.fittrack.data.isRegular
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

fun timeOf(t: Long): String = if (t <= 0) "" else DateTimeFormatter.ofPattern("h:mm a").format(Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()))

@Composable
fun FoodScreen(d: AppData, snack: SnackbarHostState, request: String?, onRequestHandled: () -> Unit) = Domain(Tab.Food) { FoodScreenIn(d, snack, request, onRequestHandled) }

/** FoodScreen in its part's colour; [Domain] above sets it. */
@Composable
private fun FoodScreenIn(d: AppData, snack: SnackbarHostState, request: String?, onRequestHandled: () -> Unit) {
    val nav = LocalNav.current
    val openGoals = { nav.push("goals") }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = today()
    var day by rememberDay()
    // Whatever opens over the page keeps the day it was opened for, also past midnight.
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }
    var sheetDay by rememberSaveable { mutableStateOf(today) }
    var opened by rememberSaveable { mutableStateOf<Long?>(null) }
    var openedDay by rememberSaveable { mutableStateOf(today) }
    var editQuick by remember { mutableStateOf(false) }
    var savingMeal by rememberSaveable { mutableStateOf<String?>(null) }
    var picking by rememberSaveable { mutableStateOf(false) }
    fun open(start: String, on: String = day) {
        sheetDay = on
        sheet = start
    }
    val pl = plan(d)
    val list = rememberLazyListState()
    LaunchedEffect(request) {
        if (request != null) {
            day = today
            // Water is logged on the page itself, below the calories (and the card asking for age and sex); the rest opens over it.
            if (request == "water") list.animateScrollToItem(if (pl.setup) 2 else 3, -list.layoutInfo.viewportSize.height / 4)
            else open(request, today)
            onRequestHandled()
        }
    }
    val log = dayLog(d, day)
    val t = totals(log.food)
    val tg = target(d, day, pl)
    val quick = quickList(d, today)

    fun save(message: String, long: Boolean = false, f: (AppData) -> AppData) {
        scope.launch { snack.undoable(ctx, message, Store.change(ctx, f), long) }
    }
    val once = rememberTaps()
    fun logFood(name: String, kcal: Int, p: Int?, c: Int?, f: Int?, items: List<app.fittrack.data.FoodItem>, src: String) {
        val meal = if (day == today) mealNow() else "snack"
        val food = Food(newId(), name, kcal, p, c, f, meal, System.currentTimeMillis(), items, src)
        save("Added $name") { it.withDay(day) { l -> l.copy(food = l.food + food) } }
    }

    ScreenScaffold(
        "Food",
        listState = list,
        onMenu = LocalNav.current.menu,
        actions = {
            if (day != today) TextButton(onClick = { day = today }) { Text("Today") }
            IconButton(onClick = { picking = true }) { Icon(Icons.Filled.CalendarMonth, contentDescription = "Choose a day") }
        },
        // Pinned under the list, so it never lies over the page's own buttons.
        bottomBar = { BigButton("Log food", { open("food") }, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), icon = Icons.Filled.Add, height = if (lowScreen()) 48.dp else 60.dp) },
        // The day strip sits in the saffron band, under the title.
        headerExtra = {
            val from = minOf(day, Day.add(today, -13), firstDay(d) ?: today)
            val days = remember(from, today) { daysFrom(from, today) }
            DateStrip(days, day, today, onPick = { day = it }, badge = { x ->
                val k = totals(dayLog(d, x).food).kcal
                if (k > 0) (if (k >= 1000) dec2(Math.round(k / 100.0) / 10.0) + "k" else "$k") else null
            })
        },
    ) {
        item { Hero(t, tg, pl, burned(d, day)) }
        if (!pl.setup) {
            item {
                FitCard(onClick = openGoals, color = MaterialTheme.colorScheme.secondaryContainer, padding = 16.dp) {
                    Text("Add your age and sex", style = MaterialTheme.typography.titleSmall)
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
                        if (editQuick) save("Removed ${m.name}", long = true) { it.copy(meals = it.meals.filter { x -> x.id != m.id }) }
                        else once { save("Added ${m.name}") { logMeal(it, day, m, if (day == today) mealNow() else "snack") } }
                    },
                ) { q ->
                    if (editQuick) {
                        if (q.regularId != null) save("Removed from favourites") { it.copy(regulars = it.regulars.filter { r -> r.id != q.regularId }) }
                    } else {
                        once { logFood(q.name, q.kcal, q.p, q.c, q.f, q.items, "quick") }
                    }
                }
            }
        }
        item { Header("Meals", action = "${fmt(t.kcal)} kcal") }
        MEALS.forEach { m ->
            val list = log.food.filter { it.meal == m }.sortedBy { it.t }
            item(key = m) { MealCard(m, list, d, onAdd = { open(m) }, onSave = if (list.size > 1) ({ savingMeal = m }) else null) { openedDay = day; opened = it.id } }
        }
    }

    sheet?.let { s -> FoodSheet(d, sheetDay, s, scope, snack, onClose = { sheet = null }) }
    if (picking) DayPickerDialog(day, today, onDismiss = { picking = false }) { picking = false; day = it }

    savingMeal?.let { m ->
        var name by rememberSaveable { mutableStateOf("My " + MEAL_NAMES.getValue(m).lowercase()) }
        val foods = log.food.filter { it.meal == m }
        AlertDialog(
            onDismissRequest = { savingMeal = null },
            title = { Text("Save as a meal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(foods.joinToString(", ") { it.name }, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(name, { name = it.take(30) }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank() && foods.isNotEmpty(), onClick = {
                    savingMeal = null
                    save("Saved ${name.trim()}") { it.copy(meals = it.meals + mealFrom(name, foods)) }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { savingMeal = null }) { Text("Cancel") } },
        )
    }

    val food = opened?.let { id -> dayLog(d, openedDay).food.firstOrNull { it.id == id } }
    if (food != null) {
        val reg = isRegular(d, food.name)
        FoodEditSheet(
            food, reg, onDismiss = { opened = null },
            onSave = { x ->
                opened = null
                save("Saved ${x.name}") { it.withDay(openedDay) { l -> l.copy(food = l.food.map { y -> if (y.id == x.id) x else y }) } }
            },
            onFavourite = {
                opened = null
                if (reg) save("Removed from favourites") { it.copy(regulars = it.regulars.filterNot { r -> r.name.equals(food.name, true) }) }
                else save("Added to favourites") { it.copy(regulars = it.regulars + Regular(newId(), food.name, food.kcal, food.p, food.c, food.f)) }
            },
            onAgain = {
                opened = null
                logFood(food.name, food.kcal, food.p, food.c, food.f, food.items, "again")
            },
            onDelete = {
                opened = null
                save("Deleted ${food.name}", long = true) { it.withDay(openedDay) { l -> l.copy(food = l.food.filter { x -> x.id != food.id }) } }
            },
        )
    }
}

@Composable
private fun Hero(t: Totals, tg: Int, pl: Plan, burned: Int) {
    val left = tg - t.kcal
    val c = MaterialTheme.colorScheme
    val ring: @Composable (Dp) -> Unit = { size ->
        CalorieRing(t.kcal, tg, size, 18.dp, gain = pl.way == GoalWay.Gain) {
            Tight { Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(fmt(abs(left)), style = MaterialTheme.typography.displayMedium, color = c.onSurface)
                Text(if (left < 0) "kcal over" else "kcal left", style = MaterialTheme.typography.titleSmall, color = c.onSurfaceVariant)
                Text("${fmt(t.kcal)} / ${fmt(tg)}", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            } }
        }
    }
    val burn: @Composable () -> Unit = {
        if (burned > 0) {
            Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = c.primary, modifier = Modifier.size(18.dp))
                Text(
                    " ${fmt(burned)} kcal burned",
                    style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = c.onSurface,
                )
            }
        }
    }
    FitCard {
        // On its side the bars stand beside the ring, not under it.
        if (lowScreen()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(32.dp), verticalAlignment = Alignment.CenterVertically) {
            ring(176.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                MacroBar("Protein", t.p, pl.prot, Modifier.fillMaxWidth())
                MacroBar("Carbs", t.c, pl.carb, Modifier.fillMaxWidth())
                MacroBar("Fat", t.f, pl.fat, Modifier.fillMaxWidth())
                burn()
            }
        } else Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            ring(200.dp)
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                MacroBar("Protein", t.p, pl.prot, Modifier.weight(1f))
                MacroBar("Carbs", t.c, pl.carb, Modifier.weight(1f))
                MacroBar("Fat", t.f, pl.fat, Modifier.weight(1f))
            }
            burn()
        }
    }
}

@Composable
private fun QuickAdd(quick: List<Quick>, meals: List<SavedMeal>, edit: Boolean, hasRegulars: Boolean, onToggleEdit: () -> Unit, onMeal: (SavedMeal) -> Unit, onTap: (Quick) -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Favourites", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(start = 4.dp))
            if (hasRegulars) TextButton(onClick = onToggleEdit) { Text(if (edit) "Done" else "Edit") }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(meals, key = { "m" + it.id }) { m ->
                AssistChip(
                    onClick = { onMeal(m) },
                    label = { ChipLabel(m.name, fmt(m.parts.sumOf { it.kcal })) },
                    leadingIcon = { Icon(Icons.Filled.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    trailingIcon = { Icon(if (edit) Icons.Filled.Close else Icons.Filled.Add, contentDescription = if (edit) "Remove" else "Add", modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.widthIn(max = 320.dp),
                )
            }
            items(quick.filter { !edit || it.regularId != null }) { q ->
                AssistChip(
                    onClick = { onTap(q) },
                    label = { ChipLabel(q.name, fmt(q.kcal)) },
                    leadingIcon = if (q.regularId != null) ({ Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(16.dp)) }) else null,
                    trailingIcon = { Icon(if (edit) Icons.Filled.Close else Icons.Filled.Add, contentDescription = if (edit) "Remove" else "Add", modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.widthIn(max = 320.dp),
                )
            }
        }
    }
}

/** A chip's name with its calories set apart in a softer colour. */
@Composable
fun ChipLabel(name: String, kcal: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        Text("  $kcal", color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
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
                if (list.isNotEmpty()) Text("${fmt(list.sumOf { it.kcal })} kcal", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            }
            if (onSave != null) IconButton(onClick = onSave) { Icon(Icons.Filled.BookmarkAdd, contentDescription = "Save $name as a meal", tint = c.onSurfaceVariant) }
            FilledTonalIconButton(onClick = onAdd) { Icon(Icons.Filled.Add, contentDescription = "Add to $name") }
        }
        if (list.isNotEmpty()) Column(Modifier.padding(top = 8.dp)) {
            list.forEach { e ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onOpen(e) }.padding(horizontal = 4.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (isRegular(d, e.name)) Icon(Icons.Filled.Star, contentDescription = "Favourite", tint = c.primary, modifier = Modifier.size(16.dp).padding(end = 2.dp))
                    Text(e.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 4.dp))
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
                    Fit("Water", MaterialTheme.typography.titleMedium)
                    Fit("${dec2(glasses * glassMl / 1000.0)} L of ${dec2(goal * glassMl / 1000.0)}", MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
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

