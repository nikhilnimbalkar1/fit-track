package app.fittrack.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.foundation.clickable
import androidx.compose.ui.Alignment
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import app.fittrack.ai.AiError
import app.fittrack.ai.Gemini
import app.fittrack.data.AppData
import app.fittrack.data.DEFAULT_MODEL
import app.fittrack.data.Day
import app.fittrack.data.Profile
import app.fittrack.data.Store
import app.fittrack.data.fmt
import app.fittrack.data.dec2
import app.fittrack.data.kg1
import app.fittrack.data.plan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val PACES = listOf(0.25, 0.5, 0.75, 1.0)
private val ACTIVITY = listOf(1.2 to "Desk job", 1.375 to "Light", 1.55 to "Moderate", 1.725 to "Very active")
private val EAT_BACK = listOf(0.0 to "Don't add", 0.5 to "Add half", 1.0 to "Add all")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GoalsScreen(d: AppData, snack: SnackbarHostState) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val uri = LocalUriHandler.current
    val p = d.profile
    val pl = plan(d)
    var sex by remember(p) { mutableStateOf(p.sex) }
    var age by remember(p) { mutableStateOf(p.age?.toString() ?: "") }
    var height by remember(p) { mutableStateOf(kg1(p.heightCm)) }
    var start by remember(p) { mutableStateOf(kg1(p.startKg)) }
    var goal by remember(p) { mutableStateOf(kg1(p.goalKg)) }
    var rate by remember(p) { mutableStateOf(p.rate) }
    var act by remember(p) { mutableStateOf(p.activity) }
    var own by remember(p) { mutableStateOf(p.ownKcal?.toString() ?: "") }
    var eat by remember(p) { mutableStateOf(p.eatBack) }
    val nav = LocalNav.current

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Goals", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            IconButton(onClick = { nav.push("settings") }) { Icon(Icons.Filled.Settings, contentDescription = "Settings") }
        }
        ElevatedCard(colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                Text("Daily target", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text("${fmt(pl.kcal)} kcal", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text("Protein ${pl.prot} g · Carbs ${pl.carb} g · Fat ${pl.fat} g", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
        OutlinedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                KeyValue("Base burn", fmt(pl.bmr))
                KeyValue("Daily burn", fmt(pl.tdee))
                KeyValue("Deficit (${dec2(p.rate)} kg/week)", "−" + fmt(pl.deficit))
                if ((p.ownKcal ?: 0) > 0) KeyValue("Using your own target", fmt(p.ownKcal!!))
                if (p.eatBack > 0) KeyValue("Workout kcal", if (p.eatBack >= 1) "Added in full" else "Half added")
            }
        }

        SectionTitle("About you")
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            listOf("m" to "Male", "f" to "Female").forEachIndexed { i, (k, label) ->
                SegmentedButton(selected = sex == k, onClick = { sex = k }, shape = SegmentedButtonDefaults.itemShape(i, 2)) { Text(label) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(age, { age = digits(it, 3) }, label = { Text("Age") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
            OutlinedTextField(height, { height = decimal(it, 5) }, label = { Text("Height, cm") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(start, { start = decimal(it, 5) }, label = { Text("Start, kg") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
            OutlinedTextField(goal, { goal = decimal(it, 5) }, label = { Text("Goal, kg") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
        }
        Text("Pace", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PACES.forEach { r -> FilterChip(selected = rate == r, onClick = { rate = r }, label = { Text("${dec2(r)} kg/week") }) }
        }
        Text("Activity", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ACTIVITY.forEach { (v, label) -> FilterChip(selected = act == v, onClick = { act = v }, label = { Text(label) }) }
        }
        OutlinedTextField(own, { own = digits(it, 4) }, label = { Text("Own daily target, kcal") }, placeholder = { Text("Auto") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
        Text("Workout kcal", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EAT_BACK.forEach { (v, label) -> FilterChip(selected = eat == v, onClick = { eat = v }, label = { Text("$label to target") }) }
        }
        Button(
            onClick = {
                val np = Profile(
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
                scope.launch {
                    val nd = Store.update(ctx, undoable = true) { it.copy(profile = np) }
                    snack.undoable(ctx, "Target ${fmt(plan(nd).kcal)} kcal")
                }
            },
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text("Save goals") }

        OutlinedCard(Modifier.fillMaxWidth().clickable { nav.push("settings") }) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text("Settings", fontWeight = FontWeight.SemiBold)
                    Text("Theme, reminders, workout program, water, backup and your Gemini key", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
