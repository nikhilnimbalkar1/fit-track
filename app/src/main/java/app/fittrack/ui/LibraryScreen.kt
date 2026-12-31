package app.fittrack.ui

import app.fittrack.data.todayLetter
import app.fittrack.data.forToday
import app.fittrack.anim.litFor
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import app.fittrack.data.planName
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

/**
 * [mode]: empty to browse, ["add", letter] to add to a saved workout, or from the workout under way ["add", letter, "today"]
 * and ["swap", liftId, name], which are asked about on finishing.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(d: AppData, snack: SnackbarHostState, mode: List<String>) = Domain(Tab.Workout) { LibraryScreenIn(d, snack, mode) }

/** LibraryScreen in its part's colour; [Domain] above sets it. */
@Composable
private fun LibraryScreenIn(d: AppData, snack: SnackbarHostState, mode: List<String>) {
    val nav = LocalNav.current
    val all = rememberExercises()
    val anims = rememberAnims()
    val swapId = if (mode.firstOrNull() == "swap") mode.getOrNull(1) else null
    val swapName = mode.getOrNull(2)
    val addLetter = if (mode.firstOrNull() == "add") mode.getOrNull(1) else null
    val baseEx = swapId?.let { id -> BASE.values.flatten().firstOrNull { it.id == id }?.ex }
    var query by rememberSaveable { mutableStateOf("") }
    var gear by rememberSaveable { mutableStateOf("Your gear") }
    val like = remember(all) { groupOf(all?.firstOrNull { it.id == baseEx }) }
    var muscle by rememberSaveable(all == null) { mutableStateOf(like) }
    var animated by rememberSaveable { mutableStateOf(false) }
    val list = remember(all, query, gear, muscle, animated) { all?.let { findExercises(it, query, gear, muscle, animated) } }
    val suffix = mode.joinToString("") { "/" + seg(it) }

    val c = MaterialTheme.colorScheme
    ScreenScaffold(
        when {
            swapId != null -> "Swap ${swapName ?: "exercise"}"
            addLetter != null -> "Add to " + planName(d.workout, addLetter)
            else -> "Exercises"
        },
        onBack = nav.pop, edgeToEdgeBottom = true, spacing = 2.dp,
    ) {
        item {
            OutlinedTextField(
                // A swap starts at the same muscles; a name typed in is looked for everywhere.
                query, { if (query.isEmpty() && muscle == like) muscle = null; query = it.take(40) },
                placeholder = { Text("Search") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = if (query.isNotEmpty()) ({ IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, contentDescription = "Clear") } }) else null,
                singleLine = true, shape = CircleShape,
                colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = c.surfaceContainerHigh, focusedContainerColor = c.surfaceContainerHigh, unfocusedBorderColor = Color.Transparent),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GEAR.keys.forEach { g -> FilterChip(selected = gear == g, onClick = { gear = g }, label = { Text(g) }) }
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MUSCLES.keys.forEach { m -> FilterChip(selected = muscle == m, onClick = { muscle = if (muscle == m) null else m }, label = { Text(m) }) }
            }
        }
        if (list == null) {
            item { Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            return@ScreenScaffold
        }
        item {
            Text(
                "${list.size} exercise" + (if (list.size == 1) "" else "s"),
                style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 10.dp),
            )
        }
        if (list.isEmpty()) item { Empty(Icons.Filled.Search, "No exercises found") }
        itemsIndexed(list, key = { _, e -> e.id }) { i, e ->
            Row(
                Modifier.fillMaxWidth().clip(groupShape(i, list.size)).background(c.surfaceContainer)
                    .clickable { nav.push("ex/${e.id}$suffix") }.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val a = e.a?.let { anims[it] }
                if (a != null) {
                    AnimBox(a, Modifier.size(56.dp), background = c.surfaceContainerHighest, interactive = false, lit = litFor(e.pm), faint = litFor(e.sm))
                } else {
                    Box(Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(c.surfaceContainerHighest), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.FitnessCenter, contentDescription = null, tint = c.onSurfaceVariant, modifier = Modifier.size(22.dp))
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(e.n, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Text(
                        e.pm.firstOrNull()?.let(::cap).orEmpty(),
                        style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** One exercise: its animation, the muscles it works and how to do it. [mode] as in [LibraryScreen]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExerciseScreen(d: AppData, snack: SnackbarHostState, id: String, mode: List<String>) = Domain(Tab.Workout) { ExerciseScreenIn(d, snack, id, mode) }

/** ExerciseScreen in its part's colour; [Domain] above sets it. */
@Composable
private fun ExerciseScreenIn(d: AppData, snack: SnackbarHostState, id: String, mode: List<String>) {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val scope = nav.scope
    val all = rememberExercises()
    val anims = rememberAnims()
    val e = all?.firstOrNull { it.id == id }
    var adding by rememberSaveable { mutableStateOf(false) }
    val swapId = if (mode.firstOrNull() == "swap") mode.getOrNull(1) else null
    val swapName = mode.getOrNull(2)
    val addLetter = if (mode.firstOrNull() == "add") mode.getOrNull(1) else null
    val today = today()

    ScreenScaffold(
        e?.n ?: "Exercise", onBack = nav.pop, edgeToEdgeBottom = true,
        bottomBar = if (e == null) null else ({
            Box(Modifier.fillMaxWidth().padding(16.dp)) {
                if (swapId != null) BigButton("Use instead of ${swapName ?: "it"}", {
                    scope.launch {
                        val x = Store.change(ctx) { it.copy(workout = swapLift(forToday(it.workout, todayLetter(it.workout, today), today), swapId, Swap(e.n, e.id, e.a))) }
                        nav.pop(); nav.pop()
                        snack.undoable(ctx, "${e.n} in place of ${swapName ?: "the plan's exercise"}", x)
                    }
                })
                else BigButton(if (addLetter != null) "Add to " + planName(d.workout, addLetter) else "Add to a workout", { adding = true })
            }
        }),
    ) {
        if (all == null) {
            item { Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            return@ScreenScaffold
        }
        if (e == null) {
            item { Empty(Icons.Filled.Search, "Not in the list") }
            return@ScreenScaffold
        }
        val a = e.a?.let { anims[it] }
        if (a != null) {
            item {
                AnimBox(a, Modifier.fillMaxWidth().heightIn(max = 320.dp).aspectRatio(1.2f), background = MaterialTheme.colorScheme.surfaceContainer, lit = litFor(e.pm), faint = litFor(e.sm))
            }
        }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOfNotNull(cap(e.lvl).ifEmpty { null }, gearName(e.eq), cap(e.cat).ifEmpty { null }, e.f?.let { cap(it) }).forEach { Pill(it) }
            }
        }
        if (e.pm.isNotEmpty()) {
            item {
                FitCard {
                    Text("Works", style = MaterialTheme.typography.titleMedium)
                    Text(e.pm.joinToString(", ") { cap(it) }, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 4.dp))
                    if (e.sm.isNotEmpty()) Text("Also " + e.sm.joinToString(", "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (e.ins.isNotEmpty()) {
            item {
                FitCard {
                    Text("How to", style = MaterialTheme.typography.titleMedium)
                    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        e.ins.forEachIndexed { i, step ->
                            Row {
                                Box(Modifier.size(28.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                                    Text("${i + 1}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
                                }
                                Text(step, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(start = 12.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (adding && e != null) {
        val ex: ExEntry = e
        AddLiftDialog(d.workout, ex.n, addLetter, fixed = addLetter != null, onDismiss = { adding = false }) { n ->
            adding = false
            scope.launch {
                val x = Store.change(ctx) {
                    val w = if (mode.getOrNull(2) == "today") forToday(it.workout, n.letter, today) else it.workout
                    it.copy(workout = addCustom(w, n.letter, ex.n, n.sets, n.reps, n.kg, ex.a, ex.id))
                }
                if (addLetter != null) nav.pop()
                nav.pop()
                snack.undoable(ctx, "Added ${ex.n} to " + (Store.data.value?.workout?.let { planName(it, n.letter) } ?: "workout"), x)
            }
        }
    }
}
