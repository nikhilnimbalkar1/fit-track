package app.fittrack.ui

import app.fittrack.data.pace
import app.fittrack.data.Ranges
import app.fittrack.data.GoalWay
import app.fittrack.data.GAIN_MAX
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.heightIn
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import app.fittrack.data.AppData
import app.fittrack.data.Profile
import app.fittrack.data.Store
import app.fittrack.data.dec2
import app.fittrack.data.fmt
import app.fittrack.data.kg1
import app.fittrack.data.plan
import kotlinx.coroutines.launch

val PACES = listOf(0.25, 0.5, 0.75, 1.0)
val ACTIVITY = listOf(1.2 to "Desk job", 1.375 to "Light", 1.55 to "Moderate", 1.725 to "Very active")
private val EAT_BACK = listOf(0.0 to "Don't add", 0.5 to "Add half", 1.0 to "Add all")

/** "Profile and goals": who you are and what you're aiming for; the daily target follows from it. */
@Composable
fun GoalsScreen(d: AppData, snack: SnackbarHostState) = Domain(Tab.Progress) { GoalsScreenIn(d, snack) }

/** GoalsScreen in its part's colour; [Domain] above sets it. */
@Composable
private fun GoalsScreenIn(d: AppData, snack: SnackbarHostState) {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    val p = d.profile
    // What's typed stays when the phone is turned, and starts over only when the saved profile changes.
    var name by rememberSaveable(p) { mutableStateOf(p.name) }
    var sex by rememberSaveable(p) { mutableStateOf(p.sex) }
    var age by rememberSaveable(p) { mutableStateOf(p.age?.toString() ?: "") }
    var height by rememberSaveable(p) { mutableStateOf(kg1(p.heightCm)) }
    var start by rememberSaveable(p) { mutableStateOf(kg1(p.startKg)) }
    var goal by rememberSaveable(p) { mutableStateOf(kg1(p.goalKg)) }
    var rate by rememberSaveable(p) { mutableStateOf(p.rate) }
    var act by rememberSaveable(p) { mutableStateOf(p.activity) }
    var own by rememberSaveable(p) { mutableStateOf(p.ownKcal?.toString() ?: "") }
    var eat by rememberSaveable(p) { mutableStateOf(p.eatBack) }
    var tried by rememberSaveable(p) { mutableStateOf(false) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    val draft = Profile(
        name = name.trim().take(40),
        sex = sex,
        age = age.toIntOrNull()?.takeIf { inRange(age, Ranges.AGE) },
        heightCm = height.toDoubleOrNull()?.takeIf { it in Ranges.HEIGHT } ?: p.heightCm,
        startKg = start.toDoubleOrNull()?.takeIf { it in Ranges.KG } ?: p.startKg,
        goalKg = goal.toDoubleOrNull()?.takeIf { it in Ranges.KG } ?: p.goalKg,
        activity = act,
        rate = rate,
        ownKcal = own.toIntOrNull()?.takeIf { inRange(own, Ranges.KCAL) },
        eatBack = eat,
    )
    // Where each number that can't be saved is on the page.
    val wrong = listOfNotNull(
        AT_YOU.takeUnless { inRange(age, Ranges.AGE, optional = true) && inRange(height, Ranges.HEIGHT) },
        AT_GOAL.takeUnless { inRange(start, Ranges.KG) && inRange(goal, Ranges.KG) },
        AT_TARGET.takeUnless { inRange(own, Ranges.KCAL, optional = true) },
    )
    val changed = draft != p || wrong.isNotEmpty()
    val preview = plan(d.copy(profile = draft))

    fun save() {
        if (wrong.isNotEmpty()) {
            tried = true
            scope.launch { list.animateScrollToItem(wrong.first()) }
            return
        }
        nav.pop()
        nav.scope.launch { snack.undoable(ctx, "Saved", Store.change(ctx) { it.copy(profile = draft) }) }
    }
    val back = { if (changed) leaving = true else nav.pop() }
    BackHandler(enabled = changed) { leaving = true }

    ScreenScaffold(
        "Profile and goals", onBack = back, edgeToEdgeBottom = true, listState = list,
        bottomBar = { BigButton("Save", ::save, Modifier.padding(horizontal = 16.dp, vertical = if (lowScreen()) 8.dp else 16.dp), height = if (lowScreen()) 48.dp else 64.dp) },
    ) {
        item {
            FitCard(color = MaterialTheme.colorScheme.primaryContainer) {
                Text("Daily target", style = MaterialTheme.typography.labelLarge)
                Text("${fmt(preview.kcal)} kcal", style = MaterialTheme.typography.displaySmall)
                val on = MaterialTheme.colorScheme.onPrimaryContainer
                Stats(listOf("${preview.prot} g" to "protein", "${preview.carb} g" to "carbs", "${preview.fat} g" to "fat"), Modifier.padding(top = 8.dp), color = on, soft = on)
            }
        }
        item { Header("You") }
        item {
            FitCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(name, { name = it.take(40) }, label = { Text("Name") }, singleLine = true, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words), modifier = Modifier.fillMaxWidth())
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        listOf("m" to "Male", "f" to "Female").forEachIndexed { i, (k, label) ->
                            SegmentedButton(selected = sex == k, onClick = { sex = k }, shape = SegmentedButtonDefaults.itemShape(i, 2)) { Fit(label) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        NumberField("Age", age, { age = it }, Ranges.AGE, "", Modifier.weight(1f), whole = true, optional = true, tried = tried)
                        NumberField("Height, cm", height, { height = it }, Ranges.HEIGHT, "cm", Modifier.weight(1f), tried = tried)
                    }
                    Text("Activity outside workouts", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ACTIVITY.forEach { (v, label) -> FilterChip(selected = act == v, onClick = { act = v }, label = { Text(label) }, modifier = Modifier.heightIn(min = 44.dp)) }
                    }
                }
            }
        }
        item { Header("Goal") }
        item {
            FitCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        NumberField("Start, kg", start, { start = it }, Ranges.KG, "kg", Modifier.weight(1f), tried = tried)
                        NumberField("Goal, kg", goal, { goal = it }, Ranges.KG, "kg", Modifier.weight(1f), tried = tried)
                    }
                    PaceChips(preview.way, draft, { rate = it })
                }
            }
        }
        item { Header("Target") }
        item {
            FitCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    NumberField("Own target, kcal", own, { own = it }, Ranges.KCAL, "kcal", Modifier.fillMaxWidth(), whole = true, optional = true, tried = tried, placeholder = fmt(preview.calc))
                    Text("Calories burned in workouts", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EAT_BACK.forEach { (v, label) -> FilterChip(selected = eat == v, onClick = { eat = v }, label = { Text("$label to target") }) }
                    }
                }
            }
        }
    }
    if (leaving) AlertDialog(
        onDismissRequest = { leaving = false },
        title = { Text("Save your changes?") },
        confirmButton = { TextButton(onClick = { leaving = false; save() }) { Text("Save") } },
        dismissButton = { TextButton(onClick = { leaving = false; nav.pop() }) { Text("Discard") } },
    )
}

/** Where the cards with fields are in the list, to scroll to a number that can't be saved. */
private const val AT_YOU = 2
private const val AT_GOAL = 4
private const val AT_TARGET = 6

/** How fast the weight should go down, or up: slower when gaining, and nothing to choose at the goal. */
@Composable
fun PaceChips(way: GoalWay, p: Profile, onPick: (Double) -> Unit) {
    if (way == GoalWay.Hold) return
    Text(if (way == GoalWay.Gain) "Gain" else "Lose", style = MaterialTheme.typography.labelLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PACES.filter { way == GoalWay.Lose || it <= GAIN_MAX }.forEach { r ->
            FilterChip(selected = pace(p, way) == r, onClick = { onPick(r) }, label = { Text("${dec2(r)} kg a week") }, modifier = Modifier.heightIn(min = 44.dp))
        }
    }
}
