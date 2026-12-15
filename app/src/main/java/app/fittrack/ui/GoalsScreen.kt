package app.fittrack.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.fittrack.data.AppData
import app.fittrack.data.Profile
import app.fittrack.data.Store
import app.fittrack.data.dec2
import app.fittrack.data.fmt
import app.fittrack.data.kg1
import app.fittrack.data.plan
import kotlinx.coroutines.launch

private val PACES = listOf(0.25, 0.5, 0.75, 1.0)
private val ACTIVITY = listOf(1.2 to "Desk job", 1.375 to "Light", 1.55 to "Moderate", 1.725 to "Very active")
private val EAT_BACK = listOf(0.0 to "Don't add", 0.5 to "Add half", 1.0 to "Add all")

/** "Profile and goals": who you are and what you're aiming for; the daily target follows from it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GoalsScreen(d: AppData, snack: SnackbarHostState) {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val p = d.profile
    var name by remember(p) { mutableStateOf(p.name) }
    var sex by remember(p) { mutableStateOf(p.sex) }
    var age by remember(p) { mutableStateOf(p.age?.toString() ?: "") }
    var height by remember(p) { mutableStateOf(kg1(p.heightCm)) }
    var start by remember(p) { mutableStateOf(kg1(p.startKg)) }
    var goal by remember(p) { mutableStateOf(kg1(p.goalKg)) }
    var rate by remember(p) { mutableStateOf(p.rate) }
    var act by remember(p) { mutableStateOf(p.activity) }
    var own by remember(p) { mutableStateOf(p.ownKcal?.toString() ?: "") }
    var eat by remember(p) { mutableStateOf(p.eatBack) }
    val draft = Profile(
        name = name.trim().take(40),
        sex = sex,
        age = age.toIntOrNull()?.takeIf { it in 13..99 },
        heightCm = height.toDoubleOrNull()?.takeIf { it in 100.0..250.0 } ?: p.heightCm,
        startKg = start.toDoubleOrNull()?.takeIf { it in 25.0..350.0 } ?: p.startKg,
        goalKg = goal.toDoubleOrNull()?.takeIf { it in 25.0..350.0 } ?: p.goalKg,
        activity = act,
        rate = rate,
        ownKcal = own.toIntOrNull()?.takeIf { it in 800..6000 },
        eatBack = eat,
    )
    val preview = plan(d.copy(profile = draft))
    val decimalKeys = KeyboardOptions(keyboardType = KeyboardType.Decimal)

    ScreenScaffold(
        "Profile and goals", onBack = nav.pop, edgeToEdgeBottom = true,
        bottomBar = {
            BigButton("Save", {
                nav.scope.launch {
                    val nd = Store.update(ctx, undoable = true) { it.copy(profile = draft) }
                    nav.pop()
                    snack.undoable(ctx, "Saved · target ${fmt(plan(nd).kcal)} kcal")
                }
            }, Modifier.padding(16.dp))
        },
    ) {
        item {
            FitCard(color = MaterialTheme.colorScheme.primaryContainer) {
                Text("Daily target", style = MaterialTheme.typography.labelLarge)
                Text("${fmt(preview.kcal)} kcal", style = MaterialTheme.typography.displaySmall)
                Text("Protein ${preview.prot} g · Carbs ${preview.carb} g · Fat ${preview.fat} g", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "You burn about ${fmt(preview.tdee)} a day; minus ${fmt(preview.deficit)} for ${dec2(rate)} kg a week" + if (draft.ownKcal != null) ". Using your own target." else ".",
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
        item { Header("You") }
        item {
            FitCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(name, { name = it.take(40) }, label = { Text("Name") }, singleLine = true, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words), modifier = Modifier.fillMaxWidth())
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        listOf("m" to "Male", "f" to "Female").forEachIndexed { i, (k, label) ->
                            SegmentedButton(selected = sex == k, onClick = { sex = k }, shape = SegmentedButtonDefaults.itemShape(i, 2)) { Text(label) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(age, { age = digits(it, 3) }, label = { Text("Age") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(height, { height = decimal(it, 5) }, label = { Text("Height, cm") }, singleLine = true, keyboardOptions = decimalKeys, modifier = Modifier.weight(1f))
                    }
                    Text("Activity outside workouts", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ACTIVITY.forEach { (v, label) -> FilterChip(selected = act == v, onClick = { act = v }, label = { Text(label) }) }
                    }
                }
            }
        }
        item { Header("Goal") }
        item {
            FitCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(start, { start = decimal(it, 5) }, label = { Text("Start, kg") }, singleLine = true, keyboardOptions = decimalKeys, modifier = Modifier.weight(1f))
                        OutlinedTextField(goal, { goal = decimal(it, 5) }, label = { Text("Goal, kg") }, singleLine = true, keyboardOptions = decimalKeys, modifier = Modifier.weight(1f))
                    }
                    Text("Pace", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PACES.forEach { r -> FilterChip(selected = rate == r, onClick = { rate = r }, label = { Text("${dec2(r)} kg/week") }) }
                    }
                }
            }
        }
        item { Header("Target") }
        item {
            FitCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(own, { own = digits(it, 4) }, label = { Text("Your own daily target, kcal") }, placeholder = { Text("Empty: use ${fmt(preview.calc)}") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                    Text("Calories burned in workouts", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EAT_BACK.forEach { (v, label) -> FilterChip(selected = eat == v, onClick = { eat = v }, label = { Text("$label to target") }) }
                    }
                }
            }
        }
    }
}
