package app.fittrack.ui

import app.fittrack.data.repsOk
import app.fittrack.data.Ranges
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.material3.SnackbarHostState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.fittrack.data.AppData
import app.fittrack.data.Lift
import app.fittrack.data.RepsTarget
import app.fittrack.data.SetSpec
import app.fittrack.data.Store
import app.fittrack.data.WorkoutState
import app.fittrack.data.editLift
import app.fittrack.data.editRows
import app.fittrack.data.isTimed
import app.fittrack.data.kg1
import app.fittrack.data.kgAt
import app.fittrack.data.mmss
import app.fittrack.data.planOf
import app.fittrack.data.repsAt
import app.fittrack.data.repsTarget
import app.fittrack.data.roundKg
import app.fittrack.data.rowAt
import app.fittrack.data.rowsOf
import app.fittrack.data.setTitle
import kotlinx.coroutines.launch

/** One exercise of a saved workout: a row for each set with its type, kg and reps, and the rest between them. */
@Composable
fun LiftEditor(d: AppData, snack: SnackbarHostState, letter: String, liftId: String) {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val w = d.workout
    val lift = planOf(w, letter)?.lifts?.firstOrNull { seg(it.id) == liftId || it.id == liftId }?.let { it.copy(kg = w.kg[it.id] ?: it.kg) }
    var typing by rememberSaveable { mutableStateOf<Int?>(null) }
    var target by rememberSaveable { mutableStateOf<Int?>(null) }
    if (lift == null) {
        ScreenScaffold("Exercise", onBack = nav.pop) { item { Empty(Icons.Filled.FitnessCenter, "Exercise removed") } }
        return
    }
    fun change(message: String? = null, f: (WorkoutState) -> WorkoutState) = nav.scope.launch {
        val x = Store.change(ctx) { it.copy(workout = f(it.workout)) }
        // The only message here is about a set that's gone.
        if (message != null) snack.undoable(ctx, message, x, long = true)
    }
    fun save(rows: List<SetSpec>, message: String? = null) = change(message) { editRows(it, letter, lift.id, rows) }
    val rows = rowsOf(lift)
    val c = MaterialTheme.colorScheme
    ScreenScaffold(lift.name, onBack = nav.pop, edgeToEdgeBottom = true) {
        item {
            FitCard(padding = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Set", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.width(44.dp))
                    listOf("kg", "Reps").forEach { Text(it, style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.weight(1f)) }
                    Spacer(Modifier.width(48.dp))
                }
                rows.indices.forEach { i ->
                    val k = i + 1
                    val kg = kgAt(lift, k, w.step)
                    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        SetBadge(lift, k) { typing = k }
                        Cell(if (kg > 0) kg1(kg) else "–", "${setTitle(lift, k)}, ${kg1(kg)} kg. Change") { target = k }
                        Cell(repsAt(lift, k), "${setTitle(lift, k)}, ${repsAt(lift, k)} reps. Change") { target = k }
                        IconButton(onClick = { save(rows.filterIndexed { x, _ -> x != i }, "Set removed") }, enabled = rows.size > 1) {
                            Icon(Icons.Filled.Delete, contentDescription = "Remove ${setTitle(lift, k).replaceFirstChar { it.lowercase() }}", tint = c.onSurfaceVariant)
                        }
                    }
                }
                BigButton("Add set", { save(rows + SetSpec()) }, Modifier.padding(top = 14.dp), icon = Icons.Filled.Add, tonal = true, enabled = rows.size < 20, height = 52.dp)
            }
        }
        item {
            FitCard(padding = 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Rest", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    fun rest(by: Int) = change { x -> editLift(x, letter, lift.id, lift.sets, lift.reps, (lift.rest + by).coerceIn(0, 600)) }
                    Stepper(mmss(lift.rest), { rest(-15) }, { rest(15) }, "rest", minusEnabled = lift.rest > 0)
                }
            }
        }
    }
    typing?.let { k ->
        SetTypeSheet(
            lift, k, onDismiss = { typing = null },
            onPick = { t -> typing = null; save(rows.mapIndexed { i, r -> if (i == k - 1 && r.type != t) SetSpec(t, r.reps) else r }) },
            onRemove = if (rows.size > 1) ({ typing = null; save(rows.filterIndexed { i, _ -> i != k - 1 }, "Set removed") }) else null,
        )
    }
    target?.let { k ->
        TargetDialog(lift, k, w.step, onDismiss = { target = null }) { reps, kg, all ->
            target = null
            val type = rowAt(lift, k).type
            save(rows.mapIndexed { i, r ->
                if (i != k - 1 && !(all && r.type == type)) r
                else r.copy(reps = if (reps == repsAt(lift, i + 1)) r.reps else reps, kg = if (kg == kgAt(lift, i + 1, w.step)) r.kg else kg)
            })
        }
    }
}

@Composable
private fun RowScope.Cell(text: String, says: String, onClick: () -> Unit) {
    Box(
        Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(onClick = onClick).semantics { contentDescription = says }.padding(horizontal = 6.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
}

private val SECONDS = Regex("\\s*\\b(s|sec|secs|seconds)\\b")

/** A set's kg and its reps from and to; saved for this set, or for every set like it. */
@Composable
fun TargetDialog(lift: Lift, k: Int, step: Double, onDismiss: () -> Unit, onSave: (String, Double, Boolean) -> Unit) {
    var kg by rememberSaveable { mutableDoubleStateOf(kgAt(lift, k, step)) }
    var reps by rememberSaveable { mutableStateOf(repsAt(lift, k)) }
    var tried by rememberSaveable { mutableStateOf(false) }
    val t = repsTarget(reps)
    val timed = isTimed(reps)
    val by = if (timed) 5 else 1
    fun set(x: RepsTarget) { reps = "$x" }
    fun save(all: Boolean) = if (repsOk(reps)) onSave(reps.trim(), kg, all) else tried = true
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(setTitle(lift, k)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                BigStepper("kg", kg1(kg), { kg = roundKg((kg - step).coerceAtLeast(0.0)) }, { kg = roundKg((kg + step).coerceAtMost(Ranges.LOAD.endInclusive)) }, minusEnabled = kg > 0, typed = Typed(Ranges.LOAD, "kg") { kg = roundKg(it) })
                if (t == null) RepsField(reps, { reps = it }, tried, Modifier.fillMaxWidth())
                else {
                    BigStepper("From", "${t.low}", { set(t.withLow(t.low - by)) }, { set(t.withLow(t.low + by)) }, minusEnabled = t.low > 1, typed = Typed(Ranges.SECONDS, whole = true) { set(t.withLow(it.toInt())) })
                    BigStepper("To", "${t.high}", { set(t.withHigh(t.high - by)) }, { set(t.withHigh(t.high + by)) }, minusEnabled = t.high > 1, typed = Typed(Ranges.SECONDS, whole = true) { set(t.withHigh(it.toInt())) })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = timed, onClick = { set(t.copy(rest = if (timed) SECONDS.replace(t.rest, "") else " s" + t.rest)) }, label = { Text("Seconds") })
                        val side = "/" in t.rest
                        FilterChip(selected = side, onClick = { set(t.copy(rest = if (side) t.rest.substringBefore("/").trimEnd() else t.rest + " / side")) }, label = { Text("Each side") })
                    }
                }
                if (lift.sets > 1) BigButton("Same for all sets", { save(true) }, tonal = true, height = 52.dp)
            }
        },
        confirmButton = { TextButton(onClick = { save(false) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
