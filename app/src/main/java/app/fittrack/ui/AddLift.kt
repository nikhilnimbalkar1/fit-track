package app.fittrack.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import app.fittrack.data.Ranges
import app.fittrack.data.WorkoutState
import app.fittrack.data.letters
import app.fittrack.data.nextLetter
import app.fittrack.data.planName
import app.fittrack.data.repsOk

/** What to add to which workout. */
class NewLift(val letter: String, val name: String, val sets: Int, val reps: String, val kg: Double)

/** Adds an exercise to a workout: [name] from the library, or one typed here when it's null. [fixed] is the workout, or null to choose it. */
@Composable
fun AddLiftDialog(w: WorkoutState, name: String?, start: String?, fixed: Boolean, onDismiss: () -> Unit, onLibrary: ((String) -> Unit)? = null, onAdd: (NewLift) -> Unit) {
    val existing = letters(w)
    var letter by rememberSaveable { mutableStateOf(start ?: existing.firstOrNull() ?: nextLetter(w)) }
    var own by rememberSaveable { mutableStateOf("") }
    var sets by rememberSaveable { mutableIntStateOf(3) }
    var reps by rememberSaveable { mutableStateOf("10–12") }
    var kg by rememberSaveable { mutableStateOf("") }
    var tried by rememberSaveable { mutableStateOf(false) }
    val good = repsOk(reps) && inRange(kg, Ranges.LOAD, optional = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add ${name ?: "exercise"}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!fixed) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (existing + nextLetter(w)).forEach { l ->
                        FilterChip(selected = letter == l, onClick = { letter = l }, label = { Text(if (l in existing) planName(w, l) else "New workout") })
                    }
                }
                if (onLibrary != null) AssistChip(
                    onClick = { onLibrary(letter) },
                    label = { Text("Exercise library") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
                if (name == null) OutlinedTextField(
                    own, { own = it.take(40) }, label = { Text("Exercise") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Sets", modifier = Modifier.weight(1f))
                    Stepper("$sets", { sets = (sets - 1).coerceAtLeast(1) }, { sets = (sets + 1).coerceAtMost(20) }, "sets", minusEnabled = sets > 1, plusEnabled = sets < 20)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RepsField(reps, { reps = it }, tried, Modifier.weight(1f))
                    NumberField("Weight, kg", kg, { kg = it }, Ranges.LOAD, "kg", Modifier.weight(1f), optional = true, tried = tried, placeholder = "0")
                }
            }
        },
        confirmButton = {
            TextButton(enabled = name != null || own.isNotBlank(), onClick = {
                if (good) onAdd(NewLift(letter, name ?: own.trim(), sets, reps.trim(), kg.toDoubleOrNull() ?: 0.0)) else tried = true
            }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Reps as a number or a range, with what goes with them: "10", "8–12 / side", "30 s". */
@Composable
fun RepsField(reps: String, onChange: (String) -> Unit, tried: Boolean, modifier: Modifier = Modifier) {
    val wrong = tried && !repsOk(reps)
    OutlinedTextField(
        reps, { onChange(it.take(14)) }, label = { Text("Reps") }, singleLine = true, isError = wrong,
        supportingText = if (wrong) ({ Text("Like 10 or 8–12") }) else null, modifier = modifier,
    )
}
