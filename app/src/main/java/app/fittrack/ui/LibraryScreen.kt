package app.fittrack.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.fittrack.anim.rememberAnims
import app.fittrack.data.AppData
import app.fittrack.data.BASE
import app.fittrack.data.ExEntry
import app.fittrack.data.ExerciseDb
import app.fittrack.data.GEAR
import app.fittrack.data.MUSCLES
import app.fittrack.data.Store
import app.fittrack.data.Swap
import app.fittrack.data.addCustom
import app.fittrack.data.cap
import app.fittrack.data.findExercises
import app.fittrack.data.gearName
import app.fittrack.data.letters
import app.fittrack.data.nextLetter
import app.fittrack.data.swapLift
import kotlinx.coroutines.launch

@Composable
fun rememberExercises(): List<ExEntry>? {
    val ctx = LocalContext.current
    val ready = ExerciseDb.cached()
    return produceState(ready) { if (ready == null) value = runCatching { ExerciseDb.load(ctx) }.getOrDefault(emptyList()) }.value
}

@Composable
fun TopBar(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
    }
}

/** Which muscle group a plan lift works, to start a swap search there. */
private fun groupOf(e: ExEntry?): String? = e?.pm?.firstOrNull()?.let { m -> MUSCLES.entries.firstOrNull { m in it.value }?.key }

/** [mode]: empty to browse, ["swap", liftId, name] to swap a plan lift, ["add", letter] to add to a workout. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(d: AppData, snack: SnackbarHostState, mode: List<String>) {
    val nav = LocalNav.current
    val all = rememberExercises()
    val anims = rememberAnims()
    val swapId = if (mode.firstOrNull() == "swap") mode.getOrNull(1) else null
    val swapName = mode.getOrNull(2)
    val addLetter = if (mode.firstOrNull() == "add") mode.getOrNull(1) else null
    val baseEx = swapId?.let { id -> BASE.values.flatten().firstOrNull { it.id == id }?.ex }
    var query by rememberSaveable { mutableStateOf("") }
    var gear by rememberSaveable { mutableStateOf("Your gear") }
    var muscle by rememberSaveable(all == null) { mutableStateOf(groupOf(all?.firstOrNull { it.id == baseEx })) }
    var animated by rememberSaveable { mutableStateOf(false) }
    val list = remember(all, query, gear, muscle, animated) { all?.let { findExercises(it, query, gear, muscle, animated) } }
    val suffix = mode.joinToString("") { "/" + seg(it) }

    Column(Modifier.fillMaxSize()) {
        TopBar(
            when {
                swapId != null -> "Swap ${swapName ?: "exercise"}"
                addLetter != null -> "Add to workout $addLetter"
                else -> "Exercise library"
            },
            onBack = nav.pop,
        )
        OutlinedTextField(
            query, { query = it.take(40) },
            placeholder = { Text("Search 870+ exercises") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = if (query.isNotEmpty()) ({ IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, contentDescription = "Clear") } }) else null,
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GEAR.keys.forEach { g -> FilterChip(selected = gear == g, onClick = { gear = g }, label = { Text(g) }) }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = animated, onClick = { animated = !animated }, label = { Text("Animated") })
            MUSCLES.keys.forEach { m -> FilterChip(selected = muscle == m, onClick = { muscle = if (muscle == m) null else m }, label = { Text(m) }) }
        }
        if (list == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }
        Text(
            "${list.size} exercise" + (if (list.size == 1) "" else "s") + if (gear == "Your gear") " for dumbbells, a bench and bodyweight" else "",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            items(list, key = { it.id }) { e ->
                Row(
                    Modifier.fillMaxWidth().clickable { nav.push("ex/${e.id}$suffix") }.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val a = e.a?.let { anims[it] }
                    if (a != null) {
                        AnimBox(a, Modifier.size(52.dp), still = 0.5f, background = MaterialTheme.colorScheme.surfaceContainerHigh)
                    } else {
                        Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainer), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.FitnessCenter, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(e.n, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            listOfNotNull(e.pm.firstOrNull()?.let(::cap), gearName(e.eq), cap(e.lvl).ifEmpty { null }).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                HorizontalDivider(Modifier.padding(start = 82.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            }
        }
    }
}

/** One exercise: its animation, the muscles it works and how to do it. [mode] as in [LibraryScreen]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExerciseScreen(d: AppData, snack: SnackbarHostState, id: String, mode: List<String>) {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val scope = nav.scope
    val all = rememberExercises()
    val anims = rememberAnims()
    val e = all?.firstOrNull { it.id == id }
    var adding by remember { mutableStateOf(false) }
    val swapId = if (mode.firstOrNull() == "swap") mode.getOrNull(1) else null
    val swapName = mode.getOrNull(2)
    val addLetter = if (mode.firstOrNull() == "add") mode.getOrNull(1) else null

    Column(Modifier.fillMaxSize()) {
        TopBar(e?.n ?: "Exercise", onBack = nav.pop)
        if (all == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }
        if (e == null) {
            Text("This exercise isn't in the list.", modifier = Modifier.padding(16.dp))
            return@Column
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val a = e.a?.let { anims[it] }
            if (a != null) {
                AnimBox(a, Modifier.fillMaxWidth().heightIn(max = 320.dp).aspectRatio(1.25f), background = MaterialTheme.colorScheme.surfaceContainer)
                Text("Tap the animation to pause it.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOfNotNull(cap(e.lvl).ifEmpty { null }, gearName(e.eq), cap(e.cat).ifEmpty { null }, e.f?.let { cap(it) }).forEach { SuggestionChip(onClick = {}, label = { Text(it) }) }
            }
            if (e.pm.isNotEmpty()) {
                Text("Works", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(e.pm.joinToString(", ") { cap(it) } + if (e.sm.isNotEmpty()) "; also " + e.sm.joinToString(", ") else "")
            }
            if (e.ins.isNotEmpty()) {
                Text("How to", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                e.ins.forEachIndexed { i, step ->
                    Row {
                        Text("${i + 1}.", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(28.dp))
                        Text(step, modifier = Modifier.weight(1f))
                    }
                }
            }
            Text(
                "Exercise text from the free exercise database (public domain). Animations are drawn for this app.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp),
            )
        }
        Box(Modifier.fillMaxWidth().padding(16.dp)) {
            when {
                swapId != null -> Button(
                    onClick = {
                        scope.launch {
                            Store.update(ctx, undoable = true) { it.copy(workout = swapLift(it.workout, swapId, Swap(e.n, e.id, e.a))) }
                            nav.pop(); nav.pop()
                            snack.undoable(ctx, "${e.n} in place of ${swapName ?: "the plan's exercise"}")
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) { Text("Use instead of ${swapName ?: "it"}", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                else -> Button(onClick = { adding = true }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Text(if (addLetter != null) "Add to workout $addLetter" else "Add to a workout")
                }
            }
        }
    }

    if (adding) {
        AddToWorkoutDialog(d, e?.n ?: "", addLetter, onDismiss = { adding = false }) { letter, sets, reps, kg ->
            adding = false
            val ex = e ?: return@AddToWorkoutDialog
            scope.launch {
                Store.update(ctx, undoable = true) { it.copy(workout = addCustom(it.workout, letter, ex.n, sets, reps, kg, ex.a, ex.id)) }
                if (addLetter != null) nav.pop()
                nav.pop()
                snack.undoable(ctx, "Added ${ex.n} to workout $letter")
            }
        }
    }
}

@Composable
private fun AddToWorkoutDialog(d: AppData, name: String, fixed: String?, onDismiss: () -> Unit, onAdd: (String, Int, String, Double) -> Unit) {
    val w = d.workout
    val existing = letters(w)
    val options = existing + nextLetter(w)
    var letter by remember { mutableStateOf(fixed ?: existing.first()) }
    var sets by remember { mutableIntStateOf(3) }
    var reps by remember { mutableStateOf("10–12") }
    var kg by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add $name") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (fixed == null) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        options.forEach { l -> FilterChip(selected = letter == l, onClick = { letter = l }, label = { Text(if (l in existing) "Workout $l" else "New workout $l") }) }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Sets", modifier = Modifier.weight(1f))
                    Stepper("$sets", { sets = (sets - 1).coerceAtLeast(1) }, { sets = (sets + 1).coerceAtMost(10) }, "sets", minusEnabled = sets > 1)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(reps, { reps = it.take(14) }, label = { Text("Reps") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(kg, { kg = decimal(it, 5) }, label = { Text("kg") }, placeholder = { Text("0") }, singleLine = true, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                }
            }
        },
        confirmButton = { TextButton(onClick = { onAdd(letter, sets, reps, kg.toDoubleOrNull() ?: 0.0) }) { Text("Add") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
